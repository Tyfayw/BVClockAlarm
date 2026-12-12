// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.tyfayw.bvclockalarm.core.AlarmTimeCalculator
import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.permission.PermissionChecker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [AlarmScheduler] 的系统实现：把闹钟交给 AlarmManager。
 *
 * 三条铁律：
 * 1. 只有拿到精确闹钟权限才用 setExactAndAllowWhileIdle，否则降级 setAndAllowWhileIdle，
 *    绝不因为没权限就不注册——不注册等于闹钟彻底不响；
 * 2. PendingIntent 一律 FLAG_IMMUTABLE，Android 12+ 对可变 PendingIntent 直接抛异常；
 * 3. 普通闹钟与贪睡闹钟用不同的 requestCode，否则 FLAG_UPDATE_CURRENT 会互相覆盖，
 *    表现为「设了贪睡结果普通闹钟消失」。
 *
 * @param context 任意 Context，内部只保留 applicationContext
 * @param alarmRepository 读取/更新闹钟实体
 * @param permissionChecker 精确闹钟与电池优化的真实系统状态
 * @param ioDispatcher 便于测试注入，生产用 IO
 * @param nowMillis 当前时刻，便于测试注入
 */
class AlarmSchedulerImpl(
    context: Context,
    private val alarmRepository: AlarmRepository,
    private val permissionChecker: PermissionChecker,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : AlarmScheduler {

    // 只持有 Application Context：调度器可能被 Service / Receiver 长期引用
    private val appContext: Context = context.applicationContext

    override suspend fun schedule(alarm: AlarmEntity): Boolean = withContext(ioDispatcher) {
        scheduleInternal(alarm)
    }

    override suspend fun cancel(alarmId: Long) {
        withContext(ioDispatcher) { cancelInternal(alarmId) }
    }

    override suspend fun rescheduleAll() = withContext(ioDispatcher) {
        val enabled = try {
            alarmRepository.getEnabled()
        } catch (e: Exception) {
            // 读不到就放弃本次重排，但绝不能崩：开机广播里崩溃会连累系统重启循环
            Log.e(TAG, "读取已启用闹钟失败，跳过本次重排", e)
            return@withContext
        }
        Log.i(TAG, "开始重排闹钟，共 ${enabled.size} 个")
        enabled.forEach { alarm ->
            try {
                scheduleInternal(alarm)
            } catch (e: Exception) {
                // 单个闹钟失败不能影响其余闹钟
                Log.e(TAG, "重排闹钟失败 id=${alarm.id}", e)
            }
        }
    }

    override suspend fun scheduleSnooze(alarmId: Long, triggerAtMillis: Long): Boolean =
        withContext(ioDispatcher) {
            if (alarmId == AlarmEntity.ID_UNSET) {
                Log.w(TAG, "贪睡闹钟 id 非法，忽略")
                return@withContext false
            }
            if (triggerAtMillis <= nowMillis()) {
                // 时间已过：系统会立刻触发，正是「现在就要响」的语义，只记日志不做修正
                Log.w(TAG, "贪睡触发时间已过去，将立即响铃 id=$alarmId at=$triggerAtMillis")
            }
            setAlarm(alarmId, triggerAtMillis, isSnooze = true)
        }

    override fun canScheduleExactAlarms(): Boolean =
        permissionChecker.hasExactAlarmPermission(appContext)

    override fun openExactAlarmSettings() {
        // 低版本没有该授权页，PermissionChecker 内部已做版本守卫并直接返回
        permissionChecker.openExactAlarmSettings(appContext)
    }

    override fun isIgnoringBatteryOptimizations(): Boolean =
        permissionChecker.isIgnoringBatteryOptimizations(appContext)

    override fun requestIgnoreBatteryOptimizations() {
        permissionChecker.requestIgnoreBatteryOptimizations(appContext)
    }

    // ---------------- 内部实现 ----------------

    /** 调度单个闹钟；返回是否用上了精确闹钟。 */
    private fun scheduleInternal(alarm: AlarmEntity): Boolean {
        if (alarm.id == AlarmEntity.ID_UNSET) {
            Log.w(TAG, "闹钟尚未入库（id=0），跳过调度")
            return false
        }
        if (!alarm.enabled) {
            // 已关闭的闹钟必须顺手清掉残留的 PendingIntent，否则它还会在旧时间响
            cancelInternal(alarm.id)
            return false
        }
        val triggerAt = AlarmTimeCalculator.nextTriggerAt(alarm, nowMillis())
        if (triggerAt == null) {
            // 单次闹钟已响过（nextTriggerAt 返回 null）：不再注册，并清理残留
            Log.i(TAG, "闹钟 id=${alarm.id} 已无下一次触发，取消调度")
            cancelInternal(alarm.id)
            return false
        }
        val exact = setAlarm(alarm.id, triggerAt, isSnooze = false)
        Log.i(TAG, "调度闹钟 id=${alarm.id} at=$triggerAt exact=$exact")
        return exact
    }

    /** 真正调用 AlarmManager；返回是否精确。 */
    private fun setAlarm(alarmId: Long, triggerAtMillis: Long, isSnooze: Boolean): Boolean {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            Log.e(TAG, "无法获取 AlarmManager，闹钟无法注册 id=$alarmId")
            return false
        }
        val pendingIntent = buildPendingIntent(alarmId, isSnooze)
        val exact = canScheduleExactAlarms()
        return try {
            if (exact) {
                // setExactAndAllowWhileIdle 是 API 23+，minSdk 26 可直调；Doze 下也能准时唤醒
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
            } else {
                // 无精确权限：降级为非精确。setAndAllowWhileIdle 在 Doze 下仍会唤醒，
                // 只是系统可能推迟几分钟，比 set() 更可靠，也绝不会不响。
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
            }
            exact
        } catch (e: SecurityException) {
            // Android 12+ 权限在注册瞬间被撤销会抛 SecurityException：再降级一次，保证不丢闹钟
            Log.w(TAG, "精确闹钟被系统拒绝，降级为非精确 id=$alarmId", e)
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
            } catch (e2: Exception) {
                Log.e(TAG, "降级注册闹钟也失败 id=$alarmId", e2)
            }
            false
        } catch (e: Exception) {
            Log.e(TAG, "注册闹钟失败 id=$alarmId", e)
            false
        }
    }

    /** 取消普通 + 贪睡两个 PendingIntent，任何一个残留都会导致重复响铃。 */
    private fun cancelInternal(alarmId: Long) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            Log.e(TAG, "无法获取 AlarmManager，无法取消闹钟 id=$alarmId")
            return
        }
        for (isSnooze in BOOLEAN_CASES) {
            val pendingIntent = existingPendingIntent(alarmId, isSnooze) ?: continue
            try {
                alarmManager.cancel(pendingIntent)
                // 取消后立刻作废，避免这个实例继续占着 requestCode 造成后续 FLAG_UPDATE_CURRENT 复用
                pendingIntent.cancel()
            } catch (e: Exception) {
                Log.e(TAG, "取消闹钟失败 id=$alarmId isSnooze=$isSnooze", e)
            }
        }
    }

    /** 构造（必要时创建）指向 [AlarmReceiver] 的 PendingIntent。 */
    private fun buildPendingIntent(alarmId: Long, isSnooze: Boolean): PendingIntent =
        PendingIntent.getBroadcast(
            appContext,
            requestCodeFor(alarmId, isSnooze),
            ringIntent(alarmId, isSnooze),
            // FLAG_IMMUTABLE 是 Android 12+ 的硬性要求，缺了它创建 PendingIntent 直接崩溃
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** 仅查找已存在的 PendingIntent，不存在返回 null（避免取消时凭空创建出一个）。 */
    private fun existingPendingIntent(alarmId: Long, isSnooze: Boolean): PendingIntent? =
        PendingIntent.getBroadcast(
            appContext,
            requestCodeFor(alarmId, isSnooze),
            ringIntent(alarmId, isSnooze),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun ringIntent(alarmId: Long, isSnooze: Boolean): Intent =
        Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmIntentArgs.ACTION_RING
            putExtra(AlarmIntentArgs.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntentArgs.EXTRA_IS_SNOOZE, isSnooze)
        }

    /**
     * requestCode 由 id 推导：取低 30 位左移一位，最低位表示「是否贪睡」。
     * 这样普通闹钟与贪睡闹钟永远落在不同 requestCode 上，不会互相覆盖。
     */
    private fun requestCodeFor(alarmId: Long, isSnooze: Boolean): Int {
        val base = (alarmId and REQUEST_CODE_MASK).toInt() shl 1
        return if (isSnooze) base or 1 else base
    }

    private companion object {
        const val TAG = "AlarmScheduler"

        /** 30 位掩码：左移一位后仍不溢出 Int 的正数范围。 */
        const val REQUEST_CODE_MASK = 0x3FFF_FFFFL

        /** 普通 / 贪睡两种 PendingIntent 的遍历集合。 */
        val BOOLEAN_CASES = listOf(false, true)
    }
}
