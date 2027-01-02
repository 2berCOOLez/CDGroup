package com.example.cdgroup.feature.student

import com.example.cdgroup.platform.restoreOpenGroup
import com.example.cdgroup.platform.saveOpenGroup

import com.example.cdgroup.ui.haptics.*

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cdgroup.feature.common.DashboardHeader
import com.example.cdgroup.feature.group.Group
import com.example.cdgroup.feature.group.GroupAction
import com.example.cdgroup.feature.group.GroupActionDialog
import com.example.cdgroup.feature.group.GroupDetailScreen
import com.example.cdgroup.feature.group.GroupDetailViewModel
import com.example.cdgroup.feature.group.resolveBadgeColor
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_book
import com.example.cdgroup.resources.ic_keyboard_arrow_right
import com.example.cdgroup.ui.theme.LocalAppColors
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.GlassRefreshButton
import com.example.cdgroup.ui.components.GroupCardActions
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.navigation.ScreenHost
import org.jetbrains.compose.resources.painterResource

private sealed interface StudentScreen {
    data object Dashboard : StudentScreen
    data object Homework : StudentScreen
    data class HomeworkArchive(val groupId: String) : StudentScreen
    data class HomeworkSubmission(val opened: StudentHomeworkSubmissionTarget, val origin: StudentScreen) : StudentScreen
    data class Group(val id: String) : StudentScreen
}

@Composable
fun StudentHomeScreen(
    accountEmail: String,
    studentName: String,
    avatar: Photo?,
    viewModel: StudentGroupsViewModel,
    groupDetailViewModel: GroupDetailViewModel,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onParticipantClick: (String, String) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var groupActions by remember { mutableStateOf<Pair<String, ImageBitmap?>?>(null) }
    var screen by remember(accountEmail) {
        mutableStateOf<StudentScreen>(restoreOpenGroup(accountEmail)?.let { StudentScreen.Group(it) } ?: StudentScreen.Dashboard)
    }
    val homeworkState = rememberSaveableStateHolder()
    ScreenHost(
        target = screen,
        screenKey = { it },
        isBack = { from, to ->
            to == StudentScreen.Dashboard || (from is StudentScreen.HomeworkArchive && to == StudentScreen.Homework) ||
                (from is StudentScreen.HomeworkSubmission && to == from.origin)
        },
        animateOnWeb = { from, to -> from is StudentScreen.HomeworkSubmission || to is StudentScreen.HomeworkSubmission }
    ) { destination ->
        val openSubmission: (StudentHomeworkSubmissionTarget) -> Unit = { opened ->
            if (screen == destination) {
                viewModel.clearHomeworkActionError(opened.key)
                screen = StudentScreen.HomeworkSubmission(opened, destination)
            }
        }
        when (destination) {
            is StudentScreen.Group -> GroupDetailScreen(
                groupId = destination.id,
                isTeacher = false,
                viewModel = groupDetailViewModel,
                onBack = { saveOpenGroup(accountEmail, null); screen = StudentScreen.Dashboard; viewModel.load() },
                onParticipantClick = { userId -> onParticipantClick(destination.id, userId) }
            )
            StudentScreen.Homework -> homeworkState.SaveableStateProvider("homework") {
                StudentHomeworkScreen(
                    state = state,
                    onBack = { screen = StudentScreen.Dashboard },
                    onRefresh = viewModel::loadHomework,
                    onOpenArchive = { group ->
                        if (viewModel.openHomeworkArchive(group)) screen = StudentScreen.HomeworkArchive(group.id)
                    },
                    onOpenSubmission = openSubmission
                )
            }
            is StudentScreen.HomeworkArchive -> homeworkState.SaveableStateProvider("archive/${destination.groupId}") {
                StudentHomeworkArchiveScreen(
                    archive = state.homeworkArchive?.takeIf { it.groupId == destination.groupId },
                    state = state,
                    viewModel = viewModel,
                    onBack = {
                        screen = StudentScreen.Homework
                        viewModel.loadHomework()
                    },
                    onRetry = viewModel::loadHomeworkArchive,
                    onOpenSubmission = openSubmission
                )
            }
            is StudentScreen.HomeworkSubmission -> {
                val opened = destination.opened
                val current = if (destination.origin is StudentScreen.HomeworkArchive) {
                    state.homeworkArchive?.takeIf { it.groupId == opened.groupId }
                        ?.assignments?.firstOrNull { it.assignment.messageId == opened.assignment.messageId }
                        ?.let { opened.copy(assignment = it.assignment, postedAt = it.postedAt, attempt = it.attempt) }
                } else {
                    state.homework.firstOrNull { it.id == opened.groupId && it.current.messageId == opened.assignment.messageId }
                        ?.let { opened.copy(assignment = it.current, postedAt = it.postedAt, attempt = it.attempt) }
                }
                val close = { if (screen == destination) screen = destination.origin }
                StudentHomeworkSubmissionScreen(
                    opened = opened,
                    current = current,
                    busy = state.savingHomework == opened.key,
                    canSave = state.canChangeHomework &&
                        (destination.origin is StudentScreen.HomeworkArchive || !state.homeworkError),
                    error = state.homeworkStatusError.takeIf { state.homeworkStatusErrorKey == opened.key },
                    onBack = close,
                    onHistory = { viewModel.homeworkAttempts(opened.key) },
                    onLoadPhoto = viewModel::homeworkPhoto,
                    onLoadFile = viewModel::homeworkFile,
                    onSave = { requestId, answer, url, photos, files ->
                        viewModel.saveHomeworkAnswer(opened.key, opened.attempt, requestId, answer, url, photos, files, close)
                    }
                )
            }
            StudentScreen.Dashboard -> Box(Modifier.fillMaxSize()) {
                StudentDashboard(
                    studentName = studentName,
                    avatar = avatar,
                    state = state,
                    onSettingsClick = onSettingsClick,
                    onProfileClick = onProfileClick,
                    onRefresh = viewModel::load,
                    onRespond = viewModel::respond,
                    onRetryInvitation = viewModel::retryInvitationResponse,
                    onGroupClick = { saveOpenGroup(accountEmail, it.id); screen = StudentScreen.Group(it.id) },
                    onHomeworkClick = {
                        viewModel.loadHomework()
                        screen = StudentScreen.Homework
                    },
                    onGroupActions = { group, groupAvatar ->
                        viewModel.clearLeaveError()
                        groupActions = group.id to groupAvatar
                    }
                )

                groupActions?.let { (groupId, groupAvatar) ->
                    val group = state.groups.firstOrNull { it.id == groupId }
                    if (group != null) GroupActionDialog(
                        groupName = group.name,
                        avatar = groupAvatar,
                        badge = group.resolveBadgeColor(),
                        action = GroupAction.Leave,
                        busy = state.leavingGroup,
                        error = state.leaveError,
                        onDismiss = { groupActions = null },
                        onConfirm = { viewModel.leaveGroup(group.id) { groupActions = null } }
                    )
                }
            }
        }
    }
}


