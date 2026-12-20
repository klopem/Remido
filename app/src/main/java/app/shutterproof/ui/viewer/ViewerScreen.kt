package app.shutterproof.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shutterproof.R
import app.shutterproof.data.PhotoStore
import app.shutterproof.domain.CheckpointState
import app.shutterproof.ui.common.TimeFormat
import app.shutterproof.ui.common.ZoomableProofImage

/** Full-screen proofs. Swipe between checkpoints; pinch or double-tap to zoom. */
@Composable
fun ViewerScreen(
    states: List<CheckpointState>?,
    now: Long,
    initialCheckpointId: Long,
    photos: PhotoStore,
    onBack: () -> Unit,
    onCheck: (Long) -> Unit,
    onClear: (Long) -> Unit,
) {
    val list = states ?: return
    if (list.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val initialPage = remember { list.indexOfFirst { it.checkpoint.id == initialCheckpointId }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialPage) { list.size }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            key = { page -> list[page].checkpoint.id },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            ProofPage(list[page], now, photos, onCheck, onClear)
        }
        IconButton(
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(4.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun ProofPage(
    state: CheckpointState,
    now: Long,
    photos: PhotoStore,
    onCheck: (Long) -> Unit,
    onClear: (Long) -> Unit,
) {
    val context = LocalContext.current
    val checkpoint = state.checkpoint
    val proof = state.currentProof(now)

    Box(Modifier.fillMaxSize()) {
        val photo = proof?.photo
        if (photo != null) {
            ZoomableProofImage(
                file = photos.fullFile(photo),
                contentDescription = checkpoint.statement,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(checkpoint.emoji, fontSize = 64.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(if (proof != null) R.string.viewer_no_photo else R.string.status_not_today),
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 20.dp),
        ) {
            Text(
                text = "${checkpoint.emoji}  ${if (proof != null) checkpoint.statement else checkpoint.name}",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(4.dp))
            if (proof != null) {
                // Day, time and age together, so an older photo can never pass for a fresh one.
                Text(
                    text = TimeFormat.dayTime(context, proof.takenAt, now) + " · " +
                        TimeFormat.relative(context, proof.takenAt, now),
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.titleMedium,
                )
            } else {
                state.lastCheckedAt?.let { last ->
                    Text(
                        text = stringResource(R.string.status_last, TimeFormat.dayTime(context, last, now)),
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { onCheck(checkpoint.id) }) {
                    Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (proof != null) R.string.viewer_check_again else R.string.viewer_check_now))
                }
                if (proof != null) {
                    OutlinedButton(
                        onClick = { onClear(checkpoint.id) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) {
                        Text(stringResource(R.string.viewer_clear))
                    }
                }
            }
        }
    }
}
