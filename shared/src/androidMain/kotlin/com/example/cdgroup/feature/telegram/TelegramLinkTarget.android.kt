package com.example.cdgroup.feature.telegram

import androidx.compose.ui.platform.UriHandler

internal actual fun prepareTelegramLinkTarget(uriHandler: UriHandler): TelegramLinkTarget =
    TelegramLinkTarget(uriHandler::openUri)
