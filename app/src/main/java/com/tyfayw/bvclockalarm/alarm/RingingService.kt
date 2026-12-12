// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.tyfayw.bvclockalarm.MainActivity
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.bilibili.BilibiliConfig
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.ErrorCode
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 响铃前台服务：唯一负责「发出声音 + 振动 + 全屏通知」的地方。
 *
 * 生命周期被刻意压成两段，这是本文件最重要的设计：
 *
 * 1. **同步段**：`onStartCommand` 第一件事就是 `startForeground`。
 *    Android 要求 5 秒内进入前台，否则直接 `ForegroundServiceDidNotStartInTimeException` 崩溃。
 *    所以通知文案用「正在准备」，此时还不知道 B 站音频能不能拿到。
 * 2. **异步段**：网络解析放到 `lifecycleScope`，慢一点只影响音源，不影响存活。
 *
 * 继承 [LifecycleService] 是为了在 onDestroy 自动取消协程，手写 Job 容易泄漏。
 */
class RingingService : LifecycleService() {

    private lateinit var audioPlayer: AlarmAudioPlayer
    private lateinit var vibrateHelper: VibrateHelper
    private lateinit var wakeLock: RingingWakeLock
    private var currentAlarmId: Long = AlarmEntity.ID_UNSET
    private var fallbackNotice: String? = null

    /**
     * 是否启用音量渐强。缓存成字段而不是每次查库：降级回调可能在主线程同步触发，
     * 那里不能做挂起查询，也不该为一个布尔值再访问一次数据库。
     */
    private var currentVolumeRamp: Boolean = true

    /**
     * 当前闹钟的贪睡时长；0 表示用户关掉了贪睡。
     *
     * 通知在同步段就要发出去（早于读库），那一刻还不知道真实值，因此先用默认值占位，
     * 读到实体后立即回写并刷新通知的 action —— 否则「贪睡＝关闭」的闹钟也会挂着贪睡按钮。
     */
    private var cachedSnoozeMinutes: Int = AlarmEntity.DEFAULT_SNOOZE_MINUTES

