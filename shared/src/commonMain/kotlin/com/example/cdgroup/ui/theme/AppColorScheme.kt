package com.example.cdgroup.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColorScheme(
    val isDark: Boolean,
    val backgroundBase: Color,
    val cardSurface: Color,
    val dialogSurface: Color,
    val cardBorder: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accentBlue: Color,
    val subtleFill: Color,
    val teacherFill: Color,
    val teacherText: Color,
    val studentFill: Color,
    val studentText: Color,
    val successFill: Color,
    val successText: Color,
    val positiveDeltaText: Color,
    val negativeDeltaText: Color
)

val LightAppColors = AppColorScheme(
    false, Color(0xFFFAFBFD), Color.White.copy(alpha = 0.72f),
    Color.White.copy(alpha = 0.96f), Color.White, Color(0xFF0F172A),
    Color(0xFF475569), Color(0xFF2563EB), Color(0xFFF1F5F9),
    Color(0xFFE9EEFF), Color(0xFF1849ED), Color(0xFFE4FBF3), Color(0xFF176453),
    Color(0xFFDCFCE7), Color(0xFF166534),
    positiveDeltaText = Color(0xFF16A34A), negativeDeltaText = Color(0xFFDC2626)
)
val DarkAppColors = AppColorScheme(
    true, Color(0xFF0B0F19), Color(0xFF1E293B).copy(alpha = 0.72f),
    Color(0xFF172033).copy(alpha = 0.96f), Color.White.copy(alpha = 0.12f),
    Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFF3B82F6), Color.White.copy(alpha = 0.08f),
    Color(0xFF3B82F6).copy(alpha = 0.16f), Color(0xFF93C5FD),
    Color(0xFF34D399).copy(alpha = 0.14f), Color(0xFF6EE7B7),
    Color(0xFF34D399).copy(alpha = 0.16f), Color(0xFF6EE7B7),
    positiveDeltaText = Color(0xFF4ADE80), negativeDeltaText = Color(0xFFF87171)
)
val LocalAppColors = staticCompositionLocalOf { LightAppColors }
