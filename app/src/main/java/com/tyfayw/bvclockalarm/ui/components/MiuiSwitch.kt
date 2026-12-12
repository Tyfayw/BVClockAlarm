// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * MIUI 风格胶囊开关。
 *
 * 与 Material3 的 [androidx.compose.material3.Switch] 不同，这里：
 * - 轨道是完整的胶囊形，关闭态为中性灰，开启态为主色；
 * - 滑块用 spring 平移 + 轻微放大，切换手感更「Q 弹」；
 * - 对外只暴露 [checked] / [onCheckedChange]，状态由 ViewModel 提升管理。
 */
@Composable
fun MiuiSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalMiuiColors.current
    val themeColors = MaterialTheme.colorScheme

    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> themeColors.primary
            else -> colors.divider
        },
        animationSpec = spring(
            dampingRatio = SpringDefaults.DAMPING_RATIO,
            stiffness = SpringDefaults.STIFFNESS,
        ),
        label = "switchTrackColor",
    )

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) {
            MiuiDimens.SwitchWidth - MiuiDimens.SwitchThumbSize - (MiuiDimens.SwitchHeight - MiuiDimens.SwitchThumbSize) / 2
        } else {
            (MiuiDimens.SwitchHeight - MiuiDimens.SwitchThumbSize) / 2
        },
        animationSpec = spring(
            dampingRatio = SpringDefaults.DAMPING_RATIO,
            stiffness = SpringDefaults.STIFFNESS,
        ),
        label = "switchThumbOffset",
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .width(MiuiDimens.SwitchWidth)
            .height(MiuiDimens.SwitchHeight)
            .clip(CircleShape)
            .background(trackColor)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onCheckedChange,
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(MiuiDimens.SwitchThumbSize)
                .shadow(elevation = 2.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}
