package com.example.cdgroup.feature.group

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.key
import com.example.cdgroup.feature.teacher.TeacherHomeworkEntry
import com.example.cdgroup.feature.student.prepareHomeworkPresentation
import kotlinx.datetime.TimeZone
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlin.time.Instant
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.GroupRules
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_warning
import org.jetbrains.compose.resources.painterResource
import com.example.cdgroup.feature.student.HomeworkContent
import com.example.cdgroup.feature.teacher.TeacherHomeworkState
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.GlassRefreshButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.time.Clock

private val HomeworkActionShape = RoundedCornerShape(16.dp)
private val HomeworkActionPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
private val HomeworkSecondaryBackground = Color(0xFFF1F5F9)
private val HomeworkSecondaryText = Color(0xFF475569)
private val HomeworkDisabledBackground = Color(0xFFE2E8F0)

internal const val HomeworkArchiveRetentionNotice =
    "В архиве хранятся три предыдущих задания. Более старые задания и ответы удаляются."

@Composable
internal fun HomeworkArchiveNoticeDialog(onAcknowledge: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    GlassDialog(
        onDismissRequest = onDismiss,
        maxWidth = 400.dp,
        backgroundOpacity = 0.97f,
        backgroundBaseColor = if (colors.isDark) colors.dialogSurface else HomeworkSecondaryBackground
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HomeworkWarningIcon()
            Text("Архив домашних заданий", color = colors.primaryText, fontSize = 22.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                "В архиве остаются три предыдущих задания. При публикации нового задания более старые удаляются вместе с ответами и результатами проверки.",
                color = colors.secondaryText, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center
            )
            RoundedButton(
                onClick = onAcknowledge,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = HomeworkActionShape,
                colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White)
            ) { Text("Понятно", fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun HomeworkWarningIcon() {
    val dark = LocalAppColors.current.isDark
    val fill = if (dark) Color(0xFFF87171).copy(alpha = 0.16f) else Color(0xFFFFE9E6)
    Box(Modifier.size(52.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(Res.drawable.ic_warning), null, tint = if (dark) Color(0xFFF87171) else Color(0xFFB3261E))
    }
}

@Composable
internal fun GroupHomeworkSection(
    source: GroupHomeworkSource?,
    homework: TeacherHomeworkState,
    published: Boolean,
    onCreate: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: (() -> Unit) -> Unit,
    studentCount: Int,
    onReview: (TeacherHomeworkEntry) -> Unit,
    onEdit: (TeacherHomeworkEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().glassCard(20.dp, opacity = 0.65f).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Домашние задания", Modifier.weight(1f), color = GlassInk,
                fontSize = 18.sp, fontWeight = FontWeight.Bold
            )
            GlassRefreshButton("Обновить задание", homework.loading, onRefresh)
        }
        if (source == GroupHomeworkSource.Manual) {
            val shape = RoundedCornerShape(14.dp)
            RoundedButton(
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White)
            ) { Text("Задать домашнее задание") }
        }
        HorizontalDivider(color = GlassMuted.copy(alpha = 0.14f))
        if (source == GroupHomeworkSource.Unavailable) {
            TextButton(onClick = onRetry) {
                Text("Не удалось загрузить способ публикации. Повторить", color = GlassAccent)
            }
        }
        when {
            homework.loading && homework.current == null -> CircularProgressIndicator(color = GlassAccent)
            homework.error && homework.current == null -> TextButton(onClick = { onRefresh {} }) {
                Text("Не удалось загрузить задания. Повторить", color = GlassAccent)
            }
            homework.current == null -> Text("Пока нет заданий", color = GlassMuted, fontSize = 14.sp)
            else -> {
                val entry = homework.current
                val assignment = entry.assignment
                Column(Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = published,
                        enter = fadeIn(tween(200)) + expandVertically(tween(200), expandFrom = Alignment.Top),
                        exit = fadeOut(tween(250)) + shrinkVertically(tween(250), shrinkTowards = Alignment.Top)
                    ) {
                        Text(
                            "Задание опубликовано", Modifier.padding(bottom = 12.dp),
                            color = GlassMuted, fontSize = 14.sp
                        )
                    }
                    HomeworkContent(
                        assignment, postedAt = entry.postedAt,
                        compactDiscord = true, current = true, showDeadline = false,
                        headerAction = if (assignment.discordUrl == null) ({
                            val colors = LocalAppColors.current
                            RoundedButton(
                                onClick = { onEdit(entry) },
                                modifier = Modifier.size(32.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.subtleFill, contentColor = colors.secondaryText
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(Icons.Outlined.Edit, "Редактировать текст задания", Modifier.size(18.dp))
                            }
                        }) else null,
                        afterDetails = {
                            val groupId = homework.groupId
                            if (groupId != null) {
                                key(groupId, assignment.messageId) {
                                    HomeworkDeadlineControl(groupId, assignment.messageId, assignment.dueAt) { onRefresh {} }
                                }
                            } else {
                                assignment.dueAt?.let {
                                    Text("До ${formatHomeworkDeadline(it)} (МСК)", color = GlassMuted, fontSize = 13.sp)
                                }
                            }
                            if (assignment.acceptsSubmissions) {
                                HomeworkReviewButton(entry, studentCount, onReview, fullWidth = true)
                            }
                        }
                    )
                }
                if (homework.error) {
                    TextButton(onClick = { onRefresh {} }) {
                        Text("Не удалось обновить задания. Повторить", color = GlassAccent)
                    }
                }
                if (homework.archive.isNotEmpty()) {
                    HorizontalDivider(color = GlassMuted.copy(alpha = 0.14f))
                    key(homework.groupId) { PreviousHomework(homework.archive, studentCount, onReview, onEdit) }
                }
            }
        }
    }
}

