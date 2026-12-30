package com.alaka_ala.flora.ui.tv.screens.profile

import android.content.ActivityNotFoundException
import android.content.Context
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alaka_ala.flora.R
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
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileEvent
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileUiState
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.phone.screens.profile.AutoDeleteDialog
import com.alaka_ala.flora.ui.phone.screens.profile.ClearHistoryDialog
import com.alaka_ala.flora.ui.phone.screens.profile.ImportPreviewDialog
import com.alaka_ala.flora.ui.phone.screens.profile.ImportReadResult
import com.alaka_ala.flora.ui.phone.screens.profile.WipeProfileDialog
import com.alaka_ala.flora.ui.phone.screens.profile.capitalized
import com.alaka_ala.flora.ui.phone.screens.profile.formatDuration
import com.alaka_ala.flora.ui.phone.screens.profile.formatProfileDate
import com.alaka_ala.flora.ui.phone.screens.profile.formatSpentTime
import com.alaka_ala.flora.ui.phone.screens.profile.formatStorageSize
import com.alaka_ala.flora.ui.phone.screens.profile.profileMessageText
import com.alaka_ala.flora.ui.phone.screens.profile.readImportFile
import com.alaka_ala.flora.ui.phone.screens.profile.weekdayName
import com.alaka_ala.flora.ui.tv.screens.player.TvPlayerActivity
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TvProfileTab(@param:StringRes val titleRes: Int) {
    OVERVIEW(R.string.tv_profile_tab_overview),
    ACTIVITY(R.string.tv_profile_tab_activity),
    FAVORITES(R.string.tv_profile_tab_favorites),
    DATA(R.string.tv_profile_tab_data),
}

@Composable
fun TvProfileScreen(
    navController: NavHostController,
    viewModel: ProfileViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExport by remember { mutableStateOf<ProfileExport?>(null) }
    var showAutoDelete by remember { mutableStateOf(false) }
    var showClearHistory by remember { mutableStateOf(false) }
    var showWipe by remember { mutableStateOf(false) }
    var showEditNickname by remember { mutableStateOf(false) }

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
        snackbarHostState = snackbarHostState,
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
        onOpenAutoDelete = { showAutoDelete = true },
        onOpenClearHistory = { showClearHistory = true },
        onOpenWipe = { showWipe = true },
        onOpenPrivacy = { navController.navigate(Screen.Privacy.route) },
        onOpenAppearance = { navController.navigate(Screen.Settings.route) },
        onOpenSettings = { navController.navigate(Screen.Settings.route) },
        onOpenUpdates = { navController.navigate(Screen.Update.route) },
        onOpenAbout = { navController.navigate(Screen.About.route) },
    )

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
}

