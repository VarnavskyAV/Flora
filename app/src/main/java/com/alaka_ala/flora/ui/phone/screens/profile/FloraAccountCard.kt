package com.alaka_ala.flora.ui.phone.screens.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.FloraAccountState
import com.alaka_ala.flora.domain.account.FloraAccountStatus
import com.alaka_ala.flora.ui.common.account.FloraAccountActions
import com.alaka_ala.flora.ui.common.account.FloraAccountDialog
import com.alaka_ala.flora.ui.common.account.floraLastSyncText
import com.alaka_ala.flora.ui.common.account.floraSyncActivityText

/**
 * Карточка необязательного аккаунта Flora в профиле телефона. Вся карточка —
 * одна кнопка, открывающая диалог входа/управления аккаунтом.
 */
@Composable
fun FloraAccountCard(
    state: FloraAccountState,
    actions: FloraAccountActions,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val signedIn = state.status == FloraAccountStatus.SIGNED_IN
    val hasError = state.syncError != null

    ProfileCard(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .clickable(role = Role.Button) { showDialog = true },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = when {
                        !signedIn -> Icons.Outlined.Cloud
                        hasError -> Icons.Outlined.CloudOff
                        else -> Icons.Outlined.CloudDone
                    },
                    contentDescription = null,
                    tint = if (hasError) colors.error else colors.primary,
                    modifier = Modifier.size(26.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.flora_account_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.onSurface,
                    )
                    if (signedIn) {
                        Text(
                            text = state.email ?: state.nickname
                                ?: stringResource(R.string.flora_account_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                )
            }
            if (signedIn) {
                // Две отдельные строки: время последней синхронизации остаётся
                // на месте, а текущий статус меняется только во второй строке.
                // Так карточка не «дёргается» во время отправки и загрузки.
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = floraLastSyncText(state),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = floraSyncActivityText(state),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasError) colors.error else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.flora_account_local_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.flora_account_sign_in),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                )
            }
        }
    }

    if (showDialog) {
        FloraAccountDialog(
            state = state,
            actions = actions,
            isTv = false,
            onDismiss = { showDialog = false },
        )
    }
}
