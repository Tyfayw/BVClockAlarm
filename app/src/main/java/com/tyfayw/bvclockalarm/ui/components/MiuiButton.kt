// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 主按钮：大圆角、满宽、居中文字。
 * 用于「保存」「同意并继续」「关闭闹钟」等需要强调的操作。
 */
@Composable
fun MiuiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(MiuiDimens.ButtonHeight),
        enabled = enabled,
        shape = RoundedCornerShape(MiuiDimens.ButtonCorner),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * 次要按钮：描边胶囊样式，用于「取消」「不同意」等非破坏性但需要弱化的操作。
 */
@Composable
fun MiuiSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(MiuiDimens.ButtonHeight),
        enabled = enabled,
        shape = RoundedCornerShape(MiuiDimens.ButtonCorner),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** 纯文字按钮，用于「跳过」「稍后」。 */
@Composable
fun MiuiTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * 底部操作区：把一主一次两个按钮横向并排，保证各页面底部交互一致。
 */
@Composable
fun MiuiButtonRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = MiuiDimens.PageHorizontalPadding,
                vertical = MiuiDimens.CardSpacing,
            ),
        horizontalArrangement = Arrangement.spacedBy(MiuiDimens.CardSpacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
