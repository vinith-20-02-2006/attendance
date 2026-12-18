package com.attendtrack.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SemanticStatusColors(
    val presentBg: Color,
    val presentFg: Color,
    val presentBorder: Color,
    val absentBg: Color,
    val absentFg: Color,
    val absentBorder: Color,
    val pendingBg: Color,
    val pendingFg: Color,
    val pendingBorder: Color,
    val revisionBg: Color,
    val revisionFg: Color,
    val revisionBorder: Color,
    val infoBg: Color,
    val infoFg: Color,
    val cardBorder: Color
)

val LightStatusColors = SemanticStatusColors(
    presentBg = Color(0xFFDCF5E7),
    presentFg = Color(0xFF0B6B3A),
    presentBorder = Color(0xFF8CDAB0),
    absentBg = Color(0xFFFDE8E8),
    absentFg = Color(0xFF9E1C1C),
    absentBorder = Color(0xFFF3ACAC),
    pendingBg = Color(0xFFFEF3C7),
    pendingFg = Color(0xFF92400E),
    pendingBorder = Color(0xFFF5D06F),
    revisionBg = Color(0xFFFFEDD5),
    revisionFg = Color(0xFF9A3412),
    revisionBorder = Color(0xFFF7BC82),
    infoBg = Color(0xFFD6EEF4),
    infoFg = Color(0xFF0C5162),
    cardBorder = Color(0xFFE0E7EE)
)

val DarkStatusColors = SemanticStatusColors(
    presentBg = Color(0xFF123B26),
    presentFg = Color(0xFF72E3A4),
    presentBorder = Color(0xFF226C47),
    absentBg = Color(0xFF45181C),
    absentFg = Color(0xFFF9A0A0),
    absentBorder = Color(0xFF88323A),
    pendingBg = Color(0xFF3F2D0A),
    pendingFg = Color(0xFFFCD34D),
    pendingBorder = Color(0xFF795614),
    revisionBg = Color(0xFF45230C),
    revisionFg = Color(0xFFFDBA74),
    revisionBorder = Color(0xFF854418),
    infoBg = Color(0xFF123B46),
    infoFg = Color(0xFF7AD2E6),
    cardBorder = Color(0xFF293642)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }
