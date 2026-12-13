// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.ring

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tyfayw.bvclockalarm.alarm.RingingCommands
import com.tyfayw.bvclockalarm.alarm.RingingSession
import com.tyfayw.bvclockalarm.alarm.RingingSessionHolder
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.TimeFormatter
import com.tyfayw.bvclockalarm.core.ViewModelFactory
import com.tyfayw.bvclockalarm.data.AlarmRepository
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 全屏响铃页的状态与操作。
 *
 * 数据来源有两处，按优先级合并：
 * 1. [RingingSessionHolder]：响铃服务在拉起界面前写入的实时会话，字段最全；
 * 2. [AlarmRepository]：进程被杀后重建、会话已丢失时的兜底，保证页面仍能显示时间与贪睡设置。
 *
 * 为什么让 ViewModel 持有 Application：关闭/贪睡是通过显式广播发给前台服务的，
 * 需要 Context；把副作用留在 ViewModel 里，Composable 只负责画界面与回调 onFinished。
 *
 * @param application 应用上下文，仅用于发送关闭/贪睡广播
 * @param alarmId 当前响铃的闹钟 id（来自导航参数）
 */
class RingingViewModel(
    application: Application,
    private val alarmId: Long,
    private val repository: AlarmRepository,
) : AndroidViewModel(application) {

    /** 兜底用的闹钟实体，仅在会话缺失时被读取。 */
    private val fallbackAlarm = MutableStateFlow<AlarmEntity?>(null)

    /**
     * 是否曾经观察到属于本闹钟的会话。
     *
     * 用来区分「服务还没来得及发布会话」（页面刚创建，不算结束）与「会话被服务清掉了」
     * （用户在通知栏点了关闭，页面必须收尾）。只在 [buildState] 里读写，而 combine 的
     * 变换函数始终在同一个收集协程里串行执行，因此不需要额外加锁。
     */
    private var sessionSeen = false

    /** 页面状态；会话或实体任一就绪即可渲染。 */
    val uiState: StateFlow<RingingUiState> = combine(
        RingingSessionHolder.state,
        fallbackAlarm,
    ) { session, alarm ->
        buildState(session = session?.takeIf { it.alarmId == alarmId }, alarm = alarm)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_STOP_MILLIS),
        initialValue = RingingUiState(),
    )

    init {
        viewModelScope.launch {
            // 读库失败（库损坏/被删）时保持 null：buildState 会走到「用当前时间兜底」的
            // 分支，页面仍在，用户仍能从通知栏关掉铃声，比抛异常崩掉合理。
            fallbackAlarm.value = try {
                repository.getById(alarmId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                Log.w(TAG, "读取兜底闹钟失败 id=$alarmId", throwable)
                null
            }
        }
    }

    /** 关闭闹钟：停止播放并移除前台服务，回由界面决定是否退出页面。 */
    fun dismiss() {
        RingingCommands.dismiss(getApplication(), alarmId)
    }

    /** 贪睡：停止播放并延后重新响铃。 */
    fun snooze() {
        RingingCommands.snooze(getApplication(), alarmId)
    }

    /** 返回键语义：能贪睡就贪睡，不能贪睡就直接关闭，避免退到列表后闹钟还在响。 */
    fun snoozeOrDismiss(snoozeMinutes: Int) {
        if (snoozeMinutes > 0) snooze() else dismiss()
    }

    /**
     * 合并两路数据。
     *
     * 会话优先：它带着服务端解析出的降级/错误提示与实时贪睡配置；
     * 会话缺失（进程重建）时退回数据库实体，此时只知道时间与贪睡时长。
     */
    private fun buildState(session: RingingSession?, alarm: AlarmEntity?): RingingUiState {
        if (session != null) {
            sessionSeen = true
        } else if (sessionSeen) {
            // 曾经有过会话、现在没了：服务那边已经结束（用户点了通知栏的关闭），页面必须收尾。
            return RingingUiState(loaded = true, finished = true)
        }

        if (session == null && alarm == null) {
            // 既没有会话也没有实体：绝不画空白页。用当前时间兜底渲染，
            // 同时标记 empty，界面给一点宽限后自行退出（此时没有可关闭的闹钟）。
            val now = Calendar.getInstance()
            return RingingUiState(
                loaded = true,
                empty = true,
                timeText = TimeFormatter.formatHourMinute(
                    now.get(Calendar.HOUR_OF_DAY),
                    now.get(Calendar.MINUTE),
                ),
            )
        }

        val hour = session?.hour ?: alarm?.hour ?: 0
        val minute = session?.minute ?: alarm?.minute ?: 0
        val label = (session?.label ?: alarm?.label.orEmpty()).trim()
        val snoozeMinutes = session?.snoozeMinutes ?: alarm?.snoozeMinutes ?: 0

        return RingingUiState(
            loaded = true,
            empty = false,
            timeText = TimeFormatter.formatHourMinute(hour, minute),
            label = label,
            bvTitle = session?.bvTitle,
            preparing = session?.preparing == true,
            fallbackNotice = session?.fallbackNotice,
            errorNotice = session?.errorNotice,
            snoozeMinutes = snoozeMinutes,
        )
    }

    companion object {

        private const val TAG = "RingingViewModel"

        /** 页面不可见后延迟多久停止收集，短暂的配置变更不算真正的离开。 */
        private const val SUBSCRIPTION_STOP_MILLIS = 5_000L

        /** 创建绑定具体闹钟的工厂。 */
        fun factory(application: Application, alarmId: Long) = ViewModelFactory.factory {
            RingingViewModel(
                application = application,
                alarmId = alarmId,
                repository = AppContainer.instance.alarmRepository,
            )
        }
    }
}

/**
 * 全屏响铃页的不可变状态。
 *
 * @param loaded 是否已完成首帧数据合并；false 时界面显示占位，避免闪一下空时间
 * @param empty 既没有会话也没有闹钟记录（例如进程重建后已无响铃），界面据此直接收尾
 * @param finished 会话曾经存在但已被清空（用户在通知栏关闭了闹钟），界面据此立即退出
 * @param timeText 大号显示的 `HH:mm`
 * @param label 用户标签，空串表示不显示
 * @param bvTitle 正在播放的 B 站视频标题；使用系统铃声时为 null
 * @param preparing 音频仍在准备；为 true 时显示加载提示
 * @param fallbackNotice 已降级到系统铃声的提示，null 表示没有降级
 * @param errorNotice 解析失败的具体原因，null 表示没有错误
 * @param snoozeMinutes 贪睡时长；0 表示不提供贪睡按钮
 */
data class RingingUiState(
    val loaded: Boolean = false,
    val empty: Boolean = false,
    val finished: Boolean = false,
    val timeText: String = "",
    val label: String = "",
    val bvTitle: String? = null,
    val preparing: Boolean = false,
    val fallbackNotice: String? = null,
    val errorNotice: String? = null,
    val snoozeMinutes: Int = 0,
) {
    /** 是否展示贪睡按钮。 */
    val canSnooze: Boolean get() = snoozeMinutes > 0
}
