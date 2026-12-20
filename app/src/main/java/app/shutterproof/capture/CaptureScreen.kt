package app.shutterproof.capture

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shutterproof.R
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.Executors

@Composable
fun CaptureScreen(
    viewModel: CaptureViewModel,
    volumeShutter: Flow<Unit>,
    onVolumeShutterEnabled: (Boolean) -> Unit,
    onClose: () -> Unit,
    onOpenApp: () -> Unit,
) {
    val phase by viewModel.phase.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (val current = phase) {
            CapturePhase.Loading -> Unit
            is CapturePhase.Empty -> EmptyContent(current, onClose, onOpenApp)
            is CapturePhase.Step -> StepContent(current, viewModel, volumeShutter, onVolumeShutterEnabled, onClose)
            is CapturePhase.Done -> DoneContent(current, onClose)
        }
    }
    if (phase !is CapturePhase.Step) SideEffect { onVolumeShutterEnabled(false) }
}

@Composable
private fun StepContent(
    step: CapturePhase.Step,
    viewModel: CaptureViewModel,
    volumeShutter: Flow<Unit>,
    onVolumeShutterEnabled: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val hasFlash = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }

    var granted by remember { mutableStateOf(context.hasCameraPermission()) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        val activity = context.findActivity()
        if (!ok && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        ) {
            permanentlyDenied = true
        }
    }
    // The user may have changed the permission in system settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = context.hasCameraPermission() }

    val cameraReady = hasCamera && granted
    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            // About 3 MP is plenty for a proof and keeps memory use low.
            imageCaptureResolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        android.util.Size(2048, 1536),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                    ),
                )
                .build()
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            cameraController.unbind()
            executor.shutdown()
        }
    }
    LaunchedEffect(cameraReady) {
        if (cameraReady) {
            cameraController.bindToLifecycle(lifecycleOwner)
            // Some tablets and laptops only have a front camera.
            cameraController.initializationFuture.addListener({
                val back = runCatching { cameraController.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }
                    .getOrDefault(true)
                if (!back) cameraController.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            }, ContextCompat.getMainExecutor(context))
        } else {
            cameraController.unbind()
        }
    }

    var torchOn by remember { mutableStateOf(false) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(step.status) {
        when (step.status) {
            StepStatus.Capturing -> {
                flash.snapTo(0.7f)
                flash.animateTo(0f, tween(durationMillis = 250))
            }
            StepStatus.Saved -> view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                },
            )
            else -> Unit
        }
    }

    val takePhoto: () -> Unit = {
        if (cameraReady && viewModel.beginCapture()) {
            cameraController.takePicture(
                executor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bitmap = try {
                            image.toUprightBitmap()
                        } catch (e: Exception) {
                            null
                        } catch (e: OutOfMemoryError) {
                            null
                        } finally {
                            image.close()
                        }
                        if (bitmap != null) viewModel.onPhoto(bitmap) else viewModel.onCaptureFailed()
                    }

                    override fun onError(exception: ImageCaptureException) {
                        viewModel.onCaptureFailed()
                    }
                },
            )
        }
    }
    val currentTakePhoto by rememberUpdatedState(takePhoto)
    LaunchedEffect(volumeShutter) { volumeShutter.collect { currentTakePhoto() } }
    SideEffect { onVolumeShutterEnabled(cameraReady) }

    Box(Modifier.fillMaxSize()) {
        if (cameraReady) {
            AndroidView(
                factory = { viewContext ->
                    PreviewView(viewContext).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        controller = cameraController
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            NoCameraMessage(
                hasCamera = hasCamera,
                permanentlyDenied = permanentlyDenied,
                onAllow = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = { context.openAppSettings() },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Box(Modifier.fillMaxSize().alpha(flash.value).background(Color.White))

        // Top bar: close, progress and torch.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.capture_close), tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            if (step.total > 1) {
                Text(
                    text = stringResource(R.string.capture_progress, step.index + 1, step.total),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.weight(1f))
            if (cameraReady && hasFlash) {
                IconButton(onClick = {
                    torchOn = !torchOn
                    cameraController.enableTorch(torchOn)
                }) {
                    Icon(
                        painter = painterResource(if (torchOn) R.drawable.ic_flash_on else R.drawable.ic_flash_off),
                        contentDescription = stringResource(if (torchOn) R.string.capture_torch_off else R.string.capture_torch_on),
                        tint = Color.White,
                    )
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }

        // Bottom panel: the statement is the shutter button.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "${step.checkpoint.emoji}  ${step.checkpoint.name}",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (step.status == StepStatus.Failed) {
                Text(
                    text = stringResource(R.string.capture_error),
                    color = Color(0xFFFFB4AB),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            ShutterButton(
                statement = step.checkpoint.statement,
                enabled = cameraReady && step.status.acceptsInput,
                busy = step.status == StepStatus.Capturing || step.status == StepStatus.Saving,
                onClick = takePhoto,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (step.total > 1) {
                    TextButton(onClick = viewModel::skip, enabled = step.status.acceptsInput) {
                        Text(stringResource(R.string.capture_skip), color = Color.White)
                    }
                }
                val logDescription = stringResource(R.string.capture_log_cd, step.checkpoint.statement)
                TextButton(
                    onClick = viewModel::logWithoutPhoto,
                    enabled = step.status.acceptsInput,
                    modifier = Modifier.semantics { contentDescription = logDescription },
                ) {
                    Text(stringResource(R.string.capture_log_without_photo), color = Color.White)
                }
            }
        }

        AnimatedVisibility(
            visible = step.status == StepStatus.Saved,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(88.dp),
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        text = stringResource(R.string.capture_saved, step.checkpoint.name),
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShutterButton(statement: String, enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.capture_take_photo_cd, statement)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(40.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color.Black,
            disabledContainerColor = Color.White.copy(alpha = 0.35f),
            disabledContentColor = Color.Black.copy(alpha = 0.6f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .semantics { contentDescription = description },
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(26.dp), color = Color.Black, strokeWidth = 3.dp)
        } else {
            Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = statement,
            fontSize = 22.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NoCameraMessage(
    hasCamera: Boolean,
    permanentlyDenied: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!hasCamera) {
            Text(
                text = stringResource(R.string.capture_no_camera),
                color = Color.White,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            return@Column
        }
        Text(
            text = stringResource(R.string.capture_no_permission_title),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.capture_no_permission_body),
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (permanentlyDenied) {
            FilledTonalButton(onClick = onOpenSettings) { Text(stringResource(R.string.capture_open_settings)) }
        } else {
            FilledTonalButton(onClick = onAllow) { Text(stringResource(R.string.capture_allow)) }
        }
    }
}

@Composable
private fun EmptyContent(empty: CapturePhase.Empty, onClose: () -> Unit, onOpenApp: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(if (empty.routine) R.string.capture_empty_title else R.string.shortcut_disabled),
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        if (empty.routine) {
            Text(
                text = stringResource(R.string.capture_empty_body),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        Button(onClick = onOpenApp) { Text(stringResource(R.string.capture_open_app)) }
        TextButton(onClick = onClose) { Text(stringResource(R.string.capture_close), color = Color.White) }
    }
}

@Composable
private fun DoneContent(done: CapturePhase.Done, onClose: () -> Unit) {
    val message = when {
        done.checked == 0 -> stringResource(R.string.capture_done_none)
        done.checked == done.total -> pluralStringResource(R.plurals.capture_done_all, done.total, done.total)
        else -> pluralStringResource(R.plurals.progress_checked, done.total, done.checked, done.total)
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = if (done.checked > 0) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f),
            modifier = Modifier.size(96.dp),
        )
        Text(text = message, color = Color.White, style = MaterialTheme.typography.headlineSmall)
        TextButton(onClick = onClose) { Text(stringResource(R.string.capture_close), color = Color.White) }
    }
}

/** Decodes the capture and turns it upright. The result carries no EXIF data. */
private fun ImageProxy.toUprightBitmap(): Bitmap {
    val bitmap = toBitmap()
    val rotation = imageInfo.rotationDegrees
    if (rotation == 0) return bitmap
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
