package com.example.cdgroup.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.HomeworkDialog
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal typealias HomeworkFileLoader = suspend (String, String) -> ByteArray

@Composable
internal fun HomeworkFileAttachments(
    files: List<HomeworkFileDraft>,
    attemptId: String?,
    onLoad: HomeworkFileLoader,
    onPreview: (HomeworkFile, ByteArray) -> Unit,
    enabled: Boolean = true,
    onRemove: ((String) -> Unit)? = null,
    tiled: Boolean = false
) {
    files.forEach { draft ->
        key(attemptId, draft.info.id) {
            val file = draft.info
            val colors = LocalAppColors.current
            val scope = rememberCoroutineScope()
            var loading by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf(false) }
            val save = rememberSaveHomeworkFile { error = true }
            val open: (Boolean) -> Unit = { preview ->
                loading = true
                error = false
                scope.launch {
                    try {
                        val bytes = draft.bytes ?: onLoad(checkNotNull(attemptId), file.id)
                        check(bytes.size == file.size)
                        if (preview) onPreview(file, bytes) else save(file, bytes)
                    } catch (cause: CancellationException) {
                        throw cause
                    } catch (_: Exception) {
                        error = true
                    } finally {
                        loading = false
                    }
                }
            }
            val preview = file.previewKind()?.takeIf { it.supportedInApp() }
            if (tiled) {
                HomeworkFileTile(
                    file = file,
                    openLabel = when {
                        preview == null -> "Скачать"
                        preview.audio -> "Прослушать"
                        else -> "Открыть"
                    },
                    onOpen = { open(preview != null) },
                    onRemove = onRemove?.let { remove -> { remove(file.id) } },
                    enabled = enabled && !loading,
                    loading = loading,
                    error = error
                )
            } else {
                Column(
                    Modifier.fillMaxWidth().glassCard(14.dp, .55f).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(file.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            val size = if (file.size < 1024) "${file.size} Б" else "${file.size / 1024} КБ"
                            Text(size, color = colors.secondaryText, fontSize = 12.sp)
                        }
                        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        if (onRemove != null) IconButton(onClick = { onRemove(file.id) }, enabled = enabled && !loading) {
                            Icon(Icons.Rounded.Close, "Удалить ${file.name}", tint = colors.secondaryText)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (preview != null) HomeworkWorkButton(
                            if (preview.audio) "Прослушать" else "Открыть",
                            { open(true) }, enabled = enabled && !loading
                        )
                        HomeworkWorkButton("Скачать", { open(false) }, enabled = enabled && !loading)
                    }
                    if (error) HomeworkWorkError("Не удалось получить файл. Попробуй ещё раз.")
                }
            }
        }
    }
}

@Composable
private fun HomeworkFileTile(
    file: HomeworkFile,
    openLabel: String,
    onOpen: () -> Unit,
    onRemove: (() -> Unit)?,
    enabled: Boolean,
    loading: Boolean,
    error: Boolean
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)
    val (icon, tint) = when (file.extension) {
        "doc", "docx" -> Icons.Rounded.Description to colors.accentBlue
        "xls", "xlsx" -> Icons.Rounded.TableChart to Color(0xFF249963)
        "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE25359)
        else -> if (file.previewKind()?.audio == true) Icons.Rounded.AudioFile to Color(0xFF9966E6)
            else Icons.AutoMirrored.Rounded.InsertDriveFile to colors.secondaryText
    }
    val badge = file.extension.uppercase().ifBlank {
        if (file.size < 1024) "${file.size} Б" else "${file.size / 1024} КБ"
    }
    Box(Modifier.size(80.dp).clip(shape).background(colors.subtleFill).border(1.dp, colors.cardBorder, shape)) {
        Column(
            Modifier.fillMaxSize().clickable(enabled = enabled, role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
                .semantics {
                    if (loading) stateDescription = "Загрузка файла"
                    if (error) stateDescription = "Не удалось загрузить файл"
                }
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.accentBlue)
                } else {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = tint)
                }
            }
            Text(
                file.name, Modifier.fillMaxWidth(), color = colors.primaryText,
                fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
            )
            Text(
                if (error) "Повторить" else badge, Modifier.fillMaxWidth(),
                color = if (error) MaterialTheme.colorScheme.error else colors.secondaryText,
                fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
            )
        }
        if (onRemove != null) {
            HomeworkAttachmentRemoveButton(
                onClick = onRemove, label = "Удалить ${file.name}",
                modifier = Modifier.align(Alignment.TopEnd), enabled = enabled
            )
        }
    }
}

@Composable
internal fun HomeworkFilePreviewDialog(file: HomeworkFile, bytes: ByteArray, onDismiss: () -> Unit) {
    val kind = file.previewKind() ?: return
    val colors = LocalAppColors.current
    val panelColor = Color(0xFF192231)
    val documentShape = RoundedCornerShape(20.dp)
    var previewError by remember(file) { mutableStateOf(false) }
    var downloadError by remember(file) { mutableStateOf(false) }
    val save = rememberSaveHomeworkFile { downloadError = true }
    HomeworkDialog(onDismiss) {
        GlassDialog(
            onDismissRequest = onDismiss,
            maxWidth = if (kind.audio) 480.dp else 852.dp,
            backgroundBaseColor = panelColor,
            backgroundOpacity = 0f,
            scrimColor = Color(0xFF0B0F19).copy(alpha = 0.76f),
            panelPadding = 8.dp,
            panelBorderColor = Color.White.copy(alpha = 0.14f)
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .then(if (kind.audio) Modifier.wrapContentHeight() else Modifier.heightIn(max = 820.dp))
                    .padding(horizontal = 8.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (kind.audio) Icons.Rounded.AudioFile else Icons.Rounded.Description,
                        contentDescription = null, tint = Color.White
                    )
                    Text(
                        file.name, Modifier.weight(1f), color = Color.White,
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, "Закрыть просмотр", tint = Color.White)
                    }
                }
                val previewContainer = if (kind.audio) {
                    Modifier.wrapContentHeight()
                } else {
                    Modifier.weight(1f)
                        .clip(documentShape)
                        .background(if (previewError) Color.White.copy(alpha = 0.05f) else Color.White)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), documentShape)
                }
                Box(previewContainer.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (previewError) {
                        Text(
                            "Предпросмотр недоступен. Скачай оригинал.",
                            Modifier.padding(12.dp), color = Color.White, fontSize = 14.sp
                        )
                    } else {
                        val previewModifier = if (kind.audio) Modifier.fillMaxWidth() else Modifier.matchParentSize().padding(1.dp)
                        HomeworkFilePreview(kind, bytes, previewModifier) { previewError = true }
                    }
                }
                if (downloadError) {
                    Text("Не удалось скачать файл. Попробуй ещё раз.", color = Color(0xFFFFB4AB), fontSize = 13.sp)
                }
                RoundedButton(
                    onClick = {
                        downloadError = false
                        save(file, bytes)
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentBlue, contentColor = Color.White)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Скачать оригинал", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
