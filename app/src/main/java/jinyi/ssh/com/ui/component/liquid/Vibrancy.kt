/*
 * Adapted from HyperMusicCover (https://github.com/zyl6932/HyperMusicCover),
 * HyperNavBar (https://github.com/HyperNavBar/HyperNavBar), and
 * Kyant0/AndroidLiquidGlass (https://github.com/Kyant0/AndroidLiquidGlass).
 * Licensed under the Apache License, Version 2.0.
 */
package jinyi.ssh.com.ui.component.liquid

import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.colorControls

/** Lightweight saturation boost for liquid glass surfaces. */
fun BackdropEffectScope.vibrancy() {
    colorControls(
        brightness = 0f,
        contrast = 1f,
        saturation = 1.5f
    )
}
