// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.alarm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 响铃会话的跨层状态通道。
 *
 * 数据流：RingingService（写入） → RingingSessionHolder → 响铃 UI（订阅）。
 *
 * 为什么不用 Activity 传参：响铃可能发生在 App 未运行、屏幕锁定、任务栈被清空时，
 * 用进程级单例状态 + 全屏通知拉起 Activity，任何情况下 UI 都能读到完整上下文。
 */
object RingingSessionHolder {

    private val _state = MutableStateFlow<RingingSession?>(null)

    /** 当前响铃会话；null 表示没有闹钟正在响。 */
    val state: StateFlow<RingingSession?> = _state.asStateFlow()

    /** 开始一次响铃会话。 */
    fun publish(session: RingingSession) {
        _state.value = session
    }

    /** 局部更新当前会话（如解析完成后补充视频标题、降级提示）。 */
    fun update(transform: (RingingSession) -> RingingSession) {
        _state.update { current -> current?.let(transform) }
    }

    /** 响铃结束（关闭或贪睡）时清理状态。 */
    fun clear() {
        _state.value = null
    }
}

/**
 * 一次响铃的完整描述，供全屏响铃界面渲染。
 *
 * @param alarmId 闹钟 id
 * @param hour 目标小时
 * @param minute 目标分钟
 * @param label 用户标签，可为空
 * @param bvTitle 关联视频标题；使用默认铃声时为 null
 * @param fallbackNotice 已降级到系统铃声的提示文案；未降级为 null
 * @param errorNotice 解析失败的具体原因，供用户排查；无错误为 null
 * @param snoozeMinutes 贪睡时长，0 表示不支持贪睡
 * @param volumeRamp 是否音量渐强
 * @param preparing 是否仍在准备音频（准备期间显示加载态）
 */
data class RingingSession(
    val alarmId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    val bvTitle: String? = null,
    val fallbackNotice: String? = null,
    val errorNotice: String? = null,
    val snoozeMinutes: Int = 0,
    val volumeRamp: Boolean = true,
    val preparing: Boolean = false,
)
