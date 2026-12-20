package app.shutterproof.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.shutterproof.MainActivity
import app.shutterproof.R
import app.shutterproof.capture.CaptureActivity
import app.shutterproof.container
import app.shutterproof.domain.CheckpointState
import app.shutterproof.domain.ExpiryRule
import app.shutterproof.domain.routineSummary
import app.shutterproof.ui.common.TimeFormat

/**
 * Home-screen status: every checkpoint with the day and time of its current proof, plus a
 * Leaving button. Times always include the weekday, so a widget that somehow missed an
 * update can't pass yesterday's check off as today's.
 */
class StatusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = context.container.repository
        val initial = repository.snapshot()
        provideContent {
            val states by repository.states.collectAsState(initial)
            GlanceTheme {
                StatusContent(states, System.currentTimeMillis())
            }
        }
    }
}

@Composable
private fun StatusContent(states: List<CheckpointState>, now: Long) {
    val context = LocalContext.current
    val summary = states.routineSummary(now)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(16.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .padding(12.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val title = when {
                summary.total == 0 -> context.getString(R.string.app_name)
                summary.allChecked -> context.getString(R.string.tile_subtitle_all)
                else -> context.resources.getQuantityString(
                    R.plurals.progress_checked,
                    summary.total,
                    summary.checked,
                    summary.total,
                )
            }
            Text(
                text = title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            if (summary.total > 0) {
                Row(
                    modifier = GlanceModifier
                        .cornerRadius(18.dp)
                        .background(GlanceTheme.colors.primary)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clickable(actionStartActivity(CaptureActivity.routineIntent(context))),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_camera),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                        modifier = GlanceModifier.size(16.dp),
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = context.getString(R.string.leaving),
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        if (states.isEmpty()) {
            Text(
                text = context.getString(R.string.widget_empty),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()),
            )
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(states, itemId = { it.checkpoint.id }) { state ->
                    StatusRow(state, now)
                }
            }
        }
    }
}

@Composable
private fun StatusRow(state: CheckpointState, now: Long) {
    val context = LocalContext.current
    val checkpoint = state.checkpoint
    val proof = state.currentProof(now)
    val status: String
    val description: String
    if (proof != null) {
        val time = TimeFormat.widgetTime(context, proof.takenAt, now)
        status = context.getString(R.string.widget_checked, time)
        description = context.getString(R.string.widget_checked_cd, checkpoint.name, time)
    } else {
        status = if (checkpoint.expiry == ExpiryRule.UNTIL_CLEARED) "–" else context.getString(R.string.widget_not_today)
        description = context.getString(R.string.widget_unchecked_cd, checkpoint.name)
    }
    // A current proof opens the photo; otherwise the tap takes one.
    val intent = if (proof != null) {
        MainActivity.viewerIntent(context, checkpoint.id)
    } else {
        CaptureActivity.checkIntent(context, checkpoint.id)
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(actionStartActivity(intent))
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = checkpoint.emoji, style = TextStyle(fontSize = 18.sp))
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = checkpoint.name,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = status,
            style = TextStyle(
                color = if (proof != null) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = if (proof != null) FontWeight.Medium else FontWeight.Normal,
            ),
            maxLines = 1,
        )
    }
}
