package com.example.cdgroup.ui.components

import androidx.compose.runtime.Composable

/** Web exposes group actions directly; Android keeps the navigation chevron. */
@Composable
internal expect fun GroupCardActions(
    groupName: String,
    onClick: () -> Unit,
    enabled: Boolean = true
)
