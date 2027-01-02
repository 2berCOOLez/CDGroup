package com.example.cdgroup.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cdgroup.ui.theme.LocalAppColors
import com.example.cdgroup.platform.BackHandler

private val GlassDialogScrim = Color.Black.copy(alpha = 0.25f)
private val GlassDialogCornerRadius = 28.dp

@Composable
internal fun GlassDialog(
    onDismissRequest: () -> Unit,
    dismissEnabled: Boolean = true,
    maxWidth: Dp = 400.dp,
    backgroundOpacity: Float = 0.96f,
    backgroundBaseColor: Color = Color.Transparent,
    cornerRadius: Dp = GlassDialogCornerRadius,
    scrimColor: Color = GlassDialogScrim,
    panelModifier: Modifier = Modifier.safeDrawingPadding(),
    enter: EnterTransition = fadeIn(tween(120)),
    panelPadding: Dp = 24.dp,
    panelBorderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val dismiss = rememberUpdatedState {
        if (dismissEnabled) onDismissRequest()
    }
    val focusRequester = remember { FocusRequester() }
    val panelVisibility = remember { MutableTransitionState(false).apply { targetState = true } }
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    BackHandler { dismiss.value() }

    Box(
        Modifier.fillMaxSize()
            .semantics { dialog() }
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Escape) {
                    if (event.type == KeyEventType.KeyUp) dismiss.value()
                    true
                } else {
                    false
                }
            }
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusRequester(focusRequester)
            .focusable(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxSize().background(scrimColor).pointerInput(Unit) {
                detectTapGestures { dismiss.value() }
            }
        )
        // Keep the scrim outside inset padding so only the panel avoids the IME.
        Box(
            Modifier.fillMaxSize().then(panelModifier),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visibleState = panelVisibility,
                modifier = Modifier.padding(panelPadding)
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    // A tap on empty space inside the panel must not reach the scrim.
                    .pointerInput(Unit) {}
                    .background(backgroundBaseColor, RoundedCornerShape(cornerRadius)),
                enter = enter
            ) {
                Box(
                    Modifier.fillMaxWidth().glassCard(
                        cornerRadius,
                        opacity = backgroundOpacity,
                        borderColor = panelBorderColor,
                        surfaceColor = LocalAppColors.current.dialogSurface
                    )
                ) {
                    content()
                }
            }
        }
    }
}
