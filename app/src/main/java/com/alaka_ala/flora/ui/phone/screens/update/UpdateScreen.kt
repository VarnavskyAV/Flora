package com.alaka_ala.flora.ui.phone.screens.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.update.InstalledVersionInfo
import com.alaka_ala.flora.data.network.update.UpdateInfo
import com.alaka_ala.flora.ui.common.update.DownloadProgressBlock
import com.alaka_ala.flora.ui.common.update.UpdateActionButton
import com.alaka_ala.flora.ui.common.update.VersionTransitionRow
import com.alaka_ala.flora.ui.common.update.formatUpdateBytes
import com.alaka_ala.flora.ui.viewmodel.update.RetryAction
import com.alaka_ala.flora.ui.viewmodel.update.UpdateUiState
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel

/**
 * Экран обновления для смартфона. Открывается из профиля («Проверить
 * обновление») и показывает текущую версию, результат проверки, прогресс
 * загрузки и кнопку установки.
 */
@Composable
fun UpdateScreen(
    viewModel: UpdateViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installed by viewModel.installedVersion.collectAsStateWithLifecycle()
    val canInstall by viewModel.canInstall.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()

    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { viewModel.onUpdateScreenOpened() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.22f),
                            colors.primary.copy(alpha = 0.06f),
                            Color.Transparent,
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            UpdateTopBar(onBack = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(2.dp))

                InstalledVersionCard(installed)

                Spacer(Modifier.height(18.dp))

                when (val current = state) {
                    is UpdateUiState.Idle -> IdleCard(
                        onCheck = { viewModel.checkForUpdates(userInitiated = true) }
                    )
                    is UpdateUiState.Checking -> CheckingCard()
                    is UpdateUiState.UpToDate -> UpToDateCard(
                        installed = installed,
                        onCheck = { viewModel.checkForUpdates(userInitiated = true) },
                    )
                    is UpdateUiState.Available -> AvailableCard(
                        info = current.info,
                        installed = installed,
                        onDownload = viewModel::startDownload,
                        onCheck = { viewModel.checkForUpdates(userInitiated = true) },
                    )
                    is UpdateUiState.Downloading -> DownloadingCard(
                        state = current,
                        onCancel = viewModel::cancelDownload,
                    )
                    is UpdateUiState.ReadyToInstall -> ReadyCard(
                        state = current,
                        canInstall = canInstall,
                        onInstall = viewModel::installUpdate,
                    )
                    is UpdateUiState.Failed -> FailedCard(
                        state = current,
                        onRetry = viewModel::retry,
                        onCheck = { viewModel.checkForUpdates(userInitiated = true) },
                    )
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun UpdateTopBar(onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = colors.surfaceVariant.copy(alpha = 0.55f),
            contentColor = colors.onSurface,
            border = BorderStroke(
                width = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.55f),
            ),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.update_title),
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.update_subtitle),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InstalledVersionCard(installed: InstalledVersionInfo) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = colors.surface.copy(alpha = 0.82f),
        border = BorderStroke(
            width = 1.dp,
            color = colors.outlineVariant.copy(alpha = 0.42f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.primary.copy(alpha = 0.30f),
                                colors.primary.copy(alpha = 0.08f),
                            )
                        ),
                        shape = RoundedCornerShape(18.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_current_version),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Flora ${installed.versionName}",
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceVariant.copy(alpha = 0.6f),
            ) {
                Text(
                    text = "v${installed.versionCode}",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
        }
    }
}

/**
 * Базовая карточка состояния: крупная иконка-бейдж, заголовок, описание и
 * произвольное содержимое (кнопки, версии, заметки).
 */
@Composable
private fun StatusCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = colors.surface.copy(alpha = 0.82f),
        border = BorderStroke(
            width = 1.dp,
            color = colors.outlineVariant.copy(alpha = 0.42f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = tint.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(25.dp),
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 19.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = description,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            content()
        }
    }
}

/**
 * Неброская заметка с иконкой: пояснение к загрузке/установке или
 * предупреждение о разрешении.
 */
@Composable
private fun NoteRow(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    containerColor: Color? = null,
    borderColor: Color? = null,
) {
    val colors = MaterialTheme.colorScheme
    val accent = tint ?: colors.onSurfaceVariant
    val container = containerColor ?: colors.surfaceVariant.copy(alpha = 0.32f)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = borderColor?.let { BorderStroke(1.dp, it) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(17.dp),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.onSurface,
            )
        }
    }
}

@Composable
private fun PermissionNote(text: String) {
    val colors = MaterialTheme.colorScheme
    NoteRow(
        icon = Icons.Outlined.Info,
        text = text,
        tint = colors.primary,
        containerColor = colors.primary.copy(alpha = 0.10f),
        borderColor = colors.primary.copy(alpha = 0.24f),
    )
}

