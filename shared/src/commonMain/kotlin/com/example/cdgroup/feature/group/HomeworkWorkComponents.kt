package com.example.cdgroup.feature.group

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.platform.Photo
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.HomeworkDialog
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.CancellationException
import kotlin.time.Instant

private val homeworkWorkShape = RoundedCornerShape(16.dp)

@Composable
internal fun HomeworkWorkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true
) {
    val colors = LocalAppColors.current
    RoundedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        enabled = enabled,
        shape = homeworkWorkShape,
        border = if (primary) null else BorderStroke(1.dp, colors.cardBorder),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) colors.accentBlue else colors.subtleFill,
            contentColor = if (primary) Color.White else colors.primaryText,
            disabledContainerColor = colors.subtleFill,
            disabledContentColor = colors.secondaryText.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun HomeworkStatusBadge(status: HomeworkReviewStatus?) {
    val colors = LocalAppColors.current
    val (fill, ink) = when (status) {
        HomeworkReviewStatus.Accepted -> colors.successFill to colors.successText
        HomeworkReviewStatus.Returned -> if (colors.isDark) {
            Color(0xFFFFB870).copy(alpha = 0.14f) to Color(0xFFFFCC97)
        } else {
            Color(0xFFFFEBD4) to Color(0xFF8A4716)
        }
        HomeworkReviewStatus.Pending -> colors.teacherFill to colors.teacherText
        HomeworkReviewStatus.Rejected -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        null -> colors.subtleFill to colors.secondaryText
    }
    val shape = RoundedCornerShape(12.dp)
    Text(
        status?.label ?: "Не сдано",
        Modifier.background(fill, shape).border(1.dp, colors.cardBorder, shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ink
    )
}

@Composable
internal fun HomeworkWorkDialog(
    title: String,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = LocalAppColors.current
    val dismiss = { if (!busy) onDismiss() }
    HomeworkDialog(onDismissRequest = dismiss) {
        GlassDialog(
            onDismissRequest = dismiss,
            dismissEnabled = !busy,
            maxWidth = 480.dp,
            panelModifier = Modifier.statusBarsPadding().navigationBarsPadding().displayCutoutPadding().imePadding(),
            panelPadding = 12.dp,
            backgroundBaseColor = colors.dialogSurface
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = colors.primaryText)
                content()
            }
        }
    }
}

@Composable
internal fun HomeworkWorkField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    maxLength: Int,
    enabled: Boolean,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    error: String? = null,
    placeholderOnly: Boolean = false
) {
    val colors = LocalAppColors.current
    val modifier = Modifier.fillMaxWidth()
    val update: (String) -> Unit = { onChange(it.take(maxLength)) }
    Column(modifier) {
        if (!placeholderOnly) {
            Text(
                label, Modifier.padding(start = 4.dp, bottom = 5.dp),
                color = colors.secondaryText, fontSize = 12.sp
            )
        }
        PlatformTextField(
            value, update, label, modifier, enabled = enabled, minLines = minLines,
            singleLine = minLines == 1, maxLength = maxLength, keyboardOptions = keyboardOptions,
            showLabel = false,
            placeholder = if (placeholderOnly) label else "",
            placeholderColor = if (placeholderOnly) colors.secondaryText else null,
            isError = error != null, supportingText = error
        ) {
            OutlinedTextField(
                value, update, modifier.semantics { contentDescription = label }, enabled = enabled,
                singleLine = minLines == 1, minLines = minLines, maxLines = if (minLines == 1) 1 else 6,
                keyboardOptions = keyboardOptions,
                shape = if (placeholderOnly) homeworkWorkShape else RoundedCornerShape(14.dp),
                placeholder = if (placeholderOnly) ({ Text(label, color = colors.secondaryText) }) else null,
                isError = error != null, supportingText = error?.let { { Text(it) } },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.subtleFill, unfocusedContainerColor = colors.subtleFill,
                    unfocusedBorderColor = colors.secondaryText.copy(alpha = 0.4f)
                )
            )
        }
    }
}

