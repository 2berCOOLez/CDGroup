package com.example.cdgroup.feature.telegram

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.theme.LocalAppColors
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
internal data class TelegramStatus(
    val connected: Boolean = false,
    val blocked: Boolean = false,
    val label: String? = null,
    val pending: Boolean = false,
    val ready: Boolean = false,
    val candidate: String? = null
)

internal class TelegramRepository(private val client: SupabaseClient) {
    private fun args(groupId: String?) = buildJsonObject { groupId?.let { put("p_group_id", it) } }
    suspend fun status(groupId: String?) = client.postgrest.rpc("telegram_status", args(groupId)).decodeAs<TelegramStatus>()
    suspend fun begin(groupId: String?) = client.postgrest.rpc("telegram_begin_link", args(groupId)).decodeAs<String>()
    suspend fun confirm(groupId: String?) { client.postgrest.rpc("telegram_confirm_link", args(groupId)) }
    suspend fun disconnect(groupId: String?) { client.postgrest.rpc("telegram_disconnect", args(groupId)) }
    suspend fun sendStreaks(groupId: String, requestId: String) {
        client.postgrest.rpc("telegram_send_streaks", buildJsonObject {
            put("p_group_id", groupId); put("p_request_id", requestId)
        })
    }
}

internal val LocalTelegramRepository = staticCompositionLocalOf<TelegramRepository> { error("Telegram repository missing") }

@Composable
internal fun rememberTelegramConnection(groupId: String? = null, active: Boolean = true): TelegramConnection {
    val repository = LocalTelegramRepository.current
    val scope = rememberCoroutineScope()
    val connection = remember(repository, groupId) { TelegramConnection(repository, groupId, scope) }
    LaunchedEffect(connection, active) {
        if (active) connection.checkStatus()
    }
    LaunchedEffect(connection, active, connection.status?.pending) {
        if (active && connection.status?.pending == true) {
            while (true) {
                delay(3_000)
                connection.pollStatus()
            }
        }
    }
    return connection
}

internal class TelegramConnection(
    private val repository: TelegramRepository,
    private val groupId: String?,
    private val scope: CoroutineScope
) {
    var status by mutableStateOf<TelegramStatus?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var link by mutableStateOf<String?>(null)

    val pendingLink: String? get() = link.takeIf { status?.pending == true }
    val loading: Boolean get() = busy || (status == null && error == null)
    private val lock = Mutex()

    private suspend fun refresh() {
        var latest = repository.status(groupId)
        if (latest.ready && !latest.connected) {
            repository.confirm(groupId)
            latest = repository.status(groupId)
        }
        if (!latest.pending) link = null
        if (latest.connected && status?.connected != true) error = null
        status = latest
    }

    suspend fun checkStatus() {
        try {
            lock.withLock { refresh() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "Telegram пока недоступен. Повтори загрузку."
        }
    }

    suspend fun pollStatus() {
        if (busy) return
        try {
            lock.withLock { refresh() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep the last known state until the next refresh.
        }
    }

    fun retry() = action { refresh() }

    fun connect(uriHandler: UriHandler) {
        if (busy) return
        val target = prepareTelegramLinkTarget(uriHandler)
        action(onFinished = target.closeIfUnused) {
            if (status?.blocked == true) disconnectChat()
            val url = pendingLink ?: repository.begin(groupId).also {
                link = it
                status = TelegramStatus(pending = true)
            }
            openLink { target.open(url) }
        }
    }

    fun disconnect() = action {
        disconnectChat()
        refresh()
    }

    fun openUri(uriHandler: UriHandler, url: String) = openLink { uriHandler.openUri(url) }

    private fun openLink(open: () -> Unit) {
        try {
            open()
            error = null
        } catch (_: Exception) {
            error = "Не удалось открыть Telegram на этом устройстве."
        }
    }

    private suspend fun disconnectChat() {
        repository.disconnect(groupId)
        link = null
        status = TelegramStatus()
    }

    private fun action(onFinished: () -> Unit = {}, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                lock.withLock { block() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (cause: Exception) {
                val reason = (cause as? PostgrestRestException)?.message.orEmpty()
                error = when {
                    "connect_personal_telegram_first" in reason ->
                        "Сначала привяжите личный Telegram в настройках CDGroup."
                    "try_again_later" in reason ->
                        "Подождите несколько секунд и повторите попытку."
                    else -> "Не удалось выполнить действие. Проверьте соединение и повторите попытку."
                }
            } finally {
                busy = false
                onFinished()
            }
        }
    }
}

@Composable
internal fun TelegramConnectionControl(
    connection: TelegramConnection,
    onRequestDisconnect: () -> Unit,
    entry: @Composable (String, String, Boolean, Boolean, () -> Unit) -> Unit
) {
    val uri = LocalUriHandler.current
    val current = connection.status
    val loading = connection.loading
    val title = when {
        current?.blocked == true -> "Переподключить Telegram"
        current?.connected == true -> "Telegram подключён"
        current?.pending == true -> "Открыть Telegram"
        current == null && connection.error != null -> "Повторить подключение Telegram"
        else -> "Привязать Telegram"
    }
    val subtitle = when {
        current?.blocked == true -> "Разблокируй бота в Telegram и подключи снова"
        current?.connected == true -> current.label.orEmpty().ifBlank { "Уведомления подключены" }
        current?.pending == true -> "Нажми Start — подключение завершится автоматически"
        loading -> "Проверяем подключение…"
        else -> "Получать уведомления в Telegram"
    }
    entry(title, subtitle, !loading, loading) {
        when {
            current == null -> connection.retry()
            current.connected && !current.blocked -> connection.openUri(uri, "https://t.me/CDGroupBot")
            else -> connection.connect(uri)
        }
    }
    if (current?.connected == true) {
        val coral = Color(0xFFEF4444)
        val textColor = if (LocalAppColors.current.isDark) Color(0xFFF87171) else Color(0xFFDC2626)
        RoundedButton(
            onClick = onRequestDisconnect,
            enabled = !connection.busy,
            modifier = Modifier
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 12.dp)
                .fillMaxWidth()
                .height(42.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = coral.copy(alpha = 0.12f),
                contentColor = textColor,
                disabledContainerColor = coral.copy(alpha = 0.12f),
                disabledContentColor = textColor.copy(alpha = 0.6f)
            ),
            border = BorderStroke(1.dp, coral.copy(alpha = 0.25f))
        ) {
            Text("Отключить Telegram")
        }
    }
    connection.error?.let {
        Text(
            it,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            color = MaterialTheme.colorScheme.error
        )
    }
}
