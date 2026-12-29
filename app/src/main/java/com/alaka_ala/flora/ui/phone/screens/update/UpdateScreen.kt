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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alaka_ala.flora.data.update.InstalledVersionInfo
import com.alaka_ala.flora.data.update.UpdateInfo
import com.alaka_ala.flora.domain.update.RetryAction
import com.alaka_ala.flora.domain.update.UpdateUiState
import com.alaka_ala.flora.domain.update.UpdateViewModel
import com.alaka_ala.flora.ui.update.DownloadProgressBlock
import com.alaka_ala.flora.ui.update.UpdateActionButton
import com.alaka_ala.flora.ui.update.UpdateStatusBadge
import com.alaka_ala.flora.ui.update.VersionTransitionRow
import com.alaka_ala.flora.ui.update.formatUpdateBytes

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
                .height(380.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.14f),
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
                    contentDescription = "Назад",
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
                text = "ОБНОВЛЕНИЯ",
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.8.sp,
            )
            Text(
                text = "Обновление приложения",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onBackground,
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
        color = colors.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Текущая версия",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = "Flora ${installed.versionName} (${installed.versionCode})",
                    fontSize = 16.sp,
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
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
        ) {
            UpdateStatusBadge(icon = icon, tint = tint, isTv = false)

            Spacer(Modifier.height(16.dp))

            Text(
                text = title,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = description,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = colors.onSurfaceVariant,
            )

            content()
        }
    }
}

@Composable
private fun IdleCard(onCheck: () -> Unit) {
    StatusCard(
        icon = Icons.Outlined.SystemUpdate,
        tint = MaterialTheme.colorScheme.primary,
        title = "Проверим наличие обновлений",
        description = "Flora проверит, появилась ли новая версия в официальном источнике.",
    ) {
        Spacer(Modifier.height(20.dp))
        UpdateActionButton(
            label = "Проверить обновление",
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
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer,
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
                    text = "Проверяем обновления…",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Это займёт несколько секунд.",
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
        title = "У вас последняя версия",
        description = "Flora ${installed.versionName} (${installed.versionCode}) — актуальная версия. " +
            "Когда появится новая, приложение сообщит об этом при запуске.",
    ) {
        Spacer(Modifier.height(20.dp))
        UpdateActionButton(
            label = "Проверить снова",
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
        title = "Доступно обновление",
        description = "В официальном источнике появилась новая версия Flora.",
    ) {
        Spacer(Modifier.height(18.dp))

        VersionTransitionRow(
            current = installed,
            info = info,
            isTv = false,
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Файл скачается во внутреннюю память приложения. После загрузки откроется " +
                "системный установщик Android — установка пройдёт без потери данных.",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.onSurfaceVariant,
        )

        Spacer(Modifier.height(22.dp))

        UpdateActionButton(
            label = "Скачать обновление",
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
            Text("Проверить снова")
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
        title = "Загрузка обновления",
        description = "Flora ${state.info.versionName} скачивается во внутреннюю память приложения.",
    ) {
        Spacer(Modifier.height(22.dp))

        DownloadProgressBlock(state = state, isTv = false)

        Spacer(Modifier.height(18.dp))

        Text(
            text = "Если свернуть экран, загрузка продолжится в приложении. " +
                "Вернуться к прогрессу можно здесь или через диалог обновления.",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = "Отменить загрузку",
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
        title = "Обновление готово",
        description = "Flora ${state.info.versionName} (${state.info.versionCode}) скачана " +
            "(${formatUpdateBytes(context, state.apkFile.length())}).",
    ) {
        Spacer(Modifier.height(16.dp))

        if (!canInstall) {
            PermissionNote(
                text = "Нужно разрешить Flora установку приложений из этого источника. " +
                    "Нажмите «Установить», включите переключатель в настройках Android " +
                    "и вернитесь в приложение."
            )
        } else {
            Text(
                text = "Нажмите «Установить» — откроется системный установщик Android. " +
                    "После установки приложение закроется, откройте его снова.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = "Установить",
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
            "Не удалось проверить обновления"
        } else {
            "Не удалось обновить приложение"
        },
        description = state.message,
    ) {
        Spacer(Modifier.height(20.dp))

        UpdateActionButton(
            label = "Повторить",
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
                Text("Проверить наличие обновлений")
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
