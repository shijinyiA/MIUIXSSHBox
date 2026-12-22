/*
 * Adapted from miuix (https://github.com/compose-miuix-ui/miuix) and
 * HyperMusicCover (https://github.com/zyl6932/HyperMusicCover).
 * Licensed under the Apache License, Version 2.0.
 */
package jinyi.ssh.com.ui.component.animation

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.sqrt

/**
 * Spring spec shared by pager tab navigation.
 * Distance sets the natural duration instead of stretching multi-tab jumps linearly.
 */
internal val PagerNavigationSpringSpec: SpringSpec<Float> = spring(
    stiffness = 322.2f,
    dampingRatio = 32.31f / (2f * sqrt(322.2f)),
    visibilityThreshold = 0.5f
)
