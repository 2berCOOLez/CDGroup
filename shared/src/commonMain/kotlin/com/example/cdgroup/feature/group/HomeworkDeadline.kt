package com.example.cdgroup.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_deadline_alarm
import com.example.cdgroup.resources.ic_event
import com.example.cdgroup.ui.theme.LocalAppColors
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Instant

internal const val MoscowOffsetMinutes = 180
internal val HomeworkTimeZone = FixedOffsetTimeZone(UtcOffset(minutes = MoscowOffsetMinutes))

internal fun formatHomeworkDeadline(instant: Instant): String =
    instant.toLocalDateTime(HomeworkTimeZone).let { "${it.date.formatHomeworkDate()} ${it.deadlineTime()}" }

internal fun LocalDate.formatHomeworkDate(): String =
    "${day.toString().padStart(2, '0')}.${(month.ordinal + 1).toString().padStart(2, '0')}.$year"

private fun LocalDateTime.deadlineTime(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

@Composable
internal fun HomeworkDeadlineSelector(
    deadline: Instant?,
    enabled: Boolean,
    onOpen: () -> Unit,
    onClear: () -> Unit
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    val localDeadline = deadline?.toLocalDateTime(HomeworkTimeZone)
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(shape)
            .background(colors.subtleFill).border(1.dp, colors.cardBorder, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).fillMaxHeight()
                .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(Res.drawable.ic_event), null, Modifier.size(20.dp), tint = colors.accentBlue)
            Text(
                text = localDeadline?.let { "${it.date.formatHomeworkDate()} в ${it.deadlineTime()} МСК" }
                    ?: "Указать срок (необязательно)",
                modifier = Modifier.weight(1f),
                color = if (localDeadline == null) colors.secondaryText else colors.primaryText,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
        }
        if (deadline != null) {
            IconButton(onClick = onClear, enabled = enabled, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Close, "Сбросить срок", Modifier.size(18.dp), tint = colors.secondaryText)
            }
        }
    }
}

internal class HomeworkDeadlineRepository(private val client: SupabaseClient) {
    suspend fun set(groupId: String, messageId: String, dueAt: Instant?) {
        client.postgrest.rpc("set_homework_deadline", buildJsonObject {
            put("p_group_id", JsonPrimitive(groupId))
            put("p_message_id", JsonPrimitive(messageId))
            put("p_due_at", dueAt?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
        })
    }
}

internal val LocalHomeworkDeadlineRepository = staticCompositionLocalOf<HomeworkDeadlineRepository> {
    error("Homework deadline repository missing")
}

@Composable
internal fun HomeworkDeadlineControl(groupId: String, messageId: String, dueAt: Instant?, onSaved: () -> Unit) {
    val colors = LocalAppColors.current
    val repository = LocalHomeworkDeadlineRepository.current
    val scope = rememberCoroutineScope()
    var displayedDeadline by remember(dueAt) { mutableStateOf(dueAt) }
    var editing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val deadline = displayedDeadline
    val badgeTextColor = if (deadline == null) colors.accentBlue else colors.primaryText

    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(colors.subtleFill)
            .heightIn(min = 36.dp).clickable(role = Role.Button, onClick = { editing = true })
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(if (deadline == null) Res.drawable.ic_event else Res.drawable.ic_deadline_alarm),
            null, Modifier.size(16.dp), tint = badgeTextColor
        )
        Text(
            if (deadline == null) "Добавить срок" else "До ${formatHomeworkDeadline(deadline)} (МСК)",
            color = badgeTextColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        if (deadline != null) {
            Icon(Icons.Outlined.Edit, "Изменить срок", Modifier.size(14.dp), tint = colors.secondaryText)
        }
    }

    if (editing) {
        HomeworkDeadlineDialog(
            deadline = deadline,
            onDismiss = {
                editing = false
                error = null
            },
            busy = busy,
            error = error,
            canClear = deadline != null,
            onConfirm = { newDeadline ->
                if (!busy) {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            repository.set(groupId, messageId, newDeadline)
                            displayedDeadline = newDeadline
                            editing = false
                            onSaved()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = "Не удалось обновить срок. Попробуй ещё раз."
                        } finally {
                            busy = false
                        }
                    }
                }
            }
        )
    }
}
