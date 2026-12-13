// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Intent
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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

    /** 通知组装全部收敛到 [RingingNotificationBuilder]，服务只负责「什么时候发」。 */
    private val notificationBuilder by lazy { RingingNotificationBuilder(this) }

    /** B 站音频解析（含超时预算与失败文案）收敛到 [BvRingtoneLoader]。 */
    private val bvRingtoneLoader by lazy { BvRingtoneLoader(this) }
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
            val placeholder = notificationBuilder.build(
                AlarmEntity.ID_UNSET,
                getString(R.string.ring_loading_audio),
                0,
            )
            notificationBuilder.startForeground(placeholder)
            stopSelf()
            return START_NOT_STICKY
        }
        currentAlarmId = alarmId

        // —— 同步段：必须先上通知，任何网络代码都不能出现在这之前 ——
        notificationBuilder.startForeground(
            notificationBuilder.build(alarmId, getString(R.string.ring_loading_audio), cachedSnoozeMinutes),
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
        val result = bvRingtoneLoader.load(bvId)
        if (!isAlive()) return
        when (result) {
            is ApiResult.Success -> {
                val source = result.data.audioSource
                // 主直链 + backupUrls 一起交给播放器，它会在失败时自行换源。
                // Referer 必须带上：B 站 CDN 校验来源页，缺了直链一律 403。
                val urls = listOf(source.url) + source.backupUrls
                val started = audioPlayer.playBvAudio(
                    urls,
                    alarm.volumeRamp,
                    bvRingtoneLoader.refererFor(bvId),
                )
                if (!started) {
                    Log.w(TAG, "ExoPlayer 起播失败，降级系统铃声")
                    onAudioFailed(getString(R.string.ring_fallback_notice), null)
                } else {
                    publishReady(bvTitle = result.data.videoInfo.title)
                }
            }
            is ApiResult.Error -> onAudioFailed(bvRingtoneLoader.failureNotice(result.code), result.userMessage)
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

    /** 只更新文案；按钮与全屏意图由 [RingingNotificationBuilder] 统一决定。 */
    private fun updateNotification(text: String) {
        guard("更新通知") {
            notificationBuilder.update(
                notificationBuilder.build(currentAlarmId, text, cachedSnoozeMinutes),
            )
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
    }
}