@Composable
private fun TvProfileContent(
    state: ProfileUiState,
    snackbarHostState: SnackbarHostState,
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
    val initialTabFocus = remember { FocusRequester() }
    val overviewEntryFocus = remember { FocusRequester() }
    val overviewPeriodFocus = remember { FocusRequester() }
    val activityEntryFocus = remember { FocusRequester() }
    val favoritesEntryFocus = remember { FocusRequester() }
    val dataEntryFocus = remember { FocusRequester() }

    LaunchedEffect(profile != null) {
        if (profile != null) {
            withFrameNanos { }
            runCatching { initialTabFocus.requestFocus() }
        }
    }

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
                    .padding(start = 26.dp, top = 14.dp, end = 30.dp, bottom = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resources.getString(R.string.tv_profile_eyebrow),
                            color = colors.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 2.sp,
                        )
                        Text(
                            text = resources.getString(R.string.profile_title),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 29.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 32.sp,
                            ),
                            color = colors.onBackground,
                        )
                    }
                    Text(
                        text = resources.getString(R.string.profile_subtitle),
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvProfileTab.entries.forEach { item ->
                        TvProfileChip(
                            text = resources.getString(item.titleRes),
                            selected = tab == item,
                            onClick = { tab = item },
                            modifier = Modifier
                                .then(
                                    if (tab == item) Modifier.focusRequester(initialTabFocus)
                                    else Modifier
                                )
                                .focusProperties {
                                    down = if (tab == item) {
                                        when (item) {
                                            TvProfileTab.OVERVIEW -> overviewEntryFocus
                                            TvProfileTab.ACTIVITY -> activityEntryFocus
                                            TvProfileTab.FAVORITES -> favoritesEntryFocus
                                            TvProfileTab.DATA -> dataEntryFocus
                                        }
                                    } else {
                                        FocusRequester.Cancel
                                    }
                                },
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
                            entryFocus = overviewEntryFocus,
                            periodFocus = overviewPeriodFocus,
                        )

                        TvProfileTab.ACTIVITY -> TvActivityTab(
                            state = state,
                            entryFocus = activityEntryFocus,
                            onSelectPeriod = onSelectChartPeriod,
                        )

                        TvProfileTab.FAVORITES -> TvFavoritesTab(
                            state = state,
                            section = collectionSection,
                            onSelectSection = { collectionSection = it },
                            entryFocus = favoritesEntryFocus,
                            onOpenFavorite = onOpenFavorite,
                            onRemoveFavorite = onRemoveFavorite,
                            onOpenHistory = onOpenHistory,
                            onResumeHistory = onResumeHistory,
                            onClearHistory = onClearHistoryItem,
                        )

                        TvProfileTab.DATA -> TvDataTab(
                            state = state,
                            entryFocus = dataEntryFocus,
                            onExport = onExport,
                            onImport = onImport,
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
private fun TvOverviewTab(
    state: ProfileUiState,
    profile: UserProfile,
    onEditNickname: () -> Unit,
    onSelectStatsPeriod: (StatsPeriod) -> Unit,
    entryFocus: FocusRequester,
    periodFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        TvIdentityCard(
            profile = profile,
            onEditNickname = onEditNickname,
            entryFocus = entryFocus,
            periodFocus = periodFocus,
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
                entryFocus = entryFocus,
                periodFocus = periodFocus,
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
    entryFocus: FocusRequester,
    periodFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    TvProfilePanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                        text = tvAvatarInitials(profile.nickname),
                        color = colors.onPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resources.getString(R.string.tv_profile_local_badge),
                        color = colors.primary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = profile.nickname,
                        color = colors.onSurface,
                        fontSize = 24.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = resources.getString(
                    R.string.profile_registered,
                    formatProfileDate(profile.createdAt),
                ),
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = resources.getString(
                    R.string.tv_profile_last_login,
                    formatProfileDate(profile.lastLoginAt),
                ),
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            Spacer(Modifier.weight(1f))
            TvProfileButton(
                text = resources.getString(R.string.profile_edit_button),
                onClick = onEditNickname,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(entryFocus)
                    .focusProperties {
                        up = periodFocus
                        down = FocusRequester.Cancel
                    },
                icon = Icons.Outlined.Edit,
            )
        }
    }
}

@Composable
private fun TvTimeCard(
    state: ProfileUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    entryFocus: FocusRequester,
    periodFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val activity = state.activity
    val totalSeconds = activity?.totalSeconds ?: 0L
    TvProfilePanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = resources.getString(R.string.profile_time_title),
                    modifier = Modifier.weight(1f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatsPeriod.entries.forEach { period ->
                        TvProfileChip(
                            text = resources.getString(
                                when (period) {
                                    StatsPeriod.ALL_TIME -> R.string.profile_period_short_all
                                    StatsPeriod.WEEK -> R.string.profile_period_short_week
                                    StatsPeriod.MONTH -> R.string.profile_period_short_month
                                }
                            ),
                            selected = state.statsPeriod == period,
                            onClick = { onSelectPeriod(period) },
                            modifier = Modifier
                                .then(
                                    if (state.statsPeriod == period) {
                                        Modifier.focusRequester(periodFocus)
                                    } else {
                                        Modifier
                                    }
                                )
                                .focusProperties { down = entryFocus },
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = formatSpentTime(resources, totalSeconds),
                fontSize = 25.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Text(
                text = resources.getString(
                    when (state.statsPeriod) {
                        StatsPeriod.ALL_TIME -> R.string.profile_period_all_time
                        StatsPeriod.WEEK -> R.string.profile_period_week
                        StatsPeriod.MONTH -> R.string.profile_period_month
                    }
                ),
                fontSize = 11.sp,
                color = colors.onSurfaceVariant,
            )

            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.36f))
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvMetric(
                    label = resources.getString(R.string.profile_avg_session),
                    value = formatDuration(resources, activity?.averageSessionSeconds ?: 0L),
                    modifier = Modifier.weight(1f),
                )
                TvMetric(
                    label = resources.getString(R.string.profile_sessions_label),
                    value = (activity?.sessionCount ?: 0).toString(),
                    modifier = Modifier.weight(0.7f),
                )
                TvMetric(
                    label = resources.getString(R.string.profile_favorite_day),
                    value = activity?.favoriteWeekday?.let {
                        capitalized(weekdayName(resources, it))
                    } ?: resources.getString(R.string.profile_value_empty),
                    modifier = Modifier.weight(1.3f),
                )
            }
        }
    }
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
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Text(
                text = resources.getString(R.string.profile_watch_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvMetric(
                    label = resources.getString(R.string.profile_watched_movies),
                    value = stats.completedCount.toString(),
                    modifier = Modifier.weight(0.8f),
                )
                TvMetric(
                    label = resources.getString(R.string.profile_watch_time),
                    value = formatDuration(resources, stats.totalWatchSeconds),
                    modifier = Modifier.weight(1f),
                )
                TvMetric(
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
                    modifier = Modifier.weight(1.25f),
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.36f))
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = resources.getString(R.string.profile_top_genres),
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = if (stats.topGenres.isEmpty()) {
                        resources.getString(R.string.profile_genres_empty)
                    } else {
                        stats.topGenres.joinToString(" · ") { it.name }
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                    fontWeight = if (stats.topGenres.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (stats.topGenres.isEmpty()) colors.onSurfaceVariant else colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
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
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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
    entryFocus: FocusRequester,
    onExport: () -> Unit,
    onImport: () -> Unit,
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
            )
            Text(
                text = resources.getString(
                    R.string.profile_storage_used,
                    formatStorageSize(resources, state.storageBytes),
                ),
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(dataTiles, key = { _, tile -> tile.title }) { index, tile ->
                TvProfileActionTile(
                    icon = tile.icon,
                    title = tile.title,
                    description = tile.description,
                    onClick = tile.onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (index == 0) Modifier.focusRequester(entryFocus) else Modifier
                        ),
                    enabled = tile.enabled,
                )
            }
            item(key = "app_title", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = resources.getString(R.string.profile_app_section_title),
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                )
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
            item(key = "upcoming", span = { GridItemSpan(maxLineSpan) }) {
                TvUpcomingStrip()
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

@Composable
private fun TvUpcomingStrip() {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resources.getString(R.string.profile_upcoming_title),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Text(
                    text = listOf(
                        resources.getString(R.string.profile_upcoming_account),
                        resources.getString(R.string.profile_upcoming_subscription),
                        resources.getString(R.string.profile_upcoming_sync),
                    ).joinToString(" · "),
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.primary.copy(alpha = 0.13f),
                contentColor = colors.primary,
            ) {
                Text(
                    text = resources.getString(R.string.profile_soon),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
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
    var draft by remember(profile.nickname) { mutableStateOf(profile.nickname) }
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
