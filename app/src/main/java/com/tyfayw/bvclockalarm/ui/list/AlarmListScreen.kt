// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.list

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tyfayw.bvclockalarm.core.TimeFormatter
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 闹钟列表页（首页）。
 *
 * 页面本身几乎没有状态：闹钟数据、排序、倒计时文案全部来自
 * [AlarmListViewModel] 的 [AlarmListUiState]，这里只保留「哪一项正在等待删除确认」。
 *
 * @param onCreateAlarm 点击右下角加号
 * @param onEditAlarm 点击某张卡片，参数为闹钟 id
 * @param onOpenSettings 点击右上角设置
 */
@Composable
fun AlarmListScreen(
    onCreateAlarm: () -> Unit,
    onEditAlarm: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val factory = remember(context) { AlarmListViewModelFactory.create(context) }
    val viewModel: AlarmListViewModel = viewModel(factory = factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val colors = LocalMiuiColors.current

    // 待删除的闹钟；非空时弹出确认框。纯界面状态，不进 ViewModel。
    var pendingDelete by remember { mutableStateOf<AlarmEntity?>(null) }

    // 开关/删除失败提示：用 Toast 而不是 Snackbar，因为这类操作发生在列表滚动中，
    // Snackbar 需要 Scaffold 承载且会被下一次滚动顶走，Toast 更不打断操作。
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    LaunchedEffect(operationError) {
        val message = operationError ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        // 提示展示后立刻清空，否则切到别的页面再回来会重放同一条
        viewModel.consumeOperationError()
    }

    Scaffold(
        containerColor = colors.pageBackground,
        topBar = { AlarmListTopBar(onOpenSettings = onOpenSettings) },
        floatingActionButton = {
            Box(modifier = Modifier.navigationBarsPadding()) {
                AlarmAddFab(onClick = onCreateAlarm)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.exactAlarmMissing) {
                ExactAlarmBanner(
                    onClick = viewModel::onExactAlarmBannerClick,
                    modifier = Modifier.padding(
                        horizontal = MiuiDimens.PageHorizontalPadding,
                        vertical = MiuiDimens.CardSpacing,
                    ),
                )
            }

            if (uiState.notificationMissing) {
                NotificationBanner(
                    onClick = viewModel::onNotificationBannerClick,
                    modifier = Modifier.padding(
                        horizontal = MiuiDimens.PageHorizontalPadding,
                        vertical = MiuiDimens.CardSpacing,
                    ),
                )
            }

            if (uiState.alarms.isEmpty() && !uiState.isLoading) {
                AlarmEmptyState()
            } else {
                AlarmListContent(
                    alarms = uiState.alarms,
                    onItemClick = { onEditAlarm(it.entity.id) },
                    onToggleEnabled = { item, checked -> viewModel.onToggleEnabled(item.entity, checked) },
                    onItemLongClick = { pendingDelete = it.entity },
                )
            }
        }
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlarmDeleteDialog(
            alarmName = deleteTarget.displayName(),
            onConfirm = {
                viewModel.onDelete(deleteTarget)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/**
 * 闹钟卡片列表。
 *
 * `key = { it.entity.id }` 保证开关切换、倒计时文案刷新时卡片不被重建，
 * 只有真正的增删才会改变列表项集合。
 */
@Composable
private fun AlarmListContent(
    alarms: List<AlarmListItem>,
    onItemClick: (AlarmListItem) -> Unit,
    onToggleEnabled: (AlarmListItem, Boolean) -> Unit,
    onItemLongClick: (AlarmListItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = MiuiDimens.PageHorizontalPadding,
            end = MiuiDimens.PageHorizontalPadding,
            top = MiuiDimens.PageVerticalPadding,
            bottom = MiuiDimens.PageVerticalPadding + 88.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(MiuiDimens.CardSpacing),
    ) {
        items(items = alarms, key = { it.entity.id }) { item ->
            AlarmListItemCard(
                item = item,
                onClick = { onItemClick(item) },
                onToggleEnabled = { checked -> onToggleEnabled(item, checked) },
                onLongClick = { onItemLongClick(item) },
            )
        }
    }
}

/** 删除弹窗里的闹钟名：优先标签，其次时间。 */
private fun AlarmEntity.displayName(): String =
    if (label.isNotBlank()) label else TimeFormatter.formatHourMinute(hour, minute)
