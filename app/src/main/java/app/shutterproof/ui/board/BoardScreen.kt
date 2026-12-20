package app.shutterproof.ui.board

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shutterproof.R
import app.shutterproof.data.PhotoStore
import app.shutterproof.domain.CheckpointState
import app.shutterproof.domain.ExpiryRule
import app.shutterproof.domain.routineSummary
import app.shutterproof.ui.common.ProofImage
import app.shutterproof.ui.common.TimeFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    states: List<CheckpointState>?,
    now: Long,
    photos: PhotoStore,
    onOpenProof: (Long) -> Unit,
    onCheck: (Long) -> Unit,
    onLeaving: () -> Unit,
    onManage: () -> Unit,
    onSettings: () -> Unit,
    onAddCheckpoint: () -> Unit,
) {
    val summary = states.orEmpty().routineSummary(now)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.board_title))
                        if (summary.total > 0) {
                            Text(
                                text = if (summary.allChecked) {
                                    stringResource(R.string.tile_subtitle_all)
                                } else {
                                    pluralStringResource(R.plurals.progress_checked, summary.total, summary.checked, summary.total)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onManage) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit_checkpoints))
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.action_settings))
                    }
                },
            )
        },
        floatingActionButton = {
            if (summary.total > 0) {
                ExtendedFloatingActionButton(
                    onClick = onLeaving,
                    // Material3 hides an extended FAB's text from accessibility and uses the icon's description.
                    icon = { Icon(painterResource(R.drawable.ic_camera), contentDescription = stringResource(R.string.leaving)) },
                    text = { Text(stringResource(R.string.leaving)) },
                )
            }
        },
    ) { padding ->
        when {
            states == null -> Unit
            states.isEmpty() -> EmptyBoard(onAddCheckpoint, Modifier.padding(padding))
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(states, key = { it.checkpoint.id }) { state ->
                    CheckpointCard(state, now, photos, onOpenProof, onCheck)
                }
            }
        }
    }
}

@Composable
private fun CheckpointCard(
    state: CheckpointState,
    now: Long,
    photos: PhotoStore,
    onOpenProof: (Long) -> Unit,
    onCheck: (Long) -> Unit,
) {
    val context = LocalContext.current
    val checkpoint = state.checkpoint
    // Only a proof that has not expired counts, even if the cleanup has not run yet.
    val proof = state.currentProof(now)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (proof != null) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        onClickLabel = stringResource(if (proof != null) R.string.card_action_view else R.string.card_action_check),
                        onClick = { if (proof != null) onOpenProof(checkpoint.id) else onCheck(checkpoint.id) },
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val thumbModifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                val photo = proof?.photo
                if (photo != null) {
                    ProofImage(photos.thumbFile(photo), contentDescription = null, modifier = thumbModifier)
                } else {
                    Box(
                        modifier = thumbModifier.background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(checkpoint.emoji, fontSize = 26.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = checkpoint.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (proof != null) {
                        val detail = if (proof.photo == null) stringResource(R.string.status_no_photo) else checkpoint.statement
                        Text(
                            text = "✓ " + stringResource(
                                R.string.status_checked,
                                TimeFormat.dayTime(context, proof.takenAt, now),
                                detail,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                if (checkpoint.expiry == ExpiryRule.UNTIL_CLEARED) R.string.status_none else R.string.status_not_today,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        state.lastCheckedAt?.let { last ->
                            Text(
                                text = stringResource(R.string.status_last, TimeFormat.dayTime(context, last, now)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            FilledTonalIconButton(onClick = { onCheck(checkpoint.id) }, modifier = Modifier.padding(end = 12.dp)) {
                Icon(painterResource(R.drawable.ic_camera), contentDescription = stringResource(R.string.card_action_check))
            }
        }
    }
}

@Composable
private fun EmptyBoard(onAddCheckpoint: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_camera),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = stringResource(R.string.board_empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.board_empty_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onAddCheckpoint) { Text(stringResource(R.string.board_add_checkpoint)) }
        }
    }
}
