// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.alarm.SystemCapabilitySnapshot
import com.tyfayw.bvclockalarm.ui.components.MiuiRowValue
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionGroup
import com.tyfayw.bvclockalarm.ui.components.MiuiSettingRow
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors

/**
 * 「权限」分组卡片：通知 / 精确闹钟 / 忽略电池优化 / 全屏通知四行。
 *
 * 每一行右侧展示真实系统状态，点击直接跳转到对应的系统设置页；
 * 状态由调用方在 `ON_RESUME` 时重新读取 [SystemCapabilitySnapshot] 传入，
 * 因此从系统设置返回后无需重启 App 即可看到最新结果。
 *
 * 低版本系统上「系统根本没有这项开关」时显示 [R.string.settings_status_unsupported]，
 * 而不是误导性地显示「未授权」。
 */
@Composable
fun PermissionSettingGroup(
    capabilities: SystemCapabilitySnapshot,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 通知权限：Android 13（TIRAMISU）起才是运行时权限，之前默认拥有。
    val notificationApplicable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    // 精确闹钟：Android 12（S）起需要用户在系统设置里单独允许。
    val exactAlarmApplicable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    // 全屏通知：Android 14（UPSIDE_DOWN_CAKE）起需要单独授权。
    val fullScreenApplicable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    MiuiSectionGroup(
        title = stringResource(R.string.settings_section_permission),
        modifier = modifier,
    ) {
        PermissionRow(
            title = stringResource(R.string.settings_notification),
            subtitle = stringResource(R.string.settings_notification_desc),
            icon = Icons.Default.Notifications,
            granted = capabilities.notificationsGranted,
            applicable = notificationApplicable,
            onClick = onOpenNotificationSettings,
            showDivider = true,
        )
        PermissionRow(
            title = stringResource(R.string.settings_exact_alarm),
            subtitle = stringResource(R.string.settings_exact_alarm_desc),
            icon = Icons.Default.Alarm,
            granted = capabilities.canScheduleExact,
            applicable = exactAlarmApplicable,
            onClick = onOpenExactAlarmSettings,
            showDivider = true,
        )
        PermissionRow(
            title = stringResource(R.string.settings_battery_optimization),
            subtitle = stringResource(R.string.settings_battery_optimization_desc),
            icon = Icons.Default.BatteryChargingFull,
            granted = capabilities.ignoringBatteryOptimizations,
            applicable = true,
            onClick = onRequestIgnoreBatteryOptimizations,
            showDivider = true,
        )
        PermissionRow(
            title = stringResource(R.string.settings_full_screen_intent),
            subtitle = stringResource(R.string.settings_full_screen_intent_desc),
            icon = Icons.Default.Fullscreen,
            granted = capabilities.canUseFullScreenIntent,
            applicable = fullScreenApplicable,
            onClick = onOpenFullScreenIntentSettings,
            showDivider = false,
        )
    }
}

/**
 * 单条权限行。
 *
 * 前置图标的着色承载「一眼看出哪里没配好」的作用：
 * 已授权用主题蓝，未授权用错误红，系统不适用则退成次要文字色。
 */
@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    granted: Boolean,
    applicable: Boolean,
    onClick: () -> Unit,
    showDivider: Boolean,
) {
    MiuiSettingRow(
        title = title,
        subtitle = subtitle,
        leadingIcon = icon,
        leadingTint = statusTint(granted = granted, applicable = applicable),
        onClick = onClick,
        showDivider = showDivider,
        trailing = {
            MiuiRowValue(value = statusText(granted = granted, applicable = applicable))
        },
    )
}

/** 右侧状态文案：系统不适用 > 已授权 > 未授权。 */
@Composable
private fun statusText(granted: Boolean, applicable: Boolean): String = when {
    !applicable -> stringResource(R.string.settings_status_unsupported)
    granted -> stringResource(R.string.settings_status_granted)
    else -> stringResource(R.string.settings_status_missing)
}

/** 前置图标颜色，语义与 [statusText] 一致。 */
@Composable
private fun statusTint(granted: Boolean, applicable: Boolean): Color {
    val colors = LocalMiuiColors.current
    return when {
        !applicable -> colors.textSecondary
        granted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }
}
