package com.victor.gesturelauncher.gesture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import kotlin.math.hypot

/** What the hand is doing right now. x / y go from 0 to 1 across the screen. */
data class HandState(
    val visible: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val pinching: Boolean = false,
    val error: String? = null,
)

/**
 * Front camera -> MediaPipe Hand Landmarker -> cursor position + pinch.
 *
 * MediaPipe gives 21 points per hand. The ones we use:
 *   0 = wrist, 4 = thumb tip, 8 = index tip, 9 = base of middle finger
 */
class HandTracker(private val context: Context) {

    private val _state = MutableStateFlow(HandState())
    val state: StateFlow<HandState> = _state.asStateFlow()

    // Everything MediaPipe-related happens on this one background thread
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var landmarker: HandLandmarker? = null

    @Volatile private var running = false

    // Smoothing + pinch memory
    private var smoothX = 0.5f
    private var smoothY = 0.5f
    private var pinching = false
    private var frameCount = 0

    fun start(lifecycleOwner: LifecycleOwner) {
        running = true
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (!running) return@addListener
            try {
                val provider = future.get().also { cameraProvider = it }

                val analysis = ImageAnalysis.Builder()
                    // Small frames = fast + less battery. Hand tracking doesn't need HD.
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(640, 480),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                                )
                            )
                            .build()
                    )
                    // If we're slow, drop old frames instead of building a queue (no lag build-up)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()

                analysis.setAnalyzer(analysisExecutor) { image -> analyze(image) }

                provider.unbindAll()
                // Bound to the launcher's lifecycle: camera turns off when you open another app
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't start camera", e)
                _state.value = HandState(error = "Couldn't start the front camera")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun stop() {
        running = false
        cameraProvider?.unbindAll()
        _state.value = HandState()
    }

    fun close() {
        stop()
        analysisExecutor.execute {
            landmarker?.close()
            landmarker = null
        }
        analysisExecutor.shutdown()
    }

    private fun analyze(image: ImageProxy) {
        try {
            if (!running) return

            val lm = landmarker ?: createLandmarker().also { landmarker = it }

            // Rotate the frame upright, then mirror it so moving your hand right moves the cursor right
            val frame = image.toBitmap()
            val matrix = Matrix().apply {
                postRotate(image.imageInfo.rotationDegrees.toFloat())
                postScale(-1f, 1f)
            }
            val upright = Bitmap.createBitmap(frame, 0, 0, frame.width, frame.height, matrix, true)

            // Async: the answer arrives in onResult() a few ms later
            lm.detectAsync(BitmapImageBuilder(upright).build(), SystemClock.uptimeMillis())
            if (++frameCount % 30 == 0) {
                Log.d(TAG, "frame #$frameCount ${upright.width}x${upright.height} rot=${image.imageInfo.rotationDegrees}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Hand tracking failed", e)
            running = false
            _state.value = HandState(
                error = "Hand tracking failed. Is hand_landmarker.task in app/src/main/assets?"
            )
        } finally {
            image.close()
        }
    }

    private fun createLandmarker(): HandLandmarker {
        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_FILE).build())
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumHands(1)
            .setMinHandDetectionConfidence(0.5f)
            .setMinHandPresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .setResultListener { result, _ -> onResult(result) }
            .setErrorListener { e -> Log.e(TAG, "MediaPipe error", e) }
            .build()
        return HandLandmarker.createFromOptions(context, options)
    }

    private fun onResult(result: HandLandmarkerResult) {
        if (frameCount % 30 == 0) Log.d(TAG, "hands found: ${result.landmarks().size}")
        if (!running) return

        val hand = result.landmarks().firstOrNull()
        if (hand == null) {
            pinching = false
            _state.value = _state.value.copy(visible = false, pinching = false)
            return
        }

        val wrist = hand[0]
        val thumbTip = hand[4]
        val indexTip = hand[8]
        val middleBase = hand[9]

        // --- Pinch ---
        // Compare thumb-index gap to hand size, so it works whether your hand is near or far.
        val handSize = hypot(middleBase.x() - wrist.x(), middleBase.y() - wrist.y())
        val gap = hypot(indexTip.x() - thumbTip.x(), indexTip.y() - thumbTip.y()) / handSize
        // Two thresholds (hysteresis) so it doesn't flicker on/off right at the edge
        pinching = if (pinching) gap < PINCH_RELEASE else gap < PINCH_START

        // --- Cursor ---
        // The point between thumb and index tip (stays put when you pinch)
        val rawX = (thumbTip.x() + indexTip.x()) / 2f
        val rawY = (thumbTip.y() + indexTip.y()) / 2f

        // You don't have to reach the very edge of the camera view to hit the screen edge
        val targetX = ((rawX - MARGIN) / (1f - 2 * MARGIN)).coerceIn(0f, 1f)
        val targetY = ((rawY - MARGIN) / (1f - 2 * MARGIN)).coerceIn(0f, 1f)

        // Smoothing: move part of the way toward the new point each frame (kills the shakes)
        if (!_state.value.visible) {
            smoothX = targetX
            smoothY = targetY
        } else {
            smoothX += SMOOTHING * (targetX - smoothX)
            smoothY += SMOOTHING * (targetY - smoothY)
        }

        _state.value = HandState(visible = true, x = smoothX, y = smoothY, pinching = pinching)
    }

    companion object {
        private const val TAG = "HandTracker"
        private const val MODEL_FILE = "hand_landmarker.task"

        private const val PINCH_START = 0.30f    // gap below this = pinch starts
        private const val PINCH_RELEASE = 0.45f  // gap above this = pinch ends
        private const val MARGIN = 0.15f         // ignore this much of each camera edge
        private const val SMOOTHING = 0.4f       // 0..1, lower = smoother but laggier
    }
}