@Composable
private fun PreviousHomework(
    archive: List<TeacherHomeworkEntry>,
    studentCount: Int,
    onReview: (TeacherHomeworkEntry) -> Unit,
    onEdit: (TeacherHomeworkEntry) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "PreviousHomeworkChevron"
    )
    val timeZone = TimeZone.currentSystemDefault()
    // Retain parsed links and formatted dates while AnimatedVisibility disposes hidden content.
    val accent = GlassAccent
    val presentations = remember(archive, timeZone, accent) {
        archive.map { entry ->
            entry to prepareHomeworkPresentation(entry.assignment, entry.postedAt, timeZone, accent)
        }
    }
    // Keep spacing inside AnimatedVisibility so it collapses along with the content.
    Column(Modifier.fillMaxWidth()) {
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                stateDescription = if (expanded) "Развёрнуто" else "Свёрнуто"
            },
            contentPadding = PaddingValues(horizontal = 0.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = GlassAccent)
        ) {
            Text("Предыдущие задания", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            // Read animation state during drawing, without recomposing the card each frame.
            Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.graphicsLayer { rotationZ = rotation.value })
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(200), expandFrom = Alignment.Top) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200), shrinkTowards = Alignment.Top) + fadeOut(tween(200))
        ) {
            Column(
                Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(HomeworkArchiveRetentionNotice, color = GlassMuted, fontSize = 13.sp)
                presentations.forEach { (entry, presentation) ->
                    key(entry.assignment.messageId) {
                        HorizontalDivider(color = GlassMuted.copy(alpha = 0.14f))
                        HomeworkContent(
                            entry.assignment, postedAt = entry.postedAt, compactDiscord = true,
                            presentation = presentation
                        )
                        if (entry.assignment.acceptsSubmissions) HomeworkReviewButton(entry, studentCount, onReview)
                        if (entry.assignment.discordUrl == null) {
                            HomeworkWorkButton("Редактировать текст", { onEdit(entry) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeworkReviewButton(
    entry: TeacherHomeworkEntry,
    studentCount: Int,
    onReview: (TeacherHomeworkEntry) -> Unit,
    fullWidth: Boolean = false
) {
    val label = "Работы учеников · ${entry.submitted} из $studentCount"
    if (!fullWidth) {
        HomeworkWorkButton(label, onClick = { onReview(entry) })
        return
    }

    val colors = LocalAppColors.current
    val accent = colors.accentBlue
    RoundedButton(
        onClick = { onReview(entry) },
        modifier = Modifier.fillMaxWidth().height(46.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = accent.copy(alpha = 0.14f),
            contentColor = if (colors.isDark) Color(0xFF93C5FD) else accent
        ),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        Icon(Icons.AutoMirrored.Rounded.List, null, Modifier.size(20.dp))
        Text(
            label, Modifier.weight(1f).padding(horizontal = 8.dp),
            fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp))
    }
}

@Composable
internal fun GroupHomeworkEditor(
    publishing: Boolean,
    error: Boolean,
    pending: HomeworkPublication?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onPublish: (String, Instant?) -> Unit
) {
    val colors = LocalAppColors.current
    var content by rememberSaveable { mutableStateOf(pending?.content.orEmpty()) }
    var deadlineMillis by rememberSaveable { mutableStateOf(pending?.deadline?.toEpochMilliseconds()) }
    val deadline = pending?.deadline ?: deadlineMillis?.let(Instant::fromEpochMilliseconds)
    val editable = !publishing && pending == null
    var choosingDeadline by rememberSaveable { mutableStateOf(false) }
    var deadlineExpired by rememberSaveable { mutableStateOf(false) }
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val requestDismiss = {
        if (!publishing) {
            if (pending == null && (content.isNotEmpty() || deadline != null)) confirmingDiscard = true else onDismiss()
        }
    }
    val updateDeadline: (Instant?) -> Unit = {
        deadlineMillis = it?.toEpochMilliseconds()
        deadlineExpired = false
        if (error) onEdit()
    }
    val updateContent: (String) -> Unit = {
        if (it.length <= GroupRules.homeworkMaxLength) {
            content = it
            if (error) onEdit()
        }
    }
    if (choosingDeadline) {
        HomeworkDeadlineDialog(
            deadline,
            onDismiss = { choosingDeadline = false },
            canClear = deadline != null
        ) {
            updateDeadline(it)
            choosingDeadline = false
        }
        return
    }
    Box(Modifier.fillMaxSize().imePadding()) {
        GlassDialog(
            onDismissRequest = {
                if (confirmingDiscard) confirmingDiscard = false else requestDismiss()
            },
            dismissEnabled = !publishing,
            maxWidth = 460.dp,
            backgroundOpacity = 0.97f,
            backgroundBaseColor = if (colors.isDark) colors.dialogSurface else HomeworkSecondaryBackground
        ) {
            if (confirmingDiscard) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HomeworkWarningIcon()
                    Text("Сбросить черновик?", color = GlassInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Задание ещё не опубликовано. Если закрыть окно, введённый текст будет удалён.",
                        color = GlassMuted, fontSize = 15.sp, lineHeight = 22.sp
                    )
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RoundedButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            shape = HomeworkActionShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFFE9E6), contentColor = Color(0xFFB3261E)
                            )
                        ) { Text("Сбросить черновик") }
                        RoundedButton(
                            onClick = { confirmingDiscard = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = HomeworkActionShape,
                            colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White)
                        ) { Text("Продолжить редактирование") }
                    }
                }
            } else {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Новое домашнее задание", color = GlassInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    PlatformTextField(
                        value = content, onValueChange = updateContent, label = "Текст задания",
                        modifier = Modifier.fillMaxWidth(), enabled = editable,
                        singleLine = false, minLines = 4, maxLength = GroupRules.homeworkMaxLength,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    ) {
                        OutlinedTextField(
                            value = content,
                            onValueChange = updateContent,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Текст задания") },
                            enabled = editable,
                            minLines = 4,
                            maxLines = 8,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = GlassInk,
                                unfocusedTextColor = GlassInk,
                                disabledTextColor = GlassInk,
                                focusedBorderColor = GlassAccent,
                                unfocusedBorderColor = Color(0xFF8291A8),
                                focusedLabelColor = GlassAccent,
                                unfocusedLabelColor = colors.secondaryText,
                                disabledLabelColor = colors.secondaryText,
                                cursorColor = GlassAccent
                            )
                        )
                    }
                    HomeworkDeadlineSelector(
                        deadline = deadline,
                        enabled = editable,
                        onOpen = { choosingDeadline = true },
                        onClear = { updateDeadline(null) }
                    )
                    if (deadlineExpired) {
                        Text("Срок уже прошёл. Выбери новую дату или сбрось срок.", color = MaterialTheme.colorScheme.error)
                    }
                    if (!publishing && pending != null) {
                        Text("Результат публикации неизвестен. Повтори запрос, чтобы проверить его.", color = MaterialTheme.colorScheme.error)
                    } else if (error) {
                        Text("Не удалось опубликовать задание. Проверь текст и срок.", color = MaterialTheme.colorScheme.error)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        RoundedButton(
                            onClick = requestDismiss,
                            enabled = !publishing,
                            shape = HomeworkActionShape,
                            contentPadding = HomeworkActionPadding,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.subtleFill,
                                contentColor = if (colors.isDark) Color(0xFFE2E8F0) else HomeworkSecondaryText,
                                disabledContainerColor = colors.subtleFill,
                                disabledContentColor = GlassMuted
                            )
                        ) { Text("Отмена") }
                        RoundedButton(
                            onClick = {
                                if (pending != null || deadline == null || deadline > Clock.System.now()) {
                                    onPublish(pending?.content ?: content, deadline)
                                } else deadlineExpired = true
                            },
                            enabled = !publishing && (pending != null || content.isNotBlank() && !deadlineExpired),
                            shape = HomeworkActionShape,
                            contentPadding = HomeworkActionPadding,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlassAccent,
                                contentColor = Color.White,
                                disabledContainerColor = if (colors.isDark) Color.White.copy(alpha = 0.06f) else HomeworkDisabledBackground,
                                disabledContentColor = if (colors.isDark) Color(0xFF64748B) else HomeworkSecondaryText
                            )
                        ) {
                            Text(when {
                                publishing -> "Публикуем…"
                                pending != null -> "Проверить публикацию"
                                else -> "Опубликовать"
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditHomeworkContentDialog(
    entry: TeacherHomeworkEntry,
    onSave: suspend (String) -> Unit,
    onDismiss: () -> Unit,
    onConflict: () -> Unit
) {
    val original = entry.assignment.content
    var content by rememberSaveable(entry.assignment.messageId) { mutableStateOf(original) }
    var saving by remember { mutableStateOf(false) }
    var conflict by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    HomeworkWorkDialog("Редактировать задание", onDismiss, busy = saving) {
        HomeworkWorkField("Текст задания", content, { content = it }, GroupRules.homeworkMaxLength, !saving, minLines = 4)
        error?.let { HomeworkWorkError(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeworkWorkButton("Отмена", onDismiss, Modifier.weight(1f), enabled = !saving)
            HomeworkWorkButton(
                if (saving) "Сохраняем…" else "Сохранить",
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            onSave(content)
                            onDismiss()
                        } catch (cause: CancellationException) {
                            throw cause
                        } catch (cause: Exception) {
                            conflict = (cause as? PostgrestRestException)?.code == "PT409"
                            if (conflict) {
                                error = "Задание изменилось или удалено. Открой его заново, чтобы увидеть актуальный текст."
                                onConflict()
                            } else {
                                error = "Не удалось сохранить текст. Попробуй ещё раз."
                            }
                        } finally {
                            saving = false
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                primary = true,
                enabled = !saving && !conflict && content.isNotBlank() && content.trim() != original
            )
        }
    }
}
