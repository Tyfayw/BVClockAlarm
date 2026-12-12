// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 关于页里的普通信息行集合。
 *
 * 从 `AboutScreen.kt` 拆出，目的有二：
 * 1. 让 `AboutScreen.kt` 保持在 300 行以内；
 * 2. 这些行**都不能复用** [com.tyfayw.bvclockalarm.ui.components.MiuiSettingRow]——
 *    后者固定 56dp 行高且标题 `maxLines = 1`，关于页的说明文字必须能换行。
 */

/** 功能简介的一行：行首圆点 + 可换行正文。 */
@Composable
internal fun AboutFeatureRow(
    text: String,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
) {
    val colors = LocalMiuiColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = MiuiDimens.SettingRowHeight)
                .padding(horizontal = MiuiDimens.CardPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = AboutBulletMark,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )
        }
        if (showDivider) {
            AboutRowDivider()
        }
    }
}

/** 可点击的信息行：标题 + 次要说明 + 右侧箭头（用于开源仓库地址）。 */
@Composable
internal fun AboutLinkRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
) {
    val colors = LocalMiuiColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .defaultMinSize(minHeight = MiuiDimens.SettingRowHeight)
                .padding(horizontal = MiuiDimens.CardPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary,
            )
        }
        if (showDivider) {
            AboutRowDivider()
        }
    }
}

/** 只读信息行：左侧标题 + 可选说明，右侧当前值（用于开源协议）。 */
@Composable
internal fun AboutValueRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showDivider: Boolean = true,
) {
    val colors = LocalMiuiColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = MiuiDimens.SettingRowHeight)
                .padding(horizontal = MiuiDimens.CardPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.End,
            )
        }
        if (showDivider) {
            AboutRowDivider()
        }
    }
}

/** 页脚：AI 声明 + UI 风格说明（两行小字，居中）。 */
@Composable
internal fun AboutFooter(modifier: Modifier = Modifier) {
    val colors = LocalMiuiColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.about_ai_footer),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.about_ui_credit),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 行间分隔线，左右留出卡片内边距，与 MIUI 的分组行视觉一致。 */
@Composable
private fun AboutRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = MiuiDimens.CardPadding),
        thickness = 0.5.dp,
        color = LocalMiuiColors.current.divider,
    )
}

/** 开源仓库地址（项目常量，不属于可翻译文案，故不放 strings.xml）。 */
internal const val AboutRepositoryUrl = "https://github.com/Tyfayw/BVClockAlarm"

/** 功能列表的行首圆点。 */
private const val AboutBulletMark = "\u2022"
