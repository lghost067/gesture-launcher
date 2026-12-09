package com.victor.gesturelauncher.gesture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Draws the hand cursor on top of the launcher.
 * It doesn't block touches, so tapping still works normally underneath.
 */
@Composable
fun GestureLayer(enabled: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tracker = remember { HandTracker(context.applicationContext) }

    // Free MediaPipe when the screen goes away
    DisposableEffect(tracker) {
        onDispose { tracker.close() }
    }

    // Camera on when gesture mode is on, off when it's off
    DisposableEffect(enabled, lifecycleOwner) {
        if (enabled) tracker.start(lifecycleOwner)
        onDispose { tracker.stop() }
    }

    val hand by tracker.state.collectAsStateWithLifecycle()
    if (!enabled) return

    Box(modifier.fillMaxSize()) {
        hand.error?.let {
            Text(
                text = it,
                color = Color(0xFFFF6B6B),
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
            )
        }

        if (hand.visible) {
            Canvas(Modifier.fillMaxSize()) {
                val center = Offset(hand.x * size.width, hand.y * size.height)
                val color = if (hand.pinching) Color(0xFF4ADE80) else Color.White
                // Soft ring + solid dot. Turns green and shrinks when you pinch.
                drawCircle(color.copy(alpha = 0.3f), radius = 32.dp.toPx(), center = center)
                drawCircle(
                    color = color,
                    radius = if (hand.pinching) 9.dp.toPx() else 13.dp.toPx(),
                    center = center
                )
            }
        }
    }
}
