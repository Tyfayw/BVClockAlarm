// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.gate

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.permission.PermissionChecker
import com.tyfayw.bvclockalarm.ui.components.MiuiPrimaryButton
import com.tyfayw.bvclockalarm.ui.components.MiuiSecondaryButton
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 首次启动的权限说明门禁页。
 *
 * 设计要点：
 * - 这页**只做说明**，绝不主动弹系统授权框：系统弹窗全部由 [MainActivity] 在用户
 *   点击「同意并继续」之后按需触发，避免首屏连弹三个框把用户吓跑；
 * - 三张卡片各自可点击，跳转对应系统设置页（回调由 Activity 传入，页面不碰 Intent）；
 * - 权限状态每次回到前台都会重新读取，用户从系统设置返回后能立刻看到「已授权」。
 *
 * @param showDeclineWarning 用户点过「不同意」或门禁被阻断时，在按钮上方显示强化提示
 * @param onAgree 同意并继续（由 Activity 记录同意标记并申请运行时权限）
 * @param onDecline 不同意（Activity 保持阻断，不进入主界面）
 * @param onOpenNotificationSettings 跳系统通知设置
 * @param onOpenExactAlarmSettings 跳系统精简闹钟设置
 * @param onRequestIgnoreBatteryOptimizations 请求电池优化白名单
 */
@Composable
fun PermissionGateScreen(
    showDeclineWarning: Boolean,
    onAgree: () -> Unit,
    onDecline: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
) {
    val colors = LocalMiuiColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionChecker: PermissionChecker = remember { AppContainer.instance.permissionChecker }

    // 初始值取「全部未授权」，避免首帧闪一下「已授权」造成误导。
    var flags by remember { mutableStateOf(GatePermissionFlags()) }

    // 每次回到前台重新读一次系统状态：用户可能刚从系统设置页返回。
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            flags = permissionChecker.readFlags(context)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MiuiDimens.PageHorizontalPadding),
        ) {
            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            GateHeader()

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            GatePermissionCard(
                icon = Icons.Filled.NotificationsActive,
                title = stringResource(R.string.gate_permission_notification_title),
                description = stringResource(R.string.gate_permission_notification_desc),
                granted = flags.notification,
                onClick = onOpenNotificationSettings,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))

            GatePermissionCard(
                icon = Icons.Filled.Alarm,
                title = stringResource(R.string.gate_permission_exact_alarm_title),
                description = stringResource(R.string.gate_permission_exact_alarm_desc),
                granted = flags.exactAlarm,
                onClick = onOpenExactAlarmSettings,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))

            GatePermissionCard(
                icon = Icons.Filled.BatteryChargingFull,
                title = stringResource(R.string.gate_permission_battery_title),
                description = stringResource(R.string.gate_permission_battery_desc),
                granted = flags.ignoringBatteryOptimizations,
                onClick = onRequestIgnoreBatteryOptimizations,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            Text(
                text = stringResource(R.string.gate_footer_note),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))

            if (showDeclineWarning) {
                GateDeclineWarning()
                Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))
            }

            MiuiPrimaryButton(
                text = stringResource(R.string.gate_agree),
                onClick = onAgree,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))

            MiuiSecondaryButton(
                text = stringResource(R.string.gate_disagree),
                onClick = onDecline,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))
        }
    }
}

/** 顶部图标 + 标题 + 副标题，独立成一个小函数便于单独调整留白。 */
@Composable
private fun GateHeader() {
    val colors = LocalMiuiColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Alarm,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp),
            )
        }

        Spacer(modifier = Modifier.height(MiuiDimens.CardPadding))

        Text(
            text = stringResource(R.string.gate_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))

        Text(
            text = stringResource(R.string.gate_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 「不同意」后的强化提示：图标 + 红字，宽度占满以便在按钮上方形成视觉阻断。 */
@Composable
private fun GateDeclineWarning() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MiuiDimens.SmallCardCorner))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(MiuiDimens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(MiuiDimens.SectionTitleSpacing))
        Text(
            text = stringResource(R.string.gate_warning),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * 门禁页需要的三个授权状态快照。
 *
 * 抽成 data class 的原因是三个布尔值要一起原子更新，
 * 否则三次分别写 state 会让界面在两个状态之间闪一帧。
 */
data class GatePermissionFlags(
    val notification: Boolean = false,
    val exactAlarm: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
)

/** 一次性读取三项状态；API 版本守卫在 [PermissionChecker] 实现内部，这里直接调用。 */
fun PermissionChecker.readFlags(context: Context): GatePermissionFlags =
    GatePermissionFlags(
        notification = hasNotificationPermission(context),
        exactAlarm = hasExactAlarmPermission(context),
        ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
    )
