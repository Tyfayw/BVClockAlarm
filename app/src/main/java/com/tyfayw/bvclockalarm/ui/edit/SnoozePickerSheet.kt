// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.ui.components.MiuiCard
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionTitle
import com.tyfayw.bvclockalarm.ui.components.MiuiSettingRow
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 贪睡时长选择弹窗。
 *
 * 候选项直接复用 [AlarmEntity.SNOOZE_OPTIONS]（含 0 表示关闭），
 * 避免界面和领域模型各维护一份列表导致取值不一致。
 */
@Composable
fun SnoozePickerSheet(
    snoozeMinutes: Int,
    onSnoozeChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = LocalMiuiColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.pageBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = MiuiDimens.SectionSpacing),
        ) {
            MiuiSectionTitle(text = stringResource(R.string.edit_snooze_sheet_title))

            MiuiCard(modifier = Modifier.padding(horizontal = MiuiDimens.PageHorizontalPadding)) {
                AlarmEntity.SNOOZE_OPTIONS.forEachIndexed { index, minutes ->
                    val selected = minutes == snoozeMinutes
                    MiuiSettingRow(
                        title = if (minutes == SNOOZE_OFF_MINUTES) {
                            stringResource(R.string.edit_snooze_off)
                        } else {
                            stringResource(R.string.edit_snooze_minutes, minutes)
                        },
                        onClick = { onSnoozeChange(minutes) },
                        showDivider = index != AlarmEntity.SNOOZE_OPTIONS.lastIndex,
                        trailing = {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/** 表示「关闭贪睡」的取值，与 [AlarmEntity.SNOOZE_OPTIONS] 中的 0 对应。 */
private const val SNOOZE_OFF_MINUTES = 0
