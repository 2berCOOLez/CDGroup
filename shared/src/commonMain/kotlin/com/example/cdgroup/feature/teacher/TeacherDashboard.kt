package com.example.cdgroup.feature.teacher

import com.example.cdgroup.ui.haptics.*

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.DashboardHeader
import com.example.cdgroup.feature.group.Group
import com.example.cdgroup.feature.group.resolveBadgeColor
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.GroupCardActions
import com.example.cdgroup.ui.components.glassCard


@Composable
internal fun TeacherDashboard(
    teacherName: String,
    avatar: Photo?,
    state: GroupsUiState,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onRetry: () -> Unit,
    onGroupClick: (Group) -> Unit,
    onGroupActions: (Group, ImageBitmap?) -> Unit,
    onAddGroup: () -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding()
        ) {
            Column(Modifier.fillMaxSize()) {
                DashboardHeader(teacherName, "П", avatar, onSettingsClick, onProfileClick)

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "heading", contentType = "heading") {
                        Column(Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                            Text("Мои группы", color = GlassInk, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                            if (state.groups.isNotEmpty()) {
                                Text(
                                    "Всего групп: ${state.groups.size}", color = GlassMuted, fontSize = 15.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                    if (state.loading) {
                        item(key = "loading", contentType = "loading") {
                            Row(
                                Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = GlassAccent, strokeWidth = 2.dp)
                                Text("Загружаем группы…", color = GlassMuted)
                            }
                        }
                    }
                    if (state.error != null) {
                        item(key = "error", contentType = "error") {
                            Box(Modifier.fillMaxWidth().dashboardGlass()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Не удалось загрузить группы", color = GlassInk, fontWeight = FontWeight.SemiBold)
                                    TextButton(onClick = onRetry) { Text("Повторить", color = GlassAccent) }
                                }
                            }
                        }
                    }
                    if (state.groups.isEmpty() && !state.loading && state.error == null) {
                        item(key = "empty", contentType = "empty") {
                            Box(Modifier.fillMaxWidth().dashboardGlass()) {
                                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text("У вас пока нет групп", color = GlassInk, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Создайте группу, чтобы приглашать учеников и задавать домашние задания.",
                                        color = GlassMuted, fontSize = 15.sp, lineHeight = 21.sp
                                    )
                                }
                            }
                        }
                    }
                    items(state.groups, key = { "group:${it.id}" }, contentType = { "group" }) { group ->
                        TeacherGroupCard(
                            group,
                            onClick = { onGroupClick(group) },
                            onLongClick = if (state.loading) null else ({ onGroupActions(group, it) })
                        )
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = onAddGroup,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 18.dp)
                    .semantics { contentDescription = "Создать группу" },
                shape = RoundedCornerShape(18.dp),
                containerColor = GlassAccent,
                contentColor = Color.White,
                icon = { Text("+", Modifier.clearAndSetSemantics {}, fontSize = 23.sp, lineHeight = 24.sp) },
                text = { Text("Создать группу", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            )
        }
    }
}

private fun Modifier.dashboardGlass() = glassCard(cornerRadius = 24.dp, opacity = 0.62f)

@Composable
private fun TeacherGroupCard(
    group: Group,
    onClick: () -> Unit,
    onLongClick: ((ImageBitmap?) -> Unit)?
) {
    val badge = remember(group.id, group.badgeColor) {
        group.resolveBadgeColor()
    }
    val badgeGradient = remember(badge) { Brush.linearGradient(listOf(badge.light, badge.deep)) }
    val photo = remember(group.avatar) { group.avatar?.decode() }
    Box(Modifier.fillMaxWidth().dashboardGlass()) {
        val haptics = LocalAppHaptics.current
        Row(
            Modifier.fillMaxWidth().combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { openActions -> { haptics.play(HapticCue.LongPress); openActions(photo) } },
                hapticFeedbackEnabled = false,
                onLongClickLabel = "Действия с группой"
            ).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(badgeGradient),
                contentAlignment = Alignment.Center
            ) {
                if (photo != null) {
                    Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Text(group.name.firstOrNull()?.uppercase() ?: "Г", color = badge.ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(group.name, color = GlassInk, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Text("Участники: ${group.participantCount}", color = GlassMuted, fontSize = 13.sp)
            }
            GroupCardActions(
                groupName = group.name,
                onClick = { onLongClick?.invoke(photo) },
                enabled = onLongClick != null
            )
        }
    }
}
