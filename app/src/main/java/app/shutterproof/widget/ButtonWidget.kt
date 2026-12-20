package app.shutterproof.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.shutterproof.R
import app.shutterproof.capture.CaptureActivity
import app.shutterproof.container
import app.shutterproof.domain.CheckpointState
import app.shutterproof.ui.common.TimeFormat

/** A 1×1 shutter for one checkpoint. The checkpoint is chosen in [ButtonWidgetConfigActivity]. */
class ButtonWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = context.container.repository
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initial = repository.snapshot()
        provideContent {
            val checkpointId = currentState(CHECKPOINT_ID)
            val states by repository.states.collectAsState(initial)
            val state = states.firstOrNull { it.checkpoint.id == checkpointId }
            GlanceTheme {
                ButtonContent(state, appWidgetId, System.currentTimeMillis())
            }
        }
    }

    companion object {
        val CHECKPOINT_ID = longPreferencesKey("checkpoint_id")
    }
}

@Composable
private fun ButtonContent(state: CheckpointState?, appWidgetId: Int, now: Long) {
    val context = LocalContext.current
    val base = GlanceModifier
        .fillMaxSize()
        .appWidgetBackground()
        .cornerRadius(20.dp)

    if (state == null) {
        // Not set up yet, or its checkpoint was deleted: tapping picks a checkpoint.
        Box(
            modifier = base
                .background(GlanceTheme.colors.surfaceVariant)
                .clickable(actionStartActivity(ButtonWidgetConfigActivity.intent(context, appWidgetId)))
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = context.getString(R.string.widget_set_up),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 2,
            )
        }
        return
    }

    val checkpoint = state.checkpoint
    val proof = state.currentProof(now)
    val description = if (proof != null) {
        context.getString(R.string.widget_checked_cd, checkpoint.name, TimeFormat.widgetTime(context, proof.takenAt, now))
    } else {
        context.getString(R.string.widget_unchecked_cd, checkpoint.name)
    }
    val textColor = if (proof != null) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSurface
    Box(
        modifier = base
            .background(if (proof != null) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.widgetBackground)
            .clickable(actionStartActivity(CaptureActivity.checkIntent(context, checkpoint.id)))
            .semantics { contentDescription = description }
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = checkpoint.emoji, style = TextStyle(fontSize = 22.sp, textAlign = TextAlign.Center))
            if (proof != null) {
                Text(
                    text = context.getString(R.string.widget_checked, TimeFormat.time(context, proof.takenAt)),
                    style = TextStyle(color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
                Text(
                    text = TimeFormat.widgetDay(context, proof.takenAt, now),
                    style = TextStyle(color = textColor, fontSize = 10.sp, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            } else {
                Text(
                    text = checkpoint.name,
                    style = TextStyle(color = textColor, fontSize = 11.sp, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}
