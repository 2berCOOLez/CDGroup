package com.example.cdgroup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import com.example.cdgroup.feature.auth.PendingRegistration
import com.example.cdgroup.feature.group.BunOperationStore
import com.example.cdgroup.resources.Res
import com.example.cdgroup.ui.components.WebHomeworkDialogHost
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.await
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.promise
import kotlin.js.Promise

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val location = window.location
    val confirmation = EmailConfirmation("${location.origin}${location.pathname}?email-confirmed=1")
    confirmation.open(location.href)

    val startup = document.getElementById("startup")
    var handoffScheduled = false
    ComposeViewport(viewportContainer = requireNotNull(document.getElementById("app"))) {
        val fontResolver = LocalFontFamilyResolver.current
        var emojiFontReady by remember(fontResolver) { mutableStateOf(false) }
        LaunchedEffect(fontResolver) {
            try {
                val emojiFont = Font("CDGroup Emoji", Res.readBytes("files/cdgroup-emoji.ttf"))
                // Preloading registers the glyphs as a fallback for the default font.
                fontResolver.preload(FontFamily(emojiFont))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                console.warn("Could not load the CDGroup emoji font", exception)
            }
            emojiFontReady = true
        }

        Box(
            Modifier.fillMaxSize().drawBehind {
                // Skiko clears the Web canvas to white before rendering the Compose scene.
                drawRect(Color.Transparent, blendMode = BlendMode.Clear)
                if (emojiFontReady && startup != null && !handoffScheduled) {
                    handoffScheduled = true
                    window.requestAnimationFrame { startup.remove() }
                }
            },
            contentAlignment = Alignment.TopCenter
        ) {
            if (emojiFontReady) {
                WebHomeworkDialogHost {
                    CDGroupApp(
                        BrowserPendingRegistration,
                        confirmation,
                        BrowserBunOperationStore,
                        modifier = Modifier.widthIn(max = 760.dp),
                        onThemeChanged = { dark ->
                            document.documentElement?.setAttribute("data-theme", if (dark) "dark" else "light")
                            document.querySelector("meta[name='theme-color']")?.setAttribute(
                                "content", if (dark) "#0b0f19" else "#fafbfd"
                            )
                        }
                    )
                }
            }
        }
    }
}

private object BrowserPendingRegistration : PendingRegistration {
    private const val EMAIL_KEY = "cdgroup.pendingRegistration.email"
    private const val ROLE_KEY = "cdgroup.pendingRegistration.role"

    override val email get() = window.localStorage.getItem(EMAIL_KEY)

    override fun save(email: String) {
        window.localStorage.setItem(EMAIL_KEY, email)
    }

    override fun clear() {
        window.localStorage.removeItem(EMAIL_KEY)
        window.localStorage.removeItem(ROLE_KEY)
    }
}

private object BrowserBunOperationStore : BunOperationStore {
    override suspend fun <T> locked(key: String, action: suspend () -> T): T {
        // A per-tab mutex cannot protect the shared localStorage journal.
        val locks = window.navigator.asDynamic().locks
        check(locks != null) { "Для изменения баланса откройте сайт по HTTPS в современном браузере" }
        val context = currentCoroutineContext()
        return (locks.request(key, { _: dynamic -> CoroutineScope(context).promise { action() } }) as Promise<T>).await()
    }

    override fun read(key: String): String? = window.localStorage.getItem(key)

    override fun write(key: String, value: String?) {
        if (value == null) window.localStorage.removeItem(key)
        else window.localStorage.setItem(key, value)
    }
}
