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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SystemUpdate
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
import com.alaka_ala.flora.ui.viewmodel.update.RetryAction
import com.alaka_ala.flora.ui.viewmodel.update.UpdateUiState
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel
import com.alaka_ala.flora.ui.common.update.DownloadProgressBlock
import com.alaka_ala.flora.ui.common.update.UpdateActionButton
import com.alaka_ala.flora.ui.common.update.VersionTransitionRow
import com.alaka_ala.flora.ui.common.update.formatUpdateBytes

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
                .height(420.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.13f),
                            colors.background.copy(alpha = 0.6f),
                            colors.background,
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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(4.dp))

                InstalledVersionCard(installed)

                Spacer(Modifier.height(16.dp))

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

                Spacer(Modifier.height(28.dp))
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
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = colors.surfaceVariant.copy(alpha = 0.55f),
            contentColor = colors.onBackground,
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
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.update_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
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
        shape = RoundedCornerShape(22.dp),
        color = colors.surface.copy(alpha = 0.62f),
        border = BorderStroke(
            width = 1.dp,
            color = colors.outlineVariant.copy(alpha = 0.38f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        color = colors.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.size(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_current_version),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Flora ${installed.versionName} (${installed.versionCode})",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
        }
    }
}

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
        shape = RoundedCornerShape(24.dp),
        color = colors.surface.copy(alpha = 0.62f),
        border = BorderStroke(
            width = 1.dp,
            color = colors.outlineVariant.copy(alpha = 0.38f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            color = tint.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Spacer(Modifier.size(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 19.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = description,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            content()
        }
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
        )
    }
}

@Composable
private fun CheckingCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface.copy(alpha = 0.62f),
        border = BorderStroke(
            width = 1.dp,
            color = colors.outlineVariant.copy(alpha = 0.38f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = colors.primary,
                strokeWidth = 3.dp,
            )
            Spacer(Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_checking_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.update_checking_desc),
                    fontSize = 14.sp,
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

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.update_download_note),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.onSurfaceVariant,
        )

        Spacer(Modifier.height(22.dp))

        UpdateActionButton(
            label = stringResource(R.string.update_action_download),
            primary = true,
            isTv = false,
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(6.dp))

        TextButton(
            onClick = onCheck,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(stringResource(R.string.update_action_check_again))
        }
    }
}

@Composable
private fun DownloadingCard(
    state: UpdateUiState.Downloading,
    onCancel: () -> Unit,
) {
    StatusCard(
        icon = Icons.Outlined.Download,
        tint = MaterialTheme.colorScheme.primary,
        title = stringResource(R.string.update_downloading_title),
        description = stringResource(R.string.update_downloading_desc, state.info.versionName),
    ) {
        Spacer(Modifier.height(22.dp))

        DownloadProgressBlock(state = state, isTv = false)

        Spacer(Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.update_downloading_note),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = stringResource(R.string.update_action_cancel_download),
            primary = false,
            isTv = false,
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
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
            PermissionNote(
                text = stringResource(R.string.update_install_permission_note)
            )
        } else {
            Text(
                text = stringResource(R.string.update_install_note),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = stringResource(R.string.update_action_install),
            primary = true,
            isTv = false,
            onClick = onInstall,
            modifier = Modifier.fillMaxWidth(),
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
    StatusCard(
        icon = Icons.Outlined.ErrorOutline,
        tint = MaterialTheme.colorScheme.error,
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
        )

        if (!isCheckFailure) {
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onCheck,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(stringResource(R.string.update_action_check_updates))
            }
        }
    }
}

@Composable
private fun PermissionNote(text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.primary.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Spacer(Modifier.size(10.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.onSurface,
            )
        }
    }
}
