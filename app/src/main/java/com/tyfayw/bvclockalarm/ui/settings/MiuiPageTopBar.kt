// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 二级页面的 MIUI 风格顶栏：左侧返回箭头 + 左对齐大标题。
 *
 * 与列表页的 [com.tyfayw.bvclockalarm.ui.list.AlarmListTopBar] 保持同一视觉节奏：
 * 标题左右缩进与分组卡片对齐，高度固定 [MiuiDimens.TopBarHeight]。
 *
 * 本组件**不处理系统栏内边距**，由所在页面的根 Column 统一施加
 * `windowInsetsPadding(WindowInsets.safeDrawing)`，避免与滚动内容重复计算。
 *
 * @param title 页面标题文案（调用方自行取字符串资源）
 * @param onBack 返回箭头点击回调
 */
@Composable
fun MiuiPageTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiuiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(MiuiDimens.TopBarHeight)
            .padding(horizontal = MiuiDimens.PageHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(MiuiDimens.TopBarHeight),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = colors.textPrimary,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
