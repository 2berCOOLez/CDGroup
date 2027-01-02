package com.example.cdgroup.feature.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.group.HomeworkAssignmentKey
import com.example.cdgroup.feature.group.HomeworkAttempt
import com.example.cdgroup.feature.group.HomeworkReviewComment
import com.example.cdgroup.feature.group.HomeworkReviewStatus
import com.example.cdgroup.feature.group.HomeworkWorkButton
import com.example.cdgroup.feature.group.formatHomeworkDeadline
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlin.time.Instant

internal data class StudentHomeworkSubmissionTarget(
    val groupId: String,
    val assignment: StudentHomework,
    val postedAt: Instant?,
    val attempt: HomeworkAttempt?
) {
    val key: HomeworkAssignmentKey get() = HomeworkAssignmentKey(groupId, assignment.messageId)
}

@Composable
internal fun StudentHomeworkSubmissionAction(
    attempt: HomeworkAttempt?,
    enabled: Boolean,
    onOpen: () -> Unit,
    currentCard: Boolean = false
) {
    val status = attempt?.status
    val action = when (status) {
        null -> "Сдать работу"
        HomeworkReviewStatus.Pending -> "Изменить ответ"
        HomeworkReviewStatus.Returned -> "Отправить исправление"
        HomeworkReviewStatus.Accepted, HomeworkReviewStatus.Rejected -> "Посмотреть ответ"
    }
    val buttonLabel = if (status == HomeworkReviewStatus.Pending) "Изменить" else action
    val editable = status == HomeworkReviewStatus.Pending || status == HomeworkReviewStatus.Returned
    if (currentCard) {
        val colors = LocalAppColors.current
        val primary = attempt == null
        RoundedButton(
            onClick = onOpen,
            modifier = Modifier.heightIn(min = 44.dp),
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
                buttonLabel,
                modifier = if (editable) Modifier.padding(start = 5.dp) else Modifier,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
    } else {
        HomeworkWorkButton(
            buttonLabel, onClick = onOpen, enabled = enabled,
            primary = status == null || status == HomeworkReviewStatus.Returned
        )
    }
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
