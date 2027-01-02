package com.example.cdgroup.feature.group

import com.example.cdgroup.ui.haptics.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cdgroup.feature.common.FullscreenPhotoViewer
import com.example.cdgroup.feature.common.GroupRules
import com.example.cdgroup.feature.common.PhotoActionMenu
import com.example.cdgroup.feature.teacher.TeacherHomeworkEntry
import com.example.cdgroup.feature.teacher.TeacherHomeworkReviewDialog
import com.example.cdgroup.feature.teacher.TeacherHomeworkState
import com.example.cdgroup.feature.teacher.TeacherHomeworkViewModel
import com.example.cdgroup.feature.telegram.TelegramGroupSheet
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.platform.rememberPhotoPicker
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_edit
import com.example.cdgroup.resources.ic_invite
import com.example.cdgroup.resources.ic_telegram
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.GlassIconButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.RoleBadge
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.NativeFieldAppearance
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.glassCardBehind
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

private val OverviewPadding = 18.dp
private val OverviewSectionGap = 16.dp
private const val MembersHeader = "members-header"
private const val MembersRow = "member"
private const val MembersEmpty = "members-empty"
private const val MembersFooter = "members-footer"

private enum class GroupPhoto { Avatar, Cover }

@Composable
fun GroupDetailScreen(
    groupId: String,
    isTeacher: Boolean,
    viewModel: GroupDetailViewModel,
    onBack: () -> Unit,
    onParticipantClick: (String) -> Unit,
    onInviteClick: () -> Unit = {},
    teacherHomeworkViewModel: TeacherHomeworkViewModel? = null,
    onAcknowledgeArchiveNotice: (() -> Unit)? = null
) {
    val haptics = LocalAppHaptics.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val homeworkState = teacherHomeworkViewModel?.state?.collectAsStateWithLifecycle()?.value
        ?.takeIf { it.groupId == groupId }
    val goBack = if (state.editing) viewModel::cancel else onBack
    BackHandler(onBack = goBack)
    LaunchedEffect(groupId) {
        viewModel.load(groupId)
        if (isTeacher) teacherHomeworkViewModel?.load(groupId)
    }
    val homeworkDraft = remember(groupId) { HomeworkDraft() }
    var showTelegram by remember(groupId) { mutableStateOf(false) }
    var showHomeworkEditor by remember(groupId) { mutableStateOf(false) }
    var editAssignment by remember(groupId) { mutableStateOf<TeacherHomeworkEntry?>(null) }
    var reviewAssignment by remember(groupId) { mutableStateOf<TeacherHomeworkEntry?>(null) }
    var homeworkPublished by remember(groupId) { mutableStateOf(false) }
    LaunchedEffect(groupId, homeworkPublished) {
        if (homeworkPublished) {
            delay(5_000)
            homeworkPublished = false
        }
    }
    var photoMenu by remember(groupId) { mutableStateOf<GroupPhoto?>(null) }
    var viewingPhoto by remember(groupId) { mutableStateOf<Photo?>(null) }
    val avatarPicker = rememberPhotoPicker(512, onResult = viewModel::setAvatar)
    val coverPicker = rememberPhotoPicker(1200, onResult = viewModel::setCover)
    GroupDetailLayout(
        groupId = groupId,
        state = state,
        canAdjustBuns = isTeacher,
        onClearBunError = viewModel::clearBunUpdateError,
        onAdjustBuns = viewModel::adjustBuns,
        onLoadBunHistory = { studentId, before -> viewModel.loadBunHistory(groupId, studentId, before) },
        onRetry = { viewModel.load(groupId) },
        onLoadBuns = { viewModel.loadBuns(groupId) },
        onLoadStreaks = { viewModel.loadStreaks(groupId, isTeacher) },
        onParticipantClick = onParticipantClick,
        streaks = { bottomClearance, wide, onBackToGroup ->
            HomeworkStreaksScreen(
                groupId = groupId,
                state = state,
                isTeacher = isTeacher,
                bottomClearance = bottomClearance,
                compact = wide,
                onBack = onBackToGroup,
                draft = homeworkDraft,
                onRetryGroup = { viewModel.load(groupId) },
                onRetryStreaks = { viewModel.loadStreaks(groupId, isTeacher) },
                onParticipantClick = onParticipantClick,
                onReview = { marks, suggestionIds, onSaved ->
                    viewModel.reviewHomework(groupId, marks, suggestionIds, onSaved)
                },
                onSetStreak = { studentId, score -> viewModel.setStreak(groupId, studentId, score) }
            )
        }
    ) { bottomClearance, wide ->
        GroupOverview(
            state = state,
            fieldsVisible = photoMenu == null && viewingPhoto == null && !showHomeworkEditor &&
                reviewAssignment == null && editAssignment == null,
            isTeacher = isTeacher,
            onBack = goBack,
            onParticipantClick = onParticipantClick,
            onInviteClick = onInviteClick,
            onTelegramClick = if (state.isReadyFor(groupId)) ({ showTelegram = true }) else null,
            onCreateHomework = {
                viewModel.clearHomeworkPublishError()
                homeworkPublished = false
                showHomeworkEditor = true
            },
            homeworkPublished = homeworkPublished,
            homeworkState = homeworkState ?: TeacherHomeworkState(groupId = groupId, loading = true),
            onRefreshHomework = { onSuccess -> teacherHomeworkViewModel?.load(groupId, onSuccess) },
            onReviewHomework = { reviewAssignment = it },
            onEditHomework = { editAssignment = it },
            bottomClearance = bottomClearance,
            wide = wide,
            onRetry = { state.groupId?.let(viewModel::load) },
            onNameChange = viewModel::setName,
            onDescriptionChange = viewModel::setDescription,
            onCurrencyEmojiChange = viewModel::setCurrencyEmoji,
            onCurrencyNameChange = viewModel::setCurrencyName,
            onEdit = viewModel::edit,
            onSave = { viewModel.save { haptics.play(HapticCue.Success) } },
            onPhotoClick = { photoMenu = it },
            onClearRemoveError = viewModel::clearRemoveMemberError,
            onMemberRemove = viewModel::removeMember
        )
    }
    reviewAssignment?.let { assignment ->
        if (isTeacher && teacherHomeworkViewModel != null) {
            TeacherHomeworkReviewDialog(
                groupId, assignment, teacherHomeworkViewModel,
                onAccepted = { viewModel.loadStreaks(groupId, includeHomeworkSuggestions = true) },
                onDismiss = { reviewAssignment = null }
            )
        }
    }
    editAssignment?.let { assignment ->
        if (isTeacher && teacherHomeworkViewModel != null) {
            EditHomeworkContentDialog(
                entry = assignment,
                onSave = { content ->
                    teacherHomeworkViewModel.editContent(groupId, assignment, content)
                    haptics.play(HapticCue.Success)
                },
                onDismiss = { editAssignment = null },
                onConflict = { teacherHomeworkViewModel.load(groupId) }
            )
        }
    }
    if (isTeacher) {
        TelegramGroupSheet(
            groupId = groupId,
            visible = showTelegram,
            canSend = state.isReadyFor(groupId) && !state.streakBusy && homeworkDraft.marks.isEmpty(),
            onDismiss = { showTelegram = false }
        )
    }
    photoMenu?.let { target ->
        val isAvatar = target == GroupPhoto.Avatar
        val photo = if (isAvatar) state.avatar else state.cover
        PhotoActionMenu(
            title = if (isAvatar) "Аватар группы" else "Обложка группы",
            hasPhoto = photo != null,
            canEdit = isTeacher,
            onView = { viewingPhoto = photo },
            onChange = if (isAvatar) avatarPicker else coverPicker,
            onDelete = if (isAvatar) viewModel::removeAvatar else viewModel::removeCover,
            onDismiss = { photoMenu = null }
        )
    }
    viewingPhoto?.let { photo -> FullscreenPhotoViewer(photo, onDismiss = { viewingPhoto = null }) }
    if (showHomeworkEditor && state.groupId == groupId && onAcknowledgeArchiveNotice != null) {
        HomeworkArchiveNoticeDialog(
            onAcknowledge = onAcknowledgeArchiveNotice,
            onDismiss = { showHomeworkEditor = false }
        )
    } else if (showHomeworkEditor && state.groupId == groupId) {
        GroupHomeworkEditor(
            publishing = state.publishingHomework,
            error = state.homeworkPublishError,
            pending = state.pendingPublication,
            onDismiss = { showHomeworkEditor = false },
            onEdit = viewModel::clearHomeworkPublishError,
            onPublish = { content, dueAt ->
                viewModel.publishHomework(groupId, content, dueAt) {
                    showHomeworkEditor = false
                    homeworkPublished = true
                    haptics.play(HapticCue.Success)
                    teacherHomeworkViewModel?.load(groupId)
                }
            }
        )
    }
}

