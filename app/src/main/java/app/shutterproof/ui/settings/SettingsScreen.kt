package app.shutterproof.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.shutterproof.BuildConfig
import app.shutterproof.R
import app.shutterproof.data.Settings
import app.shutterproof.data.ThemeMode
import app.shutterproof.tile.QuickTile
import app.shutterproof.ui.common.BackButton
import app.shutterproof.ui.common.TimeFormat
import app.shutterproof.widget.Widgets

/** Hours offered for "new day starts at": midnight to 08:00 covers night owls and early risers. */
private val dayStartHours = 0..8

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onDayStartHour: (Int) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onDeleteAllProofs: () -> Unit,
) {
    val context = LocalContext.current
    var hourMenuOpen by remember { mutableStateOf(false) }
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
    val canPinWidget = remember { Widgets.canRequestPin(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            Box {
                ListItem(
                    onClick = { hourMenuOpen = true },
                    supportingContent = { Text(stringResource(R.string.settings_day_start_desc)) },
                    trailingContent = {
                        Text(
                            text = TimeFormat.hourOfDay(context, settings.dayStartHour),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                ) {
                    Text(stringResource(R.string.settings_day_start))
                }
                DropdownMenu(expanded = hourMenuOpen, onDismissRequest = { hourMenuOpen = false }) {
                    dayStartHours.forEach { hour ->
                        DropdownMenuItem(
                            text = { Text(TimeFormat.hourOfDay(context, hour)) },
                            onClick = {
                                hourMenuOpen = false
                                onDayStartHour(hour)
                            },
                        )
                    }
                }
            }

            ListItem { Text(stringResource(R.string.settings_theme)) }
            val modes = listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark,
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                modes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = settings.theme == mode,
                        onClick = { onTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()

            if (canPinWidget) {
                ListItem(onClick = { Widgets.requestPinStatusWidget(context) }) {
                    Text(stringResource(R.string.settings_add_widget))
                }
            }
            if (QuickTile.canRequestAdd()) {
                ListItem(onClick = { QuickTile.requestAdd(context) }) {
                    Text(stringResource(R.string.settings_add_tile))
                }
            }
            ListItem(onClick = { confirmDeleteAll = true }) {
                Text(stringResource(R.string.settings_delete_all), color = MaterialTheme.colorScheme.error)
            }
            HorizontalDivider()

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.settings_privacy_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text(stringResource(R.string.settings_delete_all_title)) },
            text = { Text(stringResource(R.string.settings_delete_all_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    onDeleteAllProofs()
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
