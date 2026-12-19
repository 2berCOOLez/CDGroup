package com.example.cdgroup.feature.telegram

import androidx.compose.ui.platform.UriHandler
import kotlinx.browser.window

internal actual fun prepareTelegramLinkTarget(uriHandler: UriHandler): TelegramLinkTarget {
    // Open the tab while the browser still has the click's user activation.
    val tab = window.open("about:blank", "_blank")
        ?: return TelegramLinkTarget(window.location::assign)
    tab.opener = null
    tab.document.title = "Telegram"
    tab.document.body?.textContent = "Открываем Telegram…"
    var navigated = false
    return TelegramLinkTarget(
        open = { url ->
            check(!tab.closed)
            tab.location.replace(url)
            navigated = true
        },
        closeIfUnused = { if (!navigated && !tab.closed) tab.close() }
    )
}
