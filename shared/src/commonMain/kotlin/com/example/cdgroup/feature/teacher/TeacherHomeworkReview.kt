package com.example.cdgroup.feature.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.FullscreenPhotoViewer
import com.example.cdgroup.feature.group.HomeworkAttempt
import com.example.cdgroup.feature.group.HomeworkAttemptContent
import com.example.cdgroup.feature.group.HomeworkFile
import com.example.cdgroup.feature.group.HomeworkFileLoader
import com.example.cdgroup.feature.group.HomeworkFilePreviewDialog
import com.example.cdgroup.feature.group.HomeworkPreviousAttempts
import com.example.cdgroup.feature.group.HomeworkReviewCommentLimit
import com.example.cdgroup.feature.group.HomeworkReviewStatus
import com.example.cdgroup.feature.group.HomeworkStatusBadge
import com.example.cdgroup.feature.group.HomeworkWorkButton
import com.example.cdgroup.feature.group.HomeworkWorkError
import com.example.cdgroup.feature.group.HomeworkWorkField
import com.example.cdgroup.feature.group.formatHomeworkDeadline
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.keyboardViewportPadding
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
    Rejected("Отклонено", HomeworkReviewStatus.Rejected),
    Missing("Не сдано", null)
}

private val TeacherHomeworkWork.studentName: String
    get() = student.fullName?.takeIf { it.isNotBlank() } ?: student.username ?: "Ученик"

