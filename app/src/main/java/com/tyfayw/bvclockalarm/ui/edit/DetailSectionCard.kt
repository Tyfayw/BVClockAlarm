// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.core.TimeFormatter
import com.tyfayw.bvclockalarm.ui.components.MiuiRowValue
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionGroup
import com.tyfayw.bvclockalarm.ui.components.MiuiSettingRow
import com.tyfayw.bvclockalarm.ui.components.MiuiSwitch
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 「闹钟设置」分组卡片：标签、重复、贪睡、振动、音量渐强。
 *
 * 重复与贪睡点击后由调用方弹出 [RepeatPickerSheet] / [SnoozePickerSheet]，
 * 本组件只把当前值渲染成右侧文案。
 */
@Composable
fun DetailSectionCard(
    label: String,
    repeatDays: Int,
    snoozeMinutes: Int,
    vibrate: Boolean,
    volumeRamp: Boolean,
    onLabelChange: (String) -> Unit,
    onRepeatClick: () -> Unit,
    onSnoozeClick: () -> Unit,
    onVibrateChange: (Boolean) -> Unit,
    onVolumeRampChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    val context = LocalContext.current

    // 重复与贪睡的当前值文案：全部走既有的 TimeFormatter 与 strings key。
    val repeatText = TimeFormatter.formatRepeat(context, repeatDays)
    val snoozeText = if (snoozeMinutes == SNOOZE_OFF) {
        stringResource(R.string.edit_snooze_off)
    } else {
        stringResource(R.string.edit_snooze_minutes, snoozeMinutes)
    }

    MiuiSectionGroup(
        title = stringResource(R.string.edit_section_details),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.edit_label_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
            OutlinedTextField(
                value = label,
                onValueChange = onLabelChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.edit_label_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge,
            )
            Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
        }

        MiuiSettingRow(
            title = stringResource(R.string.edit_repeat),
            onClick = onRepeatClick,
            showDivider = true,
            trailing = { MiuiRowValue(value = repeatText) },
        )
        MiuiSettingRow(
            title = stringResource(R.string.edit_snooze),
            onClick = onSnoozeClick,
            showDivider = true,
            trailing = { MiuiRowValue(value = snoozeText) },
        )
        MiuiSettingRow(
            title = stringResource(R.string.edit_vibrate),
            showDivider = true,
            trailing = {
                MiuiSwitch(
                    checked = vibrate,
                    onCheckedChange = onVibrateChange,
                )
            },
        )
        MiuiSettingRow(
            title = stringResource(R.string.edit_volume_ramp),
            subtitle = stringResource(R.string.edit_volume_ramp_desc),
            trailing = {
                MiuiSwitch(
                    checked = volumeRamp,
                    onCheckedChange = onVolumeRampChange,
                )
            },
        )
    }
}

/** 表示「关闭贪睡」的取值，与 [com.tyfayw.bvclockalarm.data.db.AlarmEntity.SNOOZE_OPTIONS] 中的 0 对应。 */
private const val SNOOZE_OFF = 0
