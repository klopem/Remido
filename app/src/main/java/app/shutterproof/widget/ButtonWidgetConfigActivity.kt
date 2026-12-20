package app.shutterproof.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.shutterproof.MainActivity
import app.shutterproof.R
import app.shutterproof.container
import app.shutterproof.data.Checkpoint
import app.shutterproof.data.Settings
import app.shutterproof.ui.theme.ShutterproofTheme
import app.shutterproof.ui.theme.isDark
import kotlinx.coroutines.launch

/** Picks the checkpoint a one-tap widget checks, when it is placed or reconfigured. */
class ButtonWidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out without a choice cancels placing the widget.
        setResult(RESULT_CANCELED, resultIntent())
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(Settings())
            val checkpoints by container.repository.checkpoints.collectAsStateWithLifecycle(null)
            ShutterproofTheme(darkTheme = settings.theme.isDark()) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(stringResource(R.string.widget_pick_title)) },
                            navigationIcon = {
                                IconButton(onClick = ::finish) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    },
                ) { padding ->
                    val list = checkpoints
                    when {
                        list == null -> Unit
                        list.isEmpty() -> EmptyPicker(Modifier.padding(padding))
                        else -> LazyColumn(contentPadding = padding) {
                            items(list, key = { it.id }) { checkpoint ->
                                ListItem(
                                    onClick = { choose(checkpoint) },
                                    supportingContent = { Text(checkpoint.statement) },
                                    leadingContent = { Text(checkpoint.emoji, fontSize = 24.sp) },
                                ) {
                                    Text(checkpoint.name)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun EmptyPicker(modifier: Modifier) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.widget_pick_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = {
                    startActivity(Intent(this@ButtonWidgetConfigActivity, MainActivity::class.java))
                    finish()
                }) {
                    Text(stringResource(R.string.capture_open_app))
                }
            }
        }
    }

    private fun choose(checkpoint: Checkpoint) {
        lifecycleScope.launch {
            val context = this@ButtonWidgetConfigActivity
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(context, glanceId) { it[ButtonWidget.CHECKPOINT_ID] = checkpoint.id }
            ButtonWidget().update(context, glanceId)
            setResult(RESULT_OK, resultIntent())
            finish()
        }
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

    companion object {
        /** Reopens the picker for a placed widget whose checkpoint is missing. */
        fun intent(context: Context, appWidgetId: Int): Intent =
            Intent(context, ButtonWidgetConfigActivity::class.java)
                .setData("shutterproof://configure/$appWidgetId".toUri())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
}
