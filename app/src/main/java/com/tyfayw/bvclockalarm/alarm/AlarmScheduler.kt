// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.content.Context
import com.tyfayw.bvclockalarm.data.db.AlarmEntity

/**
 * 闹钟调度契约：唯一负责「把闹钟交给系统 AlarmManager」的入口。
 *
 * 设计约束：
 * - 所有调度动作都是挂起函数，内部切 IO，方便在协程里串行调用；
 * - [schedule] 会先取消同 id 的旧闹钟，避免重复触发；
 * - 精确闹钟权限缺失时**不抛异常**，而是自动降级为非精确并返回 false，
 *   由 UI 层根据 [canScheduleExactAlarms] 决定是否提示用户去授权。
 */
interface AlarmScheduler {

    /**
     * 注册某个闹钟的下一次响铃。
     *
     * @return true 表示使用了精确闹钟，false 表示权限缺失已降级
     */
    suspend fun schedule(alarm: AlarmEntity): Boolean

    /** 取消某个闹钟的全部待触发。
     */
    suspend fun cancel(alarmId: Long)

    /** 重排所有已启用闹钟（开机、时间变更、权限变更后调用）。 */
    suspend fun rescheduleAll()

    /** 注册贪睡：
     * @param alarmId 闹钟 id
     * @param triggerAtMillis 贪睡到期时间戳
     */
    suspend fun scheduleSnooze(alarmId: Long, triggerAtMillis: Long): Boolean

    /** 是否拥有精确闹钟权限（Android 12+ 可为 false）。 */
    fun canScheduleExactAlarms(): Boolean

    /** 跳转系统「闹钟和提醒」授权页；低版本无需跳转，直接返回。 */
    fun openExactAlarmSettings()

    /** 当前是否已忽略电池优化。 */
    fun isIgnoringBatteryOptimizations(): Boolean

    /** 请求加入电池优化白名单（系统弹窗）。 */
    fun requestIgnoreBatteryOptimizations()
}

/**
 * 调度相关的纯函数工具：计算触发时刻、构造 PendingIntent 参数等。
 * 与 [AlarmScheduler] 分离，便于单元测试。
 */
object AlarmIntentArgs {
    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val ACTION_RING = "com.tyfayw.bvclockalarm.action.RING"
    const val ACTION_DISMISS = "com.tyfayw.bvclockalarm.action.DISMISS"
    const val ACTION_SNOOZE = "com.tyfayw.bvclockalarm.action.SNOOZE"
}

/** 电池优化状态查询的结果，供 UI 展示。 */
data class BatteryOptimizationState(
    val ignoring: Boolean,
)

/** 供设置页读取的系统能力快照。 */
data class SystemCapabilitySnapshot(
    val canScheduleExact: Boolean,
    val notificationsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val canUseFullScreenIntent: Boolean,
)

/** 读取系统能力快照的工具。 */
fun interface SystemCapabilityReader {
    fun read(context: Context): SystemCapabilitySnapshot
}
