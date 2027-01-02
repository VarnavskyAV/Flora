package com.alaka_ala.flora.ui.phone.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaka_ala.flora.FloraApplication
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.AccountSyncFrequency
import com.alaka_ala.flora.domain.player.source.collapse.CollapsePlaybackPreferences
import com.alaka_ala.flora.domain.player.source.collapse.CollapseStreamPreference
import com.alaka_ala.flora.ui.common.account.descriptionRes
import com.alaka_ala.flora.ui.common.account.shortLabelRes
import com.alaka_ala.flora.ui.common.account.titleRes
import kotlin.math.roundToInt

/**
 * Настройки приложения на телефоне.
 *
 * Здесь собраны параметры источника Collapse и частота синхронизации аккаунта;
 * оформление и стиль плеера открываются отдельными карточками в профиле.
 * Параметры показаны компактными дискретными ползунками, чтобы список
 * вариантов не растягивал экран на несколько прокруток.
 */
@Composable
fun PhoneSettingsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val preferences = remember { CollapsePlaybackPreferences(context) }
    var selected by remember { mutableStateOf(preferences.getPreferredStream()) }
    val accountController = remember {
        (context.applicationContext as FloraApplication).profileEnvironment.accountController
    }
    val accountState by accountController.state.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = stringResource(R.string.settings_phone_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.size(6.dp))

                SettingsSectionHeader(
                    eyebrow = "COLLAPSE",
                    title = stringResource(R.string.settings_collapse_source_title),
                    description = stringResource(R.string.settings_collapse_source_desc),
                )

                Spacer(Modifier.size(14.dp))

                val streamEntries = CollapseStreamPreference.entries
                CompactSliderSetting(
                    accessibilityTitle = stringResource(R.string.settings_collapse_source_title),
                    valueTitle = stringResource(selected.titleRes),
                    valueDescription = stringResource(selected.descriptionRes),
                    positionLabels = streamEntries.map { stringResource(it.titleRes) },
                    selectedIndex = streamEntries.indexOf(selected).coerceAtLeast(0),
                    onSelect = { index ->
                        streamEntries.getOrNull(index)?.let { preference ->
                            if (preference != selected) {
                                selected = preference
                                preferences.setPreferredStream(preference)
                            }
                        }
                    },
                )

                Text(
                    text = stringResource(R.string.settings_collapse_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )

                Spacer(Modifier.size(26.dp))

                SettingsSectionHeader(
                    eyebrow = "FLORA",
                    title = stringResource(R.string.settings_sync_title),
                    description = stringResource(R.string.settings_sync_desc),
                )

                Spacer(Modifier.size(14.dp))

                val frequencies = AccountSyncFrequency.entries
                val selectedFrequency = accountState.syncFrequency
                CompactSliderSetting(
                    accessibilityTitle = stringResource(R.string.settings_sync_title),
                    valueTitle = stringResource(selectedFrequency.titleRes()),
                    valueDescription = stringResource(selectedFrequency.descriptionRes()),
                    positionLabels = frequencies.map { stringResource(it.shortLabelRes()) },
                    selectedIndex = frequencies.indexOf(selectedFrequency).coerceAtLeast(0),
                    onSelect = { index ->
                        frequencies.getOrNull(index)?.let { frequency ->
                            accountController.setSyncFrequency(frequency)
                        }
                    },
                )

                Text(
                    text = stringResource(R.string.settings_sync_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )

                Spacer(Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    eyebrow: String,
    title: String,
    description: String,
) {
    Text(
        text = eyebrow,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        letterSpacing = 1.6.sp
    )
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
    Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp)
    )
}

/**
 * Компактная карточка настройки с дискретным ползунком: текущее значение
 * показывается текстом, а под шкалой подписаны все позиции.
 */
@Composable
private fun CompactSliderSetting(
    accessibilityTitle: String,
    valueTitle: String,
    valueDescription: String,
    positionLabels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val lastIndex = positionLabels.lastIndex.coerceAtLeast(0)
    val safeSelectedIndex = selectedIndex.coerceIn(0, lastIndex)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = valueTitle,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = valueDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            if (lastIndex > 0) {
                Slider(
                    value = safeSelectedIndex.toFloat(),
                    onValueChange = { raw ->
                        val index = raw.roundToInt().coerceIn(0, lastIndex)
                        if (index != safeSelectedIndex) onSelect(index)
                    },
                    valueRange = 0f..lastIndex.toFloat(),
                    steps = (positionLabels.size - 2).coerceAtLeast(0),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .semantics {
                            contentDescription = accessibilityTitle
                            stateDescription = valueTitle
                        }
                )

                Row(modifier = Modifier.fillMaxWidth()) {
                    positionLabels.forEachIndexed { index, label ->
                        val isSelected = index == safeSelectedIndex
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
