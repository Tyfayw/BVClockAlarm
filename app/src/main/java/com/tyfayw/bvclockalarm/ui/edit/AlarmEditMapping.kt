// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import com.tyfayw.bvclockalarm.data.db.AlarmEntity

/**
 * 编辑态与数据库实体之间的双向映射。
 *
 * 单独成文件而不是塞在 [AlarmEditViewModel] 里：这是纯粹的字段搬运，
 * 没有任何业务分支，和 ViewModel 的生命周期、协程都不相干，
 * 拆出来让两边各自保持在一屏可读的长度内。
 */

/** 把状态转成实体：既用于保存，也用于预览下一次触发时刻。 */
internal fun AlarmEditUiState.toDraftEntity() = AlarmEntity(
    id = alarmId,
    hour = hour,
    minute = minute,
    label = label.trim(),
    repeatDays = repeatDays,
    enabled = enabled,
    bvId = bvId,
    videoTitle = videoTitle,
    snoozeMinutes = snoozeMinutes,
    vibrate = vibrate,
    volumeRamp = volumeRamp,
    createdAt = createdAt,
    // 编辑保存 = 重新起一轮：清掉「已响过」标记。
    // 单次闹钟响过一轮后 firedOnce 留在库里为 true，AlarmTimeCalculator.nextTriggerAt()
    // 对它直接返回 null，AlarmSchedulerImpl 拿到 null 只做 cancel 就退出。
    // 若这里原样写回 true，用户改完时间/标签甚至改成重复后，界面上一切正常却永远不会再响。
    // 进编辑页时（fromEntity）保持读入，只有「保存」这个动作才视为重新起一轮。
    firedOnce = false,
)

/** 用数据库实体覆盖编辑态。 */
internal fun AlarmEditUiState.fromEntity(entity: AlarmEntity) = copy(
    alarmId = entity.id,
    hour = entity.hour,
    minute = entity.minute,
    label = entity.label,
    repeatDays = entity.repeatDays,
    snoozeMinutes = entity.snoozeMinutes,
    vibrate = entity.vibrate,
    volumeRamp = entity.volumeRamp,
    bvId = entity.bvId,
    videoTitle = entity.videoTitle,
    bvInput = entity.bvId.orEmpty(),
    bvCheck = if (entity.bvId != null && entity.videoTitle != null) {
        BvCheckState.Valid(entity.bvId, entity.videoTitle)
    } else {
        BvCheckState.Idle
    },
    enabled = entity.enabled,
    createdAt = entity.createdAt,
    firedOnce = entity.firedOnce,
    isLoading = false,
)
