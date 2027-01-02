package com.alaka_ala.flora.ui.tv.screens.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface as TvSurface
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.update.InstalledVersionInfo
import com.alaka_ala.flora.data.network.update.UpdateInfo
import com.alaka_ala.flora.ui.common.update.DownloadProgressBlock
import com.alaka_ala.flora.ui.common.update.UpdateActionButton
import com.alaka_ala.flora.ui.common.update.UpdateStatusBadge
import com.alaka_ala.flora.ui.common.update.VersionTransitionRow
import com.alaka_ala.flora.ui.common.update.formatUpdateBytes
import com.alaka_ala.flora.ui.common.update.requestFocusWhenReady
import com.alaka_ala.flora.ui.viewmodel.update.RetryAction
import com.alaka_ala.flora.ui.viewmodel.update.UpdateUiState
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel

/**
 * Экран обновления для ТВ. Управляется пультом: основное действие текущего
 * состояния получает фокус автоматически, остальные кнопки доступны через
 * D-pad. Содержимое прокручивается, поэтому кнопка действия остаётся
 * достижимой даже на 720p и при увеличенном системном шрифте. Прогресс
 * загрузки обновляется без перехвата фокуса.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvUpdateScreen(
    viewModel: UpdateViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installed by viewModel.installedVersion.collectAsStateWithLifecycle()
    val canInstall by viewModel.canInstall.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme

    val actionFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val actionBringIntoView = remember { BringIntoViewRequester() }
    val scrollState = rememberScrollState()

    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { viewModel.onUpdateScreenOpened() }

    val focusKey = when (val current = state) {
        UpdateUiState.Idle -> "idle"
        UpdateUiState.Checking -> "checking"
        is UpdateUiState.UpToDate -> "uptodate"
        is UpdateUiState.Available -> "available-${current.info.versionCode}"
        is UpdateUiState.Downloading -> "downloading-${current.info.versionCode}"
        is UpdateUiState.ReadyToInstall -> "ready-${current.info.versionCode}-$canInstall"
        is UpdateUiState.Failed -> "failed-${current.retryAction}-${current.info?.versionCode}"
    }
    // В состоянии проверки кнопок действия нет — фокус остаётся на «Назад»,
    // чтобы пульт не терял управление. В остальных состояниях фокус уходит
    // на основное действие и прокручивает к нему содержимое.
    val hasPrimaryAction = state !is UpdateUiState.Checking

    LaunchedEffect(focusKey) {
        if (hasPrimaryAction) {
            if (actionFocus.requestFocusWhenReady()) {
                withFrameNanos { }
                runCatching { actionBringIntoView.bringIntoView() }
            }
        } else {
            backFocus.requestFocusWhenReady()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(start = 52.dp, end = 56.dp, top = 26.dp, bottom = 24.dp)
    ) {
        TvUpdateHeader(
            onBack = onBack,
            installed = installed,
            backFocus = backFocus,
        )

        Spacer(Modifier.height(20.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val viewportHeight = maxHeight

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .heightIn(min = viewportHeight)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                M3Surface(
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(32.dp),
                    color = colors.surface.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (val current = state) {
                            UpdateUiState.Idle -> TvIdleContent(
                                onCheck = { viewModel.checkForUpdates(userInitiated = true) },
                                focusRequester = actionFocus,
                                bringIntoViewRequester = actionBringIntoView,
                            )

                            UpdateUiState.Checking -> TvCheckingContent()

                            is UpdateUiState.UpToDate -> TvUpToDateContent(
                                installed = installed,
                                onCheck = { viewModel.checkForUpdates(userInitiated = true) },
                                focusRequester = actionFocus,
                                bringIntoViewRequester = actionBringIntoView,
                            )

                            is UpdateUiState.Available -> TvAvailableContent(
                                info = current.info,
                                installed = installed,
                                onDownload = viewModel::startDownload,
                                onCheck = { viewModel.checkForUpdates(userInitiated = true) },
                                focusRequester = actionFocus,
                                bringIntoViewRequester = actionBringIntoView,
                            )

                            is UpdateUiState.Downloading -> TvDownloadingContent(
                                state = current,
                                onCancel = viewModel::cancelDownload,
                                focusRequester = actionFocus,
                                bringIntoViewRequester = actionBringIntoView,
                            )

                            is UpdateUiState.ReadyToInstall -> TvReadyContent(
                                state = current,
                                canInstall = canInstall,
                                onInstall = viewModel::installUpdate,
                                focusRequester = actionFocus,
                                bringIntoViewRequester = actionBringIntoView,
                            )

                            is UpdateUiState.Failed -> TvFailedContent(
                                state = current,
                                onRetry = viewModel::retry,
                                onCheck = { viewModel.checkForUpdates(userInitiated = true) },
                                focusRequester = actionFocus,
                                bringIntoViewRequester = actionBringIntoView,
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
    backFocus: FocusRequester,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvBackButton(onClick = onBack, focusRequester = backFocus)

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
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TvBackButton(
    onClick: () -> Unit,
    focusRequester: FocusRequester,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = CircleShape
    TvSurface(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .shadow(6.dp, shape)
            .focusRequester(focusRequester),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface.copy(alpha = 0.78f),
            contentColor = colors.onSurface,
            focusedContainerColor = colors.primary,
            focusedContentColor = colors.onPrimary,
            pressedContainerColor = colors.primary,
            pressedContentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceVariant.copy(alpha = 0.4f),
            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.5f),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, colors.onPrimary.copy(alpha = 0.85f)),
                shape = shape,
            ),
            pressedBorder = Border(
                border = BorderStroke(2.dp, colors.onPrimary.copy(alpha = 0.85f)),
                shape = shape,
            ),
        ),
        interactionSource = interactionSource,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = if (focused) colors.onPrimary else colors.onSurface,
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
private fun TvUpdateDescription(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = 19.sp,
        lineHeight = 27.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/**
 * Пояснение под основным текстом. Длинные примечания не «разъезжаются» на
 * всю ширину карточки и читаются как отдельный блок.
 */
