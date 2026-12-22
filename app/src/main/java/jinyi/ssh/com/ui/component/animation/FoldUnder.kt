/*
 * Adapted from HyperMusicCover (https://github.com/zyl6932/HyperMusicCover).
 * Licensed under the Apache License, Version 2.0.
 */
package jinyi.ssh.com.ui.component.animation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Smoothly expands or collapses dependent controls under a parent toggle or dropdown.
 */
@Composable
internal fun FoldUnder(
    visible: Boolean,
    settled: Boolean = true,
    content: @Composable () -> Unit
) {
    val state = remember(settled, if (settled) Unit else visible) { MutableTransitionState(visible) }
    state.targetState = visible
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        content()
    }
}
