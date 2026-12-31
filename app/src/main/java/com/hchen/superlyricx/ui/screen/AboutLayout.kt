/*
 * This file is part of SuperLyricX.
 *
 * Copyright (C) 2026 HChenX
 *
 * SuperLyricX is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SuperLyricX is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with SuperLyricX. If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.hchen.superlyricx.ui.screen

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.hchen.superlyricx.BuildConfig
import com.hchen.superlyricx.R
import com.hchen.superlyricx.ui.data.LocalPagerState
import com.hchen.superlyricx.ui.data.LocalWideScreenChrome
import com.hchen.superlyricx.ui.data.UIConstants
import com.hchen.superlyricx.ui.data.contentPaddingValues
import com.hchen.superlyricx.ui.data.wideScreenHorizontalPadding
import com.hchen.superlyricx.ui.effect.BgEffectBackground
import com.hchen.superlyricx.ui.effect.cardBlendColors
import com.hchen.superlyricx.ui.effect.cardBlur
import com.hchen.superlyricx.ui.effect.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
@SuppressLint("LocalContextGetResourceValueCall")
fun AboutLayout(
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    isWideScreen: Boolean = false,
) {
    val context = LocalContext.current
    val pagerState = LocalPagerState.current
    val wideChrome = LocalWideScreenChrome.current
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()

    val scrollProgressState = remember {
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex > 0) 1f
            else {
                val spacer = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "logoSpacer" }
                if (spacer != null && spacer.size > 0) {
                    (lazyListState.firstVisibleItemScrollOffset.toFloat() / spacer.size).coerceIn(0f, 1f)
                } else 0f
            }
        }
    }

    val isInDark = isSystemInDarkTheme()
    val cardBlend = remember(isInDark) { cardBlendColors(isInDark) }
    val logoBlend = remember(isInDark) {
        if (isInDark) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }

    val backdrop = rememberBlurBackdrop()
    val barBackdrop = rememberBlurBackdrop()
    val logoEffect = if (backdrop != null) {
        Modifier.textureBlur(
            backdrop = backdrop,
            shape = RoundedCornerShape(24.dp),
            blurRadius = 100f,
            noiseCoefficient = BlurDefaults.NoiseCoefficient,
            colors = BlurDefaults.blurColors(blendColors = logoBlend),
            contentBlendMode = BlendMode.DstIn,
        )
    } else Modifier

    val collapsed by remember { derivedStateOf { scrollProgressState.value >= 0.99f } }
    val blurActive by remember(barBackdrop) { derivedStateOf { barBackdrop != null && scrollProgressState.value >= 0.99f } }
    val density = LocalDensity.current
    val viewportHeightDp by remember {
        derivedStateOf { with(density) { lazyListState.layoutInfo.viewportSize.height.toDp() } }
    }
    var logoHeightDp by remember { mutableStateOf(260.dp) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        popupHost = {},
        topBar = {
            GlassTopAppBar(
                title = stringResource(R.string.about),
                isContentScrolled = collapsed,
                expandable = false,
                progressiveBlur = blurActive,
                backdrop = barBackdrop,
                scrollBehavior = scrollBehavior,
                contentModifier = Modifier.wideScreenHorizontalPadding(wideChrome),
                titleAlpha = { ((scrollProgressState.value - 0.35f) / 0.65f).coerceIn(0f, 1f) * wideChrome.titleAlpha() },
                centerObstructionStart = wideChrome.centerObstructionStart(),
                backgroundAlpha = { if (collapsed) 1f else 0f },
                defaultWindowInsetsPadding = false,
            )
        },
    ) { pv ->
        val cardSurfaceColor = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer
        val footerHeight = (viewportHeightDp - 560.dp).coerceAtLeast(paddingValues.calculateBottomPadding() + 16.dp)
        Box(modifier = if (barBackdrop != null && blurActive) Modifier.layerBackdrop(barBackdrop) else Modifier) {
            BgEffectBackground(
                dynamicBackground = pagerState.currentPage == UIConstants.ABOUT_PAGE_INDEX,
                isOs3Effect = true,
                isFullSize = false,
                modifier = Modifier.fillMaxSize(),
                bgModifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier,
                alpha = { 1f - scrollProgressState.value },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wideScreenHorizontalPadding(wideChrome)
                        .padding(top = pv.calculateTopPadding() + if (isWideScreen) 24.dp else 72.dp)
                        .onSizeChanged { size -> with(density) { logoHeightDp = size.height.toDp() } },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        modifier = Modifier
                            .size(132.dp)
                            .graphicsLayer {
                                val iconProgress = ((scrollProgressState.value - 0.35f) / 0.15f).coerceIn(0f, 1f)
                                alpha = 1f - iconProgress
                                scaleX = 1f - iconProgress * 0.05f
                                scaleY = 1f - iconProgress * 0.05f
                            }
                            .then(logoEffect),
                        painter = painterResource(R.drawable.ic_superlyricx_logo),
                        contentDescription = null,
                        tint = if (backdrop != null) Color.White else MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 5.dp)
                            .graphicsLayer {
                                val nameProgress = ((scrollProgressState.value - 0.20f) / 0.15f).coerceIn(0f, 1f)
                                alpha = 1f - nameProgress
                                scaleX = 1f - nameProgress * 0.05f
                                scaleY = 1f - nameProgress * 0.05f
                            }
                            .then(
                                if (backdrop != null) {
                                    Modifier.textureBlur(
                                        backdrop = backdrop,
                                        shape = RoundedCornerShape(16.dp),
                                        blurRadius = 100f,
                                        noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                        colors = BlurDefaults.blurColors(blendColors = logoBlend),
                                        contentBlendMode = BlendMode.DstIn,
                                    )
                                } else Modifier
                            ),
                        text = stringResource(R.string.app_name),
                        color = MiuixTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 35.sp,
                    )
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val versionProgress = ((scrollProgressState.value - 0.05f) / 0.15f).coerceIn(0f, 1f)
                                alpha = 1f - versionProgress
                                scaleX = 1f - versionProgress * 0.05f
                                scaleY = 1f - versionProgress * 0.05f
                            },
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        text = BuildConfig.VERSION_NAME,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .graphicsLayer {
                                val versionProgress = ((scrollProgressState.value - 0.05f) / 0.15f).coerceIn(0f, 1f)
                                alpha = 1f - versionProgress
                                scaleX = 1f - versionProgress * 0.05f
                                scaleY = 1f - versionProgress * 0.05f
                            },
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f),
                        text = "${BuildConfig.VERSION_CODE} · ${BuildConfig.BUILD_HASH} · ${BuildConfig.BUILD_TYPE.replaceFirstChar { it.uppercase() }}",
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                    contentPadding = wideChrome.contentPaddingValues(),
                    overscrollEffect = null,
                ) {
                    item(key = "logoSpacer") {
                        Spacer(Modifier.fillMaxWidth().height(logoHeightDp + if (isWideScreen) 80.dp else 180.dp))
                    }
                    item(key = "about_intro") {
                        Column(modifier = Modifier.padding(top = pv.calculateTopPadding())) {
                            SmallTitle(
                                text = stringResource(R.string.about_intro),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Card(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp)
                                    .cardBlur(backdrop = backdrop, cardBlend = cardBlend),
                                colors = CardDefaults.defaultColors(cardSurfaceColor, Color.Transparent),
                            ) {
                                BasicComponent(
                                    title = stringResource(R.string.app_details),
                                    summary = stringResource(R.string.about_intro_summary),
                                )
                            }
                        }
                    }
                    item(key = "about_developer") {
                        Column {
                            SmallTitle(
                                text = stringResource(R.string.developer),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Card(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp)
                                    .cardBlur(backdrop = backdrop, cardBlend = cardBlend),
                                colors = CardDefaults.defaultColors(cardSurfaceColor, Color.Transparent),
                            ) {
                                ArrowPreference(
                                    title = "焕晨",
                                    summary = "GitHub | Developer",
                                    startAction = {
                                        Box(Modifier.padding(end = 8.dp)) {
                                            Icon(
                                                painter = painterResource(R.drawable.hchen),
                                                contentDescription = "HuanChen",
                                                tint = Color.Unspecified,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                        }
                                    },
                                    onClick = { openUrl(context, "https://github.com/HChenX") },
                                )
                                ArrowPreference(
                                    title = "晨暮",
                                    summary = "Love | Forever",
                                    startAction = {
                                        Box(Modifier.padding(end = 8.dp)) {
                                            Icon(
                                                painter = painterResource(R.drawable.chenmu),
                                                contentDescription = "ChenMu",
                                                tint = Color.Unspecified,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                        }
                                    },
                                    onClick = { Toast.makeText(context, "❤\uFE0F", Toast.LENGTH_SHORT).show() },
                                )
                            }
                        }
                    }
                    item(key = "about_discussion") {
                        Column {
                            SmallTitle(
                                text = stringResource(R.string.discussion),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Card(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp)
                                    .cardBlur(backdrop = backdrop, cardBlend = cardBlend),
                                colors = CardDefaults.defaultColors(cardSurfaceColor, Color.Transparent),
                            ) {
                                ArrowPreference(
                                    title = stringResource(R.string.telegram_group),
                                    onClick = { openUrl(context, "https://t.me/HChenX_Chat") },
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.telegram_channel),
                                    onClick = { openUrl(context, "https://t.me/HChen_Module") },
                                )
                            }
                        }
                    }
                    item(key = "about_others") {
                        Column {
                            SmallTitle(
                                text = stringResource(R.string.others),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Card(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp)
                                    .cardBlur(backdrop = backdrop, cardBlend = cardBlend),
                                colors = CardDefaults.defaultColors(cardSurfaceColor, Color.Transparent),
                            ) {
                                ArrowPreference(
                                    title = stringResource(R.string.project_url),
                                    onClick = { openUrl(context, "https://github.com/HChenX/SuperLyricX") },
                                )
                            }
                        }
                    }
                    item(key = "about_footer") {
                        Spacer(Modifier.fillMaxWidth().height(footerHeight))
                    }
                }
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Log.w("AboutLayout", "Failed to open url $url", e)
        Toast.makeText(context, R.string.no_activity, Toast.LENGTH_SHORT).show()
    }
}
