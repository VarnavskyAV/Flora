package com.alaka_ala.flora.ui.common.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.update.InstalledVersionInfo
import com.alaka_ala.flora.data.network.update.UpdateInfo
import com.alaka_ala.flora.ui.viewmodel.update.RetryAction
import com.alaka_ala.flora.ui.viewmodel.update.UpdateUiState
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel

/**
 * Автоматический диалог о новой версии. Показывается поверх любого экрана
 * (главная, поиск, настройки и т. д.) и одинаково работает на телефоне и ТВ.
 */
@Composable
fun UpdateDialogHost(
    viewModel: UpdateViewModel,
    isTv: Boolean,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val visible by viewModel.showDialog.collectAsStateWithLifecycle()
    val canInstall by viewModel.canInstall.collectAsStateWithLifecycle()
    val installed by viewModel.installedVersion.collectAsStateWithLifecycle()

    if (!visible) return

    when (val current = state) {
        is UpdateUiState.Available,
        is UpdateUiState.Downloading,
        is UpdateUiState.ReadyToInstall,
        is UpdateUiState.Failed -> {
            UpdateDialog(
                state = current,
                installed = installed,
                canInstall = canInstall,
                isTv = isTv,
                onDismiss = viewModel::dismissDialog,
                onDownload = viewModel::startDownload,
                onCancelDownload = viewModel::cancelDownload,
                onInstall = viewModel::installUpdate,
                onRetry = viewModel::retry,
            )
        }
        else -> Unit
    }
}

