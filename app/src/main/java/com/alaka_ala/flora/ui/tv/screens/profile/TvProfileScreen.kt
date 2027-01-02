package com.alaka_ala.flora.ui.tv.screens.profile

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.FloraAccountState
import com.alaka_ala.flora.domain.account.FloraAccountStatus
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.ProfileExport
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSendState
import com.alaka_ala.flora.ui.common.account.FloraAccountActions
import com.alaka_ala.flora.ui.common.account.FloraAccountDialog
import com.alaka_ala.flora.ui.viewmodel.profile.ProfileEvent
import com.alaka_ala.flora.ui.viewmodel.profile.ProfileUiState
import com.alaka_ala.flora.ui.viewmodel.profile.ProfileViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.phone.screens.profile.AutoDeleteDialog
import com.alaka_ala.flora.ui.phone.screens.profile.ClearHistoryDialog
import com.alaka_ala.flora.ui.phone.screens.profile.ImportPreviewDialog
import com.alaka_ala.flora.ui.phone.screens.profile.ImportReadResult
import com.alaka_ala.flora.ui.phone.screens.profile.LanReceiveDialog
import com.alaka_ala.flora.ui.phone.screens.profile.LanSendDialog
import com.alaka_ala.flora.ui.phone.screens.profile.WipeProfileDialog
import com.alaka_ala.flora.ui.phone.screens.profile.capitalized
import com.alaka_ala.flora.ui.phone.screens.profile.formatDuration
import com.alaka_ala.flora.ui.phone.screens.profile.formatProfileDate
import com.alaka_ala.flora.ui.phone.screens.profile.formatSpentTime
import com.alaka_ala.flora.ui.phone.screens.profile.formatStorageSize
import com.alaka_ala.flora.ui.phone.screens.profile.localizedProfileNickname
import com.alaka_ala.flora.ui.phone.screens.profile.profileMessageText
import com.alaka_ala.flora.ui.phone.screens.profile.readImportFile
import com.alaka_ala.flora.ui.phone.screens.profile.weekdayName
import com.alaka_ala.flora.ui.tv.screens.player.TvPlayerActivity
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TvProfileTab(
    @param:StringRes val titleRes: Int,
    val icon: ImageVector,
) {
    OVERVIEW(R.string.tv_profile_tab_overview, Icons.Outlined.Person),
    ACTIVITY(R.string.tv_profile_tab_activity, Icons.Outlined.BarChart),
    FAVORITES(R.string.tv_profile_tab_favorites, Icons.Outlined.FavoriteBorder),
    DATA(R.string.tv_profile_tab_data, Icons.Outlined.Shield),
}