@Composable
private fun TvUpdateNote(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
    borderColor: Color? = null,
) {
    val colors = MaterialTheme.colorScheme
    M3Surface(
        modifier = modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = borderColor?.let { BorderStroke(1.dp, it) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Spacer(Modifier.size(10.dp))
            Text(
                text = text,
                fontSize = 16.sp,
                lineHeight = 23.sp,
                color = if (borderColor != null) colors.onSurface else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TvIdleContent(
    onCheck: () -> Unit,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    val colors = MaterialTheme.colorScheme
    UpdateStatusBadge(icon = Icons.Outlined.SystemUpdate, tint = colors.primary, isTv = true)
    Spacer(Modifier.height(22.dp))
    TvUpdateTitle(stringResource(R.string.update_check_prompt_title))
    Spacer(Modifier.height(10.dp))
    TvUpdateDescription(stringResource(R.string.update_check_prompt_desc))
    Spacer(Modifier.height(28.dp))
    TvSingleAction(
        label = stringResource(R.string.update_action_check),
        primary = true,
        icon = Icons.Outlined.Refresh,
        focusRequester = focusRequester,
        bringIntoViewRequester = bringIntoViewRequester,
        onClick = onCheck,
    )
}

@Composable
private fun TvCheckingContent() {
    val colors = MaterialTheme.colorScheme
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

@Composable
private fun TvUpToDateContent(
    installed: InstalledVersionInfo,
    onCheck: () -> Unit,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    val colors = MaterialTheme.colorScheme
    UpdateStatusBadge(icon = Icons.Outlined.CheckCircle, tint = colors.primary, isTv = true)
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
        icon = Icons.Outlined.Refresh,
        focusRequester = focusRequester,
        bringIntoViewRequester = bringIntoViewRequester,
        onClick = onCheck,
    )
}

@Composable
private fun TvAvailableContent(
    info: UpdateInfo,
    installed: InstalledVersionInfo,
    onDownload: () -> Unit,
    onCheck: () -> Unit,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    val colors = MaterialTheme.colorScheme
    UpdateStatusBadge(icon = Icons.Outlined.SystemUpdate, tint = colors.primary, isTv = true)
    Spacer(Modifier.height(22.dp))
    TvUpdateTitle(stringResource(R.string.update_available_title))
    Spacer(Modifier.height(10.dp))
    TvUpdateDescription(stringResource(R.string.update_available_desc))
    Spacer(Modifier.height(24.dp))
    VersionTransitionRow(
        current = installed,
        info = info,
        isTv = true,
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
    )
    Spacer(Modifier.height(18.dp))
    TvUpdateNote(text = stringResource(R.string.update_download_note))
    Spacer(Modifier.height(28.dp))
    TvActionRow(
        primaryLabel = stringResource(R.string.update_action_download),
        primaryIcon = Icons.Outlined.Download,
        onPrimary = onDownload,
        secondaryLabel = stringResource(R.string.update_action_check_again),
        secondaryIcon = Icons.Outlined.Refresh,
        onSecondary = onCheck,
        focusRequester = focusRequester,
        bringIntoViewRequester = bringIntoViewRequester,
    )
}

@Composable
private fun TvDownloadingContent(
    state: UpdateUiState.Downloading,
    onCancel: () -> Unit,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    val colors = MaterialTheme.colorScheme
    UpdateStatusBadge(icon = Icons.Outlined.Download, tint = colors.primary, isTv = true)
    Spacer(Modifier.height(22.dp))
    TvUpdateTitle(stringResource(R.string.update_downloading_title))
    Spacer(Modifier.height(10.dp))
    TvUpdateDescription(
        stringResource(R.string.update_downloading_desc, state.info.versionName)
    )
    Spacer(Modifier.height(26.dp))
    DownloadProgressBlock(
        state = state,
        isTv = true,
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
    )
    Spacer(Modifier.height(20.dp))
    TvUpdateNote(text = stringResource(R.string.update_downloading_note))
    Spacer(Modifier.height(28.dp))
    TvSingleAction(
        label = stringResource(R.string.update_action_cancel_download),
        primary = false,
        icon = Icons.Outlined.Close,
        focusRequester = focusRequester,
        bringIntoViewRequester = bringIntoViewRequester,
        onClick = onCancel,
    )
}

@Composable
private fun TvReadyContent(
    state: UpdateUiState.ReadyToInstall,
    canInstall: Boolean,
    onInstall: () -> Unit,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    UpdateStatusBadge(icon = Icons.Outlined.CheckCircle, tint = colors.primary, isTv = true)
    Spacer(Modifier.height(22.dp))
    TvUpdateTitle(stringResource(R.string.update_ready_title))
    Spacer(Modifier.height(10.dp))
    TvUpdateDescription(
        stringResource(
            R.string.update_ready_desc,
            state.info.versionName,
            state.info.versionCode,
            formatUpdateBytes(context, state.apkFile.length()),
        )
    )
    Spacer(Modifier.height(16.dp))
    if (canInstall) {
        TvUpdateNote(text = stringResource(R.string.update_install_note))
    } else {
        TvUpdateNote(
            text = stringResource(R.string.update_install_permission_note),
            accent = colors.primary,
            containerColor = colors.primary.copy(alpha = 0.10f),
            borderColor = colors.primary.copy(alpha = 0.24f),
        )
    }
    Spacer(Modifier.height(28.dp))
    TvSingleAction(
        label = stringResource(R.string.update_action_install),
        primary = true,
        icon = Icons.Outlined.SystemUpdate,
        focusRequester = focusRequester,
        bringIntoViewRequester = bringIntoViewRequester,
        onClick = onInstall,
    )
}

@Composable
private fun TvFailedContent(
    state: UpdateUiState.Failed,
    onRetry: () -> Unit,
    onCheck: () -> Unit,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    val isCheckFailure = state.retryAction == RetryAction.CHECK
    UpdateStatusBadge(
        icon = Icons.Outlined.ErrorOutline,
        tint = MaterialTheme.colorScheme.error,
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
    TvUpdateDescription(state.message)
    Spacer(Modifier.height(28.dp))
    TvActionRow(
        primaryLabel = stringResource(R.string.action_retry),
        primaryIcon = Icons.Outlined.Refresh,
        onPrimary = onRetry,
        secondaryLabel = if (isCheckFailure) {
            null
        } else {
            stringResource(R.string.update_action_check_again)
        },
        secondaryIcon = Icons.Outlined.Refresh,
        onSecondary = if (isCheckFailure) {
            null
        } else {
            { onCheck() }
        },
        focusRequester = focusRequester,
        bringIntoViewRequester = bringIntoViewRequester,
    )
}

@Composable
private fun TvSingleAction(
    label: String,
    primary: Boolean,
    icon: ImageVector?,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
    onClick: () -> Unit,
) {
    UpdateActionButton(
        label = label,
        primary = primary,
        isTv = true,
        onClick = onClick,
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester),
        focusRequester = focusRequester,
        icon = icon,
    )
}

@Composable
private fun TvActionRow(
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String?,
    onSecondary: (() -> Unit)?,
    focusRequester: FocusRequester,
    bringIntoViewRequester: BringIntoViewRequester,
    primaryIcon: ImageVector? = null,
    secondaryIcon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Основная кнопка идёт первой — на неё сразу переводится фокус.
        UpdateActionButton(
            label = primaryLabel,
            primary = true,
            isTv = true,
            onClick = onPrimary,
            modifier = Modifier
                .weight(1f)
                .bringIntoViewRequester(bringIntoViewRequester),
            focusRequester = focusRequester,
            icon = primaryIcon,
        )
        if (secondaryLabel != null && onSecondary != null) {
            UpdateActionButton(
                label = secondaryLabel,
                primary = false,
                isTv = true,
                onClick = onSecondary,
                modifier = Modifier.weight(1f),
                icon = secondaryIcon,
            )
        }
    }
}
