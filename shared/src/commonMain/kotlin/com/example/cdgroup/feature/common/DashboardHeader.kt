package com.example.cdgroup.feature.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_settings
import org.jetbrains.compose.resources.painterResource
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassBorder
import com.example.cdgroup.ui.components.GlassInk

@Composable
internal fun DashboardHeader(
    name: String,
    fallbackInitial: String,
    avatar: Photo?,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "CDG", modifier = Modifier.weight(1f), color = GlassInk,
            fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
        )
        val dark = LocalAppColors.current.isDark
        val controlBorder = if (dark) BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)) else GlassBorder
        val controlColors = IconButtonDefaults.iconButtonColors(
            containerColor = Color.White.copy(alpha = if (dark) 0.10f else 0.58f), contentColor = GlassInk
        )
        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.size(48.dp).border(controlBorder, CircleShape),
            colors = controlColors
        ) {
            Icon(painterResource(Res.drawable.ic_settings), "Открыть настройки", Modifier.size(24.dp))
        }
        IconButton(
            onClick = onProfileClick,
            modifier = Modifier.size(48.dp).border(controlBorder, CircleShape),
            colors = controlColors
        ) {
            val photo = remember(avatar) { avatar?.decode() }
            if (photo != null) {
                Image(photo, "Открыть профиль", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
            } else {
                Text(
                    name.firstOrNull()?.uppercase() ?: fallbackInitial,
                    color = GlassAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { contentDescription = "Открыть профиль" }
                )
            }
        }
    }
}