@Composable
fun TvProfileScreen(
    navController: NavHostController,
    viewModel: ProfileViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val accountActions = remember(viewModel) {
        FloraAccountActions(
            login = viewModel::accountLogin,
            register = viewModel::accountRegister,
            logout = viewModel::accountLogout,
            syncNow = viewModel::accountSyncNow,
            restore = viewModel::accountRestore,
            requestTvLink = viewModel::requestTvLink,
            pollTvLink = viewModel::pollTvLink,
            confirmTvLink = viewModel::confirmTvLink,
            loadSubmissions = viewModel::loadFilmSubmissions,
            submitFilm = viewModel::submitFilm,
        )
    }
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExport by remember { mutableStateOf<ProfileExport?>(null) }
    var showAutoDelete by remember { mutableStateOf(false) }
    var showClearHistory by remember { mutableStateOf(false) }
    var showWipe by remember { mutableStateOf(false) }
    var showEditNickname by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var pendingLanAction by rememberSaveable { mutableStateOf<TvLanAction?>(null) }
    val lanSendState by viewModel.lanSendState.collectAsStateWithLifecycle()
    val lanReceiveState by viewModel.lanReceiveState.collectAsStateWithLifecycle()

    fun runLanAction(action: TvLanAction) {
        when (action) {
            TvLanAction.SEND -> viewModel.requestLanSend()
            TvLanAction.RECEIVE -> viewModel.startLanReceive()
        }
    }

    val lanPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingLanAction
        pendingLanAction = null
        if (granted && action != null) {
            runLanAction(action)
        } else if (!granted) {
            viewModel.reportLanPermissionDenied()
        }
    }

    fun requestLanAction(action: TvLanAction) {
        val needsPermission = Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_LOCAL_NETWORK,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingLanAction = action
            lanPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            runLanAction(action)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val export = pendingExport
        pendingExport = null
        if (uri != null && export != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(export.json.toByteArray(Charsets.UTF_8))
                        } ?: error("OutputStream is unavailable")
                    }.isSuccess
                }
                snackbarHostState.showSnackbar(
                    resources.getString(
                        if (saved) R.string.profile_export_saved
                        else R.string.profile_export_failed
                    )
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                when (val result = withContext(Dispatchers.IO) { readImportFile(context, uri) }) {
                    is ImportReadResult.Success -> viewModel.prepareImport(result.text)
                    ImportReadResult.TooLarge -> viewModel.reportImportFileTooLarge()
                    ImportReadResult.Failed -> snackbarHostState.showSnackbar(
                        resources.getString(R.string.profile_import_error_io)
                    )
                }
            }
        }
    }

    LaunchedEffect(viewModel, resources) {
        viewModel.eventStream.collect { event ->
            when (event) {
                is ProfileEvent.SaveExport -> {
                    pendingExport = event.export
                    try {
                        exportLauncher.launch(event.export.fileName)
                    } catch (_: ActivityNotFoundException) {
                        // На части ТВ нет DocumentsUI. Сохраняем копию в доступную
                        // приложению папку Documents и показываем путь пользователю.
                        pendingExport = null
                        scope.launch {
                            val path = withContext(Dispatchers.IO) {
                                saveTvExportFallback(context, event.export)
                            }
                            snackbarHostState.showSnackbar(
                                if (path != null) {
                                    resources.getString(
                                        R.string.tv_profile_export_fallback_saved,
                                        path,
                                    )
                                } else {
                                    resources.getString(R.string.tv_profile_export_fallback_failed)
                                }
                            )
                        }
                    }
                }

                is ProfileEvent.ImportFinished -> scope.launch {
                    snackbarHostState.showSnackbar(
                        resources.getString(
                            R.string.profile_import_success,
                            event.summary.totalApplied,
                        )
                    )
                }

                is ProfileEvent.Message -> scope.launch {
                    snackbarHostState.showSnackbar(profileMessageText(resources, event))
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageInfo()
    }

    TvProfileContent(
        state = state,
        accountState = accountState,
        snackbarHostState = snackbarHostState,
        onOpenAccount = { showAccountDialog = true },
        onEditNickname = { showEditNickname = true },
        onSelectStatsPeriod = viewModel::selectStatsPeriod,
        onSelectChartPeriod = viewModel::selectChartPeriod,
        onOpenFavorite = { favorite ->
            navController.navigate(Screen.MovieDetails.createRoute(favorite.filmId))
        },
        onRemoveFavorite = viewModel::removeFavorite,
        onOpenHistory = { item ->
            navController.navigate(Screen.MovieDetails.createRoute(item.filmId))
        },
        onResumeHistory = { item ->
            scope.launch {
                val point = viewModel.resumePoint(item)
                val source = PlayerSourceRegistry.find(PlayerSourceId(point.sourceId))?.id
                    ?: PlayerSourceRegistry.default.id
                context.startActivity(
                    TvPlayerActivity.intent(
                        context = context,
                        source = source,
                        movieId = item.filmId.toString(),
                        type = MediaTypes.playerType(item.type),
                        resume = point.toResume(),
                        restoreProgress = false,
                        title = item.title,
                        posterUrl = item.posterUrl,
                    )
                )
            }
        },
        onClearHistoryItem = viewModel::clearHistoryItem,
        onExport = viewModel::requestExport,
        onImport = {
            try {
                importLauncher.launch(arrayOf("*/*"))
            } catch (_: ActivityNotFoundException) {
                scope.launch {
                    when (val result = withContext(Dispatchers.IO) {
                        readLatestTvImportFallback(context)
                    }) {
                        is TvFallbackImport.Success -> viewModel.prepareImport(result.json)
                        TvFallbackImport.NoFile -> snackbarHostState.showSnackbar(
                            resources.getString(R.string.tv_profile_import_no_file)
                        )

                        TvFallbackImport.TooLarge -> viewModel.reportImportFileTooLarge()
                        TvFallbackImport.Failed -> snackbarHostState.showSnackbar(
                            resources.getString(R.string.profile_import_error_io)
                        )
                    }
                }
            }
        },
        onLanSend = { requestLanAction(TvLanAction.SEND) },
        onLanReceive = { requestLanAction(TvLanAction.RECEIVE) },
        onOpenAutoDelete = { showAutoDelete = true },
        onOpenClearHistory = { showClearHistory = true },
        onOpenWipe = { showWipe = true },
        onOpenPrivacy = { navController.navigate(Screen.Privacy.route) },
        onOpenAppearance = { navController.navigate(Screen.ThemeSettings.route) },
        onOpenSettings = { navController.navigate(Screen.Settings.route) },
        onOpenUpdates = { navController.navigate(Screen.Update.route) },
        onOpenAbout = { navController.navigate(Screen.About.route) },
    )

    if (lanSendState !is BackupLanSendState.Idle) {
        LanSendDialog(
            state = lanSendState,
            onStop = viewModel::stopLanSend,
        )
    }

    if (lanReceiveState.active) {
        LanReceiveDialog(
            state = lanReceiveState,
            onRefresh = viewModel::refreshLanDiscovery,
            onReceive = viewModel::receiveLanBackup,
            onDismiss = viewModel::stopLanReceive,
        )
    }

    val preview = state.importPreview
    if (preview != null) {
        ImportPreviewDialog(
            preview = preview,
            strategy = state.importStrategy,
            isBusy = state.isBusy,
            onSelectStrategy = viewModel::selectImportStrategy,
            onDismiss = viewModel::cancelImport,
            onConfirm = viewModel::confirmImport,
        )
    }

    if (showAutoDelete) {
        AutoDeleteDialog(
            currentDays = state.settings.autoDeleteHistoryDays,
            onDismiss = { showAutoDelete = false },
            onApply = { days ->
                showAutoDelete = false
                viewModel.setAutoDeleteHistoryDays(days)
            },
        )
    }

    if (showClearHistory) {
        ClearHistoryDialog(
            onDismiss = { showClearHistory = false },
            onConfirm = {
                showClearHistory = false
                viewModel.clearAllHistory()
            },
        )
    }

    if (showWipe) {
        WipeProfileDialog(
            onDismiss = { showWipe = false },
            onWipe = { confirmation ->
                val success = viewModel.wipeAllData(confirmation)
                if (success) showWipe = false
                success
            },
        )
    }

    val profile = state.profile
    if (showEditNickname && profile != null) {
        TvNicknameDialog(
            profile = profile,
            onDismiss = { showEditNickname = false },
            onSave = { nickname ->
                val success = viewModel.updateNickname(nickname)
                if (success) showEditNickname = false
                success
            },
        )
    }

    if (showAccountDialog) {
        FloraAccountDialog(
            state = accountState,
            actions = accountActions,
            isTv = true,
            onDismiss = { showAccountDialog = false },
        )
    }
}

@Composable
private fun TvProfileContent(
    state: ProfileUiState,
    accountState: FloraAccountState,
    snackbarHostState: SnackbarHostState,
    onOpenAccount: () -> Unit,
    onEditNickname: () -> Unit,
    onSelectStatsPeriod: (StatsPeriod) -> Unit,
    onSelectChartPeriod: (ChartPeriod) -> Unit,
    onOpenFavorite: (FavoriteItem) -> Unit,
    onRemoveFavorite: (FavoriteItem) -> Unit,
    onOpenHistory: (WatchHistory) -> Unit,
    onResumeHistory: (WatchHistory) -> Unit,
    onClearHistoryItem: (WatchHistory) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onLanSend: () -> Unit,
    onLanReceive: () -> Unit,
    onOpenAutoDelete: () -> Unit,
    onOpenClearHistory: () -> Unit,
    onOpenWipe: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    var tab by rememberSaveable { mutableStateOf(TvProfileTab.OVERVIEW) }
    var collectionSection by rememberSaveable {
        mutableStateOf(TvCollectionSection.FAVORITES)
    }
    val profile = state.profile

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        if (state.isLoading || profile == null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = colors.primary)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = resources.getString(R.string.profile_loading),
                    color = colors.onSurfaceVariant,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 26.dp, top = 16.dp, end = 30.dp, bottom = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resources.getString(R.string.profile_title),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 34.sp,
                            ),
                            color = colors.onBackground,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = resources.getString(R.string.profile_subtitle),
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    TvProfileAccountBadge(
                        state = accountState,
                        onClick = onOpenAccount,
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvProfileTab.entries.forEach { item ->
                        TvProfileNavTab(
                            text = resources.getString(item.titleRes),
                            icon = item.icon,
                            selected = tab == item,
                            onClick = { tab = item },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when (tab) {
                        TvProfileTab.OVERVIEW -> TvOverviewTab(
                            state = state,
                            profile = profile,
                            onEditNickname = onEditNickname,
                            onSelectStatsPeriod = onSelectStatsPeriod,
                        )

                        TvProfileTab.ACTIVITY -> TvActivityTab(
                            state = state,
                            onSelectPeriod = onSelectChartPeriod,
                        )

                        TvProfileTab.FAVORITES -> TvFavoritesTab(
                            state = state,
                            section = collectionSection,
                            onSelectSection = { collectionSection = it },
                            onOpenFavorite = onOpenFavorite,
                            onRemoveFavorite = onRemoveFavorite,
                            onOpenHistory = onOpenHistory,
                            onResumeHistory = onResumeHistory,
                            onClearHistory = onClearHistoryItem,
                        )

                        TvProfileTab.DATA -> TvDataTab(
                            state = state,
                            onExport = onExport,
                            onImport = onImport,
                            onLanSend = onLanSend,
                            onLanReceive = onLanReceive,
                            onOpenAutoDelete = onOpenAutoDelete,
                            onOpenClearHistory = onOpenClearHistory,
                            onOpenWipe = onOpenWipe,
                            onOpenPrivacy = onOpenPrivacy,
                            onOpenAppearance = onOpenAppearance,
                            onOpenSettings = onOpenSettings,
                            onOpenUpdates = onOpenUpdates,
                            onOpenAbout = onOpenAbout,
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 28.dp, end = 30.dp, bottom = 14.dp),
        )
    }
}

@Composable
private fun TvProfileAccountBadge(
    state: FloraAccountState,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val resources = LocalResources.current
    val signedIn = state.status == FloraAccountStatus.SIGNED_IN
    val hasError = state.syncError != null
    val label = if (signedIn) {
        state.email ?: state.nickname ?: resources.getString(R.string.flora_account_title)
    } else {
        resources.getString(R.string.tv_profile_local_badge)
    }
    val tint = if (hasError) colors.error else colors.primary
    Surface(
        onClick = onClick,
        modifier = Modifier.widthIn(max = 260.dp),
        shape = RoundedCornerShape(50),
        color = colors.surface.copy(alpha = 0.62f),
        border = BorderStroke(
            1.dp,
            colors.outlineVariant.copy(alpha = 0.4f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = when {
                    !signedIn -> Icons.Outlined.Shield
                    hasError -> Icons.Outlined.CloudOff
                    else -> Icons.Outlined.CloudDone
                },
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                color = tint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvOverviewTab(
    state: ProfileUiState,
    profile: UserProfile,
    onEditNickname: () -> Unit,
    onSelectStatsPeriod: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        TvIdentityCard(
            profile = profile,
            onEditNickname = onEditNickname,
            modifier = Modifier
                .width(284.dp)
                .fillMaxHeight(),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvTimeCard(
                state = state,
                onSelectPeriod = onSelectStatsPeriod,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.08f),
            )
            TvWatchStatsCard(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}

@Composable
private fun TvIdentityCard(
    profile: UserProfile,
    onEditNickname: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val nickname = localizedProfileNickname(resources, profile.nickname)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.38f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.2f),
                            colors.surface.copy(alpha = 0.84f),
                            colors.surface.copy(alpha = 0.58f),
                        )
                    )
                ),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(190.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.24f),
                                Color.Transparent,
                            )
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
            ) {
                Box(
                    modifier = Modifier.size(98.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(colors.onSurface.copy(alpha = 0.07f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        colors.primary,
                                        colors.secondary.copy(alpha = 0.82f),
                                        colors.primary.copy(alpha = 0.68f),
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tvAvatarInitials(nickname),
                            color = colors.onPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = nickname,
                    color = colors.onSurface,
                    fontSize = 25.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(16.dp))
                TvProfileInfoLine(
                    text = resources.getString(
                        R.string.profile_registered,
                        formatProfileDate(profile.createdAt),
                    )
                )
                Spacer(Modifier.height(8.dp))
                TvProfileInfoLine(
                    text = resources.getString(
                        R.string.tv_profile_last_login,
                        formatProfileDate(profile.lastLoginAt),
                    )
                )

                Spacer(Modifier.weight(1f))
                TvProfileButton(
                    text = resources.getString(R.string.profile_edit_button),
                    onClick = onEditNickname,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.Edit,
                )
            }
        }
    }
}

@Composable
private fun TvProfileInfoLine(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.78f)),
        )
        Text(
            text = text,
            color = colors.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvTimeCard(
    state: ProfileUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val activity = state.activity
    val totalSeconds = activity?.totalSeconds ?: 0L
    val caption = when (state.statsPeriod) {
        StatsPeriod.ALL_TIME -> resources.getString(R.string.profile_period_all_time)
        StatsPeriod.WEEK -> resources.getString(R.string.profile_period_week)
        StatsPeriod.MONTH -> resources.getString(R.string.profile_period_month)
    }
    val labels = mapOf(
        StatsPeriod.ALL_TIME to resources.getString(R.string.profile_period_short_all),
        StatsPeriod.WEEK to resources.getString(R.string.profile_period_short_week),
        StatsPeriod.MONTH to resources.getString(R.string.profile_period_short_month),
    )
    TvProfilePanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = resources.getString(R.string.profile_time_title),
                    modifier = Modifier.weight(1f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatsPeriod.entries.forEach { period ->
                    TvProfileChip(
                        text = labels.getValue(period),
                        selected = state.statsPeriod == period,
                        onClick = { onSelectPeriod(period) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = formatSpentTime(resources, totalSeconds),
                fontSize = 30.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = caption,
                fontSize = 11.sp,
                color = colors.onSurfaceVariant,
            )

            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.36f))
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvMetric(
                    label = resources.getString(R.string.profile_avg_session),
                    value = formatDuration(resources, activity?.averageSessionSeconds ?: 0L),
                    modifier = Modifier.weight(1f),
                )
                TvMetricDivider()
                TvMetric(
                    label = resources.getString(R.string.profile_sessions_label),
                    value = (activity?.sessionCount ?: 0).toString(),
                    modifier = Modifier.weight(0.72f),
                )
                TvMetricDivider()
                TvMetric(
                    label = resources.getString(R.string.profile_favorite_day),
                    value = activity?.favoriteWeekday?.let {
                        capitalized(weekdayName(resources, it))
                    } ?: resources.getString(R.string.profile_value_empty),
                    modifier = Modifier.weight(1.2f),
                )
            }
        }
    }
}