@Composable
internal fun TeacherHomeworkReviewScreen(
    entry: TeacherHomeworkEntry,
    onLoadWorks: suspend () -> List<TeacherHomeworkWork>,
    onLoadHistory: suspend (String) -> List<HomeworkAttempt>,
    onLoadPhoto: suspend (String, String) -> Photo,
    onLoadFile: HomeworkFileLoader,
    onReview: suspend (HomeworkAttempt, Boolean, String) -> HomeworkAttempt,
    onAccepted: () -> Unit,
    onBack: () -> Unit
) {
    val active = LocalScreenActive.current
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()
    var queue by remember { mutableStateOf(emptyList<TeacherHomeworkWork>()) }
    var filter by rememberSaveable { mutableStateOf(WorkFilter.All.name) }
    val queueScroll = rememberLazyListState()
    var selectedStudent by rememberSaveable { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var viewingPhoto by remember { mutableStateOf<Photo?>(null) }
    var viewingFile by remember { mutableStateOf<Pair<HomeworkFile, ByteArray>?>(null) }
    val previewPhoto: (Photo) -> Unit = { viewingPhoto = it }
    val previewFile: (HomeworkFile, ByteArray) -> Unit = { file, bytes -> viewingFile = file to bytes }
    val selected = queue.firstOrNull { it.student.userId == selectedStudent }
    val attempt = selected?.attempt
    val previewing = viewingPhoto != null || viewingFile != null
    val goBack = {
        if (active && !saving && !previewing) {
            if (selectedStudent == null) onBack()
            else {
                selectedStudent = null
                saveError = null
            }
        }
    }
    BackHandler(onBack = goBack)

    LaunchedEffect(entry.assignment.messageId, retry) {
        loading = true
        loadError = false
        try {
            val works = onLoadWorks()
            queue = works
            if (works.none { it.student.userId == selectedStudent && it.attempt != null }) selectedStudent = null
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            loadError = true
        } finally {
            loading = false
        }
    }

    Box(
        Modifier.fillMaxSize().then(keyboardViewportPadding(active)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize()
                .statusBarsPadding().displayCutoutPadding().navigationBarsPadding().imePadding()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBackButton(
                    if (attempt == null) "К группе" else "К списку работ", goBack,
                    enabled = active && !saving && !previewing
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        if (attempt == null) "Работы учеников" else "Проверка работы",
                        fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.primaryText,
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
                    )
                    if (attempt != null) {
                        Text(
                            selected.studentName, color = colors.secondaryText, fontSize = 13.sp,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (attempt == null) {
                ReviewQueue(
                    entry, queue, WorkFilter.valueOf(filter), queueScroll, loading, loadError, active,
                    onFilter = { option ->
                        if (filter != option.name) {
                            filter = option.name
                            queueScroll.requestScrollToItem(0)
                        }
                    },
                    onRetry = { retry++ },
                    onOpen = { selectedStudent = it }
                )
            } else key(attempt.id) {
                val submit: (Boolean, String) -> Unit = { accept, comment ->
                    if (active && !saving && !loading && !loadError && !previewing) {
                        saving = true
                        saveError = null
                        scope.launch {
                            try {
                                val reviewed = onReview(attempt, accept, comment)
                                queue = queue.map { if (it.student.userId == reviewed.studentId) it.copy(attempt = reviewed) else it }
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
                ReviewWork(
                    entry, attempt, onLoadPhoto, previewPhoto, onLoadFile, previewFile,
                    onLoadHistory = { onLoadHistory(attempt.studentId) },
                    canReview = !loading && !loadError && attempt.status == HomeworkReviewStatus.Pending,
                    enabled = active && !previewing, loading = loading, loadError = loadError,
                    saving = saving, saveError = saveError, onRetry = { retry++ }, onReview = submit
                )
            }
        }
    }
    viewingPhoto?.let { photo -> FullscreenPhotoViewer(photo) { viewingPhoto = null } }
    viewingFile?.let { (file, bytes) -> HomeworkFilePreviewDialog(file, bytes) { viewingFile = null } }
}

@Composable
private fun ReviewQueue(
    entry: TeacherHomeworkEntry,
    works: List<TeacherHomeworkWork>,
    filter: WorkFilter,
    scroll: LazyListState,
    loading: Boolean,
    error: Boolean,
    enabled: Boolean,
    onFilter: (WorkFilter) -> Unit,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit
) {
    val colors = LocalAppColors.current
    val filtered = remember(works, filter) {
        works.filter { filter == WorkFilter.All || it.attempt?.status == filter.status }
            .sortedWith(compareBy({ it.attempt?.status != HomeworkReviewStatus.Pending }, { it.studentName }))
    }
    LazyColumn(
        Modifier.fillMaxSize(), state = scroll,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "assignment") { ReviewAssignment(entry) }
        if (!loading && !error && works.isNotEmpty()) {
            item(key = "filters") {
                Column(Modifier.padding(top = 6.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    .selectable(filter == option, enabled = enabled, role = Role.Tab) { onFilter(option) }
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                color = if (filter == option) colors.teacherText else colors.primaryText,
                                fontSize = 13.sp, fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
        when {
            loading -> item { ReviewCard { Text("Загружаем работы…", color = colors.secondaryText) } }
            error -> item { ReviewCard { HomeworkWorkButton("Повторить загрузку", onRetry, enabled = enabled) } }
            works.isEmpty() -> item { ReviewCard { Text("В группе пока нет учеников", color = colors.secondaryText) } }
            filtered.isEmpty() -> item { ReviewCard { Text("В этом статусе пока нет работ", color = colors.secondaryText) } }
            else -> items(filtered, key = { "student/${it.student.userId}" }) { work ->
                val click = if (work.attempt == null) Modifier else Modifier.clickable(enabled = enabled, role = Role.Button) {
                    onOpen(work.student.userId)
                }
                Row(
                    Modifier.fillMaxWidth().glassCard(18.dp, opacity = 0.82f).then(click)
                        .heightIn(min = 62.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        work.studentName, Modifier.weight(1f), color = colors.primaryText,
                        fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    HomeworkStatusBadge(work.attempt?.status)
                    if (work.attempt != null) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = colors.secondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ReviewWork(
    entry: TeacherHomeworkEntry,
    attempt: HomeworkAttempt,
    onLoadPhoto: suspend (String, String) -> Photo,
    onPreviewPhoto: (Photo) -> Unit,
    onLoadFile: HomeworkFileLoader,
    onPreviewFile: (HomeworkFile, ByteArray) -> Unit,
    onLoadHistory: suspend () -> List<HomeworkAttempt>,
    canReview: Boolean,
    enabled: Boolean,
    loading: Boolean,
    loadError: Boolean,
    saving: Boolean,
    saveError: String?,
    onRetry: () -> Unit,
    onReview: (Boolean, String) -> Unit
) {
    val colors = LocalAppColors.current
    val commentCard = remember { BringIntoViewRequester() }
    var comment by rememberSaveable { mutableStateOf("") }
    var returning by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(returning, canReview) {
        if (returning && canReview) commentCard.bringIntoView()
    }
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ReviewAssignment(entry)
        ReviewCard {
            Text("Ответ ученика", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            HomeworkAttemptContent(
                attempt, onLoadPhoto, onPreviewPhoto, onLoadFile, onPreviewFile, compactAttachments = true
            )
            HomeworkPreviousAttempts(
                attempt, onLoadPhoto, onPreviewPhoto, onLoadFile, onPreviewFile,
                compactAttachments = true, onLoad = onLoadHistory
            )
        }
        if (canReview) {
            ReviewCard(Modifier.bringIntoViewRequester(commentCard)) {
                Text(
                    if (returning) "Что нужно исправить" else "Комментарий к проверке",
                    color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                )
                CompositionLocalProvider(LocalScreenActive provides enabled) {
                    HomeworkWorkField(
                        if (returning) "Напиши, что нужно исправить" else "Комментарий по желанию",
                        comment, { comment = it }, HomeworkReviewCommentLimit,
                        enabled = enabled && !saving, minLines = 2, placeholderOnly = true
                    )
                }
            }
        }
    }
    if (canReview || loading || loadError || saveError != null) {
        HorizontalDivider(color = colors.cardBorder)
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            saveError?.let { HomeworkWorkError(it) }
            if (loading) Text("Обновляем ответ…", color = colors.secondaryText, fontSize = 13.sp)
            if (loadError) HomeworkWorkButton("Обновить ответ", onRetry, Modifier.fillMaxWidth(), enabled = enabled)
            if (canReview) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeworkWorkButton(
                        if (returning) "Отмена" else "На доработку",
                        { returning = !returning }, Modifier.weight(1f).heightIn(min = 48.dp),
                        enabled = enabled && !saving
                    )
                    HomeworkWorkButton(
                        when {
                            saving -> "Сохраняем…"
                            returning -> "Вернуть работу"
                            else -> "Принять работу"
                        },
                        { onReview(!returning, comment.trim()) }, Modifier.weight(1f).heightIn(min = 48.dp),
                        primary = true, enabled = enabled && !saving && (!returning || comment.isNotBlank())
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewAssignment(entry: TeacherHomeworkEntry) {
    val colors = LocalAppColors.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflowed by remember { mutableStateOf(false) }
    ReviewCard {
        Text("Задание", color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Опубликовано ${formatHomeworkDeadline(entry.postedAt)} МСК", color = colors.secondaryText, fontSize = 12.sp)
            entry.assignment.dueAt?.let {
                Text("Срок до ${formatHomeworkDeadline(it)} МСК", color = colors.secondaryText, fontSize = 12.sp)
            }
        }
        if (entry.assignment.content.isNotBlank()) {
            Text(
                entry.assignment.content, color = colors.primaryText, fontSize = 14.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflowed = it.hasVisualOverflow }
            )
            if (expanded || overflowed) {
                HomeworkWorkButton(if (expanded) "Свернуть" else "Показать полностью", { expanded = !expanded })
            }
        }
    }
}

@Composable
private fun ReviewCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().glassCard(24.dp, opacity = 0.82f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}
