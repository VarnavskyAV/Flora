package com.alaka_ala.flora.ui.common.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.FloraAccountError
import com.alaka_ala.flora.domain.account.FloraLinkPollResult
import com.alaka_ala.flora.domain.account.FloraTvLinkRequestResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Сопряжение ТВ: устройство показывает одноразовый код, телефон подтверждает его
 * вошедшим аккаунтом. Пока диалог открыт, статус кода опрашивается раз в 2,5 с.
 * После подтверждения менеджер сохраняет токены и запускает обычную синхронизацию.
 */
@Composable
fun FloraTvLinkDialog(
    actions: FloraAccountActions,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf<String?>(null) }
    var expiresInSeconds by remember { mutableStateOf<Long?>(null) }
    var requestError by remember { mutableStateOf<FloraAccountError?>(null) }
    var pollError by remember { mutableStateOf<FloraAccountError?>(null) }
    var expired by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(attempt) {
        code = null
        expiresInSeconds = null
        requestError = null
        pollError = null
        expired = false
        when (val result = actions.requestTvLink()) {
            is FloraTvLinkRequestResult.Success -> {
                code = result.link.code
                expiresInSeconds = result.link.expiresInSeconds
            }

            is FloraTvLinkRequestResult.Failure -> requestError = result.error
        }
    }

    LaunchedEffect(code) {
        val currentCode = code ?: return@LaunchedEffect
        while (currentCoroutineContext().isActive) {
            when (val result = actions.pollTvLink(currentCode)) {
                FloraLinkPollResult.Confirmed -> {
                    onDismiss()
                    return@LaunchedEffect
                }

                FloraLinkPollResult.Waiting -> Unit
                FloraLinkPollResult.Expired -> {
                    expired = true
                    return@LaunchedEffect
                }

                is FloraLinkPollResult.Failure -> {
                    pollError = result.error
                    return@LaunchedEffect
                }
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    val failed = requestError != null || pollError != null || expired
    val requestErrorKind = requestError
    val pollErrorKind = pollError

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.flora_pair_tv_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.flora_pair_tv_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                when {
                    requestErrorKind != null -> Text(
                        text = floraAccountErrorText(requestErrorKind),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )

                    expired -> Text(
                        text = stringResource(R.string.flora_pair_tv_expired),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )

                    pollErrorKind != null -> Text(
                        text = floraAccountErrorText(pollErrorKind),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )

                    code == null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.flora_pair_tv_requesting),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    else -> {
                        Text(
                            text = stringResource(R.string.flora_pair_tv_code_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = code.orEmpty(),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 8.sp,
                            ),
                            color = colors.primary,
                        )
                        expiresInSeconds?.let { seconds ->
                            val minutes = ((seconds + 59) / 60).coerceAtLeast(1L)
                            Text(
                                text = stringResource(R.string.flora_pair_tv_ttl_minutes, minutes),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = stringResource(R.string.flora_pair_tv_waiting),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (failed) {
                Button(onClick = { attempt++ }) {
                    Text(stringResource(R.string.flora_pair_retry))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.flora_account_close))
                }
            }
        },
        dismissButton = {
            if (failed) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.flora_account_close))
                }
            }
        },
    )
}

private const val POLL_INTERVAL_MS = 2_500L
