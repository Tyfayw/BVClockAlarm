// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.data.db.RepeatDaysMask
import com.tyfayw.bvclockalarm.ui.components.MiuiCard
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionTitle
import com.tyfayw.bvclockalarm.ui.components.MiuiSettingRow
import com.tyfayw.bvclockalarm.ui.components.MiuiSwitch
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens
import java.time.DayOfWeek

/** 周一到周日的固定展示顺序，不依赖 [DayOfWeek] 枚举顺序。 */
private val WEEK_ORDER: List<DayOfWeek> = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY,
)

/** 单日对应的短标签资源 id。 */
private fun shortLabelRes(day: DayOfWeek): Int = when (day) {
    DayOfWeek.MONDAY -> R.string.repeat_short_mon
    DayOfWeek.TUESDAY -> R.string.repeat_short_tue
    DayOfWeek.WEDNESDAY -> R.string.repeat_short_wed
    DayOfWeek.THURSDAY -> R.string.repeat_short_thu
    DayOfWeek.FRIDAY -> R.string.repeat_short_fri
    DayOfWeek.SATURDAY -> R.string.repeat_short_sat
    else -> R.string.repeat_short_sun
}

/**
 * 重复规则选择弹窗。
 *
 * 上半部分是四种常用规则的一键设置，下半部分是逐日开关；
 * 两者改的是同一份 `repeatDays` 掩码，因此选完之后能立刻看出等价规则。
 *
 * @param onDone 选项改变后关闭弹窗（由调用方控制 sheet 的显示状态）
 */
@Composable
fun RepeatPickerSheet(
    repeatDays: Int,
    onSetRepeat: (Int) -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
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
            MiuiSectionTitle(text = stringResource(R.string.edit_repeat_sheet_title))

            MiuiCard(modifier = Modifier.padding(horizontal = MiuiDimens.PageHorizontalPadding)) {
                MiuiSettingRow(
                    title = stringResource(R.string.repeat_none),
                    onClick = { onSetRepeat(RepeatDaysMask.NONE) },
                    trailing = { if (repeatDays == RepeatDaysMask.NONE) CheckMark() },
                )
                MiuiSettingRow(
                    title = stringResource(R.string.repeat_every_day),
                    onClick = { onSetRepeat(RepeatDaysMask.EVERY_DAY) },
                    showDivider = true,
                    trailing = { if (repeatDays == RepeatDaysMask.EVERY_DAY) CheckMark() },
                )
                MiuiSettingRow(
                    title = stringResource(R.string.repeat_workday),
                    onClick = { onSetRepeat(RepeatDaysMask.WORKDAY) },
                    showDivider = true,
                    trailing = { if (repeatDays == RepeatDaysMask.WORKDAY) CheckMark() },
                )
                MiuiSettingRow(
                    title = stringResource(R.string.repeat_weekend),
                    onClick = { onSetRepeat(RepeatDaysMask.WEEKEND) },
                    showDivider = true,
                    trailing = { if (repeatDays == RepeatDaysMask.WEEKEND) CheckMark() },
                )
            }

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            // 逐日开关：一行七天，每项等宽居中，窄屏也不换行。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MiuiDimens.PageHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WEEK_ORDER.forEach { day ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(shortLabelRes(day)),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        MiuiSwitch(
                            checked = RepeatDaysMask.contains(repeatDays, day),
                            onCheckedChange = { onToggleDay(day) },
                        )
                    }
                }
            }
        }
    }
}

/** 统一的「选中」对勾，避免每个选项各写一遍颜色。 */
@Composable
private fun CheckMark() {
    Icon(
        imageVector = Icons.Filled.Check,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.primary,
    )
}
