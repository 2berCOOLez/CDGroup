package com.example.cdgroup.feature.student

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.FullscreenPhotoViewer
import com.example.cdgroup.feature.group.HomeworkAnswerLimit
import com.example.cdgroup.feature.group.HomeworkAnswerPhoto
import com.example.cdgroup.feature.group.HomeworkAnswerPhotoByteLimit
import com.example.cdgroup.feature.group.HomeworkAnswerPhotoLimit
import com.example.cdgroup.feature.group.HomeworkAnswerPhotoMaxSide
import com.example.cdgroup.feature.group.HomeworkAnswerUrlLimit
import com.example.cdgroup.feature.group.HomeworkAttempt
import com.example.cdgroup.feature.group.HomeworkAttemptContent
import com.example.cdgroup.feature.group.HomeworkFile
import com.example.cdgroup.feature.group.HomeworkFileAttachments
import com.example.cdgroup.feature.group.HomeworkFileCount
import com.example.cdgroup.feature.group.HomeworkFileDraft
import com.example.cdgroup.feature.group.HomeworkFileLoader
import com.example.cdgroup.feature.group.HomeworkFileMiB
import com.example.cdgroup.feature.group.HomeworkFilePreviewDialog
import com.example.cdgroup.feature.group.HomeworkFilesTotalBytes
import com.example.cdgroup.feature.group.HomeworkFilesTotalMiB
import com.example.cdgroup.feature.group.rememberHomeworkFilePicker
import com.example.cdgroup.feature.group.HomeworkPhotoThumbnails
import com.example.cdgroup.feature.group.HomeworkPreviousAttempts
import com.example.cdgroup.feature.group.HomeworkReviewStatus
import com.example.cdgroup.feature.group.HomeworkWorkButton
import com.example.cdgroup.feature.group.HomeworkWorkError
import com.example.cdgroup.feature.group.formatHomeworkDeadline
import com.example.cdgroup.feature.group.isValidHomeworkAnswerUrl
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.platform.rememberPhotoPicker
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.NativeFieldAppearance
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.PlatformTextFieldFocusRequester
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.keyboardViewportPadding
import com.example.cdgroup.ui.navigation.LocalScreenActive
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.datetime.TimeZone
import kotlin.uuid.Uuid

private val SubmissionControlShape = RoundedCornerShape(16.dp)