@Composable
private fun GroupOverview(
    state: GroupDetailState,
    fieldsVisible: Boolean,
    isTeacher: Boolean,
    onBack: () -> Unit,
    onParticipantClick: (String) -> Unit,
    onInviteClick: () -> Unit,
    onTelegramClick: (() -> Unit)?,
    onCreateHomework: () -> Unit,
    homeworkPublished: Boolean,
    homeworkState: TeacherHomeworkState,
    onRefreshHomework: (() -> Unit) -> Unit,
    onReviewHomework: (TeacherHomeworkEntry) -> Unit,
    onEditHomework: (TeacherHomeworkEntry) -> Unit,
    bottomClearance: Dp,
    wide: Boolean,
    onRetry: () -> Unit,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCurrencyEmojiChange: (String) -> Unit,
    onCurrencyNameChange: (String) -> Unit,
    onEdit: () -> Unit,
    onSave: () -> Unit,
    onPhotoClick: (GroupPhoto) -> Unit,
    onClearRemoveError: () -> Unit,
    onMemberRemove: (String, () -> Unit) -> Unit
) {
    var memberToRemove by remember { mutableStateOf<GroupMember?>(null) }
    var confirmingRemoval by remember { mutableStateOf(false) }
    val canRemoveMembers = isTeacher && !state.editing
    val error = state.error
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GlassAccent,
        focusedLabelColor = GlassAccent,
        cursorColor = GlassAccent,
        unfocusedBorderColor = GlassMuted.copy(alpha = 0.55f)
    )
    val listState = rememberLazyListState()
    val horizontalPadding = if (wide) 0.dp else OverviewPadding
    val topPadding = if (wide) 0.dp else 16.dp
    val listModifier = if (wide) Modifier else Modifier.statusBarsPadding().imePadding()
    Box(Modifier.fillMaxSize().then(listModifier)) {
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val indicatorColor = Color(0xFF1C211E)
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = indicatorColor,
                    trackColor = indicatorColor.copy(alpha = 0.16f),
                    strokeWidth = 3.dp
                )
            }
        }
        if (!state.loading) LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().membersCard(listState, horizontalPadding),
            contentPadding = PaddingValues(
                start = horizontalPadding, end = horizontalPadding,
                top = topPadding, bottom = 20.dp + bottomClearance
            )
        ) {
            if (error != null && state.name.isEmpty()) {
                item(key = "loading-or-error", contentType = "loading-or-error") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(Modifier.height(48.dp))
                        Text(error, color = Color(0xFFB3261E))
                        TextButton(onClick = onRetry) {
                            Text("Повторить", color = GlassAccent)
                        }
                    }
                }
            } else {
                item(key = "cover", contentType = "cover") {
                    val preset = remember(state.badgeColor, state.groupId) {
                        resolveGroupBadgeColor(state.badgeColor, state.groupId.orEmpty())
                    }
                    val avatarShape = RoundedCornerShape(20.dp)
                    Box(Modifier.fillMaxWidth().height(212.dp)) {
                        Box(
                            Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(24.dp))
                                .background(preset.coverBrush)
                                .then(if (isTeacher || state.cover != null) {
                                    Modifier.clickable(onClickLabel = "Действия с обложкой группы") { onPhotoClick(GroupPhoto.Cover) }
                                } else Modifier)
                        ) {
                            val coverBitmap = remember(state.cover) { state.cover?.decode() }
                            if (coverBitmap != null) {
                                Image(coverBitmap, "Фото шапки группы", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                        }
                        if (isTeacher && !state.editing) {
                            Row(
                                Modifier.align(Alignment.TopEnd).padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onTelegramClick != null) {
                                    GlassIconButton(Res.drawable.ic_telegram, "Telegram", onTelegramClick)
                                }
                                GlassIconButton(
                                    Res.drawable.ic_invite, "Пригласить ученика", onInviteClick, iconSize = 21.dp
                                )
                            }
                        }
                        Box(
                            Modifier.align(Alignment.BottomStart).padding(start = 16.dp).size(76.dp)
                                .clip(avatarShape).background(preset.deep).border(3.dp, Color.White, avatarShape)
                                .then(if (isTeacher || state.avatar != null) {
                                    Modifier.clickable(onClickLabel = "Действия с аватаром группы") { onPhotoClick(GroupPhoto.Avatar) }
                                } else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            val bitmap = remember(state.avatar) { state.avatar?.decode() }
                            if (bitmap != null) {
                                Image(
                                    bitmap, "Аватар группы",
                                    Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(17.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(state.name.firstOrNull()?.uppercase() ?: "Г", color = preset.ink,
                                    fontSize = 34.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item(key = "name", contentType = "name") {
                    Box(Modifier.padding(top = OverviewSectionGap)) {
                        if (state.editing) {
                            GroupNameField(state.name, onNameChange, fieldsVisible, !state.saving)
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    state.name, modifier = Modifier.weight(1f), color = GlassInk,
                                    fontSize = 31.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold
                                )
                                if (isTeacher) {
                                    EditGroupButton(onClick = onEdit, enabled = !state.saving)
                                }
                            }
                        }
                    }
                }
                item(key = "description", contentType = "description") {
                    Column(
                        Modifier.fillMaxWidth().padding(top = OverviewSectionGap)
                            .glassCard(20.dp, opacity = 0.65f).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("О группе", color = GlassMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (state.editing) {
                            PlatformTextField(
                                value = state.description, onValueChange = onDescriptionChange, label = "О группе",
                                modifier = Modifier.fillMaxWidth(), placeholder = "Расскажи, чем занимаетесь в группе",
                                singleLine = false, minLines = 4, maxLength = GroupRules.descriptionMaxLength,
                                enabled = !state.saving, visible = fieldsVisible, showLabel = false,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                            ) {
                                OutlinedTextField(
                                    value = state.description, onValueChange = onDescriptionChange,
                                    placeholder = { Text("Расскажи, чем занимаетесь в группе") },
                                    minLines = 4, maxLines = 8, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text("${state.description.length}/${GroupRules.descriptionMaxLength}", color = GlassMuted, fontSize = 11.sp,
                                modifier = Modifier.align(Alignment.End))
                        } else {
                            Text(state.description.ifBlank { "Учитель пока ничего не рассказал о группе." },
                                color = if (state.description.isBlank()) GlassMuted else GlassInk,
                                fontSize = 15.sp, lineHeight = 22.sp)
                        }
                    }
                }
                if (state.editing) item(key = "currency", contentType = "currency") {
                    Column(
                        Modifier.fillMaxWidth().padding(top = OverviewSectionGap)
                            .glassCard(20.dp, opacity = 0.65f).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Валюта группы", color = GlassMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        GroupCurrencyEditor(
                            state.emoji, state.currencyName, onCurrencyEmojiChange, onCurrencyNameChange,
                            enabled = !state.saving, visible = fieldsVisible
                        )
                    }
                }
                if (error != null) item(key = "error", contentType = "error") {
                    Text(error, Modifier.padding(top = OverviewSectionGap), color = Color(0xFFB3261E))
                }
                if (isTeacher && state.editing) item(key = "edit-action", contentType = "edit-action") {
                    val shape = RoundedCornerShape(18.dp)
                    RoundedButton(
                        onClick = onSave, enabled = !state.saving,
                        colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White),
                        shape = shape,
                        modifier = Modifier.fillMaxWidth().padding(top = OverviewSectionGap).heightIn(min = 52.dp)
                    ) {
                        Text(if (state.saving) "Сохраняем…" else "Сохранить изменения", fontWeight = FontWeight.Bold)
                    }
                }
                if (isTeacher && !state.editing) {
                    item(key = "homework-source") {
                        GroupHomeworkSection(
                            source = state.homeworkSource,
                            homework = homeworkState,
                            published = homeworkPublished,
                            onCreate = onCreateHomework,
                            onRetry = onRetry,
                            onRefresh = onRefreshHomework,
                            studentCount = state.members.count { !it.isTeacher },
                            onReview = onReviewHomework,
                            onEdit = onEditHomework,
                            modifier = Modifier.padding(top = OverviewSectionGap)
                        )
                    }
                }
                item(key = MembersHeader, contentType = MembersHeader) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = OverviewSectionGap)
                            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Участники", color = GlassInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        MemberCountBadge(state.members.size)
                    }
                }
                if (state.members.isEmpty()) {
                    item(key = MembersEmpty, contentType = MembersEmpty) {
                        Text(
                            "Не удалось загрузить участников", Modifier.padding(horizontal = 18.dp),
                            color = GlassMuted, fontSize = 14.sp
                        )
                    }
                }
                itemsIndexed(
                    state.members,
                    key = { _, member -> "member:${member.userId}" },
                    contentType = { _, _ -> MembersRow }
                ) { index, member ->
                    Column(Modifier.padding(horizontal = 18.dp)) {
                        GroupMemberRow(
                            member = member,
                            onClick = { onParticipantClick(member.userId) },
                            onLongClick = if (canRemoveMembers && !member.isTeacher) ({
                                onClearRemoveError()
                                confirmingRemoval = false
                                memberToRemove = member
                            }) else null
                        )
                        if (index < state.members.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(GlassMuted.copy(alpha = 0.12f)))
                        }
                    }
                }
                item(key = MembersFooter, contentType = MembersFooter) {
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
        GlassBackButton(
            if (state.editing) "Отменить редактирование" else "К списку групп",
            onBack,
            Modifier.align(Alignment.TopStart).padding(start = horizontalPadding + 10.dp, top = topPadding + 10.dp),
            iconSize = 21.dp
        )
    }
    memberToRemove?.let { member ->
        MemberRemovalDialog(
            member = member,
            confirming = confirmingRemoval,
            busy = state.removingMember,
            error = state.removeMemberError,
            onDismiss = { memberToRemove = null },
            onRequestConfirmation = { confirmingRemoval = true },
            onConfirm = { onMemberRemove(member.userId) { memberToRemove = null } }
        )
    }
}

private fun Modifier.membersCard(listState: LazyListState, horizontalPadding: Dp) = glassCardBehind(24.dp, opacity = 0.65f) {
    val layout = listState.layoutInfo
    val visible = layout.visibleItemsInfo
    val first = visible.firstOrNull { item ->
        when (item.contentType) {
            MembersHeader, MembersRow, MembersEmpty, MembersFooter -> true
            else -> false
        }
    } ?: return@glassCardBehind null

    // Keep offscreen corners outside the viewport while the members list scrolls.
    val offscreenCorner = 24.dp.toPx()
    val left = horizontalPadding.roundToPx().toFloat()
    val top = first.takeIf { it.key == MembersHeader }?.let {
        it.offset - layout.viewportStartOffset + OverviewSectionGap.roundToPx().toFloat()
    } ?: -offscreenCorner
    val bottom = visible.lastOrNull()?.takeIf { it.key == MembersFooter }?.let {
        (it.offset + it.size - layout.viewportStartOffset).toFloat()
    } ?: (size.height + offscreenCorner)
    Rect(left, top, size.width - left, bottom)
}

@Composable
private fun GroupMemberRow(
    member: GroupMember,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val haptics = LocalAppHaptics.current
    val tint = if (member.isTeacher) GlassAccent else Color(0xFF176453)
    val pastel = if (member.isTeacher) Color(0xFFE9EEFF) else Color(0xFFE4FBF3)
    val role = if (member.isTeacher) "Учитель" else "Ученик"
    val name = member.fullName?.takeIf { it.isNotBlank() } ?: role
    Row(
        Modifier.fillMaxWidth().combinedClickable(
            onClick = onClick,
            hapticFeedbackEnabled = false,
            onLongClickLabel = "Действия с участником",
            onLongClick = onLongClick?.let { action -> { haptics.play(HapticCue.LongPress); action() } }
        ).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(pastel), contentAlignment = Alignment.Center) {
            val bitmap = remember(member.avatar) { member.avatar?.decode() }
            if (bitmap != null) {
                Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(name.take(1).uppercase(), color = tint, fontWeight = FontWeight.Bold)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(name, color = GlassInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            member.username?.takeIf { it.isNotBlank() }?.let {
                Text("@$it", color = GlassMuted, fontSize = 12.sp)
            }
        }
        RoleBadge(member.isTeacher)
    }
}

@Composable
private fun EditGroupButton(onClick: () -> Unit, enabled: Boolean) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val opacity by animateFloatAsState(if (enabled && hovered) 0.94f else 0.78f)

    IconButton(
        onClick = onClick,
        modifier = Modifier.size(40.dp).glassCard(20.dp, opacity, borderColor = Color.White),
        enabled = enabled,
        interactionSource = interactions
    ) {
        Icon(
            painterResource(Res.drawable.ic_edit),
            contentDescription = "Редактировать группу",
            modifier = Modifier.size(20.dp),
            tint = GlassInk
        )
    }
}

@Composable
private fun GroupNameField(name: String, onNameChange: (String) -> Unit, visible: Boolean, enabled: Boolean) {
    Column(
        Modifier.fillMaxWidth().glassCard(20.dp, opacity = 0.78f).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Название группы", color = GlassMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        PlatformTextField(
            value = name, onValueChange = onNameChange, label = "Название группы",
            modifier = Modifier.fillMaxWidth(), enabled = enabled, visible = visible,
            maxLength = GroupRules.nameMaxLength, showLabel = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            appearance = NativeFieldAppearance.Plain
        ) {
            BasicTextField(
                value = name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = GlassInk),
                cursorBrush = SolidColor(GlassAccent),
                singleLine = true, enabled = enabled
            )
        }
    }
}

@Composable
private fun MemberCountBadge(count: Int) {
    val colors = LocalAppColors.current
    val background = if (colors.isDark) colors.accentBlue.copy(alpha = 0.18f) else Color(0xFFE9EEFF)
    val outline = if (colors.isDark) {
        Modifier.border(1.dp, colors.accentBlue.copy(alpha = 0.30f), CircleShape)
    } else Modifier
    Text(
        count.toString(), color = if (colors.isDark) colors.teacherText else GlassAccent,
        fontSize = 10.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.background(background, CircleShape).then(outline).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