@Composable
internal fun HomeworkAttemptContent(
    attempt: HomeworkAttempt,
    onLoadPhoto: suspend (String, String) -> Photo,
    onPreviewPhoto: (Photo) -> Unit,
    onLoadFile: HomeworkFileLoader,
    onPreviewFile: (HomeworkFile, ByteArray) -> Unit,
    showStatus: Boolean = true,
    showComment: Boolean = true,
    compactAttachments: Boolean = false
) {
    val colors = LocalAppColors.current
    val uriHandler = LocalUriHandler.current
    Column(
        Modifier.fillMaxWidth().background(colors.subtleFill, homeworkWorkShape)
            .border(1.dp, colors.cardBorder, homeworkWorkShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showStatus) HomeworkStatusBadge(attempt.status)
        val whenSubmitted = formatHomeworkDeadline(Instant.parse(attempt.submittedAt))
        Text(
            "Попытка ${attempt.number} · $whenSubmitted МСК",
            color = colors.secondaryText, fontSize = 12.sp
        )
        if (attempt.late) {
            Text(
                if (attempt.number == 1) "Сдано после срока" else "Первая сдача после срока",
                color = colors.secondaryText, fontSize = 12.sp
            )
        }
        attempt.editedAt?.let {
            Text("Изменено ${formatHomeworkDeadline(Instant.parse(it))} МСК", color = colors.secondaryText, fontSize = 12.sp)
        }
        if (attempt.answer.isNotBlank()) Text(attempt.answer, color = colors.primaryText, fontSize = 14.sp)
        if (attempt.url.isNotBlank() && isValidHomeworkAnswerUrl(attempt.url)) {
            Text(attempt.url, color = colors.primaryText, fontSize = 13.sp)
            HomeworkWorkButton("Открыть ссылку", onClick = { uriHandler.openUri(attempt.url) })
        }
        val photos = remember(attempt.photoIds) { attempt.photoIds.map { HomeworkAnswerPhoto(it) } }
        val files = remember(attempt.files) { attempt.files.map { HomeworkFileDraft(it) } }
        if (compactAttachments) {
            if (photos.isNotEmpty() || files.isNotEmpty()) FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeworkPhotoThumbnails(photos, attempt.id, onLoadPhoto, onPreviewPhoto, enabled = true, onRemove = null, tileSize = 80.dp)
                HomeworkFileAttachments(files, attempt.id, onLoadFile, onPreviewFile, tiled = true)
            }
        } else {
            HomeworkPhotoAttachments(photos, attempt.id, onLoadPhoto, onPreviewPhoto)
            HomeworkFileAttachments(files, attempt.id, onLoadFile, onPreviewFile)
        }
        if (showComment) HomeworkReviewComment(attempt)
    }
}

@Composable
internal fun HomeworkReviewComment(attempt: HomeworkAttempt) {
    if (attempt.comment.isBlank()) return
    val colors = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Комментарий учителя", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.secondaryText)
        Text(attempt.comment, color = colors.primaryText, fontSize = 14.sp)
    }
}

@Composable
internal fun HomeworkPreviousAttempts(
    attempt: HomeworkAttempt,
    onLoadPhoto: suspend (String, String) -> Photo,
    onPreviewPhoto: (Photo) -> Unit,
    onLoadFile: HomeworkFileLoader,
    onPreviewFile: (HomeworkFile, ByteArray) -> Unit,
    compactAttachments: Boolean = false,
    onLoad: suspend () -> List<HomeworkAttempt>
) {
    if (attempt.number <= 1) return
    var expanded by remember(attempt.id) { mutableStateOf(false) }
    var retry by remember(attempt.id) { mutableStateOf(0) }
    var previous by remember(attempt.id) { mutableStateOf<List<HomeworkAttempt>?>(null) }
    var error by remember(attempt.id) { mutableStateOf(false) }
    LaunchedEffect(attempt.id, expanded, retry) {
        if (!expanded || previous != null) return@LaunchedEffect
        error = false
        try {
            previous = onLoad().filter { it.number < attempt.number }
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            error = true
        }
    }
    HomeworkWorkButton(
        if (expanded) "Скрыть предыдущие попытки" else "Предыдущие попытки · ${attempt.number - 1}",
        onClick = { expanded = !expanded }
    )
    if (expanded) {
        when {
            error -> HomeworkWorkButton("Повторить загрузку попыток", onClick = { retry++ })
            previous == null -> Text("Загружаем попытки…", color = LocalAppColors.current.secondaryText, fontSize = 13.sp)
            else -> previous.orEmpty().forEach {
                HomeworkAttemptContent(it, onLoadPhoto, onPreviewPhoto, onLoadFile, onPreviewFile, compactAttachments = compactAttachments)
            }
        }
    }
}

@Composable
internal fun HomeworkWorkError(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
}