@Composable
internal fun StudentHomeworkSubmissionScreen(
    opened: StudentHomeworkSubmissionTarget,
    current: StudentHomeworkSubmissionTarget?,
    busy: Boolean,
    canSave: Boolean,
    error: String?,
    onBack: () -> Unit,
    onHistory: suspend () -> List<HomeworkAttempt>,
    onLoadPhoto: suspend (String, String) -> Photo,
    onLoadFile: HomeworkFileLoader,
    onSave: (String, String, String, List<HomeworkAnswerPhoto>, List<HomeworkFileDraft>) -> Unit
) {
    val colors = LocalAppColors.current
    val active = LocalScreenActive.current
    val assignment = current ?: opened
    val attempt = assignment.attempt
    val changed = current != null && attempt != opened.attempt
    val editable = current?.assignment?.acceptsSubmissions == true && !changed &&
        (attempt == null || attempt.status == HomeworkReviewStatus.Pending || attempt.status == HomeworkReviewStatus.Returned)
    val editing = attempt?.status == HomeworkReviewStatus.Pending
    val highlightFeedback = attempt != null && attempt.comment.isNotBlank() &&
        (attempt.status == HomeworkReviewStatus.Returned || attempt.status == HomeworkReviewStatus.Rejected)
    var answer by rememberSaveable { mutableStateOf(opened.attempt?.answer.orEmpty()) }
    var url by rememberSaveable { mutableStateOf(opened.attempt?.url.orEmpty()) }
    val initialPhotos = remember(opened) { opened.attempt?.photoIds.orEmpty().map { HomeworkAnswerPhoto(it) } }
    var photos by remember(opened) { mutableStateOf(initialPhotos) }
    var photoProcessing by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var viewingPhoto by remember { mutableStateOf<Photo?>(null) }
    val previewPhoto: (Photo) -> Unit = { viewingPhoto = it }
    val pickPhoto = rememberPhotoPicker(HomeworkAnswerPhotoMaxSide, onProcessing = { photoProcessing = it }) { bytes ->
        if (editable && photos.size < HomeworkAnswerPhotoLimit) {
            photoError = when {
                bytes == null -> "Не удалось открыть фото. Выбери другое."
                bytes.size > HomeworkAnswerPhotoByteLimit -> "Фото слишком большое. Выбери другое."
                else -> {
                    photos = photos + HomeworkAnswerPhoto(Uuid.random().toString(), Photo(bytes))
                    null
                }
            }
        }
    }
    val initialFiles = remember(opened) { opened.attempt?.files.orEmpty().map { HomeworkFileDraft(it) } }
    var files by remember(opened) { mutableStateOf(initialFiles) }
    var filesProcessing by remember { mutableStateOf(false) }
    var fileError by remember { mutableStateOf(false) }
    var viewingFile by remember { mutableStateOf<Pair<HomeworkFile, ByteArray>?>(null) }
    val previewFile: (HomeworkFile, ByteArray) -> Unit = { file, bytes -> viewingFile = file to bytes }
    val remainingFileBytes = HomeworkFilesTotalBytes - files.sumOf { it.info.size }
    val pickFiles = rememberHomeworkFilePicker(
        slots = HomeworkFileCount - files.size,
        remainingBytes = remainingFileBytes,
        onProcessing = { filesProcessing = it }
    ) { selection ->
        if (editable) {
            files = files + selection.files.map {
                HomeworkFileDraft(HomeworkFile(Uuid.random().toString(), it.name, it.bytes.size), it.bytes)
            }
            fileError = selection.skipped
        }
    }
    var linkOpen by rememberSaveable { mutableStateOf(url.isNotBlank()) }
    val requestId = rememberSaveable { Uuid.random().toString() }
    val validUrl = isValidHomeworkAnswerUrl(url)
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val back = {
        if (!busy) {
            when {
                confirmingDiscard -> confirmingDiscard = false
                answer != opened.attempt?.answer.orEmpty() || url != opened.attempt?.url.orEmpty() ||
                    photos != initialPhotos || photoProcessing || files != initialFiles || filesProcessing ->
                    confirmingDiscard = true
                else -> onBack()
            }
        }
    }
    BackHandler(onBack = back)

    Box(
        Modifier.fillMaxSize().then(keyboardViewportPadding(active)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize()
                .statusBarsPadding().displayCutoutPadding().navigationBarsPadding().imePadding()
        ) {
            SubmissionHeader(
                title = when {
                    current == null -> "Задание недоступно"
                    changed -> "Ответ обновился"
                    attempt == null -> "Сдача задания"
                    editable -> "Изменение ответа"
                    else -> "Ответ на задание"
                },
                status = attempt?.status,
                backEnabled = !busy,
                onBack = back
            )

            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SubmissionContext(assignment, attempt?.takeIf { highlightFeedback })
                if (editable) {
                    CompositionLocalProvider(LocalScreenActive provides (active && viewingPhoto == null && viewingFile == null)) {
                        SubmissionEditor(
                            answer = answer,
                            onAnswerChange = { answer = it },
                            url = url,
                            onUrlChange = { url = it },
                            linkOpen = linkOpen,
                            onAddLink = { linkOpen = true },
                            onRemoveLink = {
                                url = ""
                                linkOpen = false
                            },
                            validUrl = validUrl,
                            enabled = !busy && !confirmingDiscard,
                            photoCount = photos.size,
                            photoProcessing = photoProcessing,
                            onAddPhoto = {
                                photoError = null
                                pickPhoto()
                            },
                            fileCount = files.size,
                            addFileEnabled = !filesProcessing && files.size < HomeworkFileCount && remainingFileBytes > 0,
                            onAddFile = {
                                fileError = false
                                pickFiles()
                            }
                        ) {
                            if (photos.isNotEmpty() || files.isNotEmpty()) {
                                val attachmentsEnabled = LocalScreenActive.current && !busy && !confirmingDiscard
                                FlowRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HomeworkPhotoThumbnails(
                                        photos = photos,
                                        attemptId = opened.attempt?.id,
                                        onLoad = onLoadPhoto,
                                        onPreview = previewPhoto,
                                        enabled = attachmentsEnabled,
                                        onRemove = { id -> photos = photos.filterNot { it.id == id } },
                                        tileSize = 80.dp
                                    )
                                    HomeworkFileAttachments(
                                        files, opened.attempt?.id, onLoadFile, previewFile,
                                        enabled = attachmentsEnabled,
                                        onRemove = { id -> files = files.filterNot { it.info.id == id } },
                                        tiled = true
                                    )
                                }
                            }
                            if (photoProcessing) Text("Готовим фото…", color = colors.secondaryText, fontSize = 13.sp)
                            photoError?.let { HomeworkWorkError(it) }
                            if (filesProcessing) Text("Читаем файлы…", color = colors.secondaryText, fontSize = 13.sp)
                            if (fileError) HomeworkWorkError(
                                "Часть файлов не добавлена. До $HomeworkFileCount файлов, $HomeworkFileMiB МиБ на файл и $HomeworkFilesTotalMiB МиБ всего."
                            )
                        }
                    }
                } else if (attempt != null) {
                    HomeworkAttemptContent(attempt, onLoadPhoto, previewPhoto, onLoadFile, previewFile, showStatus = false, showComment = !highlightFeedback)
                }
                if (attempt != null) HomeworkPreviousAttempts(attempt, onLoadPhoto, previewPhoto, onLoadFile, previewFile, onLoad = onHistory)
            }

            if (editable || error != null || confirmingDiscard) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (confirmingDiscard) {
                        Text("Сбросить черновик?", color = colors.primaryText, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeworkWorkButton("Продолжить", { confirmingDiscard = false }, Modifier.weight(1f))
                            HomeworkWorkButton("Сбросить", onBack, Modifier.weight(1f), primary = true)
                        }
                    } else {
                        error?.let { HomeworkWorkError(it) }
                        if (editable) {
                            RoundedButton(
                                onClick = {
                                    val text = answer.trim()
                                    val pastedUrl = text.takeIf {
                                        url.isBlank() && it.isNotEmpty() && it.length <= HomeworkAnswerUrlLimit &&
                                            isValidHomeworkAnswerUrl(it)
                                    }
                                    onSave(requestId, if (pastedUrl == null) text else "", pastedUrl ?: url.trim(), photos, files)
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                enabled = active && canSave && !busy && !photoProcessing && !filesProcessing && validUrl &&
                                    (answer.isNotBlank() || url.isNotBlank() || photos.isNotEmpty() || files.isNotEmpty()),
                                shape = SubmissionControlShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accentBlue,
                                    contentColor = Color.White,
                                    disabledContainerColor = colors.subtleFill,
                                    disabledContentColor = colors.secondaryText
                                )
                            ) {
                                Text(
                                    when {
                                        busy -> "Сохраняем…"
                                        editing -> "Сохранить изменения"
                                        else -> "Отправить на проверку"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    viewingPhoto?.let { photo -> FullscreenPhotoViewer(photo) { viewingPhoto = null } }
    viewingFile?.let { (file, bytes) -> HomeworkFilePreviewDialog(file, bytes) { viewingFile = null } }
}

@Composable
private fun SubmissionHeader(
    title: String,
    status: HomeworkReviewStatus?,
    backEnabled: Boolean,
    onBack: () -> Unit
) {
    val colors = LocalAppColors.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        val compact = maxWidth < 360.dp
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassBackButton("К заданиям", onBack, enabled = backEnabled)
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = colors.primaryText,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (status != null) {
                Box(Modifier.widthIn(max = if (compact) 104.dp else 160.dp)) {
                    CurrentHomeworkStatusBadge(status)
                }
            }
        }
    }
}

@Composable
private fun SubmissionContext(target: StudentHomeworkSubmissionTarget, feedback: HomeworkAttempt?) {
    val colors = LocalAppColors.current
    val timeZone = TimeZone.currentSystemDefault()
    val display = remember(target.assignment, target.postedAt, timeZone, colors.accentBlue) {
        prepareHomeworkPresentation(target.assignment, target.postedAt, timeZone, colors.accentBlue)
    }
    var expanded by rememberSaveable(display.content.text) { mutableStateOf(false) }
    var overflowing by remember(display.content) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().glassCard(24.dp, opacity = 0.75f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Задание", color = colors.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        display.date?.let { Text("Опубликовано $it", color = colors.secondaryText, fontSize = 13.sp) }
        target.assignment.dueAt?.let {
            Text("Срок до ${formatHomeworkDeadline(it)} МСК", color = colors.secondaryText, fontSize = 13.sp)
        }
        if (display.content.isNotBlank()) {
            Text(
                display.content, color = colors.primaryText, fontSize = 15.sp, lineHeight = 22.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflowing = it.hasVisualOverflow }
            )
            if (overflowing || expanded) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text(if (expanded) "Свернуть" else "Показать полностью", color = colors.accentBlue)
                }
            }
        }
        if (display.attachments.isNotEmpty()) {
            Text(display.attachments, color = colors.secondaryText, fontSize = 13.sp)
        }
        if (feedback != null) {
            val rejected = feedback.status == HomeworkReviewStatus.Rejected
            val tint = when {
                rejected && colors.isDark -> Color(0xFFFCA5A5)
                rejected -> Color(0xFFB91C1C)
                colors.isDark -> Color(0xFFFCD34D)
                else -> Color(0xFF92400E)
            }
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.fillMaxWidth().background(tint.copy(alpha = 0.11f), shape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Комментарий учителя", color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(feedback.comment, color = colors.primaryText, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun SubmissionEditor(
    answer: String,
    onAnswerChange: (String) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    linkOpen: Boolean,
    onAddLink: () -> Unit,
    onRemoveLink: () -> Unit,
    validUrl: Boolean,
    enabled: Boolean,
    photoCount: Int,
    photoProcessing: Boolean,
    onAddPhoto: () -> Unit,
    fileCount: Int,
    addFileEnabled: Boolean,
    onAddFile: () -> Unit,
    photoContent: @Composable () -> Unit
) {
    val colors = LocalAppColors.current
    val active = LocalScreenActive.current
    val focus = remember { PlatformTextFieldFocusRequester() }
    val linkFocus = remember { PlatformTextFieldFocusRequester() }
    var initialFocusRequested by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active && enabled && !initialFocusRequested) {
            withFrameNanos { }
            focus.requestFocus()
            initialFocusRequested = true
        }
    }
    Column(Modifier.fillMaxWidth().glassCard(24.dp, opacity = 0.82f)) {
        SubmissionField(
            value = answer,
            onChange = onAnswerChange,
            label = "Текст ответа",
            placeholder = "Напиши ответ, решение или вставь ссылку...",
            maxLength = HomeworkAnswerLimit,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            multiline = true,
            focusRequester = focus
        )
        HorizontalDivider(color = colors.cardBorder)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubmissionAttachmentChip(
                        label = if (linkOpen) "Ссылка" else "+ Прикрепить ссылку",
                        icon = Icons.Rounded.Link,
                        onClick = { if (linkOpen) linkFocus.requestFocus() else onAddLink() },
                        enabled = enabled && active,
                        selected = linkOpen
                    )
                    SubmissionAttachmentChip(
                        label = if (photoCount == 0) "+ Фото" else "Фото $photoCount/$HomeworkAnswerPhotoLimit",
                        icon = Icons.Rounded.AddPhotoAlternate,
                        onClick = onAddPhoto,
                        enabled = enabled && active && !photoProcessing && photoCount < HomeworkAnswerPhotoLimit,
                        selected = photoCount > 0
                    )
                    SubmissionAttachmentChip(
                        label = if (fileCount == 0) "+ Файлы" else "Файлы $fileCount/$HomeworkFileCount",
                        icon = Icons.Rounded.AttachFile,
                        onClick = onAddFile,
                        enabled = enabled && active && addFileEnabled,
                        selected = fileCount > 0
                    )
                }
                Text(
                    "${answer.length} / $HomeworkAnswerLimit",
                    color = colors.secondaryText, fontSize = 12.sp
                )
            }
            AnimatedVisibility(
                visible = linkOpen,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        Modifier.fillMaxWidth().background(colors.subtleFill, SubmissionControlShape).padding(start = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Link, null, Modifier.size(18.dp), tint = colors.secondaryText)
                        SubmissionField(
                            value = url,
                            onChange = onUrlChange,
                            label = "Ссылка на работу",
                            placeholder = "https://...",
                            maxLength = HomeworkAnswerUrlLimit,
                            enabled = enabled && linkOpen,
                            modifier = Modifier.weight(1f),
                            isError = !validUrl,
                            focusRequester = linkFocus
                        )
                        IconButton(onClick = onRemoveLink, enabled = enabled && active, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Close, "Удалить ссылку", Modifier.size(18.dp), tint = colors.secondaryText)
                        }
                    }
                    if (!validUrl) HomeworkWorkError("Введи ссылку с http:// или https://")
                }
            }
            photoContent()
        }
    }
}

