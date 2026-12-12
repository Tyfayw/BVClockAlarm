// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tyfayw.bvclockalarm.core.GateState
import com.tyfayw.bvclockalarm.ui.gate.PermissionGateScreen
import com.tyfayw.bvclockalarm.ui.ring.RingingScreen
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 应用根：门禁与主界面的唯一分岔点。
 *
 * 结构上刻意让门禁页**在 NavHost 之外**：
 * 主界面图根本没有「进入」的入口，因此不存在被深链接或返回键绕过的可能。
 *
 * @param gateState 由 Activity 计算的当前门禁状态
 * @param onAgree 点击「同意并继续」
 * @param onDecline 点击「不同意」（不进入主界面）
 * @param onOpenNotificationSettings 跳系统通知设置
 * @param onOpenExactAlarmSettings 跳系统精确闹钟设置
 * @param onRequestIgnoreBatteryOptimizations 请求电池优化白名单
 * @param onOpenFullScreenIntentSettings 跳全屏通知设置（Android 14+）
 * @param pendingRingingAlarmId 由通知/全屏意图拉起时要求立即进入的响铃页；null 表示无
 * @param onRingingConsumed 响铃页已导航，通知 Activity 清空待处理参数
 */
@Composable
fun AppRoot(
    gateState: GateState,
    onAgree: () -> Unit,
    onDecline: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    pendingRingingAlarmId: Long? = null,
    onRingingConsumed: () -> Unit = {},
) {
    val colors = LocalMiuiColors.current

    // 记录用户是否点过「不同意」，用于在说明页顶部展示强化提示。
    var declinedOnce by remember { mutableStateOf(false) }

    // 响铃页需要在门禁之外也能到达：用户可能在闹钟已设好之后才撤销权限，
    // 此时门禁会重新变成 Pending，但闹钟该响还得响，否则就是「权限一撤，闹钟全废」。
    // 用 rememberUpdatedState 保证回调是最新的，又不进入 LaunchedEffect 的 key。
    val currentOnRingingConsumed by rememberUpdatedState(onRingingConsumed)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground),
    ) {
        AnimatedContent(
            targetState = gateState,
            transitionSpec = {
                fadeIn(animationSpec = tween(MiuiDimens.GATE_FADE_MILLIS)) togetherWith
                    fadeOut(animationSpec = tween(MiuiDimens.GATE_FADE_MILLIS))
            },
            label = "gateSwitch",
        ) { state ->
            when (state) {
                GateState.Loading -> {
                    // 过渡态：留空即可，避免启动瞬间闪一下说明页
                    Box(modifier = Modifier.fillMaxSize())
                }

                GateState.Granted -> {
                    MainNavigationHost(
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                        onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
                        onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                    )
                }

                GateState.Pending, GateState.Blocked -> {
                    PermissionGateScreen(
                        showDeclineWarning = declinedOnce || state == GateState.Blocked,
                        onAgree = {
                            onAgree()
                        },
                        onDecline = {
                            declinedOnce = true
                            onDecline()
                        },
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                        onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
                    )
                }
            }
        }

        // 响铃页以覆盖层形式压在门禁之上：无论门禁是什么状态，
        // 只要有闹钟正在响，用户都必须看到并能关掉它。
        val ringingId = pendingRingingAlarmId
        if (ringingId != null) {
            RingingScreen(
                alarmId = ringingId,
                onFinished = { currentOnRingingConsumed() },
            )
        }
    }
}
