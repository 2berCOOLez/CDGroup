package com.example.cdgroup.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

internal val LocalScreenActive = staticCompositionLocalOf { true }

@Composable
internal fun <T> ScreenHost(
    target: T,
    screenKey: (T) -> Any,
    isBack: (from: T, to: T) -> Boolean,
    modifier: Modifier = Modifier.fillMaxSize(),
    animateOnWeb: ((from: T, to: T) -> Boolean)? = null,
    content: @Composable (T) -> Unit
) {
    val parentActive = LocalScreenActive.current
    if (!navigationAnimationsEnabled && animateOnWeb == null) {
        Box(modifier) {
            key(screenKey(target)) {
                CompositionLocalProvider(LocalScreenActive provides parentActive) {
                    content(target)
                }
            }
        }
        return
    }
    val navigation = updateTransition(target, label = "Screen transition")
    navigation.AnimatedContent(
        modifier = modifier,
        contentKey = screenKey,
        transitionSpec = { (EnterTransition.None togetherWith ExitTransition.None).using(null) }
    ) { screen ->
        val from = navigation.segment.initialState
        val to = navigation.segment.targetState
        val animate = navigationAnimationsEnabled || animateOnWeb?.invoke(from, to) == true
        val goingBack = isBack(from, to)
        val enteringOffset = if (goingBack) -0.02f else 0.04f
        val exitingOffset = if (goingBack) 0.04f else -0.02f
        val enterDuration = if (!animate) 0 else if (goingBack) 200 else 220
        val exitDuration = if (!animate) 0 else if (goingBack) 200 else 180
        val opacity = transition.animateFloat(
            transitionSpec = { tween(if (targetState == EnterExitState.Visible) enterDuration else exitDuration) },
            label = "Screen opacity"
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val offset = transition.animateFloat(
            transitionSpec = {
                tween(
                    if (targetState == EnterExitState.Visible) enterDuration else exitDuration,
                    easing = FastOutSlowInEasing
                )
            },
            label = "Screen offset"
        ) {
            when (it) {
                EnterExitState.PreEnter -> enteringOffset
                EnterExitState.Visible -> 0f
                EnterExitState.PostExit -> exitingOffset
            }
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = opacity.value
                translationX = offset.value * size.width
            }
        ) {
            CompositionLocalProvider(LocalScreenActive provides (parentActive && screenKey(screen) == screenKey(target))) {
                content(screen)
            }
        }
    }
}
