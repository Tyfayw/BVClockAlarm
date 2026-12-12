// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * MIUI 风格大圆角卡片。
 *
 * 统一承担三件事，避免每个页面各写一遍：
 * 1. 圆角与底色（浅色白卡 / 深色深灰卡）；
 * 2. 按压反馈（按下时整体缩放到 [MiuiDimens.PRESS_SCALE]，用 spring 回弹）；
 * 3. 统一内边距。
 *
 * @param onClick 为 null 时卡片不可点击，也不会产生按压动画
 */
@Composable
fun MiuiCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(MiuiDimens.CardCorner),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(MiuiDimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalMiuiColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) MiuiDimens.PRESS_SCALE else 1f,
        animationSpec = spring(
            dampingRatio = SpringDefaults.DAMPING_RATIO,
            stiffness = SpringDefaults.STIFFNESS,
        ),
        label = "cardPressScale",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape)
            .background(colors.cardBackground)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        content = content,
    )
}

/** 卡片内的分组小标题，如「重复」「铃声」。 */
@Composable
fun MiuiSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    Text(
        text = text,
        modifier = modifier.padding(
            start = MiuiDimens.PageHorizontalPadding + 4.dp,
            top = MiuiDimens.SectionTitleSpacing,
            bottom = MiuiDimens.SectionTitleSpacing,
        ),
        style = MaterialTheme.typography.labelMedium,
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** spring 动画的统一参数，保证全局手感一致。 */
internal object SpringDefaults {
    const val DAMPING_RATIO = 0.75f
    const val STIFFNESS = 380f
}
