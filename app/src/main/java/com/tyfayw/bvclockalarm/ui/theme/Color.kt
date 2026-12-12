// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 全局颜色常量。
 *
 * 设计约束：使用通用色，不使用任何厂商品牌色（如 MIUI 的小米橙）。
 * 主色沿用 Material Design 默认蓝 [BrandBlue]，深色模式与分组背景在此统一管理，
 * 其余语义色由 Material3 的 ColorScheme 派生，避免在界面里散落硬编码颜色。
 */

/** 主色：Material Design 默认蓝。 */
val BrandBlue = Color(0xFF2196F3)
val BrandBlueDark = Color(0xFF64B5F6)
val BrandBlueContainer = Color(0xFFD6EAF8)
val BrandBlueContainerDark = Color(0xFF1A3A52)

/** 浅色模式：页面背景（浅灰）与卡片（纯白），形成 MIUI 经典「分组」层次。 */
val PageBackgroundLight = Color(0xFFF2F2F7)
val CardBackgroundLight = Color(0xFFFFFFFF)
val DividerLight = Color(0xFFE5E5EA)

/** 深色模式：近黑背景 + 略亮的卡片。 */
val PageBackgroundDark = Color(0xFF0D0D10)
val CardBackgroundDark = Color(0xFF1C1C22)
val DividerDark = Color(0xFF2C2C33)

/** 文字颜色。 */
val TextPrimaryLight = Color(0xFF1A1A1A)
val TextSecondaryLight = Color(0xFF8A8A8E)
val TextPrimaryDark = Color(0xFFF2F2F7)
val TextSecondaryDark = Color(0xFF98989F)

/** 危险色：删除、关闭等操作。 */
val DangerRed = Color(0xFFE53935)

/** 响铃页的全屏深色渐变（不随主题切换，始终深色以便夜间不刺眼）。 */
val RingGradientTop = Color(0xFF1B2430)
val RingGradientMiddle = Color(0xFF12161C)
val RingGradientBottom = Color(0xFF07090C)

/** 响铃页主按钮与次要按钮。 */
val RingPrimaryButton = Color(0xFF2E7CF6)
val RingSecondaryContainer = Color(0x1FFFFFFF)
