package com.example.cdgroup.feature.group

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_delete
import com.example.cdgroup.resources.ic_exit
import com.example.cdgroup.resources.ic_warning
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val DangerBackground = Color(0xFFFEE2E2)
private val DangerInk = Color(0xFFB3261E)
private val ConfirmBackground = Color(0xFFEF4444)
private val CancelBackground = Color(0xFFF0F2F5)

internal enum class GroupAction(
    val label: String,
    val title: String,
    val confirmLabel: String,
    val busyLabel: String,
    val icon: DrawableResource
) {
    Delete("Удалить группу", "Точно удалить группу?", "Да, удалить", "Удаляем…", Res.drawable.ic_delete),
    Leave("Выйти из группы", "Точно выйти из группы?", "Да, выйти", "Выходим…", Res.drawable.ic_exit);

    val confirmationIcon: DrawableResource
        get() = if (this == Delete) icon else Res.drawable.ic_warning

    fun consequences(groupName: String) = when (this) {
        Delete -> "Группа «$groupName», её приглашения, плюшки и стрики будут удалены. Отменить это действие нельзя."
        Leave -> "Твои плюшки и стрики в группе «$groupName» будут удалены."
    }
}

@Composable
internal fun GroupActionDialog(
    groupName: String,
    avatar: ImageBitmap?,
    badge: GroupBadgeColor,
    action: GroupAction,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    var confirming by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(3) }
    LaunchedEffect(confirming) {
        if (confirming) {
            while (secondsLeft > 0) {
                delay(1000)
                secondsLeft--
            }
        }
    }

    GlassDialog(onDismissRequest = onDismiss, dismissEnabled = !busy) {
        AnimatedContent(
            targetState = confirming,
            // Keep the panel bounded to the available height and stable across both steps.
            modifier = Modifier.fillMaxWidth().height(320.dp),
            transitionSpec = {
                (fadeIn(tween(150)) togetherWith fadeOut(tween(120))).using(null)
            },
            label = "Group action confirmation"
        ) { finalStep ->
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (finalStep) {
                    Box(
                        Modifier.size(52.dp).background(DangerBackground, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(action.confirmationIcon), contentDescription = null, tint = DangerInk)
                    }
                } else {
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(badge.deep),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatar != null) {
                            Image(avatar, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Text(
                                groupName.firstOrNull()?.uppercase() ?: "Г",
                                color = badge.ink,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    if (finalStep) action.title else groupName,
                    color = GlassInk,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                if (finalStep) {
                    Text(action.consequences(groupName), color = GlassMuted, textAlign = TextAlign.Center)
                    error?.let { Text(it, color = DangerInk, textAlign = TextAlign.Center) }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GroupActionButton(
                            "Отмена", CancelBackground, GlassMuted, onDismiss,
                            modifier = Modifier.weight(1f), enabled = !busy
                        )
                        GroupActionButton(
                            label = when {
                                busy -> action.busyLabel
                                secondsLeft > 0 -> "${action.confirmLabel} ($secondsLeft)"
                                else -> action.confirmLabel
                            },
                            background = ConfirmBackground,
                            ink = Color.White,
                            onClick = onConfirm,
                            modifier = Modifier.weight(1f),
                            enabled = secondsLeft == 0 && !busy,
                            bold = true
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GroupActionButton(
                            action.label, DangerBackground, DangerInk, { confirming = true },
                            modifier = Modifier.fillMaxWidth(), enabled = !confirming && !busy, icon = action.icon
                        )
                        GroupActionButton(
                            "Отмена", CancelBackground, GlassMuted, onDismiss,
                            modifier = Modifier.fillMaxWidth(), enabled = !confirming && !busy
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupActionButton(
    label: String,
    background: Color,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: DrawableResource? = null,
    bold: Boolean = false
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = background,
            contentColor = ink,
            disabledContainerColor = if (bold) DangerBackground else background,
            disabledContentColor = GlassMuted
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}
