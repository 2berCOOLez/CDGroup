package com.example.cdgroup.feature.telegram

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.ui.theme.LocalAppColors
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.example.cdgroup.ui.components.RoundedButton

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TelegramGroupSheet(
    groupId: String,
    visible: Boolean,
    canSend: Boolean,
    onDismiss: () -> Unit
) {
    val repository = LocalTelegramRepository.current
    val scope = rememberCoroutineScope()
    val connection = rememberTelegramConnection(groupId, active = visible)
    var sending by remember(groupId) { mutableStateOf(false) }
    var sendMessage by remember(groupId) { mutableStateOf<String?>(null) }
    var sendFailed by remember(groupId) { mutableStateOf(false) }
    var requestId by remember(groupId) { mutableStateOf(Uuid.random().toString()) }
    if (!visible) return

    val colors = LocalAppColors.current
    val uri = LocalUriHandler.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val status = connection.status
    val connected = status?.connected == true
    val blocked = status?.blocked == true
    val pendingLink = connection.pendingLink
    val bindColor = if (colors.isDark) lerp(colors.accentBlue, Color.Black, 0.18f) else colors.accentBlue
    val coral = if (colors.isDark) Color(0xFFFFAEA8) else Color(0xFF9D3735)
    val coralFill = Color(0xFFFF8077).copy(alpha = if (colors.isDark) 0.16f else 0.13f)

    BackHandler {
        scope.launch {
            sheetState.hide()
            onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 460.dp,
        shape = SheetShape,
        containerColor = colors.dialogSurface.copy(alpha = 0.97f),
        contentColor = colors.primaryText,
        scrimColor = Color.Black.copy(alpha = 0.35f),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 12.dp, end = 24.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(width = 36.dp, height = 4.dp)
                    .background(colors.secondaryText.copy(alpha = 0.34f), RoundedCornerShape(50))
            )
            TelegramLogo(Modifier.padding(top = 4.dp))
            Text(
                "Telegram",
                modifier = Modifier.semantics { heading() },
                color = colors.primaryText,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Привяжите группу или чат в Telegram, чтобы бот автоматически отправлял туда новые домашние задания и уведомления",
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )
            if (connected) {
                Text(
                    text = if (blocked) "Бот недоступен" else "✓ Привязано",
                    modifier = Modifier
                        .background(if (blocked) coralFill else colors.successFill, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    color = if (blocked) coral else colors.successText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                status.label?.takeIf { it.isNotBlank() }?.let { label ->
                    Text(label, color = colors.secondaryText, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                TextButton(
                    enabled = canSend && !blocked && !sending && !connection.busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.accentBlue),
                    onClick = {
                        sending = true
                        sendMessage = null
                        scope.launch {
                            try {
                                repository.sendStreaks(groupId, requestId)
                                requestId = Uuid.random().toString()
                                sendFailed = false
                                sendMessage = "Сводка поставлена в очередь отправки."
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                sendFailed = true
                                sendMessage = "Не удалось подтвердить отправку. Попробуй снова через 30 секунд."
                            } finally {
                                sending = false
                            }
                        }
                    }
                ) { Text(if (sending) "Отправляем…" else "Отправить результаты в группу") }
                sendMessage?.let {
                    Text(it, color = if (sendFailed) coral else colors.successText, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            } else if (pendingLink != null) {
                Text(
                    "Выберите чат, в котором вы администратор. Ссылка действует 10 минут.",
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
            connection.error?.let {
                Text(it, color = coral, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
            val shape = RoundedCornerShape(16.dp)
            RoundedButton(
                onClick = {
                    when {
                        connected -> {
                            sendMessage = null
                            connection.disconnect()
                        }
                        status == null -> connection.retry()
                        else -> connection.connect(uri)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !connection.loading && !sending,
                shape = shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (connected) coralFill else bindColor,
                    contentColor = if (connected) coral else Color.White,
                    disabledContainerColor = colors.subtleFill,
                    disabledContentColor = colors.secondaryText
                )
            ) {
                if (connection.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                        color = colors.secondaryText,
                        strokeWidth = 2.dp
                    )
                }
                Text(
                    text = when {
                        connected -> "Отвязать Telegram"
                        pendingLink != null -> "Открыть Telegram"
                        status == null && connection.error != null -> "Повторить загрузку"
                        else -> "Привязать Telegram"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TelegramLogo(modifier: Modifier = Modifier) {
    val plane = remember {
        Path().apply {
            moveTo(2.2f, 11.4f)
            lineTo(21.1f, 4.1f)
            cubicTo(22.0f, 3.8f, 22.8f, 4.3f, 22.6f, 5.5f)
            lineTo(19.4f, 20.5f)
            cubicTo(19.2f, 21.5f, 18.6f, 21.8f, 17.7f, 21.3f)
            lineTo(12.8f, 17.7f)
            lineTo(10.5f, 20.0f)
            cubicTo(10.2f, 20.3f, 10.0f, 20.5f, 9.5f, 20.5f)
            lineTo(9.9f, 15.4f)
            lineTo(19.0f, 7.2f)
            cubicTo(19.4f, 6.8f, 19.0f, 6.6f, 18.5f, 6.9f)
            lineTo(7.3f, 14.0f)
            lineTo(2.5f, 12.5f)
            cubicTo(1.5f, 12.2f, 1.5f, 11.7f, 2.2f, 11.4f)
            close()
        }
    }
    Box(
        modifier.size(72.dp)
            .background(
                Brush.linearGradient(listOf(Color(0xFF2AABEE), Color(0xFF229ED9))),
                RoundedCornerShape(22.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(40.dp)) {
            scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
                drawPath(plane, Color.White)
            }
        }
    }
}
