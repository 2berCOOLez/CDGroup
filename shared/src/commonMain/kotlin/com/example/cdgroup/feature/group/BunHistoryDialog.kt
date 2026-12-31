package com.example.cdgroup.feature.group

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
internal data class BunHistoryEntry(
    @SerialName("created_at") val createdAt: String,
    @SerialName("operation_id") val operationId: String,
    @SerialName("actor_id") val actorId: String,
    val delta: Int,
    val balance: Int,
    val reason: String?
)

private const val BunHistoryPageSize = 30

@Composable
internal fun BunHistoryDialog(
    student: GroupMember,
    emoji: String,
    onLoad: suspend (BunHistoryEntry?) -> List<BunHistoryEntry>,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    var entries by remember { mutableStateOf(emptyList<BunHistoryEntry>()) }
    var request by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    LaunchedEffect(request) {
        try {
            val page = onLoad(entries.lastOrNull())
            entries = entries + page.take(BunHistoryPageSize)
            hasMore = page.size > BunHistoryPageSize
            failed = false
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }

    GlassDialog(onDismissRequest = onDismiss, maxWidth = 440.dp, backgroundBaseColor = colors.backgroundBase) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("История операций", color = colors.primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        student.fullName?.takeIf { it.isNotBlank() } ?: "Ученик",
                        color = colors.secondaryText,
                        fontSize = 14.sp
                    )
                }
                items(entries, key = { "${it.actorId}/${it.operationId}" }) { entry ->
                    val local = Instant.parse(entry.createdAt).toLocalDateTime(TimeZone.currentSystemDefault())
                    val time = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
                    val deltaColor = when {
                        entry.delta > 0 -> colors.positiveDeltaText
                        entry.delta < 0 -> colors.negativeDeltaText
                        else -> colors.primaryText
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        HorizontalDivider()
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = deltaColor)) {
                                    if (entry.delta > 0) append('+')
                                    append("${entry.delta} $emoji")
                                }
                                append(" · Баланс ${entry.balance}")
                            },
                            color = colors.primaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("${local.date.formatHomeworkDate()} · $time", color = colors.secondaryText, fontSize = 12.sp)
                        entry.reason?.let { Text(it, color = colors.secondaryText) }
                    }
                }
                if (loading || failed || hasMore || entries.isEmpty()) {
                    item {
                        when {
                            loading -> CircularProgressIndicator(Modifier.size(24.dp), color = colors.accentBlue, strokeWidth = 2.dp)
                            failed || hasMore -> {
                                if (failed) Text("Не удалось загрузить историю", color = colors.primaryText)
                                TextButton(onClick = {
                                    loading = true
                                    request++
                                }) {
                                    Text(if (failed) "Повторить" else "Загрузить ещё", color = colors.primaryText)
                                }
                            }
                            else -> Text("Операций пока нет", color = colors.secondaryText)
                        }
                    }
                }
            }
            RoundedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.subtleFill,
                    contentColor = colors.primaryText
                ),
                border = BorderStroke(1.dp, colors.cardBorder)
            ) { Text("Назад") }
        }
    }
}
