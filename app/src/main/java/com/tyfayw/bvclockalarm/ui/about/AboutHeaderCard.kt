// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.BuildConfig
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.components.MiuiCard
import com.tyfayw.bvclockalarm.ui.theme.BrandBlue
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 关于页顶部卡片：应用图标 + 名称 + 版本号 + 一句话简介。
 *
 * 图标用工程内自绘的矢量前景图 [R.drawable.ic_launcher_foreground]，
 * 叠在品牌蓝圆角底上——**不使用任何厂商素材、图标或商标**，
 * 也不依赖 adaptive-icon（部分机型上按位图路径解析会拿到空图）。
 *
 * @param modifier 外部布局修饰符
 */
@Composable
internal fun AboutHeaderCard(modifier: Modifier = Modifier) {
    val colors = LocalMiuiColors.current
    MiuiCard(
        modifier = modifier,
        contentPadding = PaddingValues(
            horizontal = MiuiDimens.CardPadding,
            vertical = 24.dp,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconBadge()
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 圆角方形图标底：品牌蓝铺底 + 自绘矢量前景。
 *
 * 前景矢量是 108×108 的视口，图形本身只占中间约 44 单位，
 * 因此放大 [AppIconGlyphScale] 倍后由父级 [Box] 的 clip 裁掉多余留白，
 * 视觉上让表盘充满圆角方块。
 */
@Composable
private fun AppIconBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(AppIconSize)
            .clip(RoundedCornerShape(AppIconCorner))
            .background(BrandBlue),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .scale(AppIconGlyphScale),
        )
    }
}

/** 图标外框边长。 */
private val AppIconSize = 72.dp

/** 图标外框圆角，跟随 MIUI 的大圆角语言。 */
private val AppIconCorner = 18.dp

/** 前景矢量的放大倍数：抵消矢量自带的 108 视口留白。 */
private const val AppIconGlyphScale = 1.55f
