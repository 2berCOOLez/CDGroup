package com.example.cdgroup.feature.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_delete
import com.example.cdgroup.resources.ic_photo_camera
import com.example.cdgroup.resources.ic_visibility
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun PhotoActionMenu(
    title: String,
    hasPhoto: Boolean,
    canEdit: Boolean,
    onView: () -> Unit,
    onChange: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialog(
        onDismissRequest = onDismiss,
        maxWidth = 320.dp,
        cornerRadius = 24.dp,
        enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.94f)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                title,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)
                    .semantics { heading() },
                color = GlassMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (hasPhoto) {
                PhotoActionRow("Посмотреть", Res.drawable.ic_visibility) {
                    onDismiss()
                    onView()
                }
            }
            if (canEdit) {
                if (hasPhoto) PhotoActionDivider()
                PhotoActionRow(if (hasPhoto) "Изменить" else "Добавить", Res.drawable.ic_photo_camera) {
                    onDismiss()
                    onChange()
                }
                if (hasPhoto) {
                    PhotoActionDivider()
                    PhotoActionRow("Удалить", Res.drawable.ic_delete, color = Color(0xFFEF4444)) {
                        onDismiss()
                        onDelete()
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoActionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 44.dp, end = 12.dp),
        color = GlassMuted.copy(alpha = 0.12f)
    )
}

@Composable
private fun PhotoActionRow(
    label: String,
    icon: DrawableResource,
    color: Color = GlassInk,
    onClick: () -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = GlassAccent.copy(alpha = when {
            pressed -> 0.14f
            hovered || focused -> 0.08f
            else -> 0f
        }),
        animationSpec = tween(120)
    )
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp)).background(background)
            .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp), tint = color)
        Text(label, color = color, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun FullscreenPhotoViewer(photo: Photo, onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    val bitmap = remember(photo) { photo.decode() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDismiss)) {
            if (bitmap != null) Image(bitmap, "Фото на весь экран", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Text("Закрыть  ×", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(24.dp))
        }
    }
}
