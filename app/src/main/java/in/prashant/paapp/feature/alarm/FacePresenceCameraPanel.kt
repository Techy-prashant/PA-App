package `in`.prashant.paapp.feature.alarm

import android.content.Context
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import `in`.prashant.paapp.core.design.PAAppTheme
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

/**
 * Pure state machine for on-device face-presence dismissal timing.
 * Tracks only whether any face is currently present; stores zero frames or templates.
 */
object FacePresenceDismissLogic {
    const val REQUIRED_HOLD_MILLIS = 1_200L

    fun nextProgress(
        currentProgress: Float,
        facePresent: Boolean,
        deltaMillis: Long,
    ): Float {
        if (deltaMillis <= 0L) return currentProgress.coerceIn(0f, 1f)
        val delta = deltaMillis.toFloat() / REQUIRED_HOLD_MILLIS.toFloat()
        return if (facePresent) {
            (currentProgress + delta).coerceIn(0f, 1f)
        } else {
            // Decay gently so momentary head motion or blink never resets painfully
            (currentProgress - delta * 0.65f).coerceIn(0f, 1f)
        }
    }
}

sealed interface FaceCameraStatus {
    data object Starting : FaceCameraStatus
    data object Active : FaceCameraStatus
    data class Unavailable(val reason: String) : FaceCameraStatus
}

/**
 * Privacy-first front camera preview with on-device ML Kit face-presence detection ONLY.
 * - No identity verification, no landmarks, no smile/blink classification, no saved images.
 * - Releases ProcessCameraProvider and ML Kit detector immediately on dispose/dismiss.
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun FacePresenceCameraPanel(
    onFaceVerifiedForDismiss: () -> Unit,
    onCameraUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var status by remember { mutableStateOf<FaceCameraStatus>(FaceCameraStatus.Starting) }
    var isFacePresent by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = holdProgress,
        label = "face_hold_progress",
    )

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val detector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .setMinFaceSize(0.18f)
            .build()
        FaceDetection.getClient(options)
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        var boundProvider: ProcessCameraProvider? = null
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val provider = providerFuture.get()
                boundProvider = provider

                val hasFrontCamera = runCatching {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                }.getOrDefault(false)
                val selector = when {
                    hasFrontCamera -> CameraSelector.DEFAULT_FRONT_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    else -> {
                        val msg = "No camera hardware available on this device."
                        status = FaceCameraStatus.Unavailable(msg)
                        onCameraUnavailable(msg)
                        return@Runnable
                    }
                }

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                    detector.process(input)
                        .addOnSuccessListener { faces ->
                            isFacePresent = faces.isNotEmpty()
                        }
                        .addOnFailureListener {
                            isFacePresent = false
                        }
                        .addOnCompleteListener {
                            imageProxy.close()
                        }
                }

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                status = FaceCameraStatus.Active
            }.onFailure { err ->
                val msg = err.message?.takeIf { it.isNotBlank() } ?: "Unable to start front camera."
                status = FaceCameraStatus.Unavailable(msg)
                onCameraUnavailable(msg)
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching { boundProvider?.unbindAll() }
            runCatching { detector.close() }
            analysisExecutor.shutdownNow()
        }
    }

    LaunchedEffect(status, triggered) {
        if (status !is FaceCameraStatus.Active || triggered) return@LaunchedEffect
        val tickMs = 60L
        while (!triggered) {
            delay(tickMs)
            holdProgress = FacePresenceDismissLogic.nextProgress(
                currentProgress = holdProgress,
                facePresent = isFacePresent,
                deltaMillis = tickMs,
            )
            if (holdProgress >= 1f) {
                triggered = true
                onFaceVerifiedForDismiss()
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isFacePresent) MaterialTheme.colorScheme.secondary else PAAppTheme.colors.borderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Color(0xFF151412)),
                contentAlignment = Alignment.Center,
            ) {
                when (val s = status) {
                    is FaceCameraStatus.Unavailable -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(PAAppTheme.spacing.md),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideocamOff,
                                contentDescription = null,
                                tint = Color(0xFFF4F1E8),
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = s.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFF4F1E8),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    else -> {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp),
                            shape = CircleShape,
                            color = if (isFacePresent) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f)
                            } else {
                                Color(0xB8151412)
                            },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        s is FaceCameraStatus.Starting -> "Starting camera…"
                                        isFacePresent -> "Face detected — hold still"
                                        else -> "Look at the camera to dismiss"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = PAAppTheme.colors.subtleSurface,
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "On-device face presence only · No photo saved · No identity recognition",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
