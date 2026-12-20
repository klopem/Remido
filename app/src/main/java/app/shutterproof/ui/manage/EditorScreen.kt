package app.shutterproof.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shutterproof.R
import app.shutterproof.data.Checkpoint
import app.shutterproof.domain.ExpiryRule
import app.shutterproof.domain.Presets
import app.shutterproof.ui.common.BackButton
import app.shutterproof.ui.common.SystemEmoji

private val statementTemplates = listOf(
    R.string.statement_off,
    R.string.statement_locked,
    R.string.statement_unplugged,
    R.string.statement_closed,
)

/** Creates a checkpoint when [existing] is null, otherwise edits it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    existing: Checkpoint?,
    onBack: () -> Unit,
    onSave: (Checkpoint) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val resources = LocalResources.current
    var emoji by rememberSaveable { mutableStateOf(existing?.emoji ?: Presets.emojiSuggestions.first()) }
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var statement by rememberSaveable { mutableStateOf(existing?.statement.orEmpty()) }
    // A new checkpoint's statement follows its name until the user edits it.
    var statementEdited by rememberSaveable { mutableStateOf(existing != null) }
    var expiry by rememberSaveable { mutableStateOf(existing?.expiry ?: ExpiryRule.END_OF_DAY) }
    var inRoutine by rememberSaveable { mutableStateOf(existing?.inRoutine ?: true) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val canSave = name.isNotBlank() && emoji.isNotBlank()
    val save = {
        val trimmedName = name.trim()
        val base = existing ?: Checkpoint(name = trimmedName, emoji = emoji, statement = "")
        onSave(
            base.copy(
                name = trimmedName,
                emoji = emoji.trim(),
                statement = statement.trim().ifEmpty { trimmedName },
                expiry = expiry,
                inRoutine = inRoutine,
            ),
        )
        onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (existing == null) R.string.editor_title_new else R.string.editor_title_edit))
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    TextButton(onClick = save, enabled = canSave) { Text(stringResource(R.string.editor_save)) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { value ->
                    name = value
                    if (!statementEdited) {
                        statement = if (value.isBlank()) "" else resources.getString(R.string.statement_off, value.trim())
                    }
                },
                label = { Text(stringResource(R.string.editor_name)) },
                placeholder = { Text(stringResource(R.string.editor_name_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel(stringResource(R.string.editor_icon))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SystemEmoji.suggestions.forEach { option ->
                    val selected = option == emoji
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { emoji = option }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(option, fontSize = 24.sp)
                    }
                }
            }
            OutlinedTextField(
                value = if (emoji in SystemEmoji.suggestions) "" else emoji,
                onValueChange = { value -> emoji = value.trim().take(MAX_EMOJI_CHARS) },
                label = { Text(stringResource(R.string.editor_icon_custom)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionLabel(stringResource(R.string.editor_statement))
            OutlinedTextField(
                value = statement,
                onValueChange = {
                    statement = it
                    statementEdited = true
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val placeholder = stringResource(R.string.editor_name_placeholder)
            val subject = name.trim().ifEmpty { placeholder }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                statementTemplates.forEach { template ->
                    val suggestion = stringResource(template, subject)
                    SuggestionChip(
                        onClick = {
                            statement = suggestion
                            statementEdited = true
                        },
                        label = { Text(suggestion) },
                    )
                }
            }

            SectionLabel(stringResource(R.string.editor_expiry))
            Column(Modifier.selectableGroup()) {
                ExpiryOption(
                    title = stringResource(R.string.editor_expiry_day),
                    description = stringResource(R.string.editor_expiry_day_desc),
                    selected = expiry == ExpiryRule.END_OF_DAY,
                    onSelect = { expiry = ExpiryRule.END_OF_DAY },
                )
                ExpiryOption(
                    title = stringResource(R.string.editor_expiry_cleared),
                    description = stringResource(R.string.editor_expiry_cleared_desc),
                    selected = expiry == ExpiryRule.UNTIL_CLEARED,
                    onSelect = { expiry = ExpiryRule.UNTIL_CLEARED },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = inRoutine, role = Role.Switch, onValueChange = { inRoutine = it })
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.editor_in_routine), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.editor_in_routine_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = inRoutine, onCheckedChange = null)
            }

            if (existing != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.editor_delete), color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.editor_delete_title, existing.name)) },
            text = { Text(stringResource(R.string.editor_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(existing.id)
                    onBack()
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private const val MAX_EMOJI_CHARS = 16

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun ExpiryOption(title: String, description: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
