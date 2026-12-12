// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.data.db.RepeatDaysMask
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 下一次响铃时刻计算的单元测试。
 *
 * 这是「界面显示的下一次」与「系统真正会响的时刻」的唯一计算入口，
 * 一旦算错，表现就是闹钟不响或提前响，因此单独覆盖。
 */
class AlarmTimeCalculatorTest {

    private fun millisOf(dateTime: LocalDateTime): Long =
        dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** 构造一个只关心时间与重复规则的最小闹钟实体。 */
    private fun testAlarm(repeatDays: Int, firedOnce: Boolean): AlarmEntity = AlarmEntity(
        id = 1L,
        hour = 8,
        minute = 0,
        repeatDays = repeatDays,
        firedOnce = firedOnce,
    )

    @Test
    fun `单次闹钟当天未到点 取今天`() {
        // 2026-06-01 是周一，07:00 询问 08:30 的闹钟
        val now = LocalDateTime.of(2026, 6, 1, 7, 0)
        val next = RepeatDaysMask.nextSingleTrigger(8, 30, now)
        assertEquals(LocalDateTime.of(2026, 6, 1, 8, 30), next)
    }

    @Test
    fun `单次闹钟当天已过点 取明天`() {
        val now = LocalDateTime.of(2026, 6, 1, 9, 0)
        val next = RepeatDaysMask.nextSingleTrigger(8, 30, now)
        assertEquals(LocalDateTime.of(2026, 6, 2, 8, 30), next)
    }

    @Test
    fun `单次闹钟恰好等于当前时刻时顺延到明天`() {
        // candidate 必须严格晚于 after，否则会算出「已经过去」的时刻导致立刻响铃
        val now = LocalDateTime.of(2026, 6, 1, 8, 30)
        val next = RepeatDaysMask.nextSingleTrigger(8, 30, now)
        assertEquals(LocalDateTime.of(2026, 6, 2, 8, 30), next)
    }

    @Test
    fun `只在周一响的闹钟 从周二起算会落到下周一`() {
        val tuesday = LocalDateTime.of(2026, 6, 2, 10, 0)
        val next = RepeatDaysMask.nextTrigger(7, 30, RepeatDaysMask.MONDAY, tuesday)
        assertEquals(LocalDateTime.of(2026, 6, 8, 7, 30), next)
        assertEquals(DayOfWeek.MONDAY, requireNotNull(next).dayOfWeek)
    }

    @Test
    fun `今天就是周一但已过点 顺延到下周一`() {
        val mondayAfter = LocalDateTime.of(2026, 6, 1, 9, 0)
        val next = RepeatDaysMask.nextTrigger(7, 30, RepeatDaysMask.MONDAY, mondayAfter)
        assertEquals(LocalDateTime.of(2026, 6, 8, 7, 30), next)
    }

    @Test
    fun `工作日闹钟在周五晚触发 下一步是下周一`() {
        val fridayNight = LocalDateTime.of(2026, 6, 5, 23, 0)
        val next = RepeatDaysMask.nextTrigger(7, 30, RepeatDaysMask.WORKDAY, fridayNight)
        assertEquals(LocalDateTime.of(2026, 6, 8, 7, 30), next)
    }

    @Test
    fun `每天都响的闹钟次日即触发`() {
        val now = LocalDateTime.of(2026, 6, 1, 9, 0)
        val next = RepeatDaysMask.nextTrigger(8, 0, RepeatDaysMask.EVERY_DAY, now)
        assertEquals(LocalDateTime.of(2026, 6, 2, 8, 0), next)
    }

    @Test
    fun `重复掩码为空时返回 null`() {
        val now = LocalDateTime.of(2026, 6, 1, 9, 0)
        assertNull(RepeatDaysMask.nextTrigger(8, 0, RepeatDaysMask.NONE, now))
    }

    @Test
    fun `贪睡时间等于当前时刻加上分钟数`() {
        val now = 1_700_000_000_000L
        assertEquals(now + 10 * 60_000L, AlarmTimeCalculator.snoozeUntil(now, 10))
    }

    @Test
    fun `已响过的单次闹钟不再产生下一次触发`() {
        val alarm = testAlarm(repeatDays = RepeatDaysMask.NONE, firedOnce = true)
        assertNull(AlarmTimeCalculator.nextTriggerAt(alarm, millisOf(LocalDateTime.of(2026, 6, 1, 9, 0))))
    }

    @Test
    fun `已响过的重复闹钟仍会继续计算下一次`() {
        // 重复闹钟的 firedOnce 表示「本轮已响过」，不能因此停掉后续周期
        val alarm = testAlarm(repeatDays = RepeatDaysMask.EVERY_DAY, firedOnce = true)
        val now = millisOf(LocalDateTime.of(2026, 6, 1, 9, 0))
        val next = AlarmTimeCalculator.nextTriggerAt(alarm, now)
        assertTrue(requireNotNull(next) > now)
    }
}