@Composable
private fun StudentDashboard(
    studentName: String,
    avatar: Photo?,
    state: StudentGroupsState,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onRefresh: (() -> Unit) -> Unit,
    onRespond: (String, Boolean) -> Unit,
    onRetryInvitation: (String) -> Unit,
    onGroupClick: (Group) -> Unit,
    onHomeworkClick: () -> Unit,
    onGroupActions: (Group, ImageBitmap?) -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()
                .statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "dashboard-header", contentType = "dashboard-header") {
                DashboardHeader(studentName, "У", avatar, onSettingsClick, onProfileClick)
            }
            item(key = "greeting", contentType = "greeting") {
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        "ТВОЁ ПРОСТРАНСТВО", color = GlassMuted, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp
                    )
                    Text(
                        "Привет, ${studentName.substringBefore(' ').ifBlank { "друг" }}!",
                        color = GlassInk, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
            item(key = "homework", contentType = "homework") {
                StudentHomeworkButton(onHomeworkClick, Modifier.padding(horizontal = 20.dp))
            }
            if (state.invitations.isNotEmpty()) {
                item(key = "invitations-heading", contentType = "invitations-heading") {
                    Text(
                        "Приглашения", Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp),
                        color = GlassInk, fontSize = 24.sp, fontWeight = FontWeight.Bold
                    )
                }
                items(
                    state.invitations,
                    key = { "invitation:${it.id}" },
                    contentType = { "invitation" }
                ) { invitation ->
                    StudentInvitationCard(
                        invitation = invitation,
                        enabled = state.respondingId == null,
                        responding = state.respondingId == invitation.id,
                        error = state.invitationError?.takeIf { it.invitationId == invitation.id },
                        onRespond = onRespond,
                        onRetry = { onRetryInvitation(invitation.id) },
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)
                    )
                }
            }
            item(key = "groups-heading", contentType = "groups-heading") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Мои группы", Modifier.weight(1f), color = GlassInk,
                        fontSize = 24.sp, fontWeight = FontWeight.Bold
                    )
                    GlassRefreshButton("Обновить группы", state.loading, onRefresh)
                }
            }
            if (state.error != null) {
                item(key = "error", contentType = "error") {
                    Box(Modifier.studentListRow()) {
                        TextButton(onClick = { onRefresh {} }) {
                            Text("Не удалось загрузить группы. Повторить", color = GlassAccent)
                        }
                    }
                }
            }
            if (state.groups.isEmpty() && !state.loading && state.error == null) {
                item(key = "empty", contentType = "empty") {
                    Column(
                        Modifier.studentListRow().fillMaxWidth().glassCard(22.dp, opacity = 0.68f).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Пока нет групп", color = GlassInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Попроси учителя пригласить тебя по юзернейму.", color = GlassMuted,
                            fontSize = 14.sp, lineHeight = 20.sp
                        )
                    }
                }
            }
            items(state.groups, key = { "group:${it.id}" }, contentType = { "group" }) { group ->
                StudentGroupCard(
                    group = group,
                    onClick = { onGroupClick(group) },
                    onLongClick = { onGroupActions(group, it) },
                    modifier = Modifier.studentListRow()
                )
            }
        }
    }
}

