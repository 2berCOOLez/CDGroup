package com.example.cdgroup.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_refresh
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

private enum class RefreshState { Idle, Loading, Success }

@Composable
internal fun GlassRefreshButton(
    label: String,
    loading: Boolean,
    onRefresh: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var showSuccess by remember { mutableStateOf(false) }
    LaunchedEffect(showSuccess) {
        if (showSuccess) {
            delay(1300)
            showSuccess = false
        }
    }

    val state = when {
        loading -> RefreshState.Loading
        showSuccess -> RefreshState.Success
        else -> RefreshState.Idle
    }
    val background by animateColorAsState(
        targetValue = if (state == RefreshState.Success) LocalAppColors.current.successFill else LocalAppColors.current.cardSurface.copy(alpha = 0.78f),
        animationSpec = tween(220),
        label = "Refresh background"
    )

    IconButton(
        onClick = { onRefresh { showSuccess = true } },
        modifier = modifier.size(40.dp).border(1.dp, LocalAppColors.current.cardBorder, CircleShape).semantics {
            contentDescription = label
            when (state) {
                RefreshState.Idle -> Unit
                RefreshState.Loading -> stateDescription = "Обновление"
                RefreshState.Success -> stateDescription = "Обновлено"
            }
        },
        enabled = enabled && state == RefreshState.Idle,
        shape = CircleShape,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = background,
            disabledContainerColor = background
        )
    ) {
        AnimatedContent(
            targetState = state,
            contentAlignment = Alignment.Center,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = tween(180))) togetherWith
                    fadeOut(tween(150))
            },
            label = "Refresh icon"
        ) { target ->
            val iconSize = Modifier.size(20.dp)
            when (target) {
                RefreshState.Idle -> Icon(painterResource(Res.drawable.ic_refresh), null, iconSize, tint = GlassInk)
                RefreshState.Loading -> CircularProgressIndicator(iconSize, color = GlassInk, strokeWidth = 2.dp)
                RefreshState.Success -> Icon(Icons.Rounded.Check, null, iconSize, tint = LocalAppColors.current.successText)
            }
        }
    }
}
