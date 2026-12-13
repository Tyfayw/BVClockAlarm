// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * AlarmManager 到点后的第一跳：读完闹钟实体 → 排好下一轮 → 拉起响铃前台服务。
 *
 * 三个刻意的设计：
 *
 * 1. **网络一律不在广播里做**。BroadcastReceiver 只有约 10 秒存活时间，
 *    B 站接口慢起来能拖到十几秒，解析必须交给 [RingingService]。
 * 2. **先拉服务，再排下一轮**。若顺序反过来，服务启动失败就等于「闹钟被吃掉」，
 *    用户第二天不会被叫醒；反之最坏只是重复响一次。
 * 3. **单次闹钟用 firedOnce 而不是 enabled 做闸门**。用户可能还要贪睡，
 *    此时把 enabled 置 false 会让贪睡路径读不到闹钟；真正 disable 放在用户点「关闭」时。
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        // 只认自己发出的 ACTION_RING。manifest 里本 receiver 是 exported=false，
        // 这里再做一次白名单校验，避免将来被同进程的其他广播误触发；
        // action 为 null 的意图同样拒绝，否则白名单形同虚设。
        if (action != AlarmIntentArgs.ACTION_RING) {
            Log.w(TAG, "忽略非响铃 action=$action")
            return
        }
        // 上面的 action 校验已经隐含 intent 非空（action 取自 intent?.action 且等于非空常量），
        // 编译器据此完成智能转换，此处无需再写安全调用
        val alarmId = intent.getLongExtra(AlarmIntentArgs.EXTRA_ALARM_ID, AlarmEntity.ID_UNSET)
        if (alarmId == AlarmEntity.ID_UNSET) {
            Log.e(TAG, "响铃广播缺少合法 alarmId，已丢弃")
            return
        }
        val isSnooze = intent.getBooleanExtra(AlarmIntentArgs.EXTRA_IS_SNOOZE, false)

        // goAsync 让 onReceive 立刻返回，数据库读取放到后台协程；finish() 必须在 finally 里
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                handleAlarm(context.applicationContext, alarmId, isSnooze)
            } catch (e: Exception) {
                // 广播里抛出任何异常都会触发「应用已停止运行」，宁可只记日志
                Log.e(TAG, "处理闹钟触发失败 id=$alarmId isSnooze=$isSnooze", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleAlarm(context: Context, alarmId: Long, isSnooze: Boolean) {
        val container = try {
            AppContainer.instance
        } catch (e: IllegalStateException) {
            Log.e(TAG, "依赖容器未初始化，无法响铃 id=$alarmId", e)
            return
        }
        val alarm = try {
            container.alarmRepository.getById(alarmId)
        } catch (e: Exception) {
            Log.e(TAG, "读取闹钟失败 id=$alarmId", e)
            null
        }
        if (alarm == null) {
            // 闹钟在响之前被删除：直接放弃，避免弹出一个找不到源头的响铃页
            Log.w(TAG, "闹钟不存在，可能已被删除 id=$alarmId")
            return
        }
        // 贪睡必须无视 enabled：单次闹钟响过一轮后已被 disable，
        // 若这里拦下来，用户点「贪睡」后就再也不会响 —— 这是最典型的线上事故。
        if (!alarm.enabled && !isSnooze) {
            Log.w(TAG, "闹钟已关闭，跳过响铃 id=$alarmId")
            return
        }

        startRinging(context, alarmId, isSnooze)

        // 贪睡是「同一轮响铃的延续」，不能推进重复规则，否则每次贪睡都会吞掉一个周期
        if (!isSnooze) {
            advanceSchedule(container.alarmRepository, container.alarmScheduler, alarm)
        }
    }

    /**
     * 响铃之后把调度推进到下一次。
     *
     * 重复闹钟：立刻排下一轮，否则用户关掉响铃后这个闹钟就永久消失了。
     * 单次闹钟：标记已响 + 取消残留，之后 [com.tyfayw.bvclockalarm.core.AlarmTimeCalculator]
     * 对它会返回 null，任何重排（开机 / 改时间）都不会再把它唤醒。
     */
    private suspend fun advanceSchedule(
        repository: AlarmRepository,
        scheduler: AlarmScheduler,
        alarm: AlarmEntity,
    ) {
        if (alarm.isRepeating) {
            try {
                scheduler.schedule(alarm)
            } catch (e: Exception) {
                Log.e(TAG, "排下一次闹钟失败 id=${alarm.id}", e)
            }
            return
        }
        try {
            repository.markFiredOnce(alarm.id)
            scheduler.cancel(alarm.id)
        } catch (e: Exception) {
            Log.e(TAG, "标记单次闹钟已响失败 id=${alarm.id}", e)
        }
    }

    private fun startRinging(context: Context, alarmId: Long, isSnooze: Boolean) {
        val intent = Intent(context, RingingService::class.java).apply {
            action = AlarmIntentArgs.ACTION_RING
            putExtra(AlarmIntentArgs.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntentArgs.EXTRA_IS_SNOOZE, isSnooze)
        }
        try {
            // 精确闹钟触发的广播属于系统豁免的后台启动前台服务场景，
            // 但 OEM 仍可能拒绝；拒绝时只能记录，不能让广播崩掉。
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            Log.e(TAG, "启动响铃前台服务失败 id=$alarmId", e)
        }
    }

    private companion object {
        const val TAG = "AlarmReceiver"
    }
}
