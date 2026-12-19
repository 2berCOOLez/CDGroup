package com.example.cdgroup.feature.telegram

import androidx.compose.ui.platform.UriHandler

internal class TelegramLinkTarget(
    val open: (String) -> Unit,
    val closeIfUnused: () -> Unit = {}
)

internal expect fun prepareTelegramLinkTarget(uriHandler: UriHandler): TelegramLinkTarget