    override fun onCreate() {
        super.onCreate()
        audioPlayer = AlarmAudioPlayer(this)
        vibrateHelper = VibrateHelper(this)
        wakeLock = RingingWakeLock(this)
        // 主直链 + 备用直链全部失败（直链过期最常见）时，立刻降级系统铃声而不是静默
        audioPlayer.onAllSourcesFailed = {
            onAudioFailed(getString(R.string.ring_fallback_notice), null)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val alarmId = intent?.getLongExtra(AlarmIntentArgs.EXTRA_ALARM_ID, AlarmEntity.ID_UNSET)
            ?: AlarmEntity.ID_UNSET
        if (alarmId == AlarmEntity.ID_UNSET) {
            // 系统用 null intent 重启服务时没有闹钟可响，直接退出，不要留下空壳前台服务。
            // 但本服务是由 startForegroundService 拉起的：不先进前台就 stopSelf，
            // 5 秒计时仍然会走完并抛 ForegroundServiceDidNotStartInTimeException。
            // 所以先补一个「正在准备」的通知再自停。
            Log.e(TAG, "缺少合法 alarmId，服务自停")
            startAsForeground(buildNotification(AlarmEntity.ID_UNSET, getString(R.string.ring_loading_audio), 0))
            stopSelf()
            return START_NOT_STICKY
        }
        currentAlarmId = alarmId

        // —— 同步段：必须先上通知，任何网络代码都不能出现在这之前 ——
        startAsForeground(
            buildNotification(alarmId, getString(R.string.ring_loading_audio), cachedSnoozeMinutes),
        )

        // 唤醒锁也必须在同步段拿：熄屏是闹钟最常见的触发场景，
        // 晚一步获取，CPU 可能已经休眠，后面的解析与播放直接卡死。
        // 用 renew 而不是 acquire：acquire 在已持有时直接返回，重复 onStartCommand
        // 不会重新计时，10 分钟超时可能正好落在第二只闹钟响到一半时。
        wakeLock.renew()

        lifecycleScope.launch {
            val alarm = loadAlarm(alarmId)
            if (!isAlive()) {
                Log.w(TAG, "服务已销毁，放弃本次响铃 id=$alarmId")
                return@launch
            }
            publishSession(alarmId, alarm, preparing = true)
            if (alarm == null) {
                Log.e(TAG, "闹钟实体不存在 id=$alarmId")
                onAudioFailed(getString(R.string.ring_fallback_notice), null)
                return@launch
            }
            currentVolumeRamp = alarm.volumeRamp
            // 贪睡时长以实体为准：同步段用的是默认值，这里回写并刷新通知按钮
            if (alarm.snoozeMinutes != cachedSnoozeMinutes) {
                cachedSnoozeMinutes = alarm.snoozeMinutes
                updateNotification(getString(R.string.ring_loading_audio))
            }
            if (alarm.vibrate) {
                try {
                    vibrateHelper.start()
                } catch (e: Exception) {
                    Log.w(TAG, "启动振动失败", e)
                }
            }
            startAudio(alarm)
        }
        // 不粘性：闹钟响过一次即过期，重启服务只会制造一个没人需要的响铃
        return START_NOT_STICKY
    }

    /** 读闹钟；失败一律返回 null，让上层走系统铃声兜底而不是崩掉。 */
    private suspend fun loadAlarm(alarmId: Long): AlarmEntity? = try {
        AppContainer.instance.alarmRepository.getById(alarmId)
    } catch (c: CancellationException) {
        // 服务销毁导致的取消不是「读取失败」，必须原样抛出，否则会继续去放系统铃声
        throw c
    } catch (e: Exception) {
        Log.e(TAG, "读取闹钟失败 id=$alarmId", e)
        null
    }

    /**
     * 解析并播放。B 站不可用时**一定**退到系统铃声：
     * 闹钟的核心承诺是「一定会响」，音源只是附加体验。
     *
     * 整条解析链有硬超时：两次串行接口 × 重试 × callTimeout 叠加起来最坏能到 70 秒以上，
     * 那段时间里只有振动、没有任何声音，用户完全可能以为闹钟没响。
     * 超过预算就当作解析失败，立刻降级。
     */
    private suspend fun startAudio(alarm: AlarmEntity) {
        if (!isAlive()) return
        val bvId = alarm.bvId
        if (bvId.isNullOrBlank()) {
            // 用户没绑 B 站视频（或已解绑），直接用系统铃声，这不是错误
            onAudioFailed(null, null)
            return
        }
        val resolved = try {
            withTimeoutOrNull(RING_RESOLVE_BUDGET_MILLIS) {
                val container = AppContainer.instance
                container.bvAudioCache.getOrResolve(bvId) { container.bvResolver.resolvePlayable(it) }
            }
        } catch (c: CancellationException) {
            // 服务销毁 / 用户关闭时协程被取消：不是错误，更不能在这里另起一路铃声
            throw c
        } catch (e: Exception) {
            Log.e(TAG, "解析 B 站音频异常 bvId=$bvId", e)
            ApiResult.Error(ErrorCode.UNKNOWN, getString(R.string.error_unknown, e.message ?: ""), e)
        }
        if (!isAlive()) return
        val result = resolved ?: run {
            Log.e(TAG, "解析 B 站音频超时（>${RING_RESOLVE_BUDGET_MILLIS}ms），降级系统铃声 bvId=$bvId")
            ApiResult.Error(ErrorCode.TIMEOUT, getString(R.string.error_timeout))
        }
        when (result) {
            is ApiResult.Success -> {
                val source = result.data.audioSource
                // 主直链 + backupUrls 一起交给播放器，它会在失败时自行换源。
                // Referer 必须带上：B 站 CDN 校验来源页，缺了直链一律 403。
                val urls = listOf(source.url) + source.backupUrls
                val started = audioPlayer.playBvAudio(urls, alarm.volumeRamp, bilibiliReferer(bvId))
                if (!started) {
                    Log.w(TAG, "ExoPlayer 起播失败，降级系统铃声")
                    onAudioFailed(getString(R.string.ring_fallback_notice), null)
                } else {
                    publishReady(bvTitle = result.data.videoInfo.title)
                }
            }
            is ApiResult.Error -> {
                // 无网单独给一句文案：用户更容易理解「是网络问题，不是 App 坏了」
                val notice = if (result.code == ErrorCode.NO_NETWORK) {
                    getString(R.string.ring_fallback_no_network)
                } else {
                    getString(R.string.ring_fallback_notice)
                }
                onAudioFailed(notice, result.userMessage)
            }
        }
    }

    /**
     * 播放成功收尾：把「正在准备」摘掉并补上视频标题。
     *
     * 漏掉这一步会让响铃页永久停在「正在准备 B 站音频…」，
     * 因为 RingingScreen 里 preparing 的优先级高于其它提示，会一直把真实内容挡住。
     */
    private fun publishReady(bvTitle: String?) {
        RingingSessionHolder.update { session ->
            session.copy(
                bvTitle = bvTitle ?: session.bvTitle,
                preparing = false,
            )
        }
        updateNotification(getString(R.string.ring_notification_text))
    }

    /** 服务是否仍然存活（未被销毁）；销毁后不得再启动任何播放。 */
    private fun isAlive(): Boolean = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    /** B 站直链要求的 Referer；取不到就不加，交由播放失败走降级。 */
    private fun bilibiliReferer(bvId: String): String? = try {
        BilibiliConfig.refererFor(bvId)
    } catch (e: Exception) {
        Log.w(TAG, "构造 Referer 失败 bvId=$bvId", e)
        null
    }

    /**
     * 降级：播系统闹铃 + 把提示写进会话供响铃页展示。
     * 即使系统铃声也拿不到，也保持振动并停留在前台，绝不自停。
     */
    private fun onAudioFailed(notice: String?, errorNotice: String?) {
        // 服务已被销毁（用户点了关闭）时再播铃声会变成「关了还在响」，且没人负责停
        if (!isAlive()) {
            Log.w(TAG, "服务已销毁，跳过降级播放 id=$currentAlarmId")
            return
        }
        if (notice != null) fallbackNotice = notice
        if (!audioPlayer.playFallbackRingtone(currentVolumeRamp)) {
            Log.e(TAG, "系统铃声也无法播放，仅保留振动 id=$currentAlarmId")
        }
        RingingSessionHolder.update { session ->
            session.copy(
                fallbackNotice = notice ?: session.fallbackNotice,
                errorNotice = errorNotice ?: session.errorNotice,
                preparing = false,
            )
        }
        updateNotification(getString(R.string.ring_notification_text))
    }

    private fun publishSession(alarmId: Long, alarm: AlarmEntity?, preparing: Boolean) {
        // 闹钟实体可能读不到（被删/库异常），此时用占位值也要发会话：
        // 响铃页没有 session 就完全空白，比显示「0:00」更糟。
        RingingSessionHolder.publish(
            RingingSession(
                alarmId = alarmId,
                hour = alarm?.hour ?: 0,
                minute = alarm?.minute ?: 0,
                label = alarm?.label ?: "",
                bvTitle = alarm?.videoTitle,
                fallbackNotice = fallbackNotice,
                snoozeMinutes = alarm?.snoozeMinutes ?: AlarmEntity.DEFAULT_SNOOZE_MINUTES,
                volumeRamp = alarm?.volumeRamp ?: true,
                preparing = preparing,
            ),
        )
    }

    // ————————————————— 通知 —————————————————

    private fun startAsForeground(notification: Notification) {
        try {
            // API 34 起必须显式声明前台类型，与 manifest 的 mediaPlayback 保持一致
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                },
            )
        } catch (e: Exception) {
            // 极端情况下（权限被撤销）前台失败；退化为普通通知，别让进程崩掉
            Log.e(TAG, "startForeground 失败，退化为普通通知", e)
            guard("发送普通通知") {
                getSystemService(NotificationManager::class.java)
                    ?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun updateNotification(text: String) = guard("更新通知") {
        getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(currentAlarmId, text, cachedSnoozeMinutes))
    }

    /**
     * 构造响铃通知。
     *
     * [snoozeMinutes] 为 0 时不加「贪睡」按钮：那个闹钟本身就不该有贪睡，
     * 点了只会进 RingingActionReceiver，白跑一趟还要读库。
     */
    private fun buildNotification(alarmId: Long, text: String, snoozeMinutes: Int): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            REQUEST_CONTENT,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(AlarmIntentArgs.EXTRA_ALARM_ID, alarmId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, AlarmNotificationChannels.RING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.ring_notification_title))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setShowWhen(false)
            .setContentIntent(contentIntent)
            .addAction(0, getString(R.string.ring_dismiss), actionIntent(alarmId, false))