@Composable
private fun TvMetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(32.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)),
    )
}

@Composable
private fun TvWatchStatsCard(
    state: ProfileUiState,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val stats = state.watchStats
    TvProfilePanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.secondary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = resources.getString(R.string.profile_watch_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TvWatchMetric(
                    label = resources.getString(R.string.profile_watched_movies),
                    value = stats.completedCount.toString(),
                    modifier = Modifier.weight(1f),
                )
                TvWatchMetric(
                    label = resources.getString(R.string.profile_watch_time),
                    value = formatDuration(resources, stats.totalWatchSeconds),
                    modifier = Modifier.weight(1f),
                )
                TvWatchMetric(
                    label = resources.getString(R.string.profile_streak),
                    value = if (state.streakDays <= 0) {
                        resources.getString(R.string.profile_streak_zero)
                    } else {
                        resources.getQuantityString(
                            R.plurals.profile_streak_days,
                            state.streakDays,
                            state.streakDays,
                        )
                    },
                    modifier = Modifier.weight(1.2f),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = resources.getString(R.string.profile_watch_time_note),
                fontSize = 10.sp,
                color = colors.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun TvMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Text(
            text = value,
            color = colors.onSurface,
            fontSize = 17.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            color = colors.onSurfaceVariant,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvWatchMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.28f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Text(
            text = value,
            color = colors.onSurface,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = colors.onSurfaceVariant,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvDataTab(
    state: ProfileUiState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onLanSend: () -> Unit,
    onLanReceive: () -> Unit,
    onOpenAutoDelete: () -> Unit,
    onOpenClearHistory: () -> Unit,
    onOpenWipe: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val autoDeleteSummary = if (state.settings.autoDeleteHistoryDays <= 0) {
        resources.getString(R.string.profile_autodelete_off)
    } else {
        resources.getString(
            R.string.profile_autodelete_days_short,
            state.settings.autoDeleteHistoryDays,
        )
    }
    val dataTiles = listOf(
        TvActionTileData(
            icon = Icons.Outlined.FileUpload,
            title = resources.getString(R.string.profile_export),
            description = resources.getString(R.string.profile_export_desc),
            onClick = onExport,
            enabled = !state.isBusy,
        ),
        TvActionTileData(
            icon = Icons.Outlined.FileDownload,
            title = resources.getString(R.string.profile_import),
            description = resources.getString(R.string.tv_profile_import_desc),
            onClick = onImport,
            enabled = !state.isBusy,
        ),
        TvActionTileData(
            icon = Icons.Outlined.WifiTethering,
            title = resources.getString(R.string.profile_lan_send),
            description = resources.getString(R.string.profile_lan_send_desc),
            onClick = onLanSend,
            enabled = !state.isBusy,
        ),
        TvActionTileData(
            icon = Icons.Outlined.WifiFind,
            title = resources.getString(R.string.profile_lan_receive),
            description = resources.getString(R.string.profile_lan_receive_desc),
            onClick = onLanReceive,
            enabled = !state.isBusy,
        ),
        TvActionTileData(
            icon = Icons.Outlined.AutoDelete,
            title = resources.getString(R.string.profile_autodelete),
            description = autoDeleteSummary,
            onClick = onOpenAutoDelete,
        ),
        TvActionTileData(
            icon = Icons.Outlined.DeleteSweep,
            title = resources.getString(R.string.profile_clear_history),
            description = resources.getString(R.string.profile_clear_history_desc),
            onClick = onOpenClearHistory,
        ),
        TvActionTileData(
            icon = Icons.Outlined.DeleteForever,
            title = resources.getString(R.string.profile_wipe),
            description = resources.getString(R.string.profile_wipe_desc),
            onClick = onOpenWipe,
        ),
        TvActionTileData(
            icon = Icons.Outlined.Shield,
            title = resources.getString(R.string.profile_privacy_row),
            description = resources.getString(R.string.profile_privacy_row_desc),
            onClick = onOpenPrivacy,
        ),
    )
    val appTiles = listOf(
        TvActionTileData(
            icon = Icons.Outlined.Palette,
            title = resources.getString(R.string.profile_app_appearance),
            description = resources.getString(R.string.profile_app_appearance_desc),
            onClick = onOpenAppearance,
        ),
        TvActionTileData(
            icon = Icons.Outlined.Settings,
            title = resources.getString(R.string.profile_app_settings),
            description = resources.getString(R.string.profile_app_settings_desc),
            onClick = onOpenSettings,
        ),
        TvActionTileData(
            icon = Icons.Outlined.SystemUpdate,
            title = resources.getString(R.string.profile_app_update),
            description = resources.getString(R.string.profile_app_update_desc),
            onClick = onOpenUpdates,
        ),
        TvActionTileData(
            icon = Icons.Outlined.Info,
            title = resources.getString(R.string.profile_app_about),
            description = resources.getString(R.string.tv_profile_about_desc),
            onClick = onOpenAbout,
        ),
    )

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = resources.getString(R.string.profile_data_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(
                    1.dp,
                    colors.outlineVariant.copy(alpha = 0.32f),
                ),
            ) {
                Text(
                    text = resources.getString(
                        R.string.profile_storage_used,
                        formatStorageSize(resources, state.storageBytes),
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(dataTiles, key = { tile -> tile.title }) { tile ->
                TvProfileActionTile(
                    icon = tile.icon,
                    title = tile.title,
                    description = tile.description,
                    onClick = tile.onClick,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = tile.enabled,
                )
            }
            item(key = "app_title", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.primary),
                    )
                    Text(
                        text = resources.getString(R.string.profile_app_section_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            items(appTiles, key = { it.title }) { tile ->
                TvProfileActionTile(
                    icon = tile.icon,
                    title = tile.title,
                    description = tile.description,
                    onClick = tile.onClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private data class TvActionTileData(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

private enum class TvLanAction {
    SEND,
    RECEIVE,
}

@Composable
private fun TvNicknameDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: suspend (String) -> Boolean,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var draft by remember(profile.nickname) {
        mutableStateOf(localizedProfileNickname(resources, profile.nickname))
    }
    var saving by remember { mutableStateOf(false) }
    val normalized = ProfileRules.normalizeNickname(draft)

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    fun save() {
        val value = normalized ?: return
        if (saving) return
        scope.launch {
            saving = true
            onSave(value)
            saving = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        containerColor = colors.surface,
        title = {
            Text(
                text = resources.getString(R.string.tv_profile_edit_dialog_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                Text(
                    text = resources.getString(R.string.tv_profile_edit_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(24) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    label = {
                        Text(resources.getString(R.string.profile_nickname_label))
                    },
                    placeholder = {
                        Text(resources.getString(R.string.profile_nickname_hint))
                    },
                    singleLine = true,
                    isError = normalized == null,
                    supportingText = {
                        if (normalized == null) {
                            Text(resources.getString(R.string.profile_nickname_error))
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TvProfileButton(
                text = resources.getString(R.string.profile_nickname_save),
                onClick = { save() },
                modifier = Modifier.width(150.dp),
                enabled = normalized != null && !saving,
            )
        },
        dismissButton = {
            TvProfileButton(
                text = resources.getString(R.string.profile_nickname_cancel),
                onClick = onDismiss,
                modifier = Modifier.width(120.dp),
                primary = false,
                enabled = !saving,
            )
        },
    )
}

private fun tvAvatarInitials(nickname: String): String {
    val words = nickname.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words.first().take(1).uppercase(Locale.getDefault())
        else -> words.take(2).joinToString("") { word ->
            word.take(1).uppercase(Locale.getDefault())
        }
    }
}

private fun saveTvExportFallback(context: Context, export: ProfileExport): String? {
    return runCatching {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: java.io.File(context.filesDir, "documents")
        if (!directory.exists()) directory.mkdirs()
        val file = java.io.File(directory, export.fileName)
        file.writeText(export.json, Charsets.UTF_8)
        file.absolutePath
    }.getOrNull()
}

private sealed interface TvFallbackImport {
    data class Success(val json: String) : TvFallbackImport
    data object NoFile : TvFallbackImport
    data object TooLarge : TvFallbackImport
    data object Failed : TvFallbackImport
}

private fun readLatestTvImportFallback(context: Context): TvFallbackImport {
    return try {
        val directories = listOfNotNull(
            context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
            context.getExternalFilesDir(null),
        ).distinctBy { it.absolutePath }
        val candidates = directories.flatMap { directory ->
            directory.listFiles().orEmpty().filter { file ->
                file.isFile &&
                    file.name.startsWith("flora-profile-") &&
                    file.extension.equals("json", ignoreCase = true)
            }
        }
        val latest = candidates.maxByOrNull { it.lastModified() }
            ?: return TvFallbackImport.NoFile
        if (latest.length() > 5L * 1024L * 1024L) return TvFallbackImport.TooLarge
        val json = latest.readText(Charsets.UTF_8)
        if (json.length > ProfileRules.MAX_BACKUP_CHARS) {
            TvFallbackImport.TooLarge
        } else {
            TvFallbackImport.Success(json)
        }
    } catch (_: Throwable) {
        TvFallbackImport.Failed
    }
}
