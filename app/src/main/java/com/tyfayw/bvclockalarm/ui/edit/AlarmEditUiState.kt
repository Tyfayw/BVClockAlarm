// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.compose.runtime.Immutable
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.data.db.RepeatDaysMask

/**
 * BV 号校验的四种状态。
 *
 * 用密封接口而不是「一个 loading 布尔 + 一个错误字符串」，
 * 是为了让界面渲染时不必猜组合是否合法（例如既在加载又有错误）。
 */
@Immutable
sealed interface BvCheckState {
    /** 尚未校验。 */
    data object Idle : BvCheckState

    /** 正在校验；[expandingShortLink] 为 true 表示处于展开短链阶段。 */
    data class Verifying(val expandingShortLink: Boolean = false) : BvCheckState

    /** 校验成功。 */
    data class Valid(val bvId: String, val title: String) : BvCheckState

    /** 校验失败，[message] 已是可直接展示的文案。 */
    data class Error(val message: String) : BvCheckState
}

/**
 * 编辑页完整状态。
 *
 * @property alarmId 0 表示新建
 * @property bvInput 输入框原始文本（可能是完整分享链接）
 * @property bvId 已校验通过的规范化 BV 号，null 表示用系统铃声
 * @property enabled / createdAt / firedOnce 从原记录带过来，编辑时不改变开关状态
 * @property isLoading 首次读取数据库是否完成
 * @property isSaving 保存中，用于禁用重复提交
 * @property saveError 保存失败文案，展示后需 `AlarmEditViewModel.consumeSaveError` 清除
 */
@Immutable
data class AlarmEditUiState(
    val alarmId: Long = AlarmEntity.ID_UNSET,
    val hour: Int = 7,
    val minute: Int = 0,
    val label: String = "",
    val repeatDays: Int = RepeatDaysMask.NONE,
    val snoozeMinutes: Int = AlarmEntity.DEFAULT_SNOOZE_MINUTES,
    val vibrate: Boolean = true,
    val volumeRamp: Boolean = true,
    val bvId: String? = null,
    val videoTitle: String? = null,
    val bvInput: String = "",
    val bvCheck: BvCheckState = BvCheckState.Idle,
    val enabled: Boolean = true,
    val createdAt: Long = 0L,
    val firedOnce: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveError: String? = null,
) {
    /** 是否为编辑已有闹钟。 */
    val isEditing: Boolean get() = alarmId != AlarmEntity.ID_UNSET
}

/**
 * ViewModel 无法自己取得、必须由工厂从 strings.xml 注入的文案。
 *
 * @property saveFailed 形如 `保存失败：%1$s`，ViewModel 用 String.format 填入原因
 * @property loadFailed 进入编辑页时读取原闹钟失败的提示
 */
@Immutable
data class EditMessages(
    val emptyInput: String,
    val invalidFormat: String,
    val saveFailed: String,
    val loadFailed: String,
)