@Composable
private fun UpdateDialog(
    state: UpdateUiState,
    installed: InstalledVersionInfo,
    canInstall: Boolean,
    isTv: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }

    val title: String
    val body: String
    val icon: ImageVector
    val iconTint: Color
    var extra: String? = null
    var primaryLabel: String? = null
    var primaryAction: (() -> Unit)? = null
    var secondaryLabel: String? = null
    var secondaryAction: (() -> Unit)? = null
    var progressState: UpdateUiState.Downloading? = null
    var versionInfo: UpdateInfo? = null

    when (state) {
        is UpdateUiState.Available -> {
            title = stringResource(R.string.update_available_title)
            body = stringResource(R.string.update_dialog_available_body, state.info.versionName)
            icon = Icons.Outlined.SystemUpdate
            iconTint = colors.primary
            versionInfo = state.info
            primaryLabel = stringResource(R.string.update_action_update)
            primaryAction = onDownload
            secondaryLabel = stringResource(R.string.update_action_later)
            secondaryAction = onDismiss
        }
        is UpdateUiState.Downloading -> {
            title = stringResource(R.string.update_downloading_title)
            body = "Flora ${state.info.versionName}"
            icon = Icons.Outlined.Download
            iconTint = colors.primary
            progressState = state
            extra = stringResource(R.string.update_dialog_download_extra)
            secondaryLabel = stringResource(R.string.update_action_cancel_download)
            secondaryAction = onCancelDownload
        }
        is UpdateUiState.ReadyToInstall -> {
            title = stringResource(R.string.update_ready_title)
            body = stringResource(
                R.string.update_dialog_ready_body,
                state.info.versionName,
                formatUpdateBytes(context, state.apkFile.length()),
            )
            icon = Icons.Outlined.CheckCircle
            iconTint = colors.primary
            extra = if (canInstall) {
                stringResource(R.string.update_dialog_ready_note)
            } else {
                stringResource(R.string.update_dialog_ready_permission)
            }
            primaryLabel = stringResource(R.string.update_action_install)
            primaryAction = onInstall
            secondaryLabel = stringResource(R.string.update_action_later)
            secondaryAction = onDismiss
        }
        is UpdateUiState.Failed -> {
            title = if (state.retryAction == RetryAction.CHECK) {
                stringResource(R.string.update_failed_check_title)
            } else {
                stringResource(R.string.update_failed_app_title)
            }
            body = state.message
            icon = Icons.Outlined.ErrorOutline
            iconTint = colors.error
            primaryLabel = stringResource(R.string.action_retry)
            primaryAction = onRetry
            secondaryLabel = stringResource(R.string.action_close)
            secondaryAction = onDismiss
        }
        else -> return
    }

    val focusKey = when (state) {
        is UpdateUiState.Available -> "available"
        is UpdateUiState.Downloading -> "downloading"
        is UpdateUiState.ReadyToInstall -> "ready-$canInstall"
        is UpdateUiState.Failed -> "failed-${state.retryAction}"
        else -> "other"
    }

    LaunchedEffect(isTv, focusKey) {
        if (isTv) {
            // Кнопка могла появиться только что после смены состояния —
            // ждём кадр и повторяем, пока фокус действительно не установится.
            focusRequester.requestFocusWhenReady()
        }
    }

    val shape = RoundedCornerShape(if (isTv) 32.dp else 28.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isTv) 48.dp else 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = if (isTv) 780.dp else 460.dp)
                    .fillMaxWidth(),
                shape = shape,
                color = colors.surface,
                tonalElevation = 6.dp,
                shadowElevation = 20.dp,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (isTv) 42.dp else 24.dp,
                        vertical = if (isTv) 36.dp else 26.dp,
                    )
                ) {
                    UpdateStatusBadge(icon = icon, tint = iconTint, isTv = isTv)

                    Spacer(Modifier.height(if (isTv) 20.dp else 16.dp))

                    Text(
                        text = title,
                        fontSize = if (isTv) 28.sp else 20.sp,
                        lineHeight = if (isTv) 34.sp else 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )

                    Spacer(Modifier.height(if (isTv) 12.dp else 8.dp))

                    Text(
                        text = body,
                        fontSize = if (isTv) 18.sp else 14.sp,
                        lineHeight = if (isTv) 25.sp else 20.sp,
                        color = colors.onSurfaceVariant,
                    )

                    versionInfo?.let { info ->
                        Spacer(Modifier.height(if (isTv) 20.dp else 16.dp))
                        VersionTransitionRow(
                            current = installed,
                            info = info,
                            isTv = isTv,
                        )
                    }

                    progressState?.let { downloading ->
                        Spacer(Modifier.height(if (isTv) 26.dp else 20.dp))
                        DownloadProgressBlock(state = downloading, isTv = isTv)
                    }

                    extra?.let { hint ->
                        Spacer(Modifier.height(if (isTv) 18.dp else 14.dp))
                        HintRow(text = hint, isTv = isTv)
                    }

                    Spacer(Modifier.height(if (isTv) 30.dp else 22.dp))

                    if (isTv) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Основная кнопка идёт первой, чтобы она получала
                            // фокус пульта даже без принудительного requestFocus.
                            primaryLabel?.let { label ->
                                UpdateActionButton(
                                    label = label,
                                    primary = true,
                                    isTv = true,
                                    onClick = { primaryAction?.invoke() },
                                    modifier = Modifier.weight(1f),
                                    focusRequester = focusRequester,
                                )
                            }
                            secondaryLabel?.let { label ->
                                UpdateActionButton(
                                    label = label,
                                    primary = false,
                                    isTv = true,
                                    onClick = { secondaryAction?.invoke() },
                                    modifier = Modifier.weight(1f),
                                    focusRequester = if (primaryLabel == null) focusRequester else null,
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            secondaryLabel?.let { label ->
                                UpdateActionButton(
                                    label = label,
                                    primary = false,
                                    isTv = false,
                                    onClick = { secondaryAction?.invoke() },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            primaryLabel?.let { label ->
                                UpdateActionButton(
                                    label = label,
                                    primary = true,
                                    isTv = false,
                                    onClick = { primaryAction?.invoke() },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VersionTransitionRow(
    current: InstalledVersionInfo,
    info: UpdateInfo,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isTv) 14.dp else 8.dp),
    ) {
        VersionChip(
            caption = stringResource(R.string.update_installed_caption),
            value = "${current.versionName} (${current.versionCode})",
            highlighted = false,
            isTv = isTv,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (isTv) 24.dp else 18.dp),
        )
        VersionChip(
            caption = stringResource(R.string.update_new_version_caption),
            value = "${info.versionName} (${info.versionCode})",
            highlighted = true,
            isTv = isTv,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun VersionChip(
    caption: String,
    value: String,
    highlighted: Boolean,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (highlighted) {
        colors.primary.copy(alpha = 0.16f)
    } else {
        colors.surfaceVariant.copy(alpha = 0.45f)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (isTv) 16.dp else 14.dp),
        color = containerColor,
        border = if (highlighted) {
            BorderStroke(1.dp, colors.primary.copy(alpha = 0.32f))
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (isTv) 16.dp else 12.dp,
                vertical = if (isTv) 12.dp else 9.dp,
            )
        ) {
            Text(
                text = caption,
                fontSize = if (isTv) 13.sp else 11.sp,
                color = if (highlighted) {
                    colors.onSurface.copy(alpha = 0.72f)
                } else {
                    colors.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = if (isTv) 17.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DownloadProgressBlock(
    state: UpdateUiState.Downloading,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val fraction = state.progressFraction()
    val barModifier = modifier
        .fillMaxWidth()
        .height(if (isTv) 10.dp else 8.dp)
        .clip(RoundedCornerShape(50))
    val barColor = colors.primary
    val trackColor = colors.primary.copy(alpha = 0.14f)

    if (fraction != null) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = barModifier,
            color = barColor,
            trackColor = trackColor,
        )
    } else {
        LinearProgressIndicator(
            modifier = barModifier,
            color = barColor,
            trackColor = trackColor,
        )
    }

    Spacer(Modifier.height(if (isTv) 12.dp else 9.dp))

    Text(
        text = downloadProgressLabel(state),
        fontSize = if (isTv) 16.sp else 13.sp,
        fontWeight = FontWeight.Medium,
        color = colors.onSurfaceVariant,
    )
}

@Composable
private fun HintRow(
    text: String,
    isTv: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier
                .padding(top = if (isTv) 2.dp else 1.dp)
                .size(if (isTv) 20.dp else 16.dp),
        )
        Spacer(Modifier.size(if (isTv) 10.dp else 8.dp))
        Text(
            text = text,
            fontSize = if (isTv) 15.sp else 12.sp,
            lineHeight = if (isTv) 21.sp else 17.sp,
            color = colors.onSurfaceVariant,
        )
    }
}
