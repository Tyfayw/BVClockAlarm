// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.components.MiuiButtonRow
import com.tyfayw.bvclockalarm.ui.components.MiuiCard
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionTitle
import com.tyfayw.bvclockalarm.ui.components.MiuiSecondaryButton
import com.tyfayw.bvclockalarm.ui.components.MiuiTextButton
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 铃声设置卡：BV 号输入 + 校验 + 结果回显。
 *
 * 校验状态由 [BvCheckState] 完整表达，这里只做分支渲染，
 * 不持有任何业务状态，也不触发网络（点「校验」只回调给 ViewModel）。
 */
@Composable
fun RingtoneSectionCard(
    bvInput: String,
    bvCheck: BvCheckState,
    onBvInputChange: (String) -> Unit,
    onVerify: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    val verifying = bvCheck is BvCheckState.Verifying

    Column(modifier = modifier.fillMaxWidth()) {
        MiuiSectionTitle(text = stringResource(R.string.edit_section_ringtone))
        MiuiCard {
            Text(
                text = stringResource(R.string.edit_bv_label),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
            OutlinedTextField(
                value = bvInput,
                onValueChange = onBvInputChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.edit_bv_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge,
            )
            Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
            Text(
                text = stringResource(R.string.edit_bv_help),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))
            MiuiButtonRow {
                MiuiSecondaryButton(
                    text = stringResource(
                        if (verifying) R.string.edit_bv_verifying else R.string.edit_bv_verify,
                    ),
                    onClick = onVerify,
                    // MiuiSecondaryButton 内部会 fillMaxWidth，在 Row 里必须先由 weight 分配槽位，
                    // 否则它会吃满整行，把后面的「改用系统铃声」挤成 0 宽度而无法点击。
                    modifier = Modifier.weight(1f),
                    enabled = !verifying,
                )
                MiuiTextButton(
                    text = stringResource(R.string.edit_bv_clear),
                    onClick = onClear,
                )
            }
            Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
            BvCheckStatus(bvCheck = bvCheck)
        }
    }
}

/** 校验结果的一行回显：未校验 / 加载中 / 成功 / 失败。 */
@Composable
private fun BvCheckStatus(
    bvCheck: BvCheckState,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    when (bvCheck) {
        is BvCheckState.Idle -> {
            Text(
                text = stringResource(R.string.edit_need_bv_or_system),
                modifier = modifier,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }

        is BvCheckState.Verifying -> {
            Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(
                        if (bvCheck.expandingShortLink) {
                            R.string.edit_bv_short_link_expanding
                        } else {
                            R.string.edit_bv_verifying
                        },
                    ),
                    modifier = Modifier.padding(start = MiuiDimens.SectionTitleSpacing),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
            }
        }

        is BvCheckState.Valid -> {
            Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.padding(start = MiuiDimens.SectionTitleSpacing)) {
                    Text(
                        text = stringResource(R.string.edit_bv_valid, bvCheck.title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = bvCheck.bvId,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        is BvCheckState.Error -> {
            Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = bvCheck.message,
                    modifier = Modifier.padding(start = MiuiDimens.SectionTitleSpacing),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
