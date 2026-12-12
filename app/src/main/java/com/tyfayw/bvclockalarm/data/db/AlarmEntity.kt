// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一个闹钟的持久化模型。
 *
 * 设计要点：
 * - 一行即一个闹钟，重复规则用位掩码（[repeatDays]）表达，便于排序与遍历；
 * - [bvId] 为空表示使用系统默认铃声，非空表示响铃时播放该 B 站视频的音频；
 * - [videoTitle] 保存时一并落库，列表与编辑页无需联网即可回显。
 */
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = ID_UNSET,

    /** 目标小时 0..23 */
    @ColumnInfo(name = "hour")
    val hour: Int,

    /** 目标分钟 0..59 */
    @ColumnInfo(name = "minute")
    val minute: Int,

    /** 标签，可为空串 */
    @ColumnInfo(name = "label")
    val label: String = "",

    /** 重复位掩码，见 [RepeatDaysMask]；0 表示单次 */
    @ColumnInfo(name = "repeat_days")
    val repeatDays: Int = RepeatDaysMask.NONE,

    /** 是否启用 */
    @ColumnInfo(name = "enabled")
    val enabled: Boolean = true,

    /** B 站 BV 号；null 表示使用系统默认铃声 */
    @ColumnInfo(name = "bv_id")
    val bvId: String? = null,

    /** 保存 BV 号时回显的视频标题 */
    @ColumnInfo(name = "video_title")
    val videoTitle: String? = null,

    /** 贪睡分钟数，0 表示关闭贪睡 */
    @ColumnInfo(name = "snooze_minutes")
    val snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,

    /** 响铃时是否振动 */
    @ColumnInfo(name = "vibrate")
    val vibrate: Boolean = true,

    /** 是否启用音量渐强 */
    @ColumnInfo(name = "volume_ramp")
    val volumeRamp: Boolean = true,

    /** 创建时间戳，用于同分钟内的稳定排序 */
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    /** 单次闹钟响过一轮后置为 false，列表据此隐藏或灰显 */
    @ColumnInfo(name = "fired_once")
    val firedOnce: Boolean = false,
) {
    /** 是否重复闹钟。 */
    val isRepeating: Boolean get() = repeatDays != RepeatDaysMask.NONE

    /** 今日排序键：小时 * 60 + 分钟。 */
    val minutesOfDay: Int get() = hour * 60 + minute

    companion object {
        /** 尚未入库的实体使用该哨兵值，避免与 SQLite 自增 id 冲突。 */
        const val ID_UNSET = 0L

        const val DEFAULT_SNOOZE_MINUTES = 10

        /** 可选贪睡时长（分钟）。 */
        val SNOOZE_OPTIONS = listOf(0, 5, 10, 15, 20, 30)
    }
}
