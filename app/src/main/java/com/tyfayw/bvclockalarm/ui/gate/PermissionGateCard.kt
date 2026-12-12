// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.gate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.components.MiuiCard
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 门禁页的一张权限说明卡：图标 + 标题 + 一行授权状态 + 说明文字。
 *
 * 为什么整卡可点击：用户看完说明后最自然的动作就是「那我去授权」，
 * 把跳转入口做成整张卡片，而不是再加一个小按钮，减少一次点击。
 *
 * @param icon 左侧圆形图标
 * @param title 权限名称
 * @param description 为什么需要这项权限（面向普通用户，不写技术细节）
 * @param granted 当前是否已授权，决定右侧状态胶囊的文案与配色
 * @param onClick 点击整卡时跳转对应系统设置页
 */
@Composable
fun GatePermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current

    MiuiCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    GatePermissionStatus(granted = granted)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = description,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/**
 * 右侧状态胶囊：已授权用主色，待授权用危险色。
 *
 * 不用纯色块而用 12% 透明度的底色，是为了在浅色与深色主题下都不刺眼。
 */
@Composable
fun GatePermissionStatus(
    granted: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (granted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.12f))
            .padding(
                horizontal = MiuiDimens.CardSpacing - 2.dp,
                vertical = 4.dp,
            ),
    ) {
        Text(
            text = stringResource(
                if (granted) {
                    R.string.gate_permission_status_granted
                } else {
                    R.string.gate_permission_status_missing
                },
            ),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
