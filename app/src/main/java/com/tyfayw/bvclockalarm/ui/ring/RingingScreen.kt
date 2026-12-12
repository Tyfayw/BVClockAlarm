// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.ring

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens
import com.tyfayw.bvclockalarm.ui.theme.RingGradientBottom
import com.tyfayw.bvclockalarm.ui.theme.RingGradientMiddle
import com.tyfayw.bvclockalarm.ui.theme.RingGradientTop
import kotlinx.coroutines.delay

/**
 * 全屏响铃页。
 *
 * 设计约束：
 * - 视觉上刻意**不跟随系统深浅色**：固定用深色渐变，夜里亮屏不刺眼；
 * - 只有一个视觉焦点（超大号时间），按钮在拇指区且高度 64dp，半梦半醒也能点中；
 * - 页面自身不播放音频、不持有播放器：音频由前台服务负责，本页只发广播与展示状态。
 *
 * 退出路径只有一条：[onFinished]，由导航层决定回到哪里；
 * 用户点关闭 / 贪睡 / 按返回键都会走它，避免退到列表后闹钟还在响。
 *
 * @param alarmId 导航参数中的闹钟 id
 * @param onFinished 关闭或贪睡后回调，导航层据此离开本页
 */
@Composable
fun RingingScreen(
    alarmId: Long,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val application = remember(context) { context.applicationContext as Application }

    val viewModel: RingingViewModel = viewModel(
        key = "ringing-$alarmId",
        factory = RingingViewModel.factory(application, alarmId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // 会话已被服务清理（例如用户在通知栏点了关闭）：这里补一次收尾，避免页面空转。
    LaunchedEffect(state.finished) {
        if (state.finished) onFinished()
    }

    // 极少数情况下既没有会话也没有闹钟记录（进程重建时数据已被删除），给一点宽限后离开。
    LaunchedEffect(state.empty) {
        if (state.empty) {
            delay(EMPTY_GRACE_MILLIS)
            onFinished()
        }
    }

    // 返回键等同「我要让闹钟别再响」：能贪睡就贪睡，否则直接关闭。
    BackHandler {
        viewModel.snoozeOrDismiss(state.snoozeMinutes)
        onFinished()
    }

    // 时间做极轻微的呼吸动效：幅度很小（0.96~1.0），只在余光里提示「还在响」，
    // 不抢注意力也不至于让半梦半醒的人以为屏幕坏了。
    val pulse = rememberPulse()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to RingGradientTop,
                        0.55f to RingGradientMiddle,
                        1f to RingGradientBottom,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = MiuiDimens.PageHorizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            Text(
                text = stringResource(R.string.ring_title),
                style = MaterialTheme.typography.labelLarge,
                color = RingTextSecondary,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))

            // 首帧数据还没合并时不画时间，避免闪一下 "00:00" 再跳成真实时间。
            if (state.loaded) {
                Text(
                    text = state.timeText,
                    fontSize = RING_CLOCK_FONT_SIZE,
                    lineHeight = RING_CLOCK_LINE_HEIGHT,
                    fontWeight = FontWeight.Light,
                    color = Color.White,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        scaleX = pulse.scale
                        scaleY = pulse.scale
                        alpha = pulse.alpha
                    },
                )
            }

            if (state.label.isNotEmpty()) {
                Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
                Text(
                    text = state.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = RingTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }

            if (!state.bvTitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
                Text(
                    text = state.bvTitle.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = RingTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }

            RingingNotice(state = state)

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            RingingActionButtons(
                snoozeLabel = stringResource(R.string.ring_snooze_with_minutes, state.snoozeMinutes),
                onSnooze = if (state.canSnooze) {
                    {
                        viewModel.snooze()
                        onFinished()
                    }
                } else {
                    null
                },
                onDismiss = {
                    viewModel.dismiss()
                    onFinished()
                },
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))
        }
    }
}

/**
 * 提示条：只可能同时出现一条，按「准备中 → 降级 → 错误」的优先级择一显示。
 *
 * 为什么不做成可关闭的 Snackbar：闹钟场景下用户不会去读说明，
 * 提示只需要「存在感」而不能再增加一次交互。
 */
@Composable
private fun RingingNotice(state: RingingUiState) {
    val message: String? = when {
        state.preparing -> stringResource(R.string.ring_loading_audio)
        !state.fallbackNotice.isNullOrBlank() -> state.fallbackNotice
        !state.errorNotice.isNullOrBlank() -> state.errorNotice
        else -> null
    }

    if (message == null) return

    Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

    Box(modifier = Modifier.fillMaxWidth()) {
        RingingNoticeBar(
            text = message,
            accent = if (state.preparing) RingTextSecondary else RingNoticeAccent,
        )
    }
}

/** 超大号时间字号：比列表卡片里的 56dp 更大，因为这是全屏唯一焦点。 */
private val RING_CLOCK_FONT_SIZE = 84.sp

/** 与字号配套的行高，避免大字号默认行高把垂直留白撑开。 */
private val RING_CLOCK_LINE_HEIGHT = 92.sp

/** 呼吸动效的两个端点，缩放与透明度共用同一条曲线，避免两者相位错开。 */
private const val PULSE_MIN_SCALE = 0.965f
private const val PULSE_MIN_ALPHA = 0.82f

/** 一次呼吸的时长；2.6s 接近静息呼吸节奏，不催促也不拖沓。 */
private const val PULSE_DURATION_MILLIS = 2_600

/** 呼吸动效的当前值。 */
private data class PulseValues(val scale: Float, val alpha: Float)

/**
 * 时间的呼吸动效。
 *
 * 用 [rememberInfiniteTransition] 而不是 spring：这是一条无限循环的曲线，
 * spring 只会收敛到终值，无法自持；用 tween + RepeatMode.Reverse 得到对称的往返。
 */
@Composable
private fun rememberPulse(): PulseValues {
    val transition = rememberInfiniteTransition(label = "ringPulse")
    val fraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = PULSE_DURATION_MILLIS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ringPulseFraction",
    )

    return PulseValues(
        scale = lerp(PULSE_MIN_SCALE, 1f, fraction),
        alpha = lerp(PULSE_MIN_ALPHA, 1f, fraction),
    )
}

/** 深色底上的主要文字色。 */
private val RingTextPrimary = Color(0xE6FFFFFF)

/** 深色底上的次要文字色。 */
private val RingTextSecondary = Color(0x99FFFFFF)

/** 降级/错误提示的强调色：暖黄，夜里比纯红更柔和。 */
private val RingNoticeAccent = Color(0xFFFFC66D)

/** 无数据时给数据库/会话留的宽限时间，避免首帧就把页面关掉。 */
private const val EMPTY_GRACE_MILLIS = 1_500L
