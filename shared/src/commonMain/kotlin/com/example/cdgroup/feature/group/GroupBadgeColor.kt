package com.example.cdgroup.feature.group

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

internal enum class GroupBadgeColor(
    val key: String, val label: String, val light: Color, val deep: Color, val ink: Color
) {
    Mint("mint", "Мятный", Color(0xFFE4FBF3), Color(0xFFB8E7D8), Color(0xFF176453)),
    Blue("blue", "Голубой", Color(0xFFECF5FF), Color(0xFFBFD8FB), Color(0xFF284A91)),
    Lavender("lavender", "Лавандовый", Color(0xFFF4EDFF), Color(0xFFD8C7FA), Color(0xFF59358E)),
    Peach("peach", "Персиковый", Color(0xFFFFF4E9), Color(0xFFF7CEAF), Color(0xFF864325)),
    Pink("pink", "Розовый", Color(0xFFFFF2F3), Color(0xFFF6CFDB), Color(0xFF8B3B5D));

    val coverBrush = Brush.linearGradient(listOf(light, deep, ink.copy(alpha = 0.62f)))
}

internal fun resolveGroupBadgeColor(key: String?, groupId: String): GroupBadgeColor =
    GroupBadgeColor.entries.firstOrNull { it.key == key }
        ?: GroupBadgeColor.entries[(groupId.hashCode() and Int.MAX_VALUE) % GroupBadgeColor.entries.size]

internal fun Group.resolveBadgeColor(): GroupBadgeColor = resolveGroupBadgeColor(badgeColor, id)