private fun Modifier.studentListRow() = padding(start = 20.dp, end = 20.dp, top = 12.dp)

@Composable
private fun StudentInvitationCard(
    invitation: StudentInvitation,
    enabled: Boolean,
    responding: Boolean,
    error: InvitationResponseError?,
    onRespond: (String, Boolean) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth().glassCard(24.dp, opacity = 0.68f).padding(18.dp)) {
        Text(
            "ТЕБЯ ПРИГЛАШАЮТ", color = GlassMuted, fontSize = 10.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.sp
        )
        Text(
            invitation.groupName, color = GlassInk, fontSize = 20.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val shape = RoundedCornerShape(14.dp)
            RoundedButton(
                onClick = { onRespond(invitation.id, true) },
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White),
                shape = shape
            ) { Text("Принять") }
            TextButton(
                onClick = { onRespond(invitation.id, false) },
                enabled = enabled
            ) { Text("Отклонить", color = GlassMuted) }
        }
        if (responding) {
            Text("Отправляем ответ…", color = GlassMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        if (error != null) {
            Text(error.message, color = Color(0xFFB3261E), fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            TextButton(onClick = onRetry, enabled = enabled) {
                Text("Повторить", color = GlassAccent)
            }
        }
    }
}

@Composable
private fun StudentHomeworkButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint = remember {
        Brush.linearGradient(
            listOf(Color(0xFFB8D6FF).copy(alpha = 0.36f), Color(0xFFD8C7FA).copy(alpha = 0.32f))
        )
    }
    Row(
        modifier.fillMaxWidth().glassCard(24.dp, opacity = 0.68f, borderColor = Color.White.copy(alpha = if (LocalAppColors.current.isDark) 0.14f else 1f))
            .background(tint).clickable(role = Role.Button, onClick = onClick).padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).background(Color.White.copy(alpha = 0.76f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(Res.drawable.ic_book), null, Modifier.size(24.dp), tint = GlassAccent)
        }
        Text(
            "Домашние задания", Modifier.weight(1f), color = GlassInk, fontSize = 17.sp,
            lineHeight = 22.sp, fontWeight = FontWeight.Bold
        )
        Icon(painterResource(Res.drawable.ic_keyboard_arrow_right), null, Modifier.size(24.dp), tint = GlassAccent)
    }
}

@Composable
private fun StudentGroupCard(
    group: Group,
    onClick: () -> Unit,
    onLongClick: (ImageBitmap?) -> Unit,
    modifier: Modifier = Modifier
) {
    val badge = group.resolveBadgeColor()
    val haptics = LocalAppHaptics.current
    val bitmap = remember(group.avatar) { group.avatar?.decode() }
    Row(
        modifier.fillMaxWidth().glassCard(22.dp, opacity = 0.68f, borderColor = Color.White.copy(alpha = if (LocalAppColors.current.isDark) 0.14f else 1f))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { haptics.play(HapticCue.LongPress); onLongClick(bitmap) },
                hapticFeedbackEnabled = false,
                onLongClickLabel = "Действия с группой"
            )
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(badge.deep),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(group.name.firstOrNull()?.uppercase() ?: "Г", color = badge.ink,
                    fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ГРУППА", color = GlassMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(group.name, color = GlassInk, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
        }
        GroupCardActions(groupName = group.name, onClick = { onLongClick(bitmap) })
    }
}
