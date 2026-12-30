package com.example.cdgroup.feature.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.group.HomeworkAnswerLimit
import com.example.cdgroup.feature.group.HomeworkAnswerUrlLimit
import com.example.cdgroup.feature.group.HomeworkAssignmentKey
import com.example.cdgroup.feature.group.HomeworkAttempt
import com.example.cdgroup.feature.group.HomeworkAttemptContent
import com.example.cdgroup.feature.group.HomeworkPreviousAttempts
import com.example.cdgroup.feature.group.HomeworkReviewComment
import com.example.cdgroup.feature.group.HomeworkReviewStatus
import com.example.cdgroup.feature.group.HomeworkStatusBadge
import com.example.cdgroup.feature.group.HomeworkWorkButton
import com.example.cdgroup.feature.group.HomeworkWorkDialog
import com.example.cdgroup.feature.group.HomeworkWorkError
import com.example.cdgroup.feature.group.HomeworkWorkField
import com.example.cdgroup.feature.group.formatHomeworkDeadline
import com.example.cdgroup.feature.group.isValidHomeworkAnswerUrl
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlin.time.Instant
import kotlin.uuid.Uuid

@Composable
internal fun StudentHomeworkSubmissionActions(
    key: HomeworkAssignmentKey,
    attempt: HomeworkAttempt?,
    state: StudentGroupsState,
    viewModel: StudentGroupsViewModel,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    currentCard: Boolean = false
) {
    var showing by remember(key) { mutableStateOf(false) }
    var openedAttempt by remember(key) { mutableStateOf<HomeworkAttempt?>(null) }
    val action = when (attempt?.status) {
        null -> "Сдать работу"
        HomeworkReviewStatus.Pending -> "Изменить ответ"
        HomeworkReviewStatus.Returned -> "Отправить исправление"
        HomeworkReviewStatus.Accepted, HomeworkReviewStatus.Rejected -> "Посмотреть ответ"
    }
    val editable = attempt?.status == HomeworkReviewStatus.Pending || attempt?.status == HomeworkReviewStatus.Returned
    val open = {
        viewModel.clearHomeworkActionError(key)
        openedAttempt = attempt
        showing = true
    }
    if (currentCard) {
        val colors = LocalAppColors.current
        val primary = attempt == null
        RoundedButton(
            onClick = open,
            modifier = modifier.heightIn(min = 44.dp),
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            border = if (primary) null else BorderStroke(1.dp, colors.cardBorder),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (primary) colors.accentBlue else colors.subtleFill,
                contentColor = if (primary) Color.White else colors.primaryText,
                disabledContainerColor = colors.subtleFill,
                disabledContentColor = colors.secondaryText
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            if (editable) Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp))
            Text(
                if (attempt?.status == HomeworkReviewStatus.Pending) "Изменить" else action,
                modifier = if (editable) Modifier.padding(start = 5.dp) else Modifier,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
    } else {
        HomeworkStatusBadge(attempt?.status)
        HomeworkWorkButton(
            action, onClick = open, enabled = enabled,
            primary = attempt == null || attempt.status == HomeworkReviewStatus.Returned
        )
    }
    if (!showing) return

    val busy = state.savingHomework == key
    val changed = openedAttempt != attempt
    val error = state.homeworkStatusError.takeIf { state.homeworkStatusErrorKey == key }
    StudentHomeworkAnswerDialog(
        title = if (changed) "Ответ обновился" else action,
        attempt = if (changed) attempt else openedAttempt,
        changed = changed,
        busy = busy,
        canSave = enabled,
        error = error,
        onHistory = { viewModel.homeworkAttempts(key) },
        onDismiss = { showing = false },
        onSave = { requestId, answer, url ->
            viewModel.saveHomeworkAnswer(key, openedAttempt, requestId, answer, url) { showing = false }
        }
    )
}

