// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.list

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.alarm.AlarmScheduler
import com.tyfayw.bvclockalarm.core.AlarmTimeCalculator
import com.tyfayw.bvclockalarm.core.TimeFormatter
import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.permission.PermissionChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 列表页单张卡片所需的全部展示数据。
 *
 * 文案在 ViewModel 里算好后塞进来（而不是在卡片里读 `now`），
 * 这样列表重组只发生在文案真正变化的项上，而不是整张表每 30 秒全量刷新。
 *
 * @property entity 原始数据（卡片只做只读展示，不参与文案计算）
 * @property timeText 超大号时间，如 `07:30`
 * @property subtitleText 「重复规则 · 标签」
 * @property countdownText 距下次响铃的倒计时；闹钟关闭或已失效时为 null
 * @property nextRingAtMillis 下一次触发时刻；无下次触发时为 null
 */
@Immutable
data class AlarmListItem(
    val entity: AlarmEntity,
    val timeText: String,
    val subtitleText: String,
    val countdownText: String?,
    val nextRingAtMillis: Long?,
)

/**
 * 列表页整体状态。
 *
 * @property alarms 已排序的闹钟列表
 * @property isLoading 首次数据库订阅尚未返回
 * @property exactAlarmMissing 精确闹钟权限缺失，需要在顶部显示提示横幅
 * @property notificationMissing 通知权限缺失，需要在顶部显示提示横幅
 */
@Immutable
data class AlarmListUiState(
    val alarms: List<AlarmListItem> = emptyList(),
    val isLoading: Boolean = true,
    val exactAlarmMissing: Boolean = false,
    val notificationMissing: Boolean = false,
)

/**
 * 闹钟列表页 ViewModel。
 *
 * 数据来源是 [AlarmRepository.observeAll]，再与一个每 30 秒一次的时钟 flow 组合，
 * 得到「带倒计时文案」的列表快照。数据库变更与时间流逝走同一条管线，
 * 因此界面不会出现「开关已关但倒计时还在跳」这类不一致。
 *
 * @param appContext 仅用于取字符串资源（[TimeFormatter] 需要 Context），持有 Application 级实例不会泄漏
 */
class AlarmListViewModel(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val permissionChecker: PermissionChecker,
    private val appContext: Context,
) : ViewModel() {

    /** 每 30 秒推一次当前时刻；倒计时文案的最小粒度是分钟，30 秒足够准时且不浪费电量。 */
    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(COUNTDOWN_TICK_MILLIS)
        }
    }

    val uiState: StateFlow<AlarmListUiState> =
        combine(repository.observeAll(), ticker) { alarms, nowMillis ->
            AlarmListUiState(
                alarms = alarms.map { it.toListItem(nowMillis) },
                isLoading = false,
                exactAlarmMissing = !scheduler.canScheduleExactAlarms(),
                notificationMissing = !permissionChecker.hasNotificationPermission(appContext),
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AlarmListUiState(),
        )

    /**
     * 切换启用状态。
     *
     * 先落库拿到最终值，再按最终值决定排期还是取消，
     * 避免并发点击时「界面开关」与「系统闹钟」状态打架。
     */
    fun onToggleEnabled(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            val applied = repository.setEnabled(alarm.id, enabled)
            val updated = alarm.copy(enabled = applied)
            if (applied) {
                scheduler.schedule(updated)
            } else {
                scheduler.cancel(updated.id)
            }
        }
    }

    /** 删除闹钟，同时撤销系统排期。 */
    fun onDelete(alarm: AlarmEntity) {
        viewModelScope.launch {
            repository.delete(alarm)
            scheduler.cancel(alarm.id)
        }
    }

    /** 精确闹钟横幅点击：跳系统授权页。 */
    fun onExactAlarmBannerClick() {
        scheduler.openExactAlarmSettings()
    }

    /** 通知权限横幅点击：跳系统通知设置页。 */
    fun onNotificationBannerClick() {
        permissionChecker.openNotificationSettings(appContext)
    }

    /** 把一个实体换算成卡片的展示数据。 */
    private fun AlarmEntity.toListItem(nowMillis: Long): AlarmListItem {
        val nextRingAt = AlarmTimeCalculator.nextTriggerAt(this, nowMillis)
        val countdown = if (enabled && nextRingAt != null) {
            val prefix = appContext.getString(R.string.list_next_ring_prefix)
            prefix + " " + TimeFormatter.formatCountdown(appContext, nextRingAt, nowMillis)
        } else {
            null
        }
        val repeatText = TimeFormatter.formatRepeat(appContext, repeatDays)
        val subtitle = if (label.isBlank()) repeatText else "$repeatText · $label"
        return AlarmListItem(
            entity = this,
            timeText = TimeFormatter.formatHourMinute(hour, minute),
            subtitleText = subtitle,
            countdownText = countdown,
            nextRingAtMillis = nextRingAt,
        )
    }

    private companion object {
        const val COUNTDOWN_TICK_MILLIS = 30_000L
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
