// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.tyfayw.bvclockalarm.R

/**
 * 通知渠道的集中定义。
 *
 * 为什么必须集中：Android 8.0 起，渠道的重要性 / 声音 / 振动只在**首次创建**时生效，
 * 之后改代码不会影响已经存在的渠道。把 id 和参数放在一处，避免响铃服务
 * 与服务外的其他通知各自创建出两个行为不同的渠道。
 *
 * 由 [com.tyfayw.bvclockalarm.BvClockApplication] 在 onCreate 调用 [createAll]，
 * 保证任何通知发出之前渠道已经就绪。
 */
object AlarmNotificationChannels {

    /** 闹钟响铃渠道：全屏 + 高优先级 + 振动。 */
    const val RING_CHANNEL_ID = "alarm_ring"

    /** 常驻 / 提示类通知渠道，重要性低，不打扰用户。 */
    const val SILENT_CHANNEL_ID = "alarm_silent"

    /**
     * 创建全部渠道。重复调用安全（已存在则忽略参数），
     * 因此 Application.onCreate 每次启动都调用不需要额外去重。
     */
    fun createAll(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (manager == null) {
            // 极少数受限场景拿不到服务；通知发不出去，但不该让 App 启动崩溃
            Log.e(TAG, "无法获取 NotificationManager，跳过通知渠道创建")
            return
        }
        // API 26 以下没有渠道概念（minSdk 26，此分支仅作语义完整，避免未来降低 minSdk 时出错）
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val ringChannel = NotificationChannel(
            RING_CHANNEL_ID,
            context.getString(R.string.ring_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.ring_channel_desc)
            // 锁屏上必须能直接看到闹钟，否则用户解锁后才发现
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = VIBRATION_PATTERN
            enableLights(true)
            // 渠道本身不出声：声音由 ExoPlayer / Ringtone 播放，
            // 若渠道也出声会与播放器叠成两路声音。
            setSound(null, null)
            setShowBadge(false)
        }

        val silentChannel = NotificationChannel(
            SILENT_CHANNEL_ID,
            context.getString(R.string.app_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        try {
            manager.createNotificationChannels(listOf(ringChannel, silentChannel))
        } catch (e: Exception) {
            Log.e(TAG, "创建通知渠道失败", e)
        }
    }

    /** 响铃渠道是否仍然存在（用户可在系统设置里删除渠道）。 */
    fun ringChannelExists(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return try {
            manager.getNotificationChannel(RING_CHANNEL_ID) != null
        } catch (e: Exception) {
            Log.w(TAG, "读取响铃渠道失败", e)
            false
        }
    }

    /** 用户是否整体关闭了本 App 的通知。 */
    fun notificationsEnabled(context: Context): Boolean = try {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    } catch (e: Exception) {
        Log.w(TAG, "读取通知开关失败，按已开启处理", e)
        true
    }

    /**
     * 闹钟播放用的音频属性。
     * 用 USAGE_ALARM 才能走「闹钟」音量通道，并在勿扰模式下按闹钟例外放行。
     */
    val ALARM_AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    /** 振动节奏：响-停-响，接近系统闹钟的手感。 */
    private val VIBRATION_PATTERN = longArrayOf(0L, 800L, 600L, 800L, 600L)

    private const val TAG = "AlarmChannels"
}
