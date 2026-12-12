// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.about

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionGroup
import com.tyfayw.bvclockalarm.ui.components.MiuiSettingRow
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 「已知问题与风险」分组：默认收起，点击展开五条真实风险说明。
 *
 * 收起态只显示一行「展开查看」，避免关于页一屏塞满免责文字；
 * 但内容必须可查，所以不做成弹窗，而是原地展开，箭头随状态旋转 180°。
 *
 * @param modifier 外部布局修饰符
 */
@Composable
internal fun AboutRiskSection(modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = RiskSpringDamping,
            stiffness = RiskSpringStiffness,
        ),
        label = "riskArrowRotation",
    )
    val colors = LocalMiuiColors.current

    MiuiSectionGroup(title = stringResource(R.string.about_section_risk), modifier = modifier) {
        MiuiSettingRow(
            title = stringResource(
                if (expanded) R.string.about_risk_collapse else R.string.about_risk_expand,
            ),
            onClick = { expanded = !expanded },
            showDivider = expanded,
            trailing = {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(arrowRotation),
                    tint = colors.textSecondary,
                )
            },
        )
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = MiuiDimens.CardPadding,
                        end = MiuiDimens.CardPadding,
                        top = 12.dp,
                        bottom = 14.dp,
                    ),
            ) {
                RiskItem(text = stringResource(R.string.about_risk_api))
                RiskItem(text = stringResource(R.string.about_risk_login))
                RiskItem(text = stringResource(R.string.about_risk_network))
                RiskItem(text = stringResource(R.string.about_risk_rom))
                RiskItem(text = stringResource(R.string.about_risk_policy))
            }
        }
    }
}

/** 一条风险：小圆点 + 正文，多条之间留固定行距。 */
@Composable
private fun RiskItem(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .size(4.dp)
                .background(colors.textSecondary, CircleShape),
        )
        Spacer(modifier = Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
    }
}

/** 箭头旋转的 spring 参数，与全局卡片按压手感一致。 */
private const val RiskSpringDamping = 0.75f
private const val RiskSpringStiffness = 380f
