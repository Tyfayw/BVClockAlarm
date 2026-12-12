// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.ring

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens
import com.tyfayw.bvclockalarm.ui.theme.RingPrimaryButton
import com.tyfayw.bvclockalarm.ui.theme.RingSecondaryContainer

/**
 * 响铃页底部的两个大按钮。
 *
 * 为什么不用 ui/components 里的 MiuiPrimaryButton：
 * 那两个组件把 `fillMaxWidth()` 与 52dp 高度写死在内部，而响铃页需要
 * 两个按钮**各占一半宽度**、高度 64dp（迷糊状态下更容易点中）。
 * 因此这里按同一套视觉语言（大圆角胶囊、按压回弹）单独实现，不改动公共组件。
 *
 * @param snoozeLabel 贪睡按钮文案（已由调用方格式化分钟数）
 * @param onSnooze 点贪睡；为 null 时隐藏贪睡按钮、关闭按钮独占整行
 * @param onDismiss 点关闭
 */
@Composable
fun RingingActionButtons(
    snoozeLabel: String,
    onSnooze: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(MiuiDimens.RingButtonHeight),
        horizontalArrangement = Arrangement.spacedBy(MiuiDimens.CardSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onSnooze != null) {
            RingActionButton(
                text = snoozeLabel,
                containerColor = RingSecondaryContainer,
                contentColor = Color.White,
                onClick = onSnooze,
                modifier = Modifier.weight(1f),
            )
        }

        RingActionButton(
            text = stringResource(R.string.ring_dismiss),
            containerColor = RingPrimaryButton,
            contentColor = Color.White,
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 单个响铃操作按钮：胶囊大圆角 + 按压回弹。
 *
 * 用 Material3 的 [Button] 而不是自绘 Surface，是为了免费拿到无障碍语义、
 * 点击涟漪与水波纹边界处理；只覆盖外观参数。
 */
@Composable
private fun RowScope.RingActionButton(
    text: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) MiuiDimens.PRESS_SCALE else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 520f),
        label = "ringButtonScale",
    )

    Button(
        onClick = onClick,
        modifier = modifier
            .height(MiuiDimens.RingButtonHeight)
            .scale(scale),
        shape = RoundedCornerShape(MiuiDimens.ButtonCorner + 6.dp),
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(
            horizontal = MiuiDimens.CardSpacing,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 响铃页顶部的提示条（降级 / 错误 / 准备中）。
 *
 * 半透明深色底 + 单行文字：夜里不刺眼，也不抢走大号时间的视觉焦点。
 *
 * @param text 提示文案，调用方负责从 strings.xml 取
 * @param accent 文字与图标强调色
 */
@Composable
fun RingingNoticeBar(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = RingSecondaryContainer,
                shape = RoundedCornerShape(MiuiDimens.SmallCardCorner),
            )
            .padding(
                horizontal = MiuiDimens.CardSpacing,
                vertical = MiuiDimens.SectionTitleSpacing,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
