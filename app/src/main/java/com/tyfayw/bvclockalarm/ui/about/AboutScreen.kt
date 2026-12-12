// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tyfayw.bvclockalarm.R
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionGroup
import com.tyfayw.bvclockalarm.ui.components.MiuiSectionTitle
import com.tyfayw.bvclockalarm.ui.settings.MiuiPageTopBar
import com.tyfayw.bvclockalarm.ui.theme.LocalMiuiColors
import com.tyfayw.bvclockalarm.ui.theme.MiuiDimens

/**
 * 关于页。
 *
 * 自上而下：应用头部卡片 → 功能简介 → **AI 生成声明（合规要求，必须醒目）**
 * → 开源信息 → 已知问题与风险 → 页脚 AI 声明与 UI 风格说明。
 *
 * 视觉沿用 MIUI 12/13 的分组卡片节奏：大圆角、充足留白、分组小标题。
 * 全页**不使用任何小米素材、图标或商标**，只在文案里注明「UI 风格参考 MIUI」。
 *
 * @param onBack 返回箭头回调
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val colors = LocalMiuiColors.current
    val context = LocalContext.current
    // stringResource 必须在 Composable 作用域取值，不能带进点击 lambda。
    val openLinkFailed = stringResource(R.string.about_open_link_failed)
    val onOpenRepository: () -> Unit = {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AboutRepositoryUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // 设备上没有可处理该链接的应用时给出可读提示，而不是静默失败。
            Log.w(LogTag, "no activity to open $AboutRepositoryUrl", e)
            Toast.makeText(context, openLinkFailed, Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        MiuiPageTopBar(title = stringResource(R.string.about_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MiuiDimens.PageHorizontalPadding),
        ) {
            Spacer(modifier = Modifier.height(MiuiDimens.PageVerticalPadding))

            AboutHeaderCard()

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            MiuiSectionGroup(title = stringResource(R.string.about_section_features)) {
                AboutFeatureRow(text = stringResource(R.string.about_feature_bv))
                AboutFeatureRow(text = stringResource(R.string.about_feature_repeat))
                AboutFeatureRow(text = stringResource(R.string.about_feature_snooze))
                AboutFeatureRow(
                    text = stringResource(R.string.about_feature_fallback),
                    showDivider = false,
                )
            }

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            MiuiSectionTitle(text = stringResource(R.string.about_section_ai))
            AiDisclosureCard()

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            MiuiSectionGroup(title = stringResource(R.string.about_section_open_source)) {
                AboutLinkRow(
                    title = stringResource(R.string.about_open_source_address),
                    subtitle = AboutRepositoryUrl,
                    onClick = onOpenRepository,
                )
                AboutValueRow(
                    title = stringResource(R.string.about_open_source_license),
                    value = stringResource(R.string.about_license_name),
                    subtitle = stringResource(R.string.about_license_desc),
                    showDivider = false,
                )
            }

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            AboutRiskSection()

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))

            AboutFooter()

            Spacer(modifier = Modifier.height(MiuiDimens.SectionSpacing))
        }
    }
}

/**
 * AI 生成声明卡片——本页**最高优先级**的合规信息。
 *
 * 用 errorContainer 底色 + error 描边 + 加粗大标题，确保用户不会错过；
 * 刻意不复用 [com.tyfayw.bvclockalarm.ui.components.MiuiCard]，
 * 因为后者的底色写死为普通卡片色，会削弱警示强度。
 */
@Composable
private fun AiDisclosureCard(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MiuiDimens.CardCorner))
            .background(scheme.errorContainer)
            .border(
                border = BorderStroke(AiCardBorderWidth, scheme.error),
                shape = RoundedCornerShape(MiuiDimens.CardCorner),
            )
            .padding(MiuiDimens.CardPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(AiIconSize),
                tint = scheme.error,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.about_ai_statement),
                // 在 headlineSmall 基础上再放大一档并加粗：合规信息必须一眼可见。
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = AiTitleFontSize,
                    lineHeight = AiTitleLineHeight,
                ),
                fontWeight = FontWeight.Bold,
                color = scheme.onErrorContainer,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.about_ai_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onErrorContainer,
        )
    }
}

/** Logcat 标签。 */
private const val LogTag = "AboutScreen"

/** AI 声明卡的描边宽度，需明显粗于普通分隔线。 */
private val AiCardBorderWidth = 1.5.dp

/** AI 声明卡警示图标尺寸。 */
private val AiIconSize = 24.dp

/** AI 声明标题字号：比 headlineSmall（20sp）再大一档，强化合规提示。 */
private val AiTitleFontSize = 22.sp

/** 与放大后的字号匹配的行高，避免多行时挤在一起。 */
private val AiTitleLineHeight = 30.sp
