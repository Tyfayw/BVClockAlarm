// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.tyfayw.bvclockalarm.core.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 系统级「闹钟可能全丢」的恢复入口。
 *
 * AlarmManager 里注册的闹钟不会跨重启存活，系统也不会替我们恢复；
 * 只要进程被杀后重排没做，用户就会遇到「闹钟明明开着却一次没响」——
 * 这是闹钟类 App 最常见的差评来源。因此任何可能让 PendingIntent 失效的事件，
 * 都要重新排一遍。
 *
 * 代码里认的 action 与 AndroidManifest 中 `.alarm.BootReceiver` 的 intent-filter 一一对应：
 * BOOT_COMPLETED / LOCKED_BOOT_COMPLETED / QUICKBOOT_POWERON / MY_PACKAGE_REPLACED /
 * TIME_SET / TIMEZONE_CHANGED / SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED。
 *
 * 其中 QUICKBOOT_POWERON 是为国产 ROM 补的：部分厂商（含 MIUI 等）开机不发标准
 * BOOT_COMPLETED 而发这个私有 action，漏掉它会导致重启后闹钟静默失联。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) {
            Log.w(TAG, "忽略未知 action=$action")
            return
        }
        // LOCKED_BOOT_COMPLETED 在用户解锁前到达，此时凭证加密存储还没解锁，
        // Room 数据库读不出数据，硬读只会拿到异常或空表。
        // 真正的重排交给随后的 BOOT_COMPLETED，这里直接返回才是正确做法。
        if (action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            Log.i(TAG, "收到 LOCKED_BOOT_COMPLETED，等解锁后的 BOOT_COMPLETED 再重排")
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // 精确闹钟权限被用户授予/撤销时会发 SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED，
                // 撤销后之前用 setExact 注册的闹钟会被系统清空，必须重排成降级模式。
                Log.i(TAG, "开始重排闹钟，触发来源 action=$action")
                AppContainer.instance.alarmScheduler.rescheduleAll()
            } catch (e: IllegalStateException) {
                Log.e(TAG, "依赖容器未初始化，跳过重排 action=$action", e)
            } catch (e: Exception) {
                // 开机广播里崩溃会被系统计入「应用反复崩溃」，必须吞掉并记录
                Log.e(TAG, "重排闹钟失败 action=$action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"

        /** 允许触发重排的 action 白名单。 */
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            // 部分国产 ROM 的开机广播，非标准 action，故用字面量
            "android.intent.action.QUICKBOOT_POWERON",
            // 系统常量 "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"，
            // API 31 才有对应常量，这里用字面量以兼容低版本编译。
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