@Composable
internal fun CurrentHomeworkStatusBadge(status: HomeworkReviewStatus) {
    val dark = LocalAppColors.current.isDark
    val (label, fill, ink) = when (status) {
        HomeworkReviewStatus.Pending -> Triple(
            "На рассмотрении",
            if (dark) Color(0xFF3B82F6).copy(alpha = 0.20f) else Color(0xFFDBEAFE),
            if (dark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
        )
        HomeworkReviewStatus.Accepted -> Triple(
            "Принято",
            if (dark) Color(0xFF22C55E).copy(alpha = 0.20f) else Color(0xFFDCFCE7),
            if (dark) Color(0xFF86EFAC) else Color(0xFF15803D)
        )
        HomeworkReviewStatus.Returned -> Triple(
            "Требует доработок",
            if (dark) Color(0xFFF59E0B).copy(alpha = 0.20f) else Color(0xFFFEF3C7),
            if (dark) Color(0xFFFCD34D) else Color(0xFFB45309)
        )
        HomeworkReviewStatus.Rejected -> Triple(
            "Отклонено",
            if (dark) Color(0xFFEF4444).copy(alpha = 0.20f) else Color(0xFFFEE2E2),
            if (dark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
        )
    }
    val shape = RoundedCornerShape(50)
    Text(
        label,
        Modifier.background(fill, shape).border(1.dp, ink.copy(alpha = 0.22f), shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        color = ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp
    )
}

@Composable
internal fun CurrentHomeworkReviewQuote(attempt: HomeworkAttempt) {
    if (attempt.comment.isBlank() ||
        (attempt.status != HomeworkReviewStatus.Returned && attempt.status != HomeworkReviewStatus.Rejected)
    ) return
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().background(colors.subtleFill, shape).border(1.dp, colors.cardBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        HomeworkReviewComment(attempt)
    }
}

@Composable
internal fun StudentHomeworkSubmissionFeedback(attempt: HomeworkAttempt) {
    val colors = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val date = formatHomeworkDeadline(Instant.parse(attempt.submittedAt))
        Text(
            "Отправлено $date МСК" + if (!attempt.late) "" else if (attempt.number == 1) {
                " · После срока"
            } else {
                " · Первая сдача после срока"
            },
            color = colors.secondaryText, fontSize = 12.sp
        )
        if (attempt.comment.isNotBlank()) {
            Text("Комментарий учителя", color = colors.secondaryText, fontSize = 12.sp)
            Text(attempt.comment, color = colors.primaryText, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StudentHomeworkAnswerDialog(
    title: String,
    attempt: HomeworkAttempt?,
    changed: Boolean,
    busy: Boolean,
    canSave: Boolean,
    error: String?,
    onHistory: suspend () -> List<HomeworkAttempt>,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var answer by rememberSaveable(attempt?.id) { mutableStateOf(attempt?.answer.orEmpty()) }
    var url by rememberSaveable(attempt?.id) { mutableStateOf(attempt?.url.orEmpty()) }
    val requestId = rememberSaveable { Uuid.random().toString() }
    val editable = !changed && (attempt == null ||
        attempt.status == HomeworkReviewStatus.Pending || attempt.status == HomeworkReviewStatus.Returned)
    val validUrl = isValidHomeworkAnswerUrl(url)
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val dismiss = {
        when {
            confirmingDiscard -> confirmingDiscard = false
            answer != attempt?.answer.orEmpty() || url != attempt?.url.orEmpty() -> confirmingDiscard = true
            else -> onDismiss()
        }
    }
    HomeworkWorkDialog(if (confirmingDiscard) "Сбросить черновик?" else title, dismiss, busy) {
        if (confirmingDiscard) {
            Text("Введённые изменения будут потеряны.", color = LocalAppColors.current.secondaryText)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeworkWorkButton("Продолжить", { confirmingDiscard = false }, Modifier.weight(1f), primary = true)
                HomeworkWorkButton("Сбросить", onDismiss, Modifier.weight(1f))
            }
            return@HomeworkWorkDialog
        }
        if (editable) {
            if (attempt?.status == HomeworkReviewStatus.Returned) HomeworkReviewComment(attempt)
            Text("Добавь текст ответа, ссылку или и то и другое.", color = LocalAppColors.current.secondaryText, fontSize = 13.sp)
            HomeworkWorkField(
                "Текст ответа", answer, { answer = it }, HomeworkAnswerLimit, !busy,
                minLines = 3
            )
            HomeworkWorkField(
                "Ссылка на работу", url, { url = it }, HomeworkAnswerUrlLimit, !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                error = "Введи ссылку с http:// или https://".takeUnless { validUrl }
            )
        } else if (attempt != null) {
            HomeworkAttemptContent(attempt)
        }
        if (attempt != null) HomeworkPreviousAttempts(attempt, onHistory)
        error?.let { HomeworkWorkError(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeworkWorkButton(
                if (editable) "Отмена" else "Закрыть", dismiss, Modifier.weight(1f), enabled = !busy
            )
            if (editable) HomeworkWorkButton(
                when {
                    busy -> "Сохраняем…"
                    attempt?.status == HomeworkReviewStatus.Pending -> "Сохранить"
                    else -> "Отправить учителю"
                },
                onClick = { onSave(requestId, answer.trim(), url.trim()) },
                modifier = Modifier.weight(1f),
                primary = true,
                enabled = canSave && !busy && validUrl && (answer.isNotBlank() || url.isNotBlank())
            )
        }
    }
}
