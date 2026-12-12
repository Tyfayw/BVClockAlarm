// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.components.MiuiCard
import com.tyfayw.bvclockalarm.ui.components.MiuiWheelPicker
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/** 小时轮盘的取值范围。 */
private val HOURS: List<Int> = (0..23).toList()

/** 分钟轮盘的取值范围；本项目只支持整分钟精度。 */
private val MINUTES: List<Int> = (0..59).toList()

/**
 * 编辑页顶部的时间选择卡。
 *
 * 两个 [MiuiWheelPicker] 并排（小时 / 分钟），中间用大字号冒号分隔，
 * 整体放在一张大圆角卡里，形成 MIUI 那种「时间就是主角」的视觉重心。
 */
@Composable
fun TimeWheelCard(
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    // 轮盘参数是常量列表，remember 一次即可，避免每次重组重新分配。
    val hours = remember { HOURS }
    val minutes = remember { MINUTES }

    MiuiCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.edit_section_time),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(MiuiDimens.SectionTitleSpacing))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuiWheelPicker(
                    values = hours,
                    selectedValue = hour,
                    onValueChange = onHourChange,
                    modifier = Modifier.weight(1f),
                )
                // 冒号用卡片内的最大字号，与两列数字的视觉高度对齐。
                Box(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Light,
                        color = colors.textPrimary,
                    )
                }
                MiuiWheelPicker(
                    values = minutes,
                    selectedValue = minute,
                    onValueChange = onMinuteChange,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(MiuiDimens.CardSpacing))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.edit_time_wheel_hour),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.width(MiuiDimens.CardSpacing))
                Text(
                    text = stringResource(R.string.edit_time_wheel_minute),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}
