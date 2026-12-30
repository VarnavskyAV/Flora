package com.alaka_ala.flora.ui.phone.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.transfer.BackupLanReceiveState
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSendState
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSource
import com.alaka_ala.flora.domain.profile.transfer.parseBackupLanEndpoint

/**
 * Одноразовая выдача резервной копии. Код и адрес показываются только на этом
 * экране; закрытие диалога останавливает сервер и снимает mDNS-объявление.
 */
@Composable
fun LanSendDialog(
    state: BackupLanSendState,
    onStop: () -> Unit,
) {
    if (state is BackupLanSendState.Idle) return
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onStop,
        shape = RoundedCornerShape(26.dp),
        containerColor = colors.surface,
        title = {
            Text(
                text = resources.getString(R.string.lan_send_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state) {
                    BackupLanSendState.Idle -> Unit
                    BackupLanSendState.Preparing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = resources.getString(R.string.lan_send_preparing),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }

                    is BackupLanSendState.Waiting -> {
                        Text(
                            text = resources.getString(R.string.lan_send_instruction),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.primary,
                            )
                            Text(
                                text = resources.getString(R.string.lan_send_waiting),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary,
                            )
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceVariant.copy(alpha = 0.45f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = resources.getString(R.string.lan_code_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                )
                                Text(
                                    text = spacedLanCode(state.offer.code),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 3.sp,
                                    ),
                                    color = colors.onSurface,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = resources.getString(R.string.lan_send_address_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                )
                                state.offer.addresses.forEach { address ->
                                    Text(
                                        text = address.display,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        color = colors.onSurface,
                                    )
                                }
                            }
                        }
                        Text(
                            text = resources.getString(R.string.lan_send_manual_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = resources.getString(R.string.lan_send_ttl_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    BackupLanSendState.Sending -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = resources.getString(R.string.lan_send_sending),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }

                    BackupLanSendState.Delivered -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = colors.primary,
                            )
                            Text(
                                text = resources.getString(R.string.lan_send_delivered_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                        }
                        Text(
                            text = resources.getString(R.string.lan_send_delivered_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    is BackupLanSendState.Failed -> {
                        Text(
                            text = lanBackupFailureText(resources, state.reason),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (state) {
                BackupLanSendState.Preparing, is BackupLanSendState.Waiting -> {
                    TextButton(onClick = onStop) {
                        Text(resources.getString(R.string.lan_action_stop))
                    }
                }

                BackupLanSendState.Delivered, is BackupLanSendState.Failed -> {
                    Button(
                        onClick = onStop,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text(resources.getString(R.string.lan_action_close))
                    }
                }

                BackupLanSendState.Sending -> {
                    TextButton(onClick = onStop) {
                        Text(resources.getString(R.string.lan_action_stop))
                    }
                }

                BackupLanSendState.Idle -> Unit
            }
        },
    )
}

/**
 * Поиск отправителя и загрузка копии. После успеха диалог закрывается, а
 * ViewModel открывает обычный ImportPreviewDialog — импорт без предпросмотра
 * и подтверждения не происходит.
 */
@Composable
fun LanReceiveDialog(
    state: BackupLanReceiveState,
    onRefresh: () -> Unit,
    onReceive: (BackupLanSource, String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!state.active) return
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showManual by rememberSaveable { mutableStateOf(false) }
    var manualAddress by rememberSaveable { mutableStateOf("") }
    var manualSelected by rememberSaveable { mutableStateOf(false) }
    var manualInvalid by remember { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var errorDismissed by remember { mutableStateOf(false) }

    LaunchedEffect(state.failure) {
        errorDismissed = false
    }

    val selectedSource = state.sources.firstOrNull { it.id == selectedId }
    val manualEndpoint = parseBackupLanEndpoint(manualAddress)
    val manualTarget = if (manualSelected && manualEndpoint != null) {
        BackupLanSource(
            id = "manual:${manualEndpoint.display}",
            name = resources.getString(R.string.lan_receive_manual_source),
            endpoint = manualEndpoint,
        )
    } else {
        null
    }
    val target = manualTarget ?: selectedSource
    val receiving = state.receiving
    val canSubmit = target != null && code.length == 6 && receiving == null

    fun clearOldError() {
        errorDismissed = true
    }

    fun applyManualAddress() {
        if (parseBackupLanEndpoint(manualAddress) == null) {
            manualSelected = false
            manualInvalid = true
        } else {
            selectedId = null
            manualSelected = true
            manualInvalid = false
            clearOldError()
        }
    }

    fun submit() {
        val current = target ?: return
        if (code.length == 6 && receiving == null) {
            onReceive(current, code)
        }
    }

    AlertDialog(
        onDismissRequest = { if (receiving == null) onDismiss() },
        shape = RoundedCornerShape(26.dp),
        containerColor = colors.surface,
        title = {
            Text(
                text = resources.getString(R.string.lan_receive_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (receiving != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = resources.getString(
                                R.string.lan_receive_receiving,
                                receiving.name,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = resources.getString(R.string.lan_receive_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    if (state.failure != null && !errorDismissed) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.errorContainer,
                            contentColor = colors.onErrorContainer,
                        ) {
                            Text(
                                text = lanBackupFailureText(resources, state.failure),
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    state.sources.forEach { source ->
                        LanSourceRow(
                            source = source,
                            selected = !manualSelected && source.id == selectedId,
                            onClick = {
                                selectedId = source.id
                                manualSelected = false
                                manualInvalid = false
                                clearOldError()
                            },
                        )
                    }
                    if (state.isDiscovering) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.primary,
                            )
                            Text(
                                text = resources.getString(R.string.lan_receive_searching),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    } else if (state.sources.isEmpty()) {
                        Text(
                            text = resources.getString(
                                if (state.discoveryFailed) R.string.lan_receive_discovery_failed
                                else R.string.lan_receive_empty
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = onRefresh,
                        enabled = !state.isDiscovering,
                    ) {
                        Text(resources.getString(R.string.lan_receive_refresh))
                    }
                    TextButton(
                        onClick = {
                            showManual = !showManual
                            if (!showManual) manualSelected = false
                            manualInvalid = false
                        },
                    ) {
                        Text(
                            resources.getString(
                                if (showManual) R.string.lan_receive_manual_hide
                                else R.string.lan_receive_manual_show
                            )
                        )
                    }
                    if (showManual) {
                        OutlinedTextField(
                            value = manualAddress,
                            onValueChange = { value ->
                                manualAddress = value.take(300)
                                manualSelected = false
                                manualInvalid = false
                                clearOldError()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Text(resources.getString(R.string.lan_receive_manual_label))
                            },
                            placeholder = {
                                Text(
                                    resources.getString(R.string.lan_receive_manual_placeholder)
                                )
                            },
                            singleLine = true,
                            isError = manualInvalid,
                            supportingText = {
                                if (manualInvalid) {
                                    Text(
                                        resources.getString(R.string.lan_receive_manual_invalid)
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { applyManualAddress() }),
                            shape = RoundedCornerShape(14.dp),
                        )
                        TextButton(
                            onClick = { applyManualAddress() },
                            enabled = manualAddress.isNotBlank(),
                        ) {
                            Text(resources.getString(R.string.lan_receive_manual_apply))
                        }
                    }
                    if (target != null) {
                        Text(
                            text = resources.getString(R.string.lan_receive_selected, target.name),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                        )
                        OutlinedTextField(
                            value = code,
                            onValueChange = { value ->
                                code = value.filter(Char::isDigit).take(6)
                                clearOldError()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Text(resources.getString(R.string.lan_receive_code_label))
                            },
                            supportingText = {
                                Text(resources.getString(R.string.lan_receive_code_support))
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (receiving != null) {
                Button(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                }
            } else {
                Button(
                    onClick = { submit() },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text(resources.getString(R.string.lan_receive_submit))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = receiving == null,
            ) {
                Text(resources.getString(R.string.lan_action_close))
            }
        },
    )
}

@Composable
private fun LanSourceRow(
    source: BackupLanSource,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.4f),
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.55f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp, end = 8.dp),
            ) {
                Text(
                    text = source.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = source.endpoint.display,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal fun spacedLanCode(code: String): String =
    if (code.length == 6) code.substring(0, 3) + " " + code.substring(3) else code
