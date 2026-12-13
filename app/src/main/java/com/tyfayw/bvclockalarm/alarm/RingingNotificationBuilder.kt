// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.tyfayw.bvclockalarm.MainActivity
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.permission.isFullScreenIntentAllowed

/**
 * 响铃通知的唯一构造点：前台通知、锁屏全屏 Intent、贪睡/关闭按钮都在这里组装。
 *
 * 从 [RingingService] 拆出来的原因有两个：
 * 1. 通知细节（渠道、优先级、全屏降级）与「声音怎么放」是两件独立的事，混在一个类里
 *    会让 5 秒前台期限的同步段变得难以阅读；
 * 2. 通知 id / 请求码这类魔法值集中在此，避免和服务里的常量互相串号。
 */
internal class RingingNotificationBuilder(private val context: Context) {

    /**
     * 构造响铃通知。
     *
     * [snoozeMinutes] 为 0 时不加「贪睡」按钮：那个闹钟本身就不该有贪睡，
     * 点了只会进 RingingActionReceiver，白跑一趟还要读库。
     */
    fun build(alarmId: Long, text: String, snoozeMinutes: Int): Notification {
        val contentIntent = PendingIntent.getActivity(
            context,
            REQUEST_CONTENT,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(AlarmIntentArgs.EXTRA_ALARM_ID, alarmId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, AlarmNotificationChannels.RING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_alarm)
            .setContentTitle(context.getString(R.string.ring_notification_title))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setShowWhen(false)
            .setContentIntent(contentIntent)
            .addAction(
                R.drawable.ic_notification_dismiss,
                context.getString(R.string.ring_dismiss),
                actionIntent(alarmId, snooze = false),
            )

        if (snoozeMinutes > 0) {
            builder.addAction(
                R.drawable.ic_notification_snooze,
                context.getString(R.string.ring_snooze),
                actionIntent(alarmId, snooze = true),
            )
        }

        if (isFullScreenIntentAllowed(context)) {
            builder.setFullScreenIntent(contentIntent, true)
        } else {
            // Android 14 起全屏意图是用户可撤销权限。没有它也能响，
            // 只是不会自动亮屏弹页，因此只降级为普通高优先级通知，绝不抛异常。
            Log.w(TAG, "缺少全屏通知权限，改为普通高优先级通知")
        }
        return builder.build()
    }

    /** 进入前台；失败时退化为普通通知，绝不让进程崩掉。 */
    fun startForeground(notification: Notification) {
        try {
            // API 34 起必须显式声明前台类型，与 manifest 的 mediaPlayback 保持一致
            ServiceCompat.startForeground(
                context as android.app.Service,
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
            notify(notification)
        }
    }

    fun update(notification: Notification) {
        notify(notification)
    }

    private fun notify(notification: Notification) {
        try {
            context.getSystemService(NotificationManager::class.java)
                ?.notify(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            Log.w(TAG, "更新通知失败", e)
        }
    }

    private fun actionIntent(alarmId: Long, snooze: Boolean): PendingIntent {
        val action = if (snooze) AlarmIntentArgs.ACTION_SNOOZE else AlarmIntentArgs.ACTION_DISMISS
        val intent = Intent(context, RingingActionReceiver::class.java).apply {
            this.action = action
            putExtra(AlarmIntentArgs.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(
            context,
            if (snooze) REQUEST_SNOOZE else REQUEST_DISMISS,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val TAG = "RingingNotification"

        /** 响铃前台通知 id；重复响铃会覆盖同一条，不会堆出多条通知。 */
        const val NOTIFICATION_ID = 2001

        private const val REQUEST_CONTENT = 100
        private const val REQUEST_DISMISS = 101
        private const val REQUEST_SNOOZE = 102
    }
}
