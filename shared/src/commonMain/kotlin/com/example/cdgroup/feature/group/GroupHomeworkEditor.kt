package com.example.cdgroup.feature.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.GroupRules
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_warning
import org.jetbrains.compose.resources.painterResource
import com.example.cdgroup.feature.student.HomeworkCard
import com.example.cdgroup.feature.teacher.TeacherHomeworkState
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.GlassRefreshButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.PlatformTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private val HomeworkActionShape = RoundedCornerShape(16.dp)
private val HomeworkActionPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
private val HomeworkSecondaryBackground = Color(0xFFF1F5F9)
private val HomeworkSecondaryText = Color(0xFF475569)
private val HomeworkDisabledBackground = Color(0xFFE2E8F0)

@Composable
internal fun GroupHomeworkSection(
    source: GroupHomeworkSource?,
    homework: TeacherHomeworkState,
    published: Boolean,
    onCreate: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: (() -> Unit) -> Unit,
    onOpenArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.fillMaxWidth().glassCard(20.dp, opacity = 0.65f).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Домашние задания", Modifier.weight(1f), color = GlassInk,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                GlassRefreshButton("Обновить задание", homework.loading, onRefresh)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (source == GroupHomeworkSource.Manual) {
                    Button(
                        onClick = onCreate,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GlassAccent, contentColor = Color.White)
                    ) { Text("Задать домашнее задание") }
                }
                TextButton(
                    onClick = onOpenArchive,
                    enabled = !homework.loading && !homework.error,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = GlassAccent, disabledContentColor = GlassMuted.copy(alpha = 0.6f)
                    )
                ) {
                    Text("Архив заданий")
                }
            }
            if (source == GroupHomeworkSource.Unavailable) {
                TextButton(onClick = onRetry) {
                    Text("Не удалось загрузить способ публикации. Повторить", color = GlassAccent)
                }
            }
            when {
                homework.loading -> CircularProgressIndicator(color = GlassAccent)
                homework.error -> TextButton(onClick = { onRefresh {} }) {
                    Text("Не удалось загрузить задание. Повторить", color = GlassAccent)
                }
                homework.current == null -> Text("Пока нет заданий", color = GlassMuted, fontSize = 14.sp)
                published -> {
                    Text("Задание опубликовано", color = GlassMuted, fontSize = 14.sp)
                }
            }
        }
        if (!homework.loading && !homework.error) homework.current?.let { current ->
            HomeworkCard(current.assignment, postedAt = current.postedAt, title = "Текущее задание")
        }
    }
}

@OptIn(ExperimentalUuidApi::class)
@Composable
internal fun GroupHomeworkEditor(
    publishing: Boolean,
    error: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onPublish: (String, String) -> Unit
) {
    var content by rememberSaveable { mutableStateOf("") }
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val requestDismiss = {
        if (!publishing) {
            if (content.isNotEmpty()) confirmingDiscard = true else onDismiss()
        }
    }
    val draftId = remember(content) { Uuid.random().toString() }
    val updateContent: (String) -> Unit = {
        if (it.length <= GroupRules.homeworkMaxLength) {
            content = it
            if (error) onEdit()
        }
    }
    Box(Modifier.fillMaxSize().imePadding()) {
        GlassDialog(
            onDismissRequest = {
                if (confirmingDiscard) confirmingDiscard = false else requestDismiss()
            },
            dismissEnabled = !publishing,
            maxWidth = 460.dp,
            backgroundOpacity = 0.97f,
            backgroundBaseColor = HomeworkSecondaryBackground
        ) {
            if (confirmingDiscard) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(52.dp).background(Color(0xFFFFE9E6), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(Res.drawable.ic_warning), null, tint = Color(0xFFB3261E))
                    }
                    Text("Сбросить черновик?", color = GlassInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Задание ещё не опубликовано. Если закрыть окно, введённый текст будет удалён.",
                        color = GlassMuted, fontSize = 15.sp, lineHeight = 22.sp
                    )
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            shape = HomeworkActionShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFFE9E6), contentColor = Color(0xFFB3261E)
                            )
                        ) { Text("Сбросить черновик") }
                        Button(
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
                        modifier = Modifier.fillMaxWidth(), enabled = !publishing,
                        singleLine = false, minLines = 4, maxLength = GroupRules.homeworkMaxLength,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    ) {
                        OutlinedTextField(
                            value = content,
                            onValueChange = updateContent,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Текст задания") },
                            enabled = !publishing,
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
                                unfocusedLabelColor = HomeworkSecondaryText,
                                disabledLabelColor = HomeworkSecondaryText,
                                cursorColor = GlassAccent
                            )
                        )
                    }
                    if (error) {
                        Text("Не удалось опубликовать задание. Попробуй ещё раз.", color = MaterialTheme.colorScheme.error)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        Button(
                            onClick = requestDismiss,
                            enabled = !publishing,
                            shape = HomeworkActionShape,
                            contentPadding = HomeworkActionPadding,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HomeworkSecondaryBackground,
                                contentColor = HomeworkSecondaryText,
                                disabledContainerColor = HomeworkSecondaryBackground,
                                disabledContentColor = GlassMuted
                            )
                        ) { Text("Отмена") }
                        Button(
                            onClick = { onPublish(draftId, content) },
                            enabled = content.isNotBlank() && !publishing,
                            shape = HomeworkActionShape,
                            contentPadding = HomeworkActionPadding,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlassAccent,
                                contentColor = Color.White,
                                disabledContainerColor = HomeworkDisabledBackground,
                                disabledContentColor = HomeworkSecondaryText
                            )
                        ) { Text(if (publishing) "Публикуем…" else "Опубликовать") }
                    }
                }
            }
        }
    }
}