        if (snoozeMinutes > 0) {
            builder.addAction(0, getString(R.string.ring_snooze), actionIntent(alarmId, true))
        }

        if (canUseFullScreenIntent()) {
            builder.setFullScreenIntent(contentIntent, true)
        } else {
            // Android 14 起全屏意图是用户可撤销权限。没有它也能响，
            // 只是不会自动亮屏弹页，因此只降级为普通高优先级通知，绝不抛异常。
            Log.w(TAG, "缺少全屏通知权限，改为普通高优先级通知")
        }
        return builder.build()
    }

    private fun actionIntent(alarmId: Long, snooze: Boolean): PendingIntent {
        val action = if (snooze) AlarmIntentArgs.ACTION_SNOOZE else AlarmIntentArgs.ACTION_DISMISS
        val intent = Intent(this, RingingActionReceiver::class.java).apply {
            this.action = action
            putExtra(AlarmIntentArgs.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(
            this,
            if (snooze) REQUEST_SNOOZE else REQUEST_DISMISS,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canUseFullScreenIntent(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        return try {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.canUseFullScreenIntent() ?: true
        } catch (e: Exception) {
            Log.w(TAG, "查询全屏意图权限失败，按允许处理", e)
            true
        }
    }

    // ————————————————— 销毁 —————————————————

    override fun onDestroy() {
        // 顺序：先静音（用户最在意），再清会话（UI 依据），最后撤通知
        guard("释放播放器") { audioPlayer.stop() }
        guard("停止振动") { vibrateHelper.stop() }
        // 与 acquire 成对释放；即便上面任何一步抛异常，也必须走到这里，否则白耗电
        guard("释放唤醒锁") { wakeLock.release() }
        RingingSessionHolder.clear()
        guard("移除前台通知") {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }

    /** 收尾动作互相独立，一个失败不能连累下一个；抽出来避免重复的 try/catch 噪音。 */
    private fun guard(what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "$what 异常", e)
        }
    }

    private companion object {
        const val TAG = "RingingService"
        const val NOTIFICATION_ID = 1001
        const val REQUEST_CONTENT = 2001
        const val REQUEST_DISMISS = 2002
        const val REQUEST_SNOOZE = 2003

        /**
         * 解析 B 站音频的总预算。
         *
         * 底层是「视频信息 + 播放地址」两次串行请求，各自带 8s 连接 / 12s 读取超时，
         * 再叠加重试退避，最坏能拖到一分钟以上。而这段时间用户只听到振动。
         * 超过这个预算就当作解析失败、立刻降级系统铃声 —— 闹钟首要承诺是「一定响」。
         */
        const val RING_RESOLVE_BUDGET_MILLIS = 10_000L
    }
}
