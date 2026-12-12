// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.list

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.ui.components.MiuiCard
import com.tyfayw.bvclockalarm.ui.components.MiuiSwitch
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors

/**
 * 闹钟列表里的单张卡片。
 *
 * 只渲染 [AlarmListItem] 里已经算好的文案，**自己不读当前时间**，
 * 也不持有任何状态：整张卡片的可重组性完全由 ViewModel 输出的 item 决定。
 *
 * 布局沿用 MIUI 的「左边信息、右边开关」惯例：
 * 超大号轻量时间 → 重复规则与标签 → 倒计时，右侧一颗胶囊开关。
 * 单击进入编辑，长按弹出删除确认。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlarmListItemCard(
    item: AlarmListItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    val enabled = item.entity.enabled

    // 点击与长按都交给外层的 combinedClickable，因此 MiuiCard 只当容器用（onClick 传 null）。
    MiuiCard(
        modifier = modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.timeText,
                    style = MaterialTheme.typography.displayLarge,
                    color = if (enabled) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.subtitleText,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.countdownText != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.countdownText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            MiuiSwitch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
            )
        }
    }
}
