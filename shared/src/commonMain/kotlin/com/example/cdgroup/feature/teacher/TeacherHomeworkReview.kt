package com.example.cdgroup.feature.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.FullscreenPhotoViewer
import com.example.cdgroup.feature.group.HomeworkAttempt
import com.example.cdgroup.feature.group.HomeworkFile
import com.example.cdgroup.feature.group.HomeworkFilePreviewDialog
import com.example.cdgroup.feature.group.HomeworkAttemptContent
import com.example.cdgroup.feature.group.HomeworkPreviousAttempts
import com.example.cdgroup.feature.group.HomeworkReviewCommentLimit
import com.example.cdgroup.feature.group.HomeworkReviewStatus
import com.example.cdgroup.feature.group.HomeworkStatusBadge
import com.example.cdgroup.feature.group.HomeworkWorkButton
import com.example.cdgroup.feature.group.HomeworkWorkDialog
import com.example.cdgroup.feature.group.HomeworkWorkError
import com.example.cdgroup.feature.group.HomeworkWorkField
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.ui.navigation.LocalScreenActive
import com.example.cdgroup.ui.theme.LocalAppColors
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class WorkFilter(val label: String, val status: HomeworkReviewStatus?) {
    All("Все", null),
    Pending("На проверке", HomeworkReviewStatus.Pending),
    Accepted("Принято", HomeworkReviewStatus.Accepted),
    Returned("На доработку", HomeworkReviewStatus.Returned),
    Missing("Не сдано", null)
}

private val TeacherHomeworkWork.studentName: String
    get() = student.fullName?.takeIf { it.isNotBlank() } ?: student.username ?: "Ученик"

