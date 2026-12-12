// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens
import kotlin.math.abs
import kotlin.math.max

/**
 * MIUI 风格的时间滚轮。
 *
 * 实现要点（自定义 Compose，不依赖任何滚轮库）：
 * - 使用 [LazyColumn] + [rememberSnapFlingBehavior] 实现「甩动后对齐到整项」；
 * - 中间行高亮、上下行按距离做缩放（0.72~1.0）与透明度（0.28~1.0）渐变，
 *   形成真实的圆柱转动观感；
 * - 上下边缘用渐隐遮罩（BlendMode.DstIn）让滑轮「消失在雾里」，避免生硬裁切；
 * - 用户停止滚动后，把当前正中项通过 [onValueChange] 回调出去，状态仍由外部持有。
 *
 * @param values 取值范围（如 0..59）
 * @param selectedValue 当前值
 * @param onValueChange 值变化回调
 * @param labelFormatter 数字转显示文案（如补零）
 * @param enabled 是否可滚动
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiuiWheelPicker(
    values: List<Int>,
    selectedValue: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelFormatter: (Int) -> String = { it.toString().padStart(2, '0') },
    enabled: Boolean = true,
) {
    if (values.isEmpty()) return

    val colors = LocalMiuiColors.current
    val visibleCount = MiuiDimens.WheelVisibleItemCount
    val itemHeight = MiuiDimens.WheelItemHeight
    val selectedIndex = remember(values, selectedValue) {
        values.indexOf(selectedValue).coerceAtLeast(0)
    }

    // 首尾各留 (visibleCount - 1) / 2 个空位，使首尾项也能滚动到正中。
    val sideSpacerCount = (visibleCount - 1) / 2

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = selectedIndex,
    )
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    // 当前居中项：首项偏移量 round 后即为最接近正中的索引。
    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return@derivedStateOf selectedIndex
            // 以容器中心为基准，找出中心线所在的 item
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            val centerItem = layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs(item.offset + item.size / 2 - viewportCenter)
            }
            (centerItem?.index ?: first.index) - sideSpacerCount
        }
    }

    // 外部传入值变化（如切换 12/24 小时制）时，滚动到对应位置。
    LaunchedEffect(selectedIndex) {
        if (centerIndex != selectedIndex) {
            listState.scrollToItem(selectedIndex)
        }
    }

    // 滚动停下后回传值；只在真正变化时回调，避免频繁触发重组。
    // 这里的 effect 不能在 selectedValue 变化时重建（会打断滚动中的手势），
    // 所以用 rememberUpdatedState 让 collect 每次都读到最新的值，
    // 否则它会一直拿 effect 启动那一刻的旧 selectedValue 做比较。
    val latestSelectedValue by rememberUpdatedState(selectedValue)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(listState, values) {
        snapshotFlow { centerIndex }
            .collect { index ->
                val value = values.getOrNull(index) ?: return@collect
                if (value != latestSelectedValue) latestOnValueChange(value)
            }
    }

    Box(
        modifier = modifier
            .height(itemHeight * visibleCount)
            .fillMaxWidth()
            .fadeEdges(),
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            userScrollEnabled = enabled,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(sideSpacerCount) {
                WheelSpacer(itemHeight = itemHeight)
            }
            items(values.size) { index ->
                val distance = abs(index - centerIndex)
                val isCenter = distance == 0
                WheelItem(
                    text = labelFormatter(values[index]),
                    itemHeight = itemHeight,
                    distance = distance,
                    maxDistance = sideSpacerCount,
                    isCenter = isCenter,
                    centerColor = MaterialTheme.colorScheme.onSurface,
                    sideColor = colors.textSecondary,
                )
            }
            items(sideSpacerCount) {
                WheelSpacer(itemHeight = itemHeight)
            }
        }
    }
}

@Composable
private fun WheelSpacer(itemHeight: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.height(itemHeight))
}

/**
 * 单个滚轮项。
 *
 * 缩放与透明度按「距离中心的行数」线性衰减，中心行加粗并放大，
 * 让视觉焦点稳定落在中间那一行。
 */
@Composable
private fun WheelItem(
    text: String,
    itemHeight: androidx.compose.ui.unit.Dp,
    distance: Int,
    maxDistance: Int,
    isCenter: Boolean,
    centerColor: Color,
    sideColor: Color,
) {
    val clampedDistance = distance.coerceAtMost(maxDistance)
    val fraction = 1f - clampedDistance.toFloat() / max(maxDistance, 1)
    val scale = 0.72f + 0.28f * fraction
    val alpha = 0.28f + 0.72f * fraction

    Box(
        modifier = Modifier
            .height(itemHeight)
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.displayMedium,
            fontWeight = if (isCenter) FontWeight.Normal else FontWeight.Light,
            color = if (isCenter) centerColor else sideColor,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 上下边缘渐隐：用竖向渐变作为遮罩，把滚轮两端「溶进」背景。
 */
private fun Modifier.fadeEdges(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.18f to Color.Black,
                0.82f to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
