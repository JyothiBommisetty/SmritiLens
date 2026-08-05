package com.smritilens.re_lens.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

fun Typography.clockDisplay(): TextStyle = displayLarge.copy(
    fontWeight = FontWeight.Light,
    fontSize = 64.sp,
    lineHeight = 64.sp,
    letterSpacing = 0.sp
)

fun Typography.clockLabel(): TextStyle = labelLarge.copy(
    fontWeight = FontWeight.Medium,
    letterSpacing = 2.sp
)

fun Typography.sectionHeaderTitle(): TextStyle = titleLarge.copy(
    fontWeight = FontWeight.SemiBold
)

fun Typography.greetingText(): TextStyle = headlineMedium.copy(
    fontWeight = FontWeight.SemiBold
)

fun Typography.cardTitle(): TextStyle = titleMedium.copy(
    fontWeight = FontWeight.SemiBold
)

fun Typography.cardBody(): TextStyle = bodyMedium.copy(
    lineHeight = 22.sp
)

fun Typography.statusLabel(): TextStyle = labelMedium.copy(
    fontWeight = FontWeight.SemiBold
)
