// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.theme

import androidx.compose.ui.unit.dp

/**
 * 全局尺寸与圆角常量。
 *
 * 所有界面统一从这里取尺寸，禁止在 Composable 里硬编码 dp 数值，
 * 以保证「大圆角、留白充足」的视觉语言在整个 App 内一致。
 */
object MiuiDimens {

    /** 卡片圆角：MIUI 12/13 的大圆角卡片。 */
    val CardCorner = 20.dp

    /** 更小的圆角容器（如标签、深色小卡片）。 */
    val SmallCardCorner = 14.dp

    /** 按钮圆角：胶囊感的大圆角。 */
    val ButtonCorner = 26.dp

    /** 页面左右边距。 */
    val PageHorizontalPadding = 16.dp

    /** 页面上下留白。 */
    val PageVerticalPadding = 12.dp

    /** 卡片内部外边距。 */
    val CardPadding = 18.dp

    /** 卡片之间的间距。 */
    val CardSpacing = 12.dp

    /** 分组小标题与卡片之间的间距。 */
    val SectionTitleSpacing = 8.dp

    /** 分组之间的间距。 */
    val SectionSpacing = 22.dp

    /** 设置项行高。 */
    val SettingRowHeight = 56.dp

    /** 主按钮高度。 */
    val ButtonHeight = 52.dp

    /** 响铃页底部按钮高度（更大，便于迷糊状态下点击）。 */
    val RingButtonHeight = 64.dp

    /** 顶部栏高度。 */
    val TopBarHeight = 56.dp

    /** 列表卡片的时间字号（超大号）。 */
    val AlarmTimeFontSize = 56.dp

    /** 滚轮选择器单项高度。 */
    val WheelItemHeight = 44.dp

    /** 滚轮选择器可见行数（奇数，保证中间一行居中）。 */
    const val WheelVisibleItemCount = 5

    /** 按压反馈缩放比例。 */
    const val PRESS_SCALE = 0.98f

    /** 开关轨道的宽度与高度。 */
    val SwitchWidth = 52.dp
    val SwitchHeight = 32.dp
    val SwitchThumbSize = 28.dp

    /** 门禁页与主界面切换的淡入淡出时长（毫秒）。 */
    const val GATE_FADE_MILLIS = 220

    /** 列表项删除/插入的动画时长（毫秒）。 */
    const val LIST_ITEM_ANIM_MILLIS = 240
}
