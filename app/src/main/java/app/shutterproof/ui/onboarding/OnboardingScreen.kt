package app.shutterproof.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.shutterproof.R
import app.shutterproof.data.Checkpoint
import app.shutterproof.domain.Preset
import app.shutterproof.domain.Presets
import app.shutterproof.tile.QuickTile
import app.shutterproof.ui.common.deviceEmoji
import app.shutterproof.widget.Widgets

/** Four short steps: what it does, pick checkpoints, camera access, quick access. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(onAddCheckpoints: (List<Checkpoint>) -> Unit, onFinish: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableStateOf(Presets.all.filter { it.suggested }.map { it.key }.toSet()) }
    var presetsAdded by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = step > 0) { step-- }

    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
        ) {
            when (step) {
                0 -> WelcomeStep(onStart = { step = 1 })
                1 -> PickStep(
                    selected = selected,
                    onToggle = { key -> selected = if (key in selected) selected - key else selected + key },
                    onContinue = {
                        // Added once, even if the user comes back to this step.
                        if (!presetsAdded) {
                            onAddCheckpoints(Presets.all.filter { it.key in selected }.map { it.toCheckpoint(context) })
                            presetsAdded = true
                        }
                        step = 2
                    },
                )
                2 -> CameraStep(onContinue = { step = 3 })
                else -> QuickAccessStep(onDone = onFinish)
            }
        }
    }
}

private fun Preset.toCheckpoint(context: Context) = Checkpoint(
    name = context.getString(name),
    emoji = deviceEmoji,
    statement = context.getString(statement),
    expiry = expiry,
    inRoutine = inRoutine,
)

@Composable
private fun ColumnScope.WelcomeStep(onStart: () -> Unit) {
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Icon(
            painterResource(R.drawable.ic_camera),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineMedium)
        listOf(
            R.string.onboarding_point_capture,
            R.string.onboarding_point_glance,
            R.string.onboarding_point_expire,
            R.string.onboarding_point_private,
        ).forEach { point ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(stringResource(point), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_start)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.PickStep(selected: Set<String>, onToggle: (String) -> Unit, onContinue: () -> Unit) {
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.onboarding_pick_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.onboarding_pick_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Presets.all.forEach { preset ->
                FilterChip(
                    selected = preset.key in selected,
                    onClick = { onToggle(preset.key) },
                    label = { Text("${preset.deviceEmoji}  ${stringResource(preset.name)}") },
                )
            }
        }
    }
    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_continue)) }
}

@Composable
private fun ColumnScope.CameraStep(onContinue: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.hasCameraPermission()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = context.hasCameraPermission() }

    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.onboarding_camera_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.onboarding_camera_body), style = MaterialTheme.typography.bodyLarge)
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.onboarding_camera_granted), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    if (granted) {
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_continue)) }
    } else {
        Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_camera_allow))
        }
        TextButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_not_now)) }
    }
}

@Composable
private fun ColumnScope.QuickAccessStep(onDone: () -> Unit) {
    val context = LocalContext.current
    val canPinWidget = remember { Widgets.canRequestPin(context) }
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.onboarding_quick_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.onboarding_quick_body), style = MaterialTheme.typography.bodyLarge)
        if (canPinWidget) {
            OutlinedButton(onClick = { Widgets.requestPinStatusWidget(context) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_add_widget))
            }
        }
        if (QuickTile.canRequestAdd()) {
            OutlinedButton(onClick = { QuickTile.requestAdd(context) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_add_tile))
            }
        }
    }
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_done)) }
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
