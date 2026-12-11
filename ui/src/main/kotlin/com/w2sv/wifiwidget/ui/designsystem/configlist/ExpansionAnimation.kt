package com.w2sv.wifiwidget.ui.designsystem.configlist

import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Shares expansion progress across corners and spacing. A stable provider lets each consumer
 * decide when to read the value and keeps Material's shape keys stable across animation frames.
 */
@Composable
internal fun Transition<Boolean>.rememberExpansionProgress(): () -> Float {
    val progress = animateFloat(transitionSpec = { tween(150) }, label = "Expansion progress") { if (it) 1f else 0f }
    return remember(progress) { { progress.value } }
}
