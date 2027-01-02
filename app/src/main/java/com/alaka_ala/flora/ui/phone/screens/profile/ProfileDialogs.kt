package com.alaka_ala.flora.ui.phone.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.model.ImportPreview
import com.alaka_ala.flora.domain.profile.model.ImportStrategy
import kotlinx.coroutines.launch

@Composable
fun ImportPreviewDialog(
    preview: ImportPreview,
    strategy: ImportStrategy,
    isBusy: Boolean,
    onSelectStrategy: (ImportStrategy) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        shape = RoundedCornerShape(26.dp),
        containerColor = colors.surface,
        title = {
            Text(
                text = resources.getString(R.string.profile_import_dialog_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = resources.getString(R.string.profile_import_preview_verified),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = resources.getString(
                        R.string.profile_import_preview_profile,
                        preview.profileNickname,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                )
                Text(
                    text = resources.getString(
                        R.string.profile_import_preview_created,
                        formatProfileDate(preview.profileCreatedAt),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = resources.getString(
                        R.string.profile_import_preview_exported,
                        formatExportDate(preview.exportedAt),
                        preview.sourceAppVersion,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = resources.getString(
                        R.string.profile_import_preview_schema,
                        preview.schemaVersion,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = resources.getString(
                        R.string.profile_import_preview_favorites,
                        preview.activeFavoritesCount,
                        preview.historyCount,
                        preview.sessionsCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                )
                Text(
                    text = resources.getString(
                        R.string.profile_import_preview_extra,
                        preview.eventsCount,
                        preview.resumePointsCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = if (preview.appearanceIncluded) {
                        resources.getString(
                            R.string.profile_import_preview_personalization,
                            preview.searchQueriesCount,
                        )
                    } else {
                        resources.getString(
                            R.string.profile_import_preview_personalization_missing
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                ImportStrategyOption(
                    selected = strategy == ImportStrategy.MERGE,
                    title = resources.getString(R.string.profile_import_preview_merge_title),
                    description = resources.getString(R.string.profile_import_preview_merge_desc),
                    onClick = { onSelectStrategy(ImportStrategy.MERGE) },
                )
                if (strategy == ImportStrategy.MERGE) {
                    Text(
                        text = resources.getString(
                            R.string.profile_import_preview_merge_stats,
                            preview.favoritesToAdd,
                            preview.historyToAdd,
                            preview.sessionsToAdd,
                            preview.eventsToAdd,
                            preview.favoritesToUpdate,
                            preview.historyToUpdate,
                        ),
                        modifier = Modifier.padding(start = 40.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    if (preview.appearanceIncluded) {
                        Text(
                            text = resources.getString(
                                R.string.profile_import_preview_merge_search_stats,
                                preview.searchQueriesToAdd,
                            ),
                            modifier = Modifier.padding(start = 40.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                ImportStrategyOption(
                    selected = strategy == ImportStrategy.REPLACE,
                    title = resources.getString(R.string.profile_import_preview_replace_title),
                    description = resources.getString(R.string.profile_import_preview_replace_desc),
                    onClick = { onSelectStrategy(ImportStrategy.REPLACE) },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.onPrimary,
                    )
                } else {
                    Text(resources.getString(R.string.profile_import_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(resources.getString(R.string.profile_cancel))
            }
        },
    )
}

@Composable
private fun ImportStrategyOption(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 4.dp, top = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun AutoDeleteDialog(
    currentDays: Int,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    var selectedDays by remember(currentDays) { mutableIntStateOf(currentDays) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = colors.surface,
        title = {
            Text(
                text = resources.getString(R.string.profile_autodelete_dialog_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                Text(
                    text = resources.getString(R.string.profile_autodelete_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Column(modifier = Modifier.selectableGroup()) {
                    ProfileRules.autoDeleteOptions.forEach { days ->
                        val label = if (days == 0) {
                            resources.getString(R.string.profile_autodelete_never)
                        } else {
                            resources.getString(R.string.profile_autodelete_days_option, days)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selectedDays == days,
                                    onClick = { selectedDays = days },
                                    role = Role.RadioButton,
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selectedDays == days, onClick = null)
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(selectedDays) }) {
                Text(
                    text = resources.getString(R.string.profile_autodelete_apply),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(resources.getString(R.string.profile_cancel))
            }
        },
    )
}

@Composable
fun ClearHistoryDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = colors.surface,
        title = {
            Text(
                text = resources.getString(R.string.profile_clear_history_dialog_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = resources.getString(R.string.profile_clear_history_dialog_message),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = resources.getString(R.string.profile_clear_history_confirm),
                    color = colors.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(resources.getString(R.string.profile_cancel))
            }
        },
    )
}

@Composable
fun WipeProfileDialog(
    onDismiss: () -> Unit,
    onWipe: suspend (String) -> Boolean,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var stage by remember { mutableIntStateOf(1) }
    var confirmation by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var showTypo by remember { mutableStateOf(false) }

    if (stage == 1) {
        AlertDialog(
            onDismissRequest = { if (!submitting) onDismiss() },
            shape = RoundedCornerShape(26.dp),
            containerColor = colors.surface,
            title = {
                Text(
                    text = resources.getString(R.string.profile_wipe_dialog_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = resources.getString(R.string.profile_wipe_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(onClick = { stage = 2 }) {
                    Text(
                        text = resources.getString(R.string.profile_wipe_dialog_continue),
                        color = colors.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(resources.getString(R.string.profile_cancel))
                }
            },
        )
    } else {
        val expectedWord = resources.getString(R.string.profile_wipe_confirmation_word)
        val matches = confirmation == expectedWord
        AlertDialog(
            onDismissRequest = { if (!submitting) onDismiss() },
            shape = RoundedCornerShape(26.dp),
            containerColor = colors.surface,
            title = {
                Text(
                    text = resources.getString(R.string.profile_wipe_second_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column {
                    Text(
                        text = resources.getString(R.string.profile_wipe_second_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = {
                            confirmation = it.take(16)
                            showTypo = false
                        },
                        modifier = Modifier
                            .fillMaxWidth(),
                        label = {
                            Text(resources.getString(R.string.profile_wipe_input_label))
                        },
                        singleLine = true,
                        isError = showTypo || (confirmation.isNotEmpty() && !matches && showTypo),
                        supportingText = {
                            if (showTypo) {
                                Text(resources.getString(R.string.profile_wipe_input_error))
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { }),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!matches) {
                            showTypo = true
                        } else if (!submitting) {
                            submitting = true
                            scope.launch {
                                // В репозиторий передаём каноническое слово: оно
                                // проверяется там и не зависит от языка интерфейса.
                                val success = onWipe(ProfileRules.DELETE_CONFIRMATION)
                                submitting = false
                                if (success) onDismiss()
                            }
                        }
                    },
                    enabled = !submitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = colors.onError,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.onError,
                        )
                    } else {
                        Text(resources.getString(R.string.profile_wipe_confirm))
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    enabled = !submitting,
                ) {
                    Text(resources.getString(R.string.profile_cancel))
                }
            },
        )
    }
}
