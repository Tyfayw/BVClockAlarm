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
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.tyfayw.bvclockalarm.MainActivity
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.ErrorCode
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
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
    private var currentAlarmId: Long = AlarmEntity.ID_UNSET
    private var fallbackNotice: String? = null

    /**
     * 是否启用音量渐强。缓存成字段而不是每次查库：降级回调可能在主线程同步触发，
     * 那里不能做挂起查询，也不该为一个布尔值再访问一次数据库。
     */
    private var currentVolumeRamp: Boolean = true

    override fun onCreate() {
        super.onCreate()
        audioPlayer = AlarmAudioPlayer(this)
        vibrateHelper = VibrateHelper(this)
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
            // 系统用 null intent 重启服务时没有闹钟可响，直接退出，不要留下空壳前台服务
            Log.e(TAG, "缺少合法 alarmId，服务自停")
            stopSelf()
            return START_NOT_STICKY
        }
        currentAlarmId = alarmId

        // —— 同步段：必须先上通知，任何网络代码都不能出现在这之前 ——
        startAsForeground(buildNotification(alarmId, getString(R.string.ring_loading_audio)))

        lifecycleScope.launch {
            val alarm = loadAlarm(alarmId)
            publishSession(alarmId, alarm, preparing = true)
            if (alarm == null) {
                Log.e(TAG, "闹钟实体不存在 id=$alarmId")
                onAudioFailed(getString(R.string.ring_fallback_notice), null)
                return@launch
            }
            currentVolumeRamp = alarm.volumeRamp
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
    } catch (e: Exception) {
        Log.e(TAG, "读取闹钟失败 id=$alarmId", e)
        null
    }

    /**
     * 解析并播放。B 站不可用时**一定**退到系统铃声：
     * 闹钟的核心承诺是「一定会响」，音源只是附加体验。
     */
    private suspend fun startAudio(alarm: AlarmEntity) {
        val bvId = alarm.bvId
        if (bvId.isNullOrBlank()) {
            // 用户没绑 B 站视频（或已解绑），直接用系统铃声，这不是错误
            onAudioFailed(null, null)
            return
        }
        val result = try {
            val container = AppContainer.instance
            container.bvAudioCache.getOrResolve(bvId) { container.bvResolver.resolvePlayable(it) }
        } catch (e: Exception) {
            Log.e(TAG, "解析 B 站音频异常 bvId=$bvId", e)
            ApiResult.Error(ErrorCode.UNKNOWN, getString(R.string.error_unknown, e.message ?: ""), e)
        }
        when (result) {
            is ApiResult.Success -> {
                val source = result.data.audioSource
                // 主直链 + backupUrls 一起交给播放器，它会在失败时自行换源
                val urls = listOf(source.url) + source.backupUrls
                if (!audioPlayer.playBvAudio(urls, alarm.volumeRamp)) {
                    Log.w(TAG, "ExoPlayer 起播失败，降级系统铃声")
                    onAudioFailed(getString(R.string.ring_fallback_notice), null)
                } else {
                    updateNotification(getString(R.string.ring_notification_text))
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
     * 降级：播系统闹铃 + 把提示写进会话供响铃页展示。
     * 即使系统铃声也拿不到，也保持振动并停留在前台，绝不自停。
     */
    private fun onAudioFailed(notice: String?, errorNotice: String?) {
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
            ?.notify(NOTIFICATION_ID, buildNotification(currentAlarmId, text))
    }

    private fun buildNotification(alarmId: Long, text: String): Notification {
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
            .addAction(0, getString(R.string.ring_snooze), actionIntent(alarmId, true))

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
    }
}
