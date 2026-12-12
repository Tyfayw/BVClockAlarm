// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data.db

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 重复规则的位掩码工具：全工程唯一实现。
 *
 * 采用位掩码而非关联表，是为了让 Room 里一条闹钟就是一行，
 * 同时保证「是否重复」与「哪几天」两种信息都不丢失。
 *
 * 约定：周一 = 第 0 位 … 周日 = 第 6 位；`0` 表示单次闹钟。
 */
object RepeatDaysMask {

    const val NONE = 0

    const val MONDAY = 1 shl 0
    const val TUESDAY = 1 shl 1
    const val WEDNESDAY = 1 shl 2
    const val THURSDAY = 1 shl 3
    const val FRIDAY = 1 shl 4
    const val SATURDAY = 1 shl 5
    const val SUNDAY = 1 shl 6

    const val WORKDAY = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY
    const val WEEKEND = SATURDAY or SUNDAY
    const val EVERY_DAY = WORKDAY or WEEKEND

    /** 位序号 → DayOfWeek，`0` 对应周一。 */
    private val ORDERED_DAYS = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY,
    )

    /** 取某天对应的位。 */
    fun bitOf(day: DayOfWeek): Int = 1 shl (day.value - 1)

    /** 判断掩码中是否包含某天。 */
    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bitOf(day) != 0

    /** 掩码是否为空（单次闹钟）。 */
    fun isEmpty(mask: Int): Boolean = mask == NONE

    /** 按周一→周日顺序展开已选中的星期。 */
    fun selectedDays(mask: Int): List<DayOfWeek> = ORDERED_DAYS.filter { contains(mask, it) }

    /** 切换某天的选中状态，返回新掩码。 */
    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bitOf(day)

    /**
     * 从某个基准时刻开始，计算掩码规则下的下一次触发时刻。
     *
     * 算法：从今天起最多向后找 8 天（覆盖「本周已过 + 下周同日」的最坏情况），
     * 命中第一个「星期被选中且时刻晚于基准」的日期。
     *
     * @param hour 目标小时 0..23
     * @param minute 目标分钟 0..59
     * @param mask 重复位掩码
     * @param after 基准时刻（不含）
     * @return 下一次触发时刻；掩码为空时返回 null
     */
    fun nextTrigger(hour: Int, minute: Int, mask: Int, after: LocalDateTime): LocalDateTime? {
        if (isEmpty(mask)) return null
        val targetTime = LocalTime.of(hour, minute)
        var date: LocalDate = after.toLocalDate()
        repeat(REPEAT_RANGE_DAYS) {
            val candidate = date.atTime(targetTime)
            if (contains(mask, date.dayOfWeek) && candidate.isAfter(after)) return candidate
            date = date.plusDays(1)
        }
        return null
    }

    /**
     * 单次闹钟的下一次触发时刻：若今天该时刻未过则今天，否则明天。
     */
    fun nextSingleTrigger(hour: Int, minute: Int, after: LocalDateTime): LocalDateTime {
        val targetTime = LocalTime.of(hour, minute)
        val today = after.toLocalDate().atTime(targetTime)
        return if (today.isAfter(after)) today else after.toLocalDate().plusDays(1).atTime(targetTime)
    }

    /** 最多向后查找 8 天，足以覆盖任意重复组合。 */
    private const val REPEAT_RANGE_DAYS = 8
}
