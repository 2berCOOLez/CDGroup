package com.example.cdgroup.ui.components

import androidx.compose.runtime.Composable

/** Hosts a full-screen overlay in a window that delivers keyboard insets. */
@Composable
internal expect fun KeyboardAwareDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
)

@Composable
internal expect fun HomeworkDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit)
