// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 卡片内的一行设置项：左侧标题（可带副标题），右侧内容区（开关/数值/箭头）。
 *
 * 所有「设置项」都通过它渲染，因此行高、字号、分隔线天然统一。
 *
 * @param title 主标题
 * @param subtitle 副标题，可为空
 * @param leadingIcon 可选前置图标
 * @param onClick 点击整行回调；为 null 时整行不可点击
 * @param showDivider 是否在底部画分隔线（分组内除最后一项外通常为 true）
 * @param trailing 右侧自定义内容（开关、时间文本等）
 */
@Composable
fun MiuiSettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color? = null,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = LocalMiuiColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .height(MiuiDimens.SettingRowHeight)
                .padding(horizontal = MiuiDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = leadingTint ?: MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(12.dp))
                trailing()
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = MiuiDimens.CardPadding, end = MiuiDimens.CardPadding),
                thickness = 0.5.dp,
                color = colors.divider,
            )
        }
    }
}

/** 右侧「当前值 + 箭头」，用于可跳转的设置项。 */
@Composable
fun MiuiRowValue(
    value: String,
    showArrow: Boolean = true,
) {
    val colors = LocalMiuiColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showArrow) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "\u203A",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textSecondary,
            )
        }
    }
}

/** 一个独立的分组卡片容器：分组标题 + 卡片内容。 */
@Composable
fun MiuiSectionGroup(
    title: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(vertical = 4.dp),
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        MiuiSectionTitle(text = title)
        MiuiCard(contentPadding = contentPadding) {
            content()
        }
    }
}
