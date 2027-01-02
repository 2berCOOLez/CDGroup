package com.example.cdgroup.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Hosts a full-screen overlay in a window that delivers keyboard insets. */
@Composable
internal expect fun KeyboardAwareDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
)

@Composable
internal expect fun HomeworkDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit)

/** Supplements Compose insets on browsers that pan or resize only the visual viewport. */
@Composable
internal expect fun keyboardViewportPadding(active: Boolean): Modifier
