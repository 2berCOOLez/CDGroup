package com.example.cdgroup.feature.group

import com.example.cdgroup.ui.haptics.*

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.RoundedButton
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HomeworkOptions = listOf(true to "Сделал", false to "Не сделал")
private val HomeworkSwitchShape = RoundedCornerShape(50)
private val HomeworkSwitchOutline = Color(0xFFCBD5E1)
private val HomeworkSwitchColorAnimation = tween<Color>(durationMillis = 240, easing = FastOutSlowInEasing)

@Stable
internal class HomeworkDraft {
    var marks by mutableStateOf(persistentMapOf<String, Boolean>())
    var skippedSuggestions by mutableStateOf(persistentSetOf<String>())
}

@Composable
internal fun HomeworkStreaksScreen(
    groupId: String,
    state: GroupDetailState,
    isTeacher: Boolean,
    bottomClearance: Dp,
    compact: Boolean,
    onBack: (() -> Unit)?,
    draft: HomeworkDraft,
    onRetryGroup: () -> Unit,
    onRetryStreaks: () -> Unit,
    onParticipantClick: (String) -> Unit,
    onReview: (Map<String, Boolean>, List<String>, () -> Unit) -> Unit,
    onSetStreak: (String, Int) -> Unit
) {
    val groupReady = state.isReadyFor(groupId)
    val haptics = LocalAppHaptics.current
    val streaks = state.streaks.takeIf { groupReady }
    val loadingStreaks = streaks == null && state.streakError == null
    val rankedStudents = streaks?.scores?.keys
    val suggestions = streaks?.suggestions.orEmpty().filter { isTeacher && it.studentId in rankedStudents.orEmpty() }
    val suggestedStudents = suggestions.map { it.studentId }.toSet()
    val pending = state.pendingStreakSubmission
    val marks = pending?.marks ?: remember(suggestedStudents, draft.marks, draft.skippedSuggestions) {
        (suggestedStudents - draft.skippedSuggestions).associateWith { true } + draft.marks
    }
    LaunchedEffect(rankedStudents, suggestedStudents) {
        if (rankedStudents != null) {
            draft.marks = draft.marks.mutate { it.keys.retainAll(rankedStudents) }
            draft.skippedSuggestions = draft.skippedSuggestions.removeAll(draft.skippedSuggestions - suggestedStudents)
        }
    }
    val places = streaks?.places
    val scoreWidth = rememberRankingScoreWidth(streaks?.scores?.values.orEmpty())
    val students = remember(state.members, places) {
        if (places == null) emptyList() else state.members
            .filter { !it.isTeacher && it.userId in places }
            .sortedBy { places[it.userId] }
    }
    var editing by remember { mutableStateOf<GroupMember?>(null) }
    val ink = GlassInk
    val colors = LocalAppColors.current
    val selectionColor = if (colors.isDark) colors.accentBlue.copy(alpha = 0.22f) else Color(0xFFDDE7FF)
    val switchOutline = if (colors.isDark) Color.White.copy(alpha = 0.14f) else HomeworkSwitchOutline

    val itemSpacing = if (compact) 8.dp else 14.dp
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var highlightedStudentId by remember { mutableStateOf<String?>(null) }
    var highlightJob by remember { mutableStateOf<Job?>(null) }
    val total = rankedStudents?.size ?: 0
    val marked = rankedStudents.orEmpty().count { it in marks }
    val allMarked = rankedStudents != null && marks.keys == rankedStudents
    val showLoading = !groupReady || loadingStreaks || state.streakBusy
    val showError = groupReady && state.streakError != null
    val firstUnmarked = students.indexOfFirst { it.userId in rankedStudents.orEmpty() && it.userId !in marks }
    Box(if (compact) Modifier.fillMaxWidth() else Modifier.fillMaxSize().statusBarsPadding()) {
        LazyColumn(
            if (compact) Modifier.fillMaxWidth() else Modifier.fillMaxSize(),
            state = listState,
            contentPadding = if (compact) PaddingValues(16.dp) else
                PaddingValues(start = 24.dp, top = 32.dp, end = 24.dp, bottom = 16.dp + bottomClearance),
            verticalArrangement = Arrangement.spacedBy(itemSpacing)
        ) {
            item(key = "heading", contentType = "heading") {
                GroupRankingHeader(
                    title = "Стрики",
                    compact = compact,
                    onBack = onBack,
                    fixedBackButton = true,
                    modifier = Modifier.padding(bottom = groupRankingHeaderGap(compact) - itemSpacing)
                )
            }
            if (showLoading) item(key = "loading-or-retry", contentType = "loading-or-retry") {
                if (state.error != null && !groupReady) {
                    TextButton(onClick = onRetryGroup) { Text("Повторить загрузку группы") }
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            state.streakError?.takeIf { groupReady }?.let { error ->
                item(key = "error", contentType = "error") {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetryStreaks, enabled = !state.streakBusy) {
                        Text("Повторить загрузку стриков", color = GlassAccent)
                    }
                }
            }
            if (streaks != null) {
                if (isTeacher) {
                    item(key = "instructions", contentType = "instructions") {
                        Column(
                            Modifier.fillMaxWidth().glassCard(20.dp, opacity = 0.65f).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Отметь, кто сделал ДЗ",
                                    modifier = Modifier.weight(1f),
                                    color = GlassInk,
                                    fontWeight = FontWeight.Bold
                                )
                                HomeworkInstructionsTooltip()
                            }
                            if (total > 0) {
                                Text("Отмечено $marked из $total", color = GlassMuted, fontSize = 14.sp)
                                LinearProgressIndicator(
                                    progress = { marked.toFloat() / total },
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                                    color = GlassAccent,
                                    trackColor = GlassAccent.copy(alpha = 0.12f),
                                    drawStopIndicator = {}
                                )
                            }
                        }
                    }
                }
                if (students.isEmpty()) item(key = "empty", contentType = "empty") { Text(if (isTeacher) "В группе пока нет учеников" else "Твой стрик пока недоступен") }
                items(students, key = { "student:${it.userId}" }, contentType = { "streak" }) { student ->
                    val score = streaks.scores[student.userId]
                    val mark = marks[student.userId]
                    val highlightColor by animateColorAsState(
                        targetValue = if (isTeacher && highlightedStudentId == student.userId) {
                            Color(0xFF64748B).copy(alpha = 0.16f)
                        } else Color.Transparent,
                        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                        label = "Unmarked student highlight"
                    )
                    GroupRankingCard(
                        name = student.fullName,
                        place = streaks.places.getValue(student.userId),
                        score = score?.toString(),
                        scoreSymbol = "🔥",
                        scoreWidth = scoreWidth,
                        onClick = if (isTeacher) {
                            if (score != null && pending == null && !state.streakBusy && state.streakError == null) {
                                { editing = student }
                            } else null
                        } else {
                            { onParticipantClick(student.userId) }
                        },
                        highlightColor = highlightColor
                    ) {
                        if (isTeacher) {
                            if (student.userId in suggestedStudents && mark == true && student.userId !in draft.marks) {
                                Text("Работа принята", color = colors.successText, fontSize = 12.sp)
                            }
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                                    .clip(HomeworkSwitchShape)
                                    .border(1.dp, switchOutline, HomeworkSwitchShape)
                                    .selectableGroup()
                            ) {
                                HomeworkOptions.forEachIndexed { index, (done, label) ->
                                    if (index > 0) VerticalDivider(thickness = 1.dp, color = switchOutline)
                                    val selected = mark == done
                                    val backgroundColor by animateColorAsState(
                                        targetValue = if (selected) selectionColor else Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.5f),
                                        animationSpec = HomeworkSwitchColorAnimation,
                                        label = "Homework choice background"
                                    )
                                    val textColor by animateColorAsState(
                                        targetValue = if (colors.isDark) { if (selected) colors.teacherText else Color.White } else if (selected) GlassAccent else ink,
                                        animationSpec = HomeworkSwitchColorAnimation,
                                        label = "Homework choice text"
                                    )
                                    Box(
                                        Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                                            .background(backgroundColor)
                                            .selectable(selected, enabled = pending == null && !state.streakBusy, role = Role.RadioButton) {
                                                haptics.play(HapticCue.Selection)
                                                if (mark == done) {
                                                    draft.marks = draft.marks.remove(student.userId)
                                                    draft.skippedSuggestions = draft.skippedSuggestions.add(student.userId)
                                                } else {
                                                    draft.marks = draft.marks.put(student.userId, done)
                                                }
                                            }.padding(horizontal = 8.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, color = textColor, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
                if (isTeacher && students.isNotEmpty()) item(key = "submit", contentType = "submit") {
                    Box(Modifier.padding(top = 8.dp)) {
                        RoundedButton(
                            onClick = {
                                highlightJob?.cancel()
                                if (pending == null && firstUnmarked >= 0) {
                                    haptics.play(HapticCue.Warning)
                                    val studentId = students[firstUnmarked].userId
                                    // Heading and instructions precede the student rows; loading/error add one item each.
                                    val studentStart = 3 + (if (showLoading) 1 else 0) + (if (showError) 1 else 0)
                                    highlightJob = scope.launch {
                                        highlightedStudentId = null
                                        try {
                                            listState.animateScrollToItem(studentStart + firstUnmarked)
                                            highlightedStudentId = studentId
                                            delay(450)
                                        } finally {
                                            highlightedStudentId = null
                                        }
                                    }
                                } else if (pending != null || allMarked && state.streakError == null) {
                                    onReview(marks, suggestions.map { it.id }) {
                                        haptics.play(HapticCue.Success)
                                        draft.marks = persistentMapOf()
                                        draft.skippedSuggestions = persistentSetOf()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.streakBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White)
                        ) { Text(if (pending == null) "Сохранить отметки" else "Проверить сохранение") }
                    }
                }
            }
        }
        if (onBack != null) {
            GlassBackButton(
                "К группе", onBack,
                Modifier.align(Alignment.TopStart).padding(
                    // Full-screen headers span the screen; only compact headers are inset by 16.dp.
                    start = (if (compact) 16.dp else 0.dp) + 18.dp,
                    top = if (compact) 16.dp else 32.dp
                )
            )
        }
    }
    editing?.let { student ->
        GroupNumberDialog(
            student = student,
            heading = "ИСПРАВИТЬ СТРИК",
            label = "Стрик",
            symbol = "🔥",
            currentValue = streaks?.scores?.get(student.userId),
            saving = state.streakBusy,
            onDismiss = { editing = null },
            onSave = { value -> onSetStreak(student.userId, value) },
            error = state.streakError
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeworkInstructionsTooltip() {
    val colors = LocalAppColors.current
    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(16.dp)

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        state = tooltipState,
        onDismissRequest = { tooltipState.dismiss() },
        tooltip = {
            PlainTooltip(
                modifier = Modifier.border(1.dp,
                    if (colors.isDark) colors.cardBorder else Color.White.copy(alpha = 0.85f), shape),
                maxWidth = 280.dp,
                shape = shape,
                containerColor = if (colors.isDark) colors.dialogSurface else Color.White.copy(alpha = 0.94f),
                contentColor = colors.primaryText,
                shadowElevation = 8.dp
            ) {
                Text(
                    "Выбери «Сделал» или «Не сделал» для каждого ученика, чтобы сохранить отметки и обновить стрик",
                    modifier = Modifier.padding(4.dp),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        }
    ) {
        IconButton(
            onClick = {
                if (tooltipState.isVisible) tooltipState.dismiss()
                else scope.launch { tooltipState.show() }
            },
            modifier = Modifier
                .size(32.dp)
                .pointerInput(tooltipState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Exit &&
                                event.changes.any { it.type == PointerType.Mouse }
                            ) {
                                tooltipState.dismiss()
                            }
                        }
                    }
                }
        ) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = "Как сохранить отметки и обновить стрик",
                modifier = Modifier.size(20.dp),
                tint = Color(0xFF94A3B8)
            )
        }
    }
}
