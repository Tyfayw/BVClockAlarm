// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.list

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tyfayw.bvclockalarm.R

/**
 * 删除闹钟的二次确认弹窗。
 *
 * 文案全部来自 strings.xml；确认按钮用错误色，与「取消」在视觉上明确区分。
 */
@Composable
fun AlarmDeleteDialog(
    alarmName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.list_delete_title)) },
        text = {
            Text(
                text = stringResource(R.string.list_delete_message, alarmName),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}