@Composable
private fun SubmissionAttachmentChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean,
    selected: Boolean
) {
    val colors = LocalAppColors.current
    RoundedButton(
        onClick = onClick,
        enabled = enabled,
        shape = SubmissionControlShape,
        border = BorderStroke(1.dp, colors.cardBorder),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.subtleFill,
            contentColor = if (selected) colors.accentBlue else colors.primaryText,
            disabledContainerColor = colors.subtleFill,
            disabledContentColor = colors.secondaryText
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(icon, null, Modifier.size(16.dp))
        Text(label, Modifier.padding(start = 5.dp), fontSize = 12.sp)
    }
}

@Composable
private fun SubmissionField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    maxLength: Int,
    enabled: Boolean,
    modifier: Modifier,
    multiline: Boolean = false,
    isError: Boolean = false,
    focusRequester: PlatformTextFieldFocusRequester? = null
) {
    val colors = LocalAppColors.current
    val editingEnabled = enabled && LocalScreenActive.current
    var inViewport by remember { mutableStateOf(true) }
    val update: (String) -> Unit = { onChange(it.take(maxLength)) }
    val style = TextStyle(color = colors.primaryText, fontSize = 16.sp, lineHeight = 22.sp)
    val options = if (multiline) KeyboardOptions.Default
        else KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false)
    PlatformTextField(
        value = value,
        onValueChange = update,
        label = label,
        modifier = modifier.onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInWindow()
            inViewport = bounds.width > 0f && bounds.height > 0f
        },
        placeholder = placeholder,
        enabled = editingEnabled,
        visible = inViewport,
        singleLine = !multiline,
        minLines = if (multiline) 6 else 1,
        maxLength = maxLength,
        keyboardOptions = options,
        showLabel = false,
        placeholderColor = colors.secondaryText,
        isError = isError,
        appearance = NativeFieldAppearance.Plain,
        focusRequester = focusRequester
    ) {
        BasicTextField(
            value = value,
            onValueChange = update,
            modifier = Modifier.fillMaxWidth().heightIn(min = if (multiline) 160.dp else 28.dp)
                .semantics { contentDescription = label },
            enabled = editingEnabled,
            textStyle = style,
            keyboardOptions = options,
            singleLine = !multiline,
            maxLines = if (multiline) 8 else 1,
            cursorBrush = SolidColor(colors.accentBlue),
            decorationBox = { field ->
                Box(contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = style.copy(color = colors.secondaryText))
                    field()
                }
            }
        )
    }
}
