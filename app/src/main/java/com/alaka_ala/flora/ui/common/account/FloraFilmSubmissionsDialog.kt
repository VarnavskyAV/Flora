package com.alaka_ala.flora.ui.common.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.FilmSubmissionCreateResult
import com.alaka_ala.flora.domain.account.FilmSubmissionItem
import com.alaka_ala.flora.domain.account.FilmSubmissionsResult
import com.alaka_ala.flora.domain.account.FloraAccountError
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Заявки на фильмы: форма предложения (Kinopoisk ID + комментарий) и список
 * собственных заявок со статусами. Доступно только вошедшему пользователю.
 */
@Composable
fun FloraFilmSubmissionsDialog(
    actions: FloraAccountActions,
    onDismiss: () -> Unit,
) {
    var items by remember { mutableStateOf<List<FilmSubmissionItem>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var pages by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<FloraAccountError?>(null) }
    var kinopoiskId by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<FloraAccountError?>(null) }
    var submitted by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    fun loadFirst() {
        scope.launch {
            loading = true
            listError = null
            when (val result = actions.loadSubmissions(1, PAGE_SIZE)) {
                is FilmSubmissionsResult.Success -> {
                    items = result.page.items
                    page = result.page.page
                    pages = result.page.pages.coerceAtLeast(1)
                    total = result.page.total
                }

                is FilmSubmissionsResult.Failure -> listError = result.error
            }
            loading = false
        }
    }

    fun loadNext() {
        if (loadingMore || page >= pages) return
        scope.launch {
            loadingMore = true
            when (val result = actions.loadSubmissions(page + 1, PAGE_SIZE)) {
                is FilmSubmissionsResult.Success -> {
                    items = items + result.page.items
                    page = result.page.page
                    pages = result.page.pages.coerceAtLeast(1)
                    total = result.page.total
                }

                is FilmSubmissionsResult.Failure -> listError = result.error
            }
            loadingMore = false
        }
    }

    fun submit() {
        if (submitting) return
        val id = kinopoiskId.trim().toIntOrNull()
        if (id == null || id <= 0) {
            formError = FloraAccountError.VALIDATION
            return
        }
        scope.launch {
            submitting = true
            formError = null
            when (val result = actions.submitFilm(id, note)) {
                is FilmSubmissionCreateResult.Success -> {
                    submitted = true
                    kinopoiskId = ""
                    note = ""
                    loadFirst()
                }

                is FilmSubmissionCreateResult.Failure -> formError = result.error
            }
            submitting = false
        }
    }

    LaunchedEffect(Unit) {
        loadFirst()
    }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text(stringResource(R.string.flora_submissions_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.flora_submissions_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = kinopoiskId,
                    onValueChange = {
                        kinopoiskId = it.filter(Char::isDigit).take(10)
                        formError = null
                        submitted = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.flora_submissions_kinopoisk_id)) },
                    supportingText = {
                        Text(stringResource(R.string.flora_submissions_kinopoisk_id_hint))
                    },
                    singleLine = true,
                    enabled = !submitting,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = {
                        note = it.take(1000)
                        formError = null
                        submitted = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.flora_submissions_note)) },
                    supportingText = {
                        Text(stringResource(R.string.flora_submissions_note_hint))
                    },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !submitting,
                )
                formError?.let { kind ->
                    Text(
                        text = floraAccountErrorText(kind),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }
                if (submitted) {
                    Text(
                        text = stringResource(R.string.flora_submissions_sent),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                    )
                }
                Button(
                    onClick = { submit() },
                    enabled = !submitting && kinopoiskId.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary,
                        )
                    } else {
                        Text(stringResource(R.string.flora_submissions_submit))
                    }
                }

                HorizontalDivider()

                Text(
                    text = if (total > 0) {
                        stringResource(R.string.flora_submissions_my_title, total)
                    } else {
                        stringResource(R.string.flora_submissions_my_title_empty)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                )
                when {
                    loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.flora_submissions_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    listError != null && items.isEmpty() -> {
                        Text(
                            text = floraAccountErrorText(listError!!),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                        )
                        TextButton(onClick = { loadFirst() }) {
                            Text(stringResource(R.string.flora_pair_retry))
                        }
                    }

                    items.isEmpty() -> Text(
                        text = stringResource(R.string.flora_submissions_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )

                    else -> {
                        items.forEach { item ->
                            SubmissionRow(item = item)
                        }
                        listError?.let { kind ->
                            Text(
                                text = floraAccountErrorText(kind),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error,
                            )
                        }
                        if (page < pages) {
                            TextButton(
                                onClick = { loadNext() },
                                enabled = !loadingMore,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (loadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(stringResource(R.string.flora_submissions_load_more))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text(stringResource(R.string.flora_account_close))
            }
        },
    )
}

@Composable
private fun SubmissionRow(item: FilmSubmissionItem) {
    val colors = MaterialTheme.colorScheme
    val statusColor = when (item.status.trim().lowercase(Locale.ROOT)) {
        "approved" -> colors.primary
        "rejected" -> colors.error
        else -> colors.tertiary
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.filmName?.takeIf { it.isNotBlank() }
                    ?: item.kinopoiskId?.let { stringResource(R.string.flora_submissions_item_id, it) }
                    ?: stringResource(R.string.flora_submissions_title),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = floraSubmissionStatusText(item.status),
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
            )
        }
        item.note?.takeIf { it.isNotBlank() }?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        item.reviewComment?.takeIf { it.isNotBlank() }?.let { comment ->
            Text(
                text = stringResource(R.string.flora_submissions_review_comment, comment),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
    }
}

private const val PAGE_SIZE = 20
