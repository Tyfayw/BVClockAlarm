// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.tyfayw.bvclockalarm.core.AlarmTimeCalculator
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 响铃页与通知按钮的唯一出口：关闭 / 贪睡。
 *
 * 为什么不用 bind 或直接调服务方法？
 * 响铃页可能在通知栏、锁屏、全屏 Activity 三个入口被点，用广播能保证
 * 「无论 UI 是否还活着」都能把命令送到，也避免 Activity 持有 Service 引用导致泄漏。
 *
 * 顺序刻意固定为「先做业务动作（贪睡排程 / 关闭落库），再停服务」：
 * 若先停服务，进程可能在落库前被回收，贪睡就丢了 —— 用户会以为按了却没响。
 */
class RingingActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val alarmId = intent.getLongExtra(AlarmIntentArgs.EXTRA_ALARM_ID, AlarmEntity.ID_UNSET)
        if (alarmId == AlarmEntity.ID_UNSET) {
            Log.e(TAG, "收到 $action 但缺少合法 alarmId，已忽略")
            return
        }
        if (action != AlarmIntentArgs.ACTION_DISMISS && action != AlarmIntentArgs.ACTION_SNOOZE) {
            Log.w(TAG, "忽略未知 action=$action")
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (action == AlarmIntentArgs.ACTION_SNOOZE) {
                    handleSnooze(context.applicationContext, alarmId)
                } else {
                    handleDismiss(context.applicationContext, alarmId)
                }
            } catch (e: Exception) {
                // 广播抛异常会直接 ANR/崩溃；兜底必须停掉响铃，否则铃声停不下来更糟
                Log.e(TAG, "处理 $action 失败 id=$alarmId", e)
                stopRinging(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * 关闭：停响铃 + 清会话 + 单次闹钟彻底关闭。
     *
     * 重复闹钟在这里**不做** disable：AlarmReceiver 已经排好了下一轮，
     * 这里的 enabled 只表示「用户是否还想要这个闹钟」，不该被一次关闭改掉。
     */
    private suspend fun handleDismiss(context: Context, alarmId: Long) {
        val repository = try {
            AppContainer.instance.alarmRepository
        } catch (e: IllegalStateException) {
            Log.e(TAG, "容器未初始化，只能停响铃 id=$alarmId", e)
            null
        }
        if (repository != null) {
            try {
                val alarm = repository.getById(alarmId)
                if (alarm != null && !alarm.isRepeating) {
                    repository.setEnabled(alarmId, false)
                }
            } catch (e: Exception) {
                Log.e(TAG, "关闭时更新闹钟状态失败 id=$alarmId", e)
            }
        }
        stopRinging(context)
    }

    /**
     * 贪睡：按闹钟自身配置的分钟数重新注册一次性闹钟。
     *
     * 关键：**无论能否读到闹钟实体，都必须把贪睡排上去**。
     * 之前写成「读不到实体就跳过排程」，结果是用户点了贪睡、界面也关了、闹钟却再也不会响 ——
     * 这是比「不响」更严重的静默失败。读不到就用默认分钟数兜底。
     */
    private suspend fun handleSnooze(context: Context, alarmId: Long) {
        // 调度器必须先独立拿到：它和「读实体」是两件不相关的事，
        // 读实体抛异常不能连累排程，否则贪睡会被静默丢掉（用户以为按了却没响）。
        val scheduler = try {
            AppContainer.instance.alarmScheduler
        } catch (e: IllegalStateException) {
            Log.e(TAG, "容器未初始化，贪睡无法排程 id=$alarmId", e)
            null
        }
        if (scheduler == null) {
            // 连调度器都没有就真的没法排贪睡了，只能停响铃，不能装作已排上
            Log.e(TAG, "贪睡排程不可用，直接停响铃 id=$alarmId")
            stopRinging(context)
            return
        }

        var minutes = AlarmEntity.DEFAULT_SNOOZE_MINUTES
        try {
            val alarm = AppContainer.instance.alarmRepository.getById(alarmId)
            if (alarm == null) {
                Log.w(TAG, "贪睡目标闹钟已不存在，仍按默认分钟数排程 id=$alarmId")
            } else if (alarm.snoozeMinutes <= 0) {
                // 用户把该闹钟的贪睡关掉了：这是「关闭」语义，不能凭空造出一次延后响铃
                Log.w(TAG, "该闹钟未启用贪睡，按关闭处理 id=$alarmId")
                handleDismiss(context, alarmId)
                return
            } else {
                minutes = alarm.snoozeMinutes
            }
        } catch (e: Exception) {
            Log.e(TAG, "读取闹钟失败，用默认分钟数继续贪睡 id=$alarmId", e)
        }

        val triggerAt = AlarmTimeCalculator.snoozeUntil(System.currentTimeMillis(), minutes)
        try {
            scheduler.scheduleSnooze(alarmId, triggerAt)
        } catch (e: Exception) {
            Log.e(TAG, "贪睡排程失败 id=$alarmId", e)
        }
        stopRinging(context)
    }

    /** 停服务并清空会话。两件事都要做：服务可能已被系统杀掉，会话却还留着。 */
    private fun stopRinging(context: Context) {
        try {
            context.stopService(Intent(context, RingingService::class.java))
        } catch (e: Exception) {
            Log.e(TAG, "停止响铃服务失败", e)
        }
        // 兜底清理：即使 onDestroy 没走到（进程被杀），响铃页也不会残留一个假会话
        RingingSessionHolder.clear()
    }

    private companion object {
        const val TAG = "RingingActionReceiver"
    }
}
