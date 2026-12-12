// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

import android.content.Context
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.data.db.RepeatDaysMask
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 时间与重复规则格式化：全工程唯一实现。
 *
 * 所有面向用户的文案都来自 strings.xml，这里只负责拼装与数值计算。
 */
object TimeFormatter {

    private const val MINUTES_PER_DAY = 24 * 60
    private const val SECONDS_PER_MINUTE = 60L

    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    /** 格式化为 `HH:mm`，如 `07:30`。 */
    fun formatHourMinute(hour: Int, minute: Int): String =
        String.format(Locale.getDefault(), "%02d:%02d", hour, minute)

    /** 把时间戳格式化为 `HH:mm`。 */
    fun formatHourMinute(epochMillis: Long): String =
        timeFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

    /**
     * 计算距目标时间戳的倒计时文案，如 `3 小时 12 分钟`、`明天`、`2 天后`。
     *
     * @param targetMillis 目标触发时刻
     * @param nowMillis 当前时刻，便于测试注入
     */
    fun formatCountdown(context: Context, targetMillis: Long, nowMillis: Long): String {
        val remainMillis = (targetMillis - nowMillis).coerceAtLeast(0L)
        val remainMinutes = remainMillis / (SECONDS_PER_MINUTE * 1000)
        return when {
            remainMinutes < 1 -> formatLessThanMinute(context)
            remainMinutes < 60 -> context.getString(R.string.list_countdown_minutes, remainMinutes.toInt())
            remainMinutes < MINUTES_PER_DAY -> {
                val hours = remainMinutes / 60
                val minutes = remainMinutes % 60
                if (minutes == 0L) {
                    context.getString(R.string.list_countdown_hours, hours.toInt())
                } else {
                    context.getString(R.string.list_countdown_hours_minutes, hours.toInt(), minutes.toInt())
                }
            }
            else -> {
                val days = remainMinutes / MINUTES_PER_DAY
                context.getString(R.string.list_alarm_days_later, days.toInt())
            }
        }
    }

    private fun formatLessThanMinute(context: Context): String =
        context.getString(R.string.list_countdown_less_minute)

    /** 展示「今天 / 明天 / N 天后」的日期前缀。 */
    fun formatRelativeDay(context: Context, targetMillis: Long, nowMillis: Long): String {
        val zone = ZoneId.systemDefault()
        val targetDate = Instant.ofEpochMilli(targetMillis).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val dayDiff = Duration.between(today.atStartOfDay(), targetDate.atStartOfDay()).toDays()
        return when {
            dayDiff <= 0L -> context.getString(R.string.list_alarm_today)
            dayDiff == 1L -> context.getString(R.string.list_alarm_tomorrow)
            else -> context.getString(R.string.list_alarm_days_later, dayDiff.toInt())
        }
    }

    /**
     * 把重复位掩码格式化为用户可读文案。
     *
     * @param repeatDays 位掩码：周一 = 1 shl 0 … 周日 = 1 shl 6；0 表示单次
     */
    fun formatRepeat(context: Context, repeatDays: Int): String = when (repeatDays) {
        RepeatDaysMask.NONE -> context.getString(R.string.repeat_none)
        RepeatDaysMask.EVERY_DAY -> context.getString(R.string.repeat_every_day)
        RepeatDaysMask.WORKDAY -> context.getString(R.string.repeat_workday)
        RepeatDaysMask.WEEKEND -> context.getString(R.string.repeat_weekend)
        else -> RepeatDaysMask.selectedDays(repeatDays)
            .joinToString(separator = " ") { day -> shortDayLabel(context, day) }
    }

    /** 单日短标签，如「一」「六」。 */
    fun shortDayLabel(context: Context, day: DayOfWeek): String {
        val resId = when (day) {
            DayOfWeek.MONDAY -> R.string.repeat_short_mon
            DayOfWeek.TUESDAY -> R.string.repeat_short_tue
            DayOfWeek.WEDNESDAY -> R.string.repeat_short_wed
            DayOfWeek.THURSDAY -> R.string.repeat_short_thu
            DayOfWeek.FRIDAY -> R.string.repeat_short_fri
            DayOfWeek.SATURDAY -> R.string.repeat_short_sat
            DayOfWeek.SUNDAY -> R.string.repeat_short_sun
        }
        return context.getString(resId)
    }

    /** 单日全称，如「周一」。 */
    fun fullDayLabel(context: Context, day: DayOfWeek): String {
        val resId = when (day) {
            DayOfWeek.MONDAY -> R.string.repeat_weekday_mon
            DayOfWeek.TUESDAY -> R.string.repeat_weekday_tue
            DayOfWeek.WEDNESDAY -> R.string.repeat_weekday_wed
            DayOfWeek.THURSDAY -> R.string.repeat_weekday_thu
            DayOfWeek.FRIDAY -> R.string.repeat_weekday_fri
            DayOfWeek.SATURDAY -> R.string.repeat_weekday_sat
            DayOfWeek.SUNDAY -> R.string.repeat_weekday_sun
        }
        return context.getString(resId)
    }
}
