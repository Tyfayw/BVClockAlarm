// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.permission

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log

/**
 * 全屏 Intent（锁屏直接弹出响铃页）权限探测的唯一实现。
 *
 * 为什么单独抽出来：门禁说明页、设置页回显、响铃服务三处都要问同一个问题，
 * 早先每个调用点各写一份，版本分支和兜底策略稍有差异就会让「设置页显示已授权、
 * 响铃却不弹全屏」这类问题无从排查。现在逻辑只有一份，改一处即全部生效。
 *
 * 注意它**不参与门禁**：没有全屏权限时闹钟照样会响（降级成横幅通知），
 * 只影响能不能在锁屏上自动展示响铃页。
 */

/**
 * @return 是否允许发起全屏 Intent 通知。
 *         Android 14 以下不限制，直接返回 true；
 *         Android 14+ 读不到状态时按「允许」处理——真缺权限时系统会自动降级，
 *         不会崩溃，误报「不可用」反而会让用户去改一个没有问题的开关。
 */
fun isFullScreenIntentAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    if (manager == null) {
        Log.e(TAG, "无法获取 NotificationManager，按「允许」处理")
        return true
    }
    return try {
        manager.canUseFullScreenIntent()
    } catch (e: Exception) {
        Log.w(TAG, "读取全屏通知权限失败，按「允许」处理", e)
        true
    }
}

private const val TAG = "FullScreenIntentSupport"
