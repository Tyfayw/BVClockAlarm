// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.data.db.RepeatDaysMask
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 下一次响铃时刻计算：全工程唯一实现。
 *
 * 闹钟列表的倒计时、调度器的 setExact、开机恢复后的重排都走这里，
 * 保证「界面上写的下一次」与「系统真正会响的时刻」永远一致。
 */
object AlarmTimeCalculator {

    /**
     * 计算某个闹钟的下一次触发时间戳（毫秒）。
     *
     * @param alarm 目标闹钟
     * @param nowMillis 当前时刻，便于测试注入
     * @return 下一次触发时刻；已失效（单次且响过）时返回 null
     */
    fun nextTriggerAt(alarm: AlarmEntity, nowMillis: Long): Long? {
        if (alarm.firedOnce && !alarm.isRepeating) return null
        val zone = ZoneId.systemDefault()
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDateTime()
        val next: LocalDateTime = if (alarm.isRepeating) {
            RepeatDaysMask.nextTrigger(
                hour = alarm.hour,
                minute = alarm.minute,
                mask = alarm.repeatDays,
                after = now,
            ) ?: return null
        } else {
            RepeatDaysMask.nextSingleTrigger(alarm.hour, alarm.minute, now)
        }
        return next.atZone(zone).toInstant().toEpochMilli()
    }

    /**
     * 计算贪睡后的再次响铃时间戳。
     */
    fun snoozeUntil(nowMillis: Long, snoozeMinutes: Int): Long =
        nowMillis + snoozeMinutes * MINUTE_MILLIS

    private const val MINUTE_MILLIS = 60L * 1000L
}
