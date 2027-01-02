package com.example.cdgroup.feature.teacher

import com.example.cdgroup.platform.rememberHomeworkArchiveNoticeStore
import com.example.cdgroup.platform.restoreOpenGroup
import com.example.cdgroup.platform.saveOpenGroup

import com.example.cdgroup.ui.haptics.*


import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cdgroup.feature.common.isValidUsername
import com.example.cdgroup.feature.common.normalizeUsername
import com.example.cdgroup.feature.group.GroupAction
import com.example.cdgroup.feature.group.GroupActionDialog
import com.example.cdgroup.feature.group.GroupDetailScreen
import com.example.cdgroup.feature.group.GroupDetailViewModel
import com.example.cdgroup.feature.group.resolveBadgeColor
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.navigation.ScreenHost

private val UsernameSeparator = Regex("[\\s,]+")

private data class TeacherDestination(
    val groupId: String?,
    val creatingGroup: Boolean,
    val review: TeacherHomeworkEntry?
)

@Composable
fun TeacherHomeScreen(
    accountEmail: String,
    teacherName: String,
    avatar: Photo?,
    viewModel: GroupsViewModel,
    groupDetailViewModel: GroupDetailViewModel,
    homeworkViewModel: TeacherHomeworkViewModel,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onInviteStudent: (String) -> Unit,
    onParticipantClick: (String, String) -> Unit
) {
    val haptics = LocalAppHaptics.current
    val groupState by viewModel.state.collectAsStateWithLifecycle()
    var groupActions by remember { mutableStateOf<Pair<String, ImageBitmap?>?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newGroupInvitees by remember { mutableStateOf("") }
    var invitationGroupId by remember { mutableStateOf<String?>(null) }
    var failedPhotos by remember { mutableStateOf(emptyList<String>()) }
    var invitationErrors by remember { mutableStateOf(emptyMap<String, String>()) }
    var selectedGroupId by remember(accountEmail) { mutableStateOf(restoreOpenGroup(accountEmail)) }
    var reviewEntry by remember(accountEmail, selectedGroupId) { mutableStateOf<TeacherHomeworkEntry?>(null) }
    val groupScreenState = rememberSaveableStateHolder()
    val archiveNoticeStore = rememberHomeworkArchiveNoticeStore()
    val archiveNoticeAccount = accountEmail.trim().lowercase()
    var archiveNoticeAcknowledged by remember(archiveNoticeStore, archiveNoticeAccount) {
        mutableStateOf(archiveNoticeStore.isAcknowledged(archiveNoticeAccount))
    }

    ScreenHost(
        target = TeacherDestination(selectedGroupId, showAddDialog, reviewEntry),
        screenKey = { it },
        isBack = { from, to -> (to.groupId == null && !to.creatingGroup) || (from.review != null && to.review == null) },
        animateOnWeb = { from, to -> from.review != null || to.review != null }
    ) { destination ->
        if (destination.groupId != null) {
            val groupId = destination.groupId
            val review = destination.review
            if (review != null) {
                TeacherHomeworkReviewScreen(
                    entry = review,
                    onLoadWorks = { homeworkViewModel.work(groupId, review.assignment.messageId) },
                    onLoadHistory = { studentId -> homeworkViewModel.history(groupId, review.assignment.messageId, studentId) },
                    onLoadPhoto = homeworkViewModel::homeworkPhoto,
                    onLoadFile = homeworkViewModel::homeworkFile,
                    onReview = homeworkViewModel::review,
                    onAccepted = { groupDetailViewModel.loadStreaks(groupId, includeHomeworkSuggestions = true) },
                    onBack = { reviewEntry = null }
                )
            } else groupScreenState.SaveableStateProvider(groupId) {
                GroupDetailScreen(
                    groupId = groupId, isTeacher = true, viewModel = groupDetailViewModel,
                    teacherHomeworkViewModel = homeworkViewModel,
                    onAcknowledgeArchiveNotice = if (archiveNoticeAcknowledged) null else ({
                        archiveNoticeStore.acknowledge(archiveNoticeAccount)
                        archiveNoticeAcknowledged = true
                    }),
                    onBack = {
                        groupScreenState.removeState(groupId)
                        saveOpenGroup(accountEmail, null)
                        selectedGroupId = null
                        viewModel.load()
                    },
                    onParticipantClick = { userId -> onParticipantClick(groupId, userId) },
                    onInviteClick = { onInviteStudent(groupId) },
                    onReviewHomework = { reviewEntry = it }
                )
            }
        } else if (destination.creatingGroup) {
            val usernames = remember(newGroupInvitees) {
                newGroupInvitees.split(UsernameSeparator)
                    .filter { it.isNotEmpty() }
                    .map(::normalizeUsername)
            }
            val invalidUsername = remember(usernames) { usernames.any { !isValidUsername(it) } }
            CreateGroupScreen(
                invitees = newGroupInvitees,
                invalidUsername = invalidUsername,
                onInviteesChange = { newGroupInvitees = it },
                onBack = { showAddDialog = false },
                creating = groupState.creating,
                error = groupState.createError,
                onCreate = { name, description, badgeColor, cover, avatar, emoji, currencyName ->
                    viewModel.create(name, description, badgeColor, usernames, cover, avatar, emoji, currencyName) { group, errors, photos ->
                        haptics.play(HapticCue.Success)
                        failedPhotos = photos
                        invitationGroupId = group.id
                        invitationErrors = errors
                        newGroupInvitees = ""
                        showAddDialog = false
                    }
                }
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                TeacherDashboard(
                    teacherName = teacherName,
                    avatar = avatar,
                    state = groupState,
                    onSettingsClick = onSettingsClick,
                    onProfileClick = onProfileClick,
                    onRetry = viewModel::load,
                    onGroupClick = { saveOpenGroup(accountEmail, it.id); selectedGroupId = it.id },
                    onGroupActions = { group, groupAvatar ->
                        viewModel.clearDeleteError()
                        groupActions = group.id to groupAvatar
                    },
                    onAddGroup = {
                        viewModel.clearCreateError()
                        showAddDialog = true
                    }
                )

                groupActions?.let { (groupId, groupAvatar) ->
                    val group = groupState.groups.firstOrNull { it.id == groupId }
                    if (group != null) GroupActionDialog(
                        groupName = group.name,
                        avatar = groupAvatar,
                        badge = group.resolveBadgeColor(),
                        action = GroupAction.Delete,
                        busy = groupState.deleting,
                        error = groupState.deleteError,
                        onDismiss = { groupActions = null },
                        onConfirm = { viewModel.deleteGroup(group.id) { groupActions = null } }
                    )
                }
            }

            invitationGroupId?.let { groupId ->
                if (invitationErrors.isNotEmpty() || failedPhotos.isNotEmpty()) {
                    BackHandler { invitationGroupId = null }
                    AlertDialog(
                        onDismissRequest = { invitationGroupId = null },
                        title = { Text("Группа создана") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                if (failedPhotos.isNotEmpty()) {
                                    Text("Не удалось сохранить изображения: ${failedPhotos.joinToString()}. Добавьте их в настройках группы.")
                                }
                                if (invitationErrors.isNotEmpty()) Text("Не все приглашения удалось отправить.")
                                invitationErrors.forEach { (username, message) ->
                                    Text("@$username — $message", modifier = Modifier.padding(top = 8.dp))
                                }
                            }
                        },
                        confirmButton = {
                            if (invitationErrors.isNotEmpty()) TextButton(onClick = {
                                invitationGroupId = null
                                onInviteStudent(groupId)
                            }) { Text("Пригласить снова") }
                        },
                        dismissButton = {
                            RoundedButton(
                                onClick = { invitationGroupId = null },
                                shape = ButtonDefaults.textShape,
                                colors = ButtonDefaults.textButtonColors(),
                                contentPadding = ButtonDefaults.TextButtonContentPadding
                            ) { Text("Закрыть") }
                        }
                    )
                }
            }
        }
    }
}
