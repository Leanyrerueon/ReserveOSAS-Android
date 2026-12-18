@file:OptIn(ExperimentalTextApi::class)

package com.ucc.reserveosas.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.R

/**
 * Inter, the website's font (views/layouts/_fonts.php), from one variable font file:
 * app/src/main/res/font/inter_variable.ttf (Google Fonts "Inter", SIL Open Font License).
 */
private fun inter(weight: FontWeight) = Font(
    R.font.inter_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Inter = FontFamily(
    inter(FontWeight.Light),
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
    inter(FontWeight.ExtraBold),
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
)

// Sizes from the website's phone layout (mobile.css, components.css, page-header.css).
val Typography = Typography(
    displayLarge = style(40, 48, FontWeight.Bold),
    displayMedium = style(34, 42, FontWeight.Bold),
    displaySmall = style(28, 36, FontWeight.Bold),          // .stat-value
    headlineLarge = style(26, 32, FontWeight.Bold),
    headlineMedium = style(24, 30, FontWeight.Bold),
    headlineSmall = style(22, 28, FontWeight.Bold),         // page heading (.dash-header-left h2)
    titleLarge = style(20, 26, FontWeight.Bold),
    titleMedium = style(16, 22, FontWeight.SemiBold),       // .section-title, card titles
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),           // form fields (16px on phones)
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),           // nothing under 12px on phones
    labelLarge = style(14, 20, FontWeight.SemiBold),        // buttons
    labelMedium = style(12, 16, FontWeight.SemiBold),       // small labels
    labelSmall = style(11, 16, FontWeight.SemiBold, 0.2),   // badges, tab labels
)
