// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 列表页的自定义顶栏：左侧大标题，右侧设置入口。
 *
 * 不用 Material3 的 LargeTopAppBar，是为了让标题的左右缩进与卡片对齐，
 * 视觉上形成「标题 - 分组卡片」的垂直节奏。
 */
@Composable
fun AlarmListTopBar(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(MiuiDimens.TopBarHeight)
            .padding(horizontal = MiuiDimens.PageHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.list_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .size(MiuiDimens.TopBarHeight)
                .clip(CircleShape)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.action_settings),
                tint = colors.textPrimary,
            )
        }
    }
}

/**
 * 权限缺失时的顶部提示条。
 *
 * 整条可点击，点击直接跳系统授权页，不需要用户先理解权限名词。
 * 文案由调用方传入，同一个组件同时服务于「精确闹钟」与「通知权限」两种缺失，
 * 避免为每种权限各写一份几乎一样的布局。
 */
@Composable
fun PermissionBanner(
    text: String,
    actionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MiuiDimens.SmallCardCorner))
            .background(MaterialTheme.colorScheme.errorContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = MiuiDimens.CardPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = actionText,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

/** 精确闹钟权限缺失时的顶部提示条。 */
@Composable
fun ExactAlarmBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PermissionBanner(
        text = stringResource(R.string.list_exact_alarm_hint),
        actionText = stringResource(R.string.list_exact_alarm_action),
        onClick = onClick,
        modifier = modifier,
    )
}

/** 通知权限缺失时的顶部提示条：没有它，响铃时用户可能看不到任何界面。 */
@Composable
fun NotificationBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PermissionBanner(
        text = stringResource(R.string.list_notification_hint),
        actionText = stringResource(R.string.list_exact_alarm_action),
        onClick = onClick,
        modifier = modifier,
    )
}

/** 空列表占位：垂直居中的两行说明文案。 */
@Composable
fun AlarmEmptyState(
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = MiuiDimens.PageHorizontalPadding * 2, vertical = 0.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.list_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))
        Text(
            text = stringResource(R.string.list_empty_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 新建闹钟的圆形悬浮按钮：主色填充 + 抬升阴影，与卡片同一套圆角语言。 */
@Composable
fun AlarmAddFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .shadow(elevation = 6.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = stringResource(R.string.list_add_alarm),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
