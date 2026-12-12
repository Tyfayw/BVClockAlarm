// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 添加 / 编辑闹钟页。
 *
 * 页面只负责编排：时间轮盘 → 闹钟设置 → 铃声 → 底部删除，
 * 所有读写库与网络校验都在 [AlarmEditViewModel] 里完成。
 *
 * @param alarmId 0 表示新建（导航层传 `NEW_ALARM_ID`）
 * @param onBack 返回列表，不保存
 * @param onSaved 保存或删除成功后返回列表
 */
@Composable
fun AlarmEditScreen(
    alarmId: Long,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    // 工厂里绑定 alarmId 与 onSaved，保证 ViewModel 生命周期内引用的是同一份回调。
    val factory = remember(alarmId) {
        AlarmEditViewModelFactory.create(
            context = context,
            alarmId = alarmId,
            onSaved = onSaved,
        )
    }
    val viewModel: AlarmEditViewModel = viewModel(factory = factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val colors = LocalMiuiColors.current

    // 两个底部弹窗的显隐；用 rememberSaveable 让旋转屏幕后弹窗状态不丢。
    var showRepeatSheet by rememberSaveable { mutableStateOf(false) }
    var showSnoozeSheet by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = colors.pageBackground,
        topBar = {
            AlarmEditTopBar(
                isEditing = uiState.isEditing,
                isSaving = uiState.isSaving,
                onBack = onBack,
                onSave = viewModel::save,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MiuiDimens.PageHorizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(MiuiDimens.PageVerticalPadding))

            // 首次加载时先占位，避免轮盘从 07:00 跳到真实值造成闪动。
            AnimatedVisibility(visible = !uiState.isLoading) {
                TimeWheelCard(
                    hour = uiState.hour,
                    minute = uiState.minute,
                    onHourChange = viewModel::onHourChange,
                    onMinuteChange = viewModel::onMinuteChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            DetailSectionCard(
                label = uiState.label,
                repeatDays = uiState.repeatDays,
                snoozeMinutes = uiState.snoozeMinutes,
                vibrate = uiState.vibrate,
                volumeRamp = uiState.volumeRamp,
                onLabelChange = viewModel::onLabelChange,
                onRepeatClick = { showRepeatSheet = true },
                onSnoozeClick = { showSnoozeSheet = true },
                onVibrateChange = viewModel::onVibrateChange,
                onVolumeRampChange = viewModel::onVolumeRampChange,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            RingtoneSectionCard(
                bvInput = uiState.bvInput,
                bvCheck = uiState.bvCheck,
                onBvInputChange = viewModel::onBvInputChange,
                onVerify = viewModel::verifyBv,
                onClear = viewModel::onClearBv,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            AlarmEditFooter(
                isEditing = uiState.isEditing,
                saveError = uiState.saveError,
                onDelete = { showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))
        }
    }

    if (showRepeatSheet) {
        RepeatPickerSheet(
            repeatDays = uiState.repeatDays,
            onSetRepeat = viewModel::onSetRepeat,
            onToggleDay = viewModel::onToggleDay,
            onDismiss = { showRepeatSheet = false },
        )
    }

    if (showSnoozeSheet) {
        SnoozePickerSheet(
            snoozeMinutes = uiState.snoozeMinutes,
            onSnoozeChange = {
                viewModel.onSnoozeChange(it)
                showSnoozeSheet = false
            },
            onDismiss = { showSnoozeSheet = false },
        )
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(
            onConfirm = {
                showDeleteDialog = false
                viewModel.delete()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

/** 删除闹钟的二次确认；文案复用编辑页既有的两条 strings key。 */
@Composable
private fun DeleteConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.edit_delete_alarm))
        },
        text = {
            Text(
                text = stringResource(R.string.edit_delete_confirm_message),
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
