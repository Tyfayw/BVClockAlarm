// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tyfayw.bvclockalarm.alarm.AlarmScheduler
import com.tyfayw.bvclockalarm.bilibili.BvResolver
import com.tyfayw.bvclockalarm.core.ApiResult
import com.tyfayw.bvclockalarm.core.BvIdExtractor
import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.data.db.RepeatDaysMask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/**
 * 添加/编辑闹钟页 ViewModel。
 *
 * 所有业务（读库、校验 BV 号、写库、排期）都收敛在这里，
 * Composable 只负责把 [AlarmEditUiState] 画出来并回调事件。
 *
 * @param alarmId 0 表示新建
 * @param onSaved 保存或删除成功后的收尾回调（导航返回）
 */
class AlarmEditViewModel(
    private val alarmId: Long,
    private val repository: AlarmRepository,
    private val bvResolver: BvResolver,
    private val scheduler: AlarmScheduler,
    private val messages: EditMessages,
    private val onSaved: () -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AlarmEditUiState(alarmId = alarmId))
    val uiState: StateFlow<AlarmEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // 读库失败必须收敛到「可操作的空状态」而不是一直 loading：
            // isLoading 为 true 时时间轮盘不显示、保存按钮也不响应，
            // 用户会看到一页永远加载不出来的空白，只能退出去。
            val existing = try {
                if (alarmId != AlarmEntity.ID_UNSET) repository.getById(alarmId) else null
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        alarmId = AlarmEntity.ID_UNSET,
                        isLoading = false,
                        saveError = messages.loadFailed,
                    )
                }
                return@launch
            }
            if (existing == null) {
                // 新建，或编辑目标已被删除：都回落到「新建」默认值，避免半死状态。
                _uiState.update { it.copy(alarmId = AlarmEntity.ID_UNSET, isLoading = false) }
            } else {
                _uiState.update { it.fromEntity(existing) }
            }
        }
    }

    fun onHourChange(hour: Int) = _uiState.update { it.copy(hour = hour.coerceIn(0, 23)) }

    fun onMinuteChange(minute: Int) = _uiState.update { it.copy(minute = minute.coerceIn(0, 59)) }

    fun onLabelChange(label: String) = _uiState.update { it.copy(label = label) }

    /** 点击某一天切换选中。 */
    fun onToggleDay(day: DayOfWeek) = _uiState.update {
        it.copy(repeatDays = RepeatDaysMask.toggle(it.repeatDays, day))
    }

    /** 快捷设置重复规则（每天 / 工作日 / 周末 / 不重复）。 */
    fun onSetRepeat(mask: Int) = _uiState.update { it.copy(repeatDays = mask) }

    fun onSnoozeChange(minutes: Int) = _uiState.update { it.copy(snoozeMinutes = minutes) }

    fun onVibrateChange(enabled: Boolean) = _uiState.update { it.copy(vibrate = enabled) }

    fun onVolumeRampChange(enabled: Boolean) = _uiState.update { it.copy(volumeRamp = enabled) }

    /**
     * 输入框变化时同步清掉上一次的校验结果。
     *
     * 用户改了 BV 号却还显示旧标题是典型的「状态骗人」，
     * 这里宁可让用户再点一次校验，也不保留过期信息。
     */
    fun onBvInputChange(input: String) = _uiState.update { state ->
        // 输入里提取出的 BV 号没变（例如只改了链接里的参数），保留已校验的标题，
        // 避免用户只是补个 ?p=2 就把刚查到的标题弄丢。
        if (state.bvId != null && BvIdExtractor.extract(input) == state.bvId) {
            return@update state.copy(bvInput = input)
        }
        // 除了清校验结果，还必须清掉 bvId / videoTitle：
        // 它们是「保存时真正落库的铃声」，不清的话用户改完 BV 号却忘了点校验就保存时，
        // 库里写的仍是上一个视频（界面显示的却是新输入），响铃时放旧视频且没有任何提示。
        state.copy(
            bvInput = input,
            bvId = null,
            videoTitle = null,
            bvCheck = BvCheckState.Idle,
        )
    }

    /** 改用系统铃声：清空 BV 号与标题。 */
    fun onClearBv() = _uiState.update {
        it.copy(bvInput = "", bvId = null, videoTitle = null, bvCheck = BvCheckState.Idle)
    }

    /**
     * 校验 BV 号。
     *
     * 流程：本地提取 BV 号 → 短链则先展开 → 网络查视频信息 → 回填标题。
     * 失败文案直接取 [ApiResult.Error.userMessage]，不在 UI 层做异常处理。
     */
    fun verifyBv() {
        val raw = _uiState.value.bvInput
        if (raw.isBlank()) {
            _uiState.update { it.copy(bvCheck = BvCheckState.Error(messages.emptyInput)) }
            return
        }
        val localId = BvIdExtractor.extract(raw)
        if (localId == null && !BvIdExtractor.containsShortLink(raw)) {
            _uiState.update { it.copy(bvCheck = BvCheckState.Error(messages.invalidFormat)) }
            return
        }
        val needsExpand = localId == null
        _uiState.update {
            it.copy(bvCheck = BvCheckState.Verifying(expandingShortLink = needsExpand))
        }
        viewModelScope.launch {
            val resolvedId = localId ?: extractViaShortLink(raw) ?: return@launch
            when (val result = bvResolver.fetchVideoInfo(resolvedId)) {
                is ApiResult.Success -> _uiState.update { state ->
                    // 请求期间用户又改了输入，丢弃这份过期结果。
                    if (state.bvInput != raw) {
                        state
                    } else {
                        state.copy(
                            bvId = result.data.bvId,
                            videoTitle = result.data.title,
                            bvCheck = BvCheckState.Valid(result.data.bvId, result.data.title),
                        )
                    }
                }

                is ApiResult.Error -> _uiState.update {
                    it.copy(bvCheck = BvCheckState.Error(result.userMessage))
                }
            }
        }
    }

    /** 展开短链并再次提取；失败时把错误状态写回并返回 null。 */
    private suspend fun extractViaShortLink(raw: String): String? =
        when (val expanded = bvResolver.expandShortLink(raw)) {
            is ApiResult.Success -> {
                val id = BvIdExtractor.extract(expanded.data)
                if (id == null) {
                    _uiState.update { it.copy(bvCheck = BvCheckState.Error(messages.invalidFormat)) }
                }
                id
            }

            is ApiResult.Error -> {
                _uiState.update { it.copy(bvCheck = BvCheckState.Error(expanded.userMessage)) }
                null
            }
        }

    /**
     * 保存并返回。
     *
     * 写入数据库与系统排期是两件独立的事：先落库拿到 id，再按 id 排期，
     * 这样新建的闹钟也能立刻在系统中生效。失败时不静默——
     * 把原因塞进 [AlarmEditUiState.saveError] 让页面展示。
     */
    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            val draft = state.toDraftEntity()
            // 不用 runCatching：它会把 CancellationException 一起吞掉，
            // 导致页面已销毁后仍触发 onSaved。这里显式放行取消，其余异常转成可见文案。
            val id: Long = try {
                if (state.isEditing) {
                    repository.update(draft)
                    draft.id
                } else {
                    repository.insert(draft)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = String.format(
                            messages.saveFailed,
                            throwable.message ?: throwable.javaClass.simpleName,
                        ),
                    )
                }
                return@launch
            }
            scheduler.schedule(draft.copy(id = id))
            _uiState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }

    /** 删除当前闹钟（仅编辑模式），成功后走 [onSaved] 返回列表。 */
    fun delete() {
        val state = _uiState.value
        if (!state.isEditing) return
        viewModelScope.launch {
            repository.deleteById(state.alarmId)
            scheduler.cancel(state.alarmId)
            onSaved()
        }
    }

    /** 把状态转成实体：既用于保存，也用于预览下一次触发时刻。 */
    private fun AlarmEditUiState.toDraftEntity() = AlarmEntity(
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
    private fun AlarmEditUiState.fromEntity(entity: AlarmEntity) = copy(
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
}