@Composable
private fun SubtleTextAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun IdleCard(onCheck: () -> Unit) {
    StatusCard(
        icon = Icons.Outlined.SystemUpdate,
        tint = MaterialTheme.colorScheme.primary,
        title = stringResource(R.string.update_check_prompt_title),
        description = stringResource(R.string.update_check_prompt_desc),
    ) {
        Spacer(Modifier.height(20.dp))
        UpdateActionButton(
            label = stringResource(R.string.update_action_check),
            primary = true,
            isTv = false,
            onClick = onCheck,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Refresh,
        )
    }
}

@Composable
private fun CheckingCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = colors.surface.copy(alpha = 0.82f),
        border = BorderStroke(
            width = 1.dp,
            color = colors.outlineVariant.copy(alpha = 0.42f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = colors.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = colors.primary,
                    strokeWidth = 3.dp,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_checking_title),
                    fontSize = 19.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.update_checking_desc),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpToDateCard(
    installed: InstalledVersionInfo,
    onCheck: () -> Unit,
) {
    StatusCard(
        icon = Icons.Outlined.CheckCircle,
        tint = MaterialTheme.colorScheme.primary,
        title = stringResource(R.string.update_up_to_date_title),
        description = stringResource(
            R.string.update_up_to_date_desc,
            installed.versionName,
            installed.versionCode,
        ),
    ) {
        Spacer(Modifier.height(20.dp))
        UpdateActionButton(
            label = stringResource(R.string.update_action_check_again),
            primary = false,
            isTv = false,
            onClick = onCheck,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Refresh,
        )
    }
}

@Composable
private fun AvailableCard(
    info: UpdateInfo,
    installed: InstalledVersionInfo,
    onDownload: () -> Unit,
    onCheck: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    StatusCard(
        icon = Icons.Outlined.SystemUpdate,
        tint = colors.primary,
        title = stringResource(R.string.update_available_title),
        description = stringResource(R.string.update_available_desc),
    ) {
        Spacer(Modifier.height(18.dp))

        VersionTransitionRow(
            current = installed,
            info = info,
            isTv = false,
        )

        Spacer(Modifier.height(16.dp))

        NoteRow(
            icon = Icons.Outlined.Info,
            text = stringResource(R.string.update_download_note),
        )

        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = stringResource(R.string.update_action_download),
            primary = true,
            isTv = false,
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Download,
        )

        Spacer(Modifier.height(4.dp))

        SubtleTextAction(
            label = stringResource(R.string.update_action_check_again),
            icon = Icons.Outlined.Refresh,
            onClick = onCheck,
        )
    }
}

@Composable
private fun DownloadingCard(
    state: UpdateUiState.Downloading,
    onCancel: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    StatusCard(
        icon = Icons.Outlined.Download,
        tint = colors.primary,
        title = stringResource(R.string.update_downloading_title),
        description = stringResource(R.string.update_downloading_desc, state.info.versionName),
    ) {
        Spacer(Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceVariant.copy(alpha = 0.32f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                DownloadProgressBlock(state = state, isTv = false)
            }
        }

        Spacer(Modifier.height(16.dp))

        NoteRow(
            icon = Icons.Outlined.Info,
            text = stringResource(R.string.update_downloading_note),
        )

        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = stringResource(R.string.update_action_cancel_download),
            primary = false,
            isTv = false,
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Close,
        )
    }
}

@Composable
private fun ReadyCard(
    state: UpdateUiState.ReadyToInstall,
    canInstall: Boolean,
    onInstall: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    StatusCard(
        icon = Icons.Outlined.CheckCircle,
        tint = colors.primary,
        title = stringResource(R.string.update_ready_title),
        description = stringResource(
            R.string.update_ready_desc,
            state.info.versionName,
            state.info.versionCode,
            formatUpdateBytes(context, state.apkFile.length()),
        ),
    ) {
        Spacer(Modifier.height(16.dp))

        if (!canInstall) {
            PermissionNote(text = stringResource(R.string.update_install_permission_note))
        } else {
            NoteRow(
                icon = Icons.Outlined.Info,
                text = stringResource(R.string.update_install_note),
            )
        }

        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = stringResource(R.string.update_action_install),
            primary = true,
            isTv = false,
            onClick = onInstall,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.SystemUpdate,
        )
    }
}

@Composable
private fun FailedCard(
    state: UpdateUiState.Failed,
    onRetry: () -> Unit,
    onCheck: () -> Unit,
) {
    val isCheckFailure = state.retryAction == RetryAction.CHECK
    val colors = MaterialTheme.colorScheme
    StatusCard(
        icon = Icons.Outlined.ErrorOutline,
        tint = colors.error,
        title = if (isCheckFailure) {
            stringResource(R.string.update_failed_check_title)
        } else {
            stringResource(R.string.update_failed_app_title)
        },
        description = state.message,
    ) {
        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = stringResource(R.string.action_retry),
            primary = true,
            isTv = false,
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.Refresh,
        )

        if (!isCheckFailure) {
            Spacer(Modifier.height(4.dp))
            SubtleTextAction(
                label = stringResource(R.string.update_action_check_updates),
                icon = Icons.Outlined.Refresh,
                onClick = onCheck,
            )
        }
    }
}
