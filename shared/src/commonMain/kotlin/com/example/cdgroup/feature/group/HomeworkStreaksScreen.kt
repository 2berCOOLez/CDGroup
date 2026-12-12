package com.example.cdgroup.feature.group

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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import kotlin.uuid.Uuid
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.launch

private val HomeworkOptions = listOf(true to "Сделал", false to "Не сделал")
private val HomeworkSwitchShape = RoundedCornerShape(50)
private val HomeworkSwitchOutline = Color(0xFFCBD5E1)
private val HomeworkSwitchColorAnimation = tween<Color>(durationMillis = 240, easing = FastOutSlowInEasing)

@Stable
internal class HomeworkDraft {
    var marks by mutableStateOf(persistentMapOf<String, Boolean>())
    var submissionId by mutableStateOf(Uuid.random().toString())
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
    onReview: (String, Map<String, Boolean>, () -> Unit) -> Unit,
    onSetStreak: (String, Int) -> Unit
) {
    val groupReady = state.isReadyFor(groupId)
    val streaks = state.streaks.takeIf { groupReady }
    val loadingStreaks = streaks == null && state.streakError == null
    val rankedStudents = streaks?.scores?.keys
    LaunchedEffect(rankedStudents) {
        if (rankedStudents != null) {
            draft.marks = draft.marks.mutate { it.keys.retainAll(rankedStudents) }
        }
    }
    val places = streaks?.places
    val students = remember(state.members, places) {
        if (places == null) emptyList() else state.members
            .filter { !it.isTeacher && it.userId in places }
            .sortedBy { places[it.userId] }
    }
    var editing by remember { mutableStateOf<GroupMember?>(null) }
    val ink = GlassInk
    val selectionColor = Color(0xFFDDE7FF)

    val itemSpacing = if (compact) 8.dp else 14.dp
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val total = rankedStudents?.size ?: 0
    val marked = rankedStudents.orEmpty().count { it in draft.marks }
    val allMarked = rankedStudents != null && draft.marks.keys == rankedStudents
    val showLoading = !groupReady || loadingStreaks || state.streakBusy
    val showError = groupReady && state.streakError != null
    val firstUnmarked = students.indexOfFirst { it.userId in rankedStudents.orEmpty() && it.userId !in draft.marks }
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
                            Text("Отметь, кто сделал ДЗ", color = GlassInk, fontWeight = FontWeight.Bold)
                            if (total > 0) {
                                Text("Отмечено $marked из $total", color = GlassMuted, fontSize = 14.sp)
                                LinearProgressIndicator(
                                    progress = { marked.toFloat() / total },
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                                    color = GlassAccent,
                                    trackColor = GlassAccent.copy(alpha = 0.12f)
                                )
                            }
                        }
                    }
                }
                if (students.isEmpty()) item(key = "empty", contentType = "empty") { Text(if (isTeacher) "В группе пока нет учеников" else "Твой стрик пока недоступен") }
                items(students, key = { "student:${it.userId}" }, contentType = { "streak" }) { student ->
                    val score = streaks.scores[student.userId]
                    val mark by remember(student.userId) {
                        derivedStateOf(structuralEqualityPolicy()) { draft.marks[student.userId] }
                    }
                    GroupRankingCard(
                        name = student.fullName,
                        place = streaks.places.getValue(student.userId),
                        score = score?.let { "🔥 $it" },
                        onClick = if (isTeacher) {
                            if (score != null && !state.streakBusy && state.streakError == null) {
                                { editing = student }
                            } else null
                        } else {
                            { onParticipantClick(student.userId) }
                        }
                    ) {
                        if (isTeacher) {
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                                    .clip(HomeworkSwitchShape)
                                    .border(1.dp, HomeworkSwitchOutline, HomeworkSwitchShape)
                                    .selectableGroup()
                            ) {
                                HomeworkOptions.forEachIndexed { index, (done, label) ->
                                    if (index > 0) VerticalDivider(thickness = 1.dp, color = HomeworkSwitchOutline)
                                    val selected = mark == done
                                    val backgroundColor by animateColorAsState(
                                        targetValue = if (selected) selectionColor else Color.White.copy(alpha = 0.5f),
                                        animationSpec = HomeworkSwitchColorAnimation,
                                        label = "Homework choice background"
                                    )
                                    val textColor by animateColorAsState(
                                        targetValue = if (selected) GlassAccent else ink,
                                        animationSpec = HomeworkSwitchColorAnimation,
                                        label = "Homework choice text"
                                    )
                                    Box(
                                        Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                                            .background(backgroundColor)
                                            .selectable(selected, enabled = !state.streakBusy, role = Role.RadioButton) {
                                                draft.marks = draft.marks.put(student.userId, done)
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!allMarked) {
                            Text(
                                "Осталось отметить: ${total - marked}. Выбери «Сделал» или «Не сделал» для каждого ученика, чтобы сохранить отметки.",
                                color = GlassMuted, fontSize = 14.sp, lineHeight = 20.sp
                            )
                            if (firstUnmarked >= 0) TextButton(
                                onClick = {
                                    // Heading and instructions precede the student rows; loading/error add one item each.
                                    val studentStart = 2 + (if (showLoading) 1 else 0) + (if (showError) 1 else 0)
                                    scope.launch { listState.animateScrollToItem(studentStart + firstUnmarked) }
                                },
                                enabled = !state.streakBusy,
                                colors = ButtonDefaults.textButtonColors(contentColor = GlassAccent)
                            ) { Text("Перейти к пропущенному") }
                        } else {
                            Text("Все ученики отмечены", color = GlassMuted, fontSize = 14.sp)
                        }
                        Button(
                            onClick = {
                                onReview(draft.submissionId, draft.marks) {
                                    draft.marks = persistentMapOf()
                                    draft.submissionId = Uuid.random().toString()
                                }
                            },
                            enabled = !state.streakBusy && state.streakError == null && allMarked,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White)
                        ) { Text("Сохранить отметки") }
                    }
                }
            }
        }
        if (onBack != null) {
            GlassBackButton(
                "К группе", onBack,
                Modifier.align(Alignment.TopStart).padding(
                    start = (if (compact) 16.dp else 24.dp) + 18.dp,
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
