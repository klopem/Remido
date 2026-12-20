package app.shutterproof.ui.manage

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shutterproof.R
import app.shutterproof.data.Checkpoint
import app.shutterproof.domain.ExpiryRule
import app.shutterproof.ui.common.BackButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageScreen(
    checkpoints: List<Checkpoint>?,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onAdd: () -> Unit,
    onMove: (Long, Int) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.manage_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                // Material3 hides an extended FAB's text from accessibility and uses the icon's description.
                icon = { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.manage_add)) },
                text = { Text(stringResource(R.string.manage_add)) },
            )
        },
    ) { padding ->
        val list = checkpoints.orEmpty()
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
        ) {
            itemsIndexed(list, key = { _, checkpoint -> checkpoint.id }) { index, checkpoint ->
                val details = buildList {
                    add(checkpoint.statement)
                    if (checkpoint.inRoutine) add(stringResource(R.string.manage_in_routine))
                    if (checkpoint.expiry == ExpiryRule.UNTIL_CLEARED) add(stringResource(R.string.manage_until_cleared))
                }
                ListItem(
                    onClick = { onEdit(checkpoint.id) },
                    modifier = Modifier.animateItem(),
                    supportingContent = { Text(details.joinToString(" · ")) },
                    leadingContent = { Text(checkpoint.emoji, fontSize = 26.sp) },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { onMove(checkpoint.id, -1) }, enabled = index > 0) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.manage_move_up, checkpoint.name),
                                )
                            }
                            IconButton(onClick = { onMove(checkpoint.id, 1) }, enabled = index < list.lastIndex) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.manage_move_down, checkpoint.name),
                                )
                            }
                        }
                    },
                ) {
                    Text(checkpoint.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
