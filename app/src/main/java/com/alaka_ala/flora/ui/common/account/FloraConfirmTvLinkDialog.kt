package com.alaka_ala.flora.ui.common.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.FloraAccountError
import com.alaka_ala.flora.domain.account.FloraAccountResult
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Телефонная часть сопряжения: уже вошедший пользователь вводит код, который
 * показан на ТВ. После подтверждения ТВ при следующем опросе получит токены.
 */
@Composable
fun FloraConfirmTvLinkDialog(
    actions: FloraAccountActions,
    onDismiss: () -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<FloraAccountError?>(null) }
    var success by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    fun submit() {
        if (busy || code.length != 6) return
        scope.launch {
            busy = true
            error = null
            when (val result = actions.confirmTvLink(code)) {
                is FloraAccountResult.Success -> success = true
                is FloraAccountResult.Failure -> error = result.error
            }
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.flora_pair_phone_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (success) {
                    Text(
                        text = stringResource(R.string.flora_pair_phone_success),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.primary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.flora_pair_phone_instruction),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { raw ->
                            code = raw.filter(Char::isLetterOrDigit)
                                .uppercase(Locale.ROOT)
                                .take(6)
                            error = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        label = { Text(stringResource(R.string.flora_pair_code_label)) },
                        singleLine = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                    )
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
            if (success) {
                Button(onClick = onDismiss) {
                    Text(stringResource(R.string.flora_account_close))
                }
            } else {
                Button(
                    onClick = { submit() },
                    enabled = !busy && code.length == 6,
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary,
                        )
                    } else {
                        Text(stringResource(R.string.flora_pair_phone_confirm))
                    }
                }
            }
        },
        dismissButton = {
            if (!success) {
                TextButton(onClick = onDismiss, enabled = !busy) {
                    Text(stringResource(R.string.flora_account_close))
                }
            }
        },
    )
}
