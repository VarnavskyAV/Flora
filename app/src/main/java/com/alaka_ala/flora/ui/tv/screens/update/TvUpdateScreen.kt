package com.alaka_ala.flora.ui.tv.screens.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface as TvSurface
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.update.InstalledVersionInfo
import com.alaka_ala.flora.ui.viewmodel.update.RetryAction
import com.alaka_ala.flora.ui.viewmodel.update.UpdateUiState
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel
import com.alaka_ala.flora.ui.common.update.DownloadProgressBlock
import com.alaka_ala.flora.ui.common.update.UpdateActionButton
import com.alaka_ala.flora.ui.common.update.UpdateStatusBadge
import com.alaka_ala.flora.ui.common.update.VersionTransitionRow
import com.alaka_ala.flora.ui.common.update.formatUpdateBytes
import kotlinx.coroutines.delay

/**
 * Экран обновления для ТВ. Управляется пультом: основное действие текущего
 * состояния получает фокус автоматически, остальные кнопки доступны через
 * D-pad. Прогресс загрузки обновляется без перехвата фокуса.
 */
@Composable
fun TvUpdateScreen(
    viewModel: UpdateViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installed by viewModel.installedVersion.collectAsStateWithLifecycle()
    val canInstall by viewModel.canInstall.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }

    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { viewModel.onUpdateScreenOpened() }

    val focusKey: String? = when (val current = state) {
        is UpdateUiState.Idle -> "idle"
        is UpdateUiState.Checking -> null
        is UpdateUiState.UpToDate -> "uptodate"
        is UpdateUiState.Available -> "available-${current.info.versionCode}"
        is UpdateUiState.Downloading -> "downloading-${current.info.versionCode}"
        is UpdateUiState.ReadyToInstall -> "ready-${current.info.versionCode}-$canInstall"
        is UpdateUiState.Failed -> "failed-${current.retryAction}-${current.info?.versionCode}"
    }

    LaunchedEffect(focusKey) {
        if (focusKey != null) {
            delay(100)
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(start = 52.dp, end = 56.dp, top = 28.dp, bottom = 28.dp)
    ) {
        TvUpdateHeader(onBack = onBack, installed = installed)

        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            M3Surface(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                color = colors.surface.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp, vertical = 38.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (val current = state) {
                        is UpdateUiState.Idle -> {
                            UpdateStatusBadge(
                                icon = Icons.Outlined.SystemUpdate,
                                tint = colors.primary,
                                isTv = true,
                            )
                            Spacer(Modifier.height(22.dp))
                            TvUpdateTitle(stringResource(R.string.update_check_prompt_title))
                            Spacer(Modifier.height(10.dp))
                            TvUpdateDescription(
                                stringResource(R.string.update_check_prompt_desc)
                            )
                            Spacer(Modifier.height(28.dp))
                            TvSingleAction(
                                label = stringResource(R.string.update_action_check),
                                primary = true,
                                focusRequester = focusRequester,
                                onClick = { viewModel.checkForUpdates(userInitiated = true) },
                            )
                        }

                        is UpdateUiState.Checking -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(56.dp),
                                color = colors.primary,
                                strokeWidth = 4.dp,
                            )
                            Spacer(Modifier.height(26.dp))
                            TvUpdateTitle(stringResource(R.string.update_checking_title))
                            Spacer(Modifier.height(10.dp))
                            TvUpdateDescription(stringResource(R.string.update_checking_desc))
                        }

                        is UpdateUiState.UpToDate -> {
                            UpdateStatusBadge(
                                icon = Icons.Outlined.CheckCircle,
                                tint = colors.primary,
                                isTv = true,
                            )
                            Spacer(Modifier.height(22.dp))
                            TvUpdateTitle(stringResource(R.string.update_up_to_date_title))
                            Spacer(Modifier.height(10.dp))
                            TvUpdateDescription(
                                stringResource(
                                    R.string.update_up_to_date_desc,
                                    installed.versionName,
                                    installed.versionCode,
                                )
                            )
                            Spacer(Modifier.height(28.dp))
                            TvSingleAction(
                                label = stringResource(R.string.update_action_check_again),
                                primary = false,
                                focusRequester = focusRequester,
                                onClick = { viewModel.checkForUpdates(userInitiated = true) },
                            )
                        }

                        is UpdateUiState.Available -> {
                            UpdateStatusBadge(
                                icon = Icons.Outlined.SystemUpdate,
                                tint = colors.primary,
                                isTv = true,
                            )
                            Spacer(Modifier.height(22.dp))
                            TvUpdateTitle(stringResource(R.string.update_available_title))
                            Spacer(Modifier.height(10.dp))
                            TvUpdateDescription(stringResource(R.string.update_available_desc))
                            Spacer(Modifier.height(24.dp))
                            VersionTransitionRow(
                                current = installed,
                                info = current.info,
                                isTv = true,
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxWidth(),
                            )
                            Spacer(Modifier.height(18.dp))
                            TvUpdateDescription(
                                stringResource(R.string.update_download_note)
                            )
                            Spacer(Modifier.height(28.dp))
                            TvActionRow(
                                primaryLabel = stringResource(R.string.update_action_download),
                                onPrimary = viewModel::startDownload,
                                secondaryLabel = stringResource(R.string.update_action_check_again),
                                onSecondary = { viewModel.checkForUpdates(userInitiated = true) },
                                focusRequester = focusRequester,
                            )
                        }

                        is UpdateUiState.Downloading -> {
                            UpdateStatusBadge(
                                icon = Icons.Outlined.Download,
                                tint = colors.primary,
                                isTv = true,
                            )
                            Spacer(Modifier.height(22.dp))
                            TvUpdateTitle(stringResource(R.string.update_downloading_title))
                            Spacer(Modifier.height(10.dp))
                            TvUpdateDescription(
                                stringResource(R.string.update_downloading_desc, current.info.versionName)
                            )
                            Spacer(Modifier.height(26.dp))
                            DownloadProgressBlock(
                                state = current,
                                isTv = true,
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxWidth(),
                            )
                            Spacer(Modifier.height(20.dp))
                            TvUpdateDescription(
                                stringResource(R.string.update_downloading_note)
                            )
                            Spacer(Modifier.height(28.dp))
                            TvSingleAction(
                                label = stringResource(R.string.update_action_cancel_download),
                                primary = false,
                                focusRequester = focusRequester,
                                onClick = viewModel::cancelDownload,
                            )
                        }

                        is UpdateUiState.ReadyToInstall -> {
                            val context = LocalContext.current
                            UpdateStatusBadge(
                                icon = Icons.Outlined.CheckCircle,
                                tint = colors.primary,
                                isTv = true,
                            )
                            Spacer(Modifier.height(22.dp))
                            TvUpdateTitle(stringResource(R.string.update_ready_title))
                            Spacer(Modifier.height(10.dp))
                            TvUpdateDescription(
                                stringResource(
                                    R.string.update_ready_desc,
                                    current.info.versionName,
                                    current.info.versionCode,
                                    formatUpdateBytes(context, current.apkFile.length()),
                                )
                            )
                            Spacer(Modifier.height(16.dp))
                            TvUpdateDescription(
                                if (canInstall) {
                                    stringResource(R.string.update_install_note)
                                } else {
                                    stringResource(R.string.update_install_permission_note)
                                }
                            )
                            Spacer(Modifier.height(28.dp))
                            TvSingleAction(
                                label = stringResource(R.string.update_action_install),
                                primary = true,
                                focusRequester = focusRequester,
                                onClick = viewModel::installUpdate,
                            )
                        }

                        is UpdateUiState.Failed -> {
                            val isCheckFailure = current.retryAction == RetryAction.CHECK
                            UpdateStatusBadge(
                                icon = Icons.Outlined.ErrorOutline,
                                tint = colors.error,
                                isTv = true,
                            )
                            Spacer(Modifier.height(22.dp))
                            TvUpdateTitle(
                                if (isCheckFailure) {
                                    stringResource(R.string.update_failed_check_title)
                                } else {
                                    stringResource(R.string.update_failed_app_title)
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                            TvUpdateDescription(current.message)
                            Spacer(Modifier.height(28.dp))
                            TvActionRow(
                                primaryLabel = stringResource(R.string.action_retry),
                                onPrimary = viewModel::retry,
                                secondaryLabel = if (isCheckFailure) {
                                    null
                                } else {
                                    stringResource(R.string.update_action_check_again)
                                },
                                onSecondary = if (isCheckFailure) {
                                    null
                                } else {
                                    { viewModel.checkForUpdates(userInitiated = true) }
                                },
                                focusRequester = focusRequester,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvUpdateHeader(
    onBack: () -> Unit,
    installed: InstalledVersionInfo,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvBackButton(onClick = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 18.dp)
        ) {
            Text(
                text = stringResource(R.string.update_tv_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
            )
            Text(
                text = stringResource(R.string.update_tv_title),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onBackground,
            )
        }

        M3Surface(
            shape = RoundedCornerShape(50),
            color = colors.surface.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Flora ${installed.versionName} (${installed.versionCode})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun TvBackButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    TvSurface(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .shadow(6.dp, CircleShape),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface.copy(alpha = 0.75f),
            contentColor = colors.onSurface,
            focusedContainerColor = colors.primary,
            focusedContentColor = colors.onPrimary,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
                shape = CircleShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                shape = CircleShape,
            ),
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun TvUpdateTitle(text: String) {
    Text(
        text = text,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun TvUpdateDescription(text: String) {
    Text(
        text = text,
        fontSize = 19.sp,
        lineHeight = 27.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun TvSingleAction(
    label: String,
    primary: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    UpdateActionButton(
        label = label,
        primary = primary,
        isTv = true,
        onClick = onClick,
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth(),
        focusRequester = focusRequester,
    )
}

@Composable
private fun TvActionRow(
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String?,
    onSecondary: (() -> Unit)?,
    focusRequester: FocusRequester,
) {
    Row(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (secondaryLabel != null && onSecondary != null) {
            UpdateActionButton(
                label = secondaryLabel,
                primary = false,
                isTv = true,
                onClick = onSecondary,
                modifier = Modifier.weight(1f),
            )
        }
        UpdateActionButton(
            label = primaryLabel,
            primary = true,
            isTv = true,
            onClick = onPrimary,
            modifier = Modifier.weight(1f),
            focusRequester = focusRequester,
        )
    }
}