@Composable
internal fun TeacherHomeworkReviewDialog(
    groupId: String,
    entry: TeacherHomeworkEntry,
    viewModel: TeacherHomeworkViewModel,
    onAccepted: () -> Unit,
    onDismiss: () -> Unit
) {
    val messageId = entry.assignment.messageId
    val scope = rememberCoroutineScope()
    var queue by remember { mutableStateOf<List<TeacherHomeworkWork>?>(null) }
    var filter by remember { mutableStateOf(WorkFilter.All) }
    var selectedStudent by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var viewingPhoto by remember { mutableStateOf<Photo?>(null) }
    val previewPhoto: (Photo) -> Unit = { viewingPhoto = it }
    var viewingFile by remember { mutableStateOf<Pair<HomeworkFile, ByteArray>?>(null) }
    val previewFile: (HomeworkFile, ByteArray) -> Unit = { file, bytes -> viewingFile = file to bytes }
    val selected = queue?.firstOrNull { it.student.userId == selectedStudent }
    val attempt = selected?.attempt
    val colors = LocalAppColors.current
    val goBack = {
        if (selectedStudent == null) onDismiss()
        else {
            selectedStudent = null
            saveError = null
        }
    }

    LaunchedEffect(groupId, messageId, retry) {
        loading = true
        loadError = false
        try {
            queue = viewModel.work(groupId, messageId)
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            loadError = true
        } finally {
            loading = false
        }
    }

    HomeworkWorkDialog(selected?.studentName ?: "Работы учеников", goBack, saving) {
        if (selected == null || attempt == null) {
            val works = queue.orEmpty()
            when {
                loading -> Text("Загружаем работы…", color = colors.secondaryText)
                loadError -> HomeworkWorkButton("Повторить загрузку", onClick = { retry++ })
                works.isEmpty() -> Text("В группе пока нет учеников", color = colors.secondaryText)
                else -> {
                    Text("Сдали ${works.count { it.attempt != null }} из ${works.size}", color = colors.secondaryText, fontSize = 14.sp)
                    FlowRow(
                        Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WorkFilter.entries.forEach { option ->
                            val shape = RoundedCornerShape(12.dp)
                            Text(
                                option.label,
                                Modifier.clip(shape)
                                    .background(if (filter == option) colors.teacherFill else colors.subtleFill)
                                    .border(1.dp, if (filter == option) colors.accentBlue else colors.cardBorder, shape)
                                    .selectable(filter == option, role = Role.Tab) { filter = option }
                                    .padding(horizontal = 9.dp, vertical = 8.dp),
                                color = if (filter == option) colors.teacherText else colors.primaryText,
                                fontSize = 12.sp, fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    val filtered = remember(works, filter) {
                        works.filter { filter == WorkFilter.All || it.attempt?.status == filter.status }
                            .sortedWith(compareBy({ it.attempt?.status != HomeworkReviewStatus.Pending }, { it.studentName }))
                    }
                    if (filtered.isEmpty()) Text("В этом статусе пока нет работ", color = colors.secondaryText)
                    else LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.student.userId }) { work ->
                            val shape = RoundedCornerShape(14.dp)
                            val click = if (work.attempt == null) Modifier else Modifier.clickable(role = Role.Button) {
                                selectedStudent = work.student.userId
                            }
                            Row(
                                Modifier.fillMaxWidth().clip(shape).background(colors.subtleFill)
                                    .border(1.dp, colors.cardBorder, shape).then(click).padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(work.studentName, Modifier.weight(1f), color = colors.primaryText, fontSize = 14.sp)
                                HomeworkStatusBadge(work.attempt?.status)
                            }
                        }
                    }
                }
            }
            HomeworkWorkButton("Закрыть", goBack, Modifier.fillMaxWidth())
        } else {
            HomeworkAttemptContent(attempt, viewModel::homeworkPhoto, previewPhoto, viewModel::homeworkFile, previewFile)
            HomeworkPreviousAttempts(attempt, viewModel::homeworkPhoto, previewPhoto, viewModel::homeworkFile, previewFile) {
                viewModel.history(groupId, messageId, attempt.studentId)
            }
            saveError?.let { HomeworkWorkError(it) }
            if (loading || loadError) {
                if (loadError) HomeworkWorkButton("Обновить ответ", onClick = { retry++ })
            } else if (attempt.status == HomeworkReviewStatus.Pending) {
                CompositionLocalProvider(LocalScreenActive provides (LocalScreenActive.current && viewingPhoto == null && viewingFile == null)) {
                    TeacherHomeworkReviewForm(attempt, saving) { accept, comment ->
                        if (!saving) {
                            saving = true
                            saveError = null
                            scope.launch {
                                try {
                                    val reviewed = viewModel.review(attempt, accept, comment)
                                    queue = queue?.map { if (it.student.userId == reviewed.studentId) it.copy(attempt = reviewed) else it }
                                    if (reviewed.status == HomeworkReviewStatus.Accepted) onAccepted()
                                } catch (cause: CancellationException) {
                                    throw cause
                                } catch (cause: PostgrestRestException) {
                                    if (cause.code == "PT409") {
                                        saveError = "Ответ изменился. Проверь обновлённую версию перед решением."
                                        loading = true
                                        retry++
                                    } else saveError = "Не удалось сохранить проверку. Попробуй ещё раз."
                                } catch (_: Exception) {
                                    saveError = "Не удалось сохранить проверку. Попробуй ещё раз."
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    }
                }
            }
            HomeworkWorkButton("К списку работ", goBack, Modifier.fillMaxWidth(), enabled = !saving)
        }
    }
    viewingPhoto?.let { photo -> FullscreenPhotoViewer(photo) { viewingPhoto = null } }
    viewingFile?.let { (file, bytes) -> HomeworkFilePreviewDialog(file, bytes) { viewingFile = null } }
}

@Composable
private fun TeacherHomeworkReviewForm(
    attempt: HomeworkAttempt,
    saving: Boolean,
    onReview: (Boolean, String) -> Unit
) {
    var comment by remember(attempt.id) { mutableStateOf("") }
    var requestingReturn by remember(attempt.id) { mutableStateOf(false) }
    HomeworkWorkField(
        if (requestingReturn) "Что нужно исправить" else "Комментарий",
        comment, { comment = it }, HomeworkReviewCommentLimit, !saving, minLines = 2
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (requestingReturn) {
            HomeworkWorkButton("Назад", { requestingReturn = false }, Modifier.weight(1f), enabled = !saving)
            HomeworkWorkButton(
                if (saving) "Сохраняем…" else "Вернуть",
                { onReview(false, comment.trim()) }, Modifier.weight(1f),
                primary = true, enabled = !saving && comment.isNotBlank()
            )
        } else {
            HomeworkWorkButton("На доработку", { requestingReturn = true }, Modifier.weight(1f), enabled = !saving)
            HomeworkWorkButton(
                if (saving) "Сохраняем…" else "Принять",
                { onReview(true, comment.trim()) }, Modifier.weight(1f), primary = true, enabled = !saving
            )
        }
    }
}
