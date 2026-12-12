// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.permission

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.core.content.ContextCompat

/**
 * [PermissionChecker] 的系统实现：只读取**真实系统状态**，不读本地缓存。
 *
 * 为什么每个方法都接收 Context 而不是在构造时持有：
 * 门禁判定、设置页回显、响铃服务各自拿到的是不同生命周期的 Context，
 * 由调用方传入可以避免把 Activity 泄漏进长生命周期对象。
 */
class PermissionCheckerImpl : PermissionChecker {

    // ---------------- 状态读取 ----------------

    override fun hasNotificationPermission(context: Context): Boolean {
        // Android 13 起通知是运行时权限；13 以下默认授予，直接视为已授权
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun hasExactAlarmPermission(context: Context): Boolean {
        // Android 12 起才有「闹钟和提醒」授权；12 以下 SCHEDULE_EXACT_ALARM 在安装时自动授予
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            Log.e(TAG, "无法获取 AlarmManager，按「无精确闹钟权限」处理")
            return false
        }
        return try {
            alarmManager.canScheduleExactAlarms()
        } catch (e: Exception) {
            // 个别 ROM 在受限用户下会抛异常；保守返回 false，让调度器走非精确降级
            Log.w(TAG, "读取精确闹钟权限失败，按未授权处理", e)
            false
        }
    }

    override fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager == null) {
            Log.e(TAG, "无法获取 PowerManager，按「未加入白名单」处理")
            return false
        }
        return try {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } catch (e: Exception) {
            Log.w(TAG, "读取电池优化白名单状态失败", e)
            false
        }
    }

    override fun canUseFullScreenIntent(context: Context): Boolean {
        // Android 14 起全屏通知需要单独授权；14 以下不限制
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (notificationManager == null) {
            Log.e(TAG, "无法获取 NotificationManager，按「可用」处理")
            return true
        }
        return try {
            notificationManager.canUseFullScreenIntent()
        } catch (e: Exception) {
            // 读不到就当作可用：真缺权限时系统会自动把全屏通知降级成横幅，不会崩溃
            Log.w(TAG, "读取全屏通知权限失败，按「可用」处理", e)
            true
        }
    }

    override fun allGranted(context: Context): Boolean {
        // 电池优化与全屏通知只影响体验、不影响「能不能响」，因此不参与门禁，
        // 否则用户会卡在说明页无法进入 App。
        return hasNotificationPermission(context) && hasExactAlarmPermission(context)
    }

    // ---------------- 跳转设置页 ----------------

    override fun openNotificationSettings(context: Context) {
        // 首选本 App 的通知分类页，失败再退到应用详情页，最后退到系统设置首页
        startFirstAvailable(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            appDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    override fun openExactAlarmSettings(context: Context) {
        // Android 12 以下没有这个授权页，直接返回，不算失败
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        startFirstAvailable(
            context,
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(packageUri(context)),
            appDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    override fun requestIgnoreBatteryOptimizations(context: Context) {
        if (isIgnoringBatteryOptimizations(context)) return
        startFirstAvailable(
            context,
            // 直接弹系统确认框。注意清单里该权限带 maxSdkVersion=33，
            // Android 14 上这个 Intent 可能不可用，因此必须保留后面的降级候选
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(packageUri(context)),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            appDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    override fun openFullScreenIntentSettings(context: Context) {
        // 仅 Android 14+ 有「全屏通知」独立开关
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        startFirstAvailable(
            context,
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData(packageUri(context)),
            appDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    override fun launchNotificationPermission(
        launcher: ManagedActivityResultLauncher<String, Boolean>,
    ) {
        // 系统授权框只能由 Activity 的 launcher 发起；Android 13 以下该权限默认已授予，
        // 这里调用也只会立刻回调 granted = true，因此不需要版本分支。
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // ---------------- 内部工具 ----------------

    /**
     * 依次尝试候选 Intent，任意一个能拉起即成功。
     *
     * 为什么不只用一个 Intent：国产 ROM 经常把系统设置页改名或移除，
     * 单点跳转失败会让用户以为按钮坏了，所以这里逐级降级并在最后打日志。
     */
    private fun startFirstAvailable(context: Context, vararg candidates: Intent): Boolean {
        for (candidate in candidates) {
            try {
                // 从 Application/Service 启动 Activity 必须带 NEW_TASK，从 Activity 启动时带上也安全
                candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(candidate)
                return true
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "设置页不存在，尝试下一个候选：${candidate.action}", e)
            } catch (e: SecurityException) {
                // 部分 ROM 对系统设置页做了调用方校验，同样降级到下一个候选
                Log.w(TAG, "设置页拒绝跳转，尝试下一个候选：${candidate.action}", e)
            }
        }
        Log.e(TAG, "所有设置页候选均不可用，请用户手动在系统设置中操作")
        return false
    }

    private fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(packageUri(context))

    private fun packageUri(context: Context): Uri =
        Uri.fromParts("package", context.packageName, null)

    private companion object {
        const val TAG = "PermissionChecker"
    }
}
