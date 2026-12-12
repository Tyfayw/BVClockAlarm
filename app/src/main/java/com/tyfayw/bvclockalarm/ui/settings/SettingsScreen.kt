// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tyfayw.bvclockalarm.BuildConfig
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.alarm.SystemCapabilitySnapshot
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionGroup
import com.tyfayw.bvclockalarm.ui.components.MiuiSettingRow
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 设置页。
 *
 * 结构对齐 MIUI 12/13 的「分组卡片 + 小标题」节奏：
 * 1. 权限组：四条权限各自显示真实系统状态，点击直达系统设置页；
 * 2. 关于组：一条入口跳转关于页；
 * 3. 底部：应用名与版本号小字。
 *
 * 权限状态在**每次回到前台**时重新读取（[Lifecycle.State.RESUMED]），
 * 因此用户从系统设置页返回后，无需杀进程即可看到最新的「已授权 / 未授权」。
 *
 * 本页只接收回调，不自己弹系统设置：所有跳转由 Activity 注入，
 * 保持 Composable 可预览、可测试。
 *
 * @param onBack 返回箭头
 * @param onOpenAbout 打开关于页
 * @param onOpenNotificationSettings 跳系统通知设置
 * @param onOpenExactAlarmSettings 跳系统「闹钟和提醒」授权页
 * @param onRequestIgnoreBatteryOptimizations 请求加入电池优化白名单
 * @param onOpenFullScreenIntentSettings 跳全屏通知权限设置（Android 14+）
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
) {
    val colors = LocalMiuiColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val capabilityReader = remember { AppContainer.instance.systemCapabilityReader }

    // 初值取「全部未授权」，避免首帧先闪一下「已授权」再跳成「未授权」。
    var capabilities by remember { mutableStateOf(UnreadCapabilities) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            capabilities = capabilityReader.read(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        MiuiPageTopBar(
            title = stringResource(R.string.settings_title),
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MiuiDimens.PageHorizontalPadding),
        ) {
            Spacer(modifier = Modifier.height(MiuiDimens.PageVerticalPadding))

            PermissionSettingGroup(
                capabilities = capabilities,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
                onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            MiuiSectionGroup(title = stringResource(R.string.settings_section_about)) {
                MiuiSettingRow(
                    title = stringResource(R.string.settings_about_entry),
                    subtitle = stringResource(R.string.settings_about_entry_desc),
                    leadingIcon = Icons.Default.Info,
                    onClick = onOpenAbout,
                    showDivider = false,
                    trailing = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                        )
                    },
                )
            }

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            SettingsFooter()

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))
        }
    }
}

/** 底部小字：应用名 + 版本号，与关于页保持同一份信息来源。 */
@Composable
private fun SettingsFooter(modifier: Modifier = Modifier) {
    val colors = LocalMiuiColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
    }
}

/**
 * 首次组合、尚未读到真实状态时的占位值。
 *
 * 四项都取 false：宁可先显示「未授权」，也不要乐观地显示「已授权」——
 * 后者会让用户在权限其实缺失的情况下放心离开，从而错过闹钟。
 */
private val UnreadCapabilities = SystemCapabilitySnapshot(
    canScheduleExact = false,
    notificationsGranted = false,
    ignoringBatteryOptimizations = false,
    canUseFullScreenIntent = false,
)
