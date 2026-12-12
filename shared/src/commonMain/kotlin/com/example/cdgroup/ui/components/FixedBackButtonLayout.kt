package com.example.cdgroup.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/** Keeps the button at its unscrolled anchor while its placeholder preserves the content layout. */
@Composable
internal fun FixedBackButtonLayout(
    label: String,
    onBack: (() -> Unit)?,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    bordered: Boolean = false,
    enabled: Boolean = true,
    content: @Composable (backButtonAnchor: Modifier) -> Unit
) {
    var hostCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var buttonPosition by remember { mutableStateOf<IntOffset?>(null) }
    Box(modifier.onPlaced { hostCoordinates = it }) {
        content(Modifier.onGloballyPositioned { anchor ->
            val host = hostCoordinates?.takeIf { it.isAttached } ?: return@onGloballyPositioned
            val position = host.localPositionOf(anchor, Offset.Zero)
            // Restore the anchor's unscrolled position, including the centered card's original offset.
            buttonPosition = IntOffset(position.x.roundToInt(), position.y.roundToInt() + scrollState.value)
        })
        val position = buttonPosition
        if (onBack != null && position != null) {
            GlassBackButton(
                label = label,
                onClick = onBack,
                modifier = Modifier.absoluteOffset { position },
                bordered = bordered,
                enabled = enabled
            )
        }
    }
}
