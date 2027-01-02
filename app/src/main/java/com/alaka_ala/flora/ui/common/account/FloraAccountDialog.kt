package com.alaka_ala.flora.ui.common.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.AccountSyncFrequency
import com.alaka_ala.flora.domain.account.FloraAccountError
import com.alaka_ala.flora.domain.account.FloraAccountResult
import com.alaka_ala.flora.domain.account.FloraAccountState
import com.alaka_ala.flora.domain.account.FloraAccountStatus
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/**
 * Необязательный вход в аккаунт Flora. Один диалог используется и на телефоне,
 * и на ТВ: он не знает о FloraLib и вызывает только действия [FloraAccountActions].
 */
@Composable
fun FloraAccountDialog(
    state: FloraAccountState,
    actions: FloraAccountActions,
    isTv: Boolean,
    onDismiss: () -> Unit,
) {
    val signedIn = state.status == FloraAccountStatus.SIGNED_IN
    var registerMode by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<FloraAccountError?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var showTvLink by remember { mutableStateOf(false) }
    var showConfirmLink by remember { mutableStateOf(false) }
    var showSubmissions by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(signedIn, registerMode) {
        if (!signedIn) {
            // На ТВ диалог открывается с пульта: сразу ставим фокус на email.
            runCatching { focusRequester.requestFocus() }
        }
    }
    LaunchedEffect(signedIn) {
        if (signedIn) error = null
    }

    fun submit() {
        if (state.isBusy) return
        scope.launch {
            error = null
            val result = if (registerMode) {
                actions.register(email, password, nickname)
            } else {
                actions.login(email, password)
            }
            if (result is FloraAccountResult.Failure) error = result.error
        }
    }

    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        title = {
            Text(
                text = stringResource(
                    when {
                        signedIn -> R.string.flora_account_title
                        registerMode -> R.string.flora_account_register_title
                        else -> R.string.flora_account_login_title
                    }
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (signedIn) {
                    val syncDisabled = state.syncFrequency == AccountSyncFrequency.NEVER
                    SignedInContent(state = state)
                    if (syncDisabled) {
                        Text(
                            text = stringResource(R.string.flora_account_sync_disabled),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = actions.syncNow,
                        enabled = !state.isBusy && !state.isSyncing && !syncDisabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.flora_account_sync_now))
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch { actions.restore() }
                        },
                        enabled = !state.isBusy && !state.isRestoring && !syncDisabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.isRestoring) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(stringResource(R.string.flora_account_restore))
                        }
                    }
                    OutlinedButton(
                        onClick = { showSubmissions = true },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.flora_submissions_open))
                    }
                    if (!isTv) {
                        OutlinedButton(
                            onClick = { showConfirmLink = true },
                            enabled = !state.isBusy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.flora_pair_phone_open))
                        }
                    }
                    OutlinedButton(
                        onClick = { showLogoutConfirm = true },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.flora_account_logout))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.flora_account_local_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    if (isTv) {
                        OutlinedButton(
                            onClick = { showTvLink = true },
                            enabled = !state.isBusy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.flora_pair_tv_login_button))
                        }
                        Text(
                            text = stringResource(R.string.flora_pair_or_email),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            error = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        label = { Text(stringResource(R.string.flora_account_email)) },
                        singleLine = true,
                        enabled = !state.isBusy,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.flora_account_password)) },
                        singleLine = true,
                        enabled = !state.isBusy,
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = stringResource(
                                        if (showPassword) {
                                            R.string.flora_account_hide_password
                                        } else {
                                            R.string.flora_account_show_password
                                        }
                                    ),
                                )
                            }
                        },
                        supportingText = if (registerMode) {
                            { Text(stringResource(R.string.flora_account_password_hint)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (registerMode) ImeAction.Next else ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!registerMode) submit()
                            },
                        ),
                    )
                    if (registerMode) {
                        OutlinedTextField(
                            value = nickname,
                            onValueChange = {
                                nickname = it
                                error = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.flora_account_nickname)) },
                            singleLine = true,
                            enabled = !state.isBusy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                        )
                    }
                    error?.let { kind ->
                        Text(
                            text = floraAccountErrorText(kind),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (signedIn) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.flora_account_close))
                }
            } else {
                Button(
                    onClick = { submit() },
                    enabled = !state.isBusy && email.isNotBlank() && password.isNotEmpty(),
                ) {
                    if (state.isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary,
                        )
                    } else {
                        Text(
                            stringResource(
                                if (registerMode) {
                                    R.string.flora_account_action_register
                                } else {
                                    R.string.flora_account_action_login
                                }
                            )
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (!signedIn) {
                TextButton(
                    onClick = {
                        registerMode = !registerMode
                        error = null
                    },
                    enabled = !state.isBusy,
                ) {
                    Text(
                        stringResource(
                            if (registerMode) {
                                R.string.flora_account_switch_to_login
                            } else {
                                R.string.flora_account_switch_to_register
                            }
                        )
                    )
                }
            }
        },
    )

    if (showTvLink) {
        FloraTvLinkDialog(
            actions = actions,
            onDismiss = { showTvLink = false },
        )
    }
    if (showConfirmLink) {
        FloraConfirmTvLinkDialog(
            actions = actions,
            onDismiss = { showConfirmLink = false },
        )
    }
    if (showSubmissions) {
        FloraFilmSubmissionsDialog(
            actions = actions,
            onDismiss = { showSubmissions = false },
        )
    }
    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { if (!state.isBusy) showLogoutConfirm = false },
            title = { Text(stringResource(R.string.flora_account_logout_confirm_title)) },
            text = { Text(stringResource(R.string.flora_account_logout_confirm_text)) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        scope.launch {
                            actions.logout()
                            onDismiss()
                        }
                    },
                    enabled = !state.isBusy,
                ) {
                    Text(stringResource(R.string.flora_account_logout))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutConfirm = false },
                    enabled = !state.isBusy,
                ) {
                    Text(stringResource(R.string.flora_pair_cancel))
                }
            },
        )
    }
}

@Composable
private fun SignedInContent(state: FloraAccountState) {
    val colors = MaterialTheme.colorScheme
    val displayName = state.nickname?.takeIf { it.isNotBlank() }
        ?: state.email?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.flora_account_title)
    Text(
        text = displayName,
        style = MaterialTheme.typography.titleMedium,
        color = colors.onSurface,
    )
    state.email?.takeIf { it.isNotBlank() }?.let { email ->
        Text(
            text = stringResource(R.string.flora_account_signed_in_as, email),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
    Text(
        text = floraSyncStatusText(state),
        style = MaterialTheme.typography.bodySmall,
        color = if (state.syncError != null) colors.error else colors.onSurfaceVariant,
    )
    if (state.isRestoring) {
        Text(
            text = stringResource(R.string.flora_account_restoring),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    } else {
        state.restoreError?.let { restoreError ->
            Text(
                text = floraAccountErrorText(restoreError),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
            )
        }
        state.lastRestoredAt?.let { restoredAt ->
            val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(restoredAt))
            Text(
                text = stringResource(R.string.flora_account_restored_at, time),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        state.lastRestore?.takeIf { it.total > 0 }?.let { summary ->
            Text(
                text = stringResource(R.string.flora_account_restored_count, summary.total),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
    Text(
        text = stringResource(R.string.flora_account_logout_note),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
    )
}
