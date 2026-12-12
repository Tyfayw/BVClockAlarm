// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * 应用主题入口。
 *
 * - 深色模式跟随系统；
 * - Android 12（API 31）及以上支持 Material You 动态取色（跟随壁纸），
 *   低版本回落到通用蓝主色；
 * - 额外提供 [LocalMiuiColors]，用于 Material3 未覆盖的语义色（页面底色、卡片底色）。
 */
@Composable
fun BvClockAlarmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = BrandBlueDark,
            onPrimary = Color.White,
            primaryContainer = BrandBlueContainerDark,
            onPrimaryContainer = TextPrimaryDark,
            background = PageBackgroundDark,
            onBackground = TextPrimaryDark,
            surface = CardBackgroundDark,
            onSurface = TextPrimaryDark,
            surfaceVariant = CardBackgroundDark,
            onSurfaceVariant = TextSecondaryDark,
            error = DangerRed,
        )
        else -> lightColorScheme(
            primary = BrandBlue,
            onPrimary = Color.White,
            primaryContainer = BrandBlueContainer,
            onPrimaryContainer = BrandBlue,
            background = PageBackgroundLight,
            onBackground = TextPrimaryLight,
            surface = CardBackgroundLight,
            onSurface = TextPrimaryLight,
            surfaceVariant = CardBackgroundLight,
            onSurfaceVariant = TextSecondaryLight,
            error = DangerRed,
        )
    }

    val miuiColors = if (darkTheme) MiuiColors(
        pageBackground = PageBackgroundDark,
        cardBackground = CardBackgroundDark,
        divider = DividerDark,
        textPrimary = TextPrimaryDark,
        textSecondary = TextSecondaryDark,
    ) else MiuiColors(
        pageBackground = PageBackgroundLight,
        cardBackground = CardBackgroundLight,
        divider = DividerLight,
        textPrimary = TextPrimaryLight,
        textSecondary = TextSecondaryLight,
    )

    CompositionLocalProvider(LocalMiuiColors provides miuiColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MiuiTypography,
            content = content,
        )
    }
}

/**
 * Material3 未覆盖的语义色，统一通过 [LocalMiuiColors] 取用。
 *
 * @property pageBackground 页面底色（浅灰分组背景）
 * @property cardBackground 卡片底色（白/深灰）
 * @property divider 分隔线
 */
data class MiuiColors(
    val pageBackground: Color,
    val cardBackground: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
)

val LocalMiuiColors = staticCompositionLocalOf {
    MiuiColors(
        pageBackground = PageBackgroundLight,
        cardBackground = CardBackgroundLight,
        divider = DividerLight,
        textPrimary = TextPrimaryLight,
        textSecondary = TextSecondaryLight,
    )
}
