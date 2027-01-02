package com.alaka_ala.flora.ui.common.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.repository.OnboardingRepository
import kotlinx.coroutines.launch

/**
 * Одноразовое объяснение и запрос разрешений на уведомления и установку
 * обновлений. Сообщение показывается один раз на установку и одинаково
 * работает на телефоне и ТВ.
 */
@Composable
fun PermissionOnboarding(
    isTv: Boolean,
    onboardingRepository: OnboardingRepository,
) {
    val context = LocalContext.current
    val shouldShow by onboardingRepository.shouldShowPermissionsOnboarding
        .collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()

    var dialogVisible by rememberSaveable { mutableStateOf(false) }
    var handled by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(shouldShow) {
        if (shouldShow && !handled) dialogVisible = true
        // После wipe или импорта профиля с непройденным онбордингом флаг снова
        // становится false, поэтому разрешаем показать экран в этой же сессии.
        if (!shouldShow) handled = false
    }

    // После системного запроса уведомлений переходим к настройке установки
    // обновлений. Экран настроек может отсутствовать на отдельной ТВ-приставке —
    // тогда просто пропускаем этот шаг.
    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { /* Результат проверяется системой при следующем запуске. */ }

    val openInstallPermissionSettings: () -> Unit = {
        if (!context.canInstallPackages()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            runCatching { installPermissionLauncher.launch(intent) }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { openInstallPermissionSettings() }

    val requestPermissions: () -> Unit = {
        if (context.needsNotificationPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openInstallPermissionSettings()
        }
    }

    val finishOnboarding: (next: () -> Unit) -> Unit = { next ->
        dialogVisible = false
        handled = true
        scope.launch {
            // Сначала фиксируем факт показа: если пользователь уйдёт в системные
            // настройки и приложение закроется, сообщение не появится повторно.
            runCatching { onboardingRepository.markPermissionsOnboardingShown() }
            next()
        }
    }

    if (dialogVisible) {
        PermissionsExplanationDialog(
            isTv = isTv,
            onAllow = {
                finishOnboarding(requestPermissions)
            },
            onLater = { finishOnboarding {} },
            onDismissRequest = { finishOnboarding {} },
        )
    }
}

@Composable
private fun PermissionsExplanationDialog(
    isTv: Boolean,
    onAllow: () -> Unit,
    onLater: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val titleSize = if (isTv) 26.sp else 20.sp
    val bodySize = if (isTv) 17.sp else 14.sp

    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = colors.surface,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.permissions_title),
                fontSize = titleSize,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.permissions_intro),
                    color = colors.onSurfaceVariant,
                    fontSize = bodySize,
                    lineHeight = bodySize * 1.35f
                )

                Spacer(Modifier.height(if (isTv) 20.dp else 16.dp))

                PermissionReason(
                    title = stringResource(R.string.permissions_notifications_title),
                    description = stringResource(R.string.permissions_notifications_desc),
                    isTv = isTv
                )

                Spacer(Modifier.height(if (isTv) 14.dp else 12.dp))

                PermissionReason(
                    title = stringResource(R.string.permissions_install_title),
                    description = stringResource(R.string.permissions_install_desc),
                    isTv = isTv
                )

                Spacer(Modifier.height(if (isTv) 20.dp else 16.dp))

                Text(
                    text = stringResource(R.string.permissions_note),
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    fontSize = if (isTv) 14.sp else 12.sp,
                    lineHeight = if (isTv) 19.sp else 16.sp
                )
            }
        },
        confirmButton = {
            // На ТВ AlertDialog сам фокусирует первую кнопку, поэтому меняем
            // порядок только там: центру пульта соответствует «Разрешить».
            if (isTv) {
                TextButton(onClick = onLater) {
                    Text(text = stringResource(R.string.permissions_not_now), fontSize = 17.sp)
                }
            } else {
                Button(onClick = onAllow) {
                    Text(
                        text = stringResource(R.string.permissions_allow),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        dismissButton = {
            if (isTv) {
                Button(onClick = onAllow) {
                    Text(
                        text = stringResource(R.string.permissions_allow),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                TextButton(onClick = onLater) {
                    Text(text = stringResource(R.string.permissions_not_now), fontSize = 15.sp)
                }
            }
        }
    )
}

@Composable
private fun PermissionReason(
    title: String,
    description: String,
    isTv: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .padding(top = if (isTv) 8.dp else 6.dp)
                .size(if (isTv) 9.dp else 7.dp)
                .clip(CircleShape)
                .background(colors.primary)
        )
        Spacer(Modifier.width(if (isTv) 12.dp else 10.dp))
        Column {
            Text(
                text = title,
                color = colors.onSurface,
                fontSize = if (isTv) 18.sp else 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = colors.onSurfaceVariant,
                fontSize = if (isTv) 15.sp else 13.sp,
                lineHeight = if (isTv) 21.sp else 18.sp
            )
        }
    }
}

private fun Context.needsNotificationPermission(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

private fun Context.canInstallPackages(): Boolean =
    packageManager.canRequestPackageInstalls()
