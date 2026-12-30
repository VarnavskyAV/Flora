package com.alaka_ala.flora.ui.phone.screens.profile

import android.content.Context
import android.content.res.Resources
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.ProfileExport
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileEvent
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileMessage
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileUiState
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.phone.screens.player.PlayerActivity
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileScreen(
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

    LaunchedEffect(viewModel) {
        viewModel.eventStream.collect { event ->
            when (event) {
                is ProfileEvent.SaveExport -> {
                    pendingExport = event.export
                    exportLauncher.launch(event.export.fileName)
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
                    val text = profileMessageText(resources, event)
                    if (event.kind == ProfileMessage.FAVORITE_REMOVED && event.favorite != null) {
                        val result = snackbarHostState.showSnackbar(
                            message = text,
                            actionLabel = resources.getString(R.string.profile_undo),
                            withDismissAction = true,
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreFavorite(event.favorite)
                        }
                    } else {
                        snackbarHostState.showSnackbar(text)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageInfo()
    }

    ProfileContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onSaveNickname = viewModel::updateNickname,
        onAvatarClick = {
            scope.launch {
                snackbarHostState.showSnackbar(resources.getString(R.string.profile_avatar_soon))
            }
        },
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
                    PlayerActivity.intent(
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
        onImportPick = {
            importLauncher.launch(arrayOf("*/*"))
        },
        onOpenPrivacy = { navController.navigate(Screen.Privacy.route) },
        onOpenAutoDelete = { showAutoDelete = true },
        onClearAllHistory = { showClearHistory = true },
        onWipe = { showWipe = true },
        onOpenAppearance = { navController.navigate(Screen.ThemeSettings.route) },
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
}

@Composable
private fun ProfileContent(
    state: ProfileUiState,
    snackbarHostState: SnackbarHostState,
    onSaveNickname: suspend (String) -> Boolean,
    onAvatarClick: () -> Unit,
    onSelectStatsPeriod: (StatsPeriod) -> Unit,
    onSelectChartPeriod: (com.alaka_ala.flora.domain.profile.model.ChartPeriod) -> Unit,
    onOpenFavorite: (FavoriteItem) -> Unit,
    onRemoveFavorite: (FavoriteItem) -> Unit,
    onOpenHistory: (WatchHistory) -> Unit,
    onResumeHistory: (WatchHistory) -> Unit,
    onClearHistoryItem: (WatchHistory) -> Unit,
    onExport: () -> Unit,
    onImportPick: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAutoDelete: () -> Unit,
    onClearAllHistory: () -> Unit,
    onWipe: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.16f),
                            colors.secondary.copy(alpha = 0.05f),
                            Color.Transparent,
                        )
                    )
                ),
        )

        val profile = state.profile
        if (state.isLoading || profile == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = colors.primary)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.profile_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(top = 18.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item(key = "profile_title") {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text(
                            text = stringResource(R.string.profile_title),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.onBackground,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.profile_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                item(key = "profile_header") {
                    ProfileHeaderCard(
                        profile = profile,
                        onSaveNickname = onSaveNickname,
                        onAvatarClick = onAvatarClick,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }

                item(key = "profile_time") {
                    AppTimeCard(
                        state = state,
                        onSelectPeriod = onSelectStatsPeriod,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }

                item(key = "profile_chart") {
                    ActivityChartCard(
                        chart = state.chart ?: com.alaka_ala.flora.domain.profile.model.ActivityChart(
                            period = state.chartPeriod
                        ),
                        onSelectPeriod = onSelectChartPeriod,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }

                item(key = "profile_collections") {
                    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                        ProfileSectionTitle(
                            title = stringResource(R.string.profile_favorites_title),
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        FavoritesCarousel(
                            favorites = state.favorites,
                            onOpen = onOpenFavorite,
                            onRemove = onRemoveFavorite,
                        )
                        StartedCarousel(
                            items = state.started,
                            onOpen = onOpenHistory,
                            onResume = onResumeHistory,
                            onClear = onClearHistoryItem,
                        )
                        CompletedCarousel(
                            items = state.completed,
                            onOpen = onOpenHistory,
                            onClear = onClearHistoryItem,
                        )
                    }
                }

                item(key = "profile_watch_stats") {
                    WatchStatsCard(
                        state = state,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }

                item(key = "profile_data") {
                    DataManagementCard(
                        state = state,
                        onExport = onExport,
                        onImport = onImportPick,
                        onOpenPrivacy = onOpenPrivacy,
                        onAutoDelete = onOpenAutoDelete,
                        onClearHistory = onClearAllHistory,
                        onWipe = onWipe,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }

                item(key = "profile_app_settings") {
                    AppSettingsCard(
                        onOpenAppearance = onOpenAppearance,
                        onOpenSettings = onOpenSettings,
                        onOpenUpdates = onOpenUpdates,
                        onOpenAbout = onOpenAbout,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }

                item(key = "profile_upcoming") {
                    UpcomingCard(modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 102.dp),
        )
    }
}

@Composable
private fun ProfileHeaderCard(
    profile: UserProfile,
    onSaveNickname: suspend (String) -> Boolean,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var draft by remember(profile.nickname) { mutableStateOf(profile.nickname) }
    var saving by remember { mutableStateOf(false) }
    val normalized = ProfileRules.normalizeNickname(draft)
    val showError = editing && normalized == null

    fun startEditing() {
        draft = profile.nickname
        editing = true
    }

    fun saveNickname() {
        val value = normalized ?: return
        if (saving) return
        scope.launch {
            saving = true
            val success = onSaveNickname(value)
            saving = false
            if (success) {
                draft = value
                editing = false
            }
        }
    }

    ProfileCard(modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val avatarDescription = stringResource(R.string.profile_avatar_description)
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary,
                                    colors.secondary.copy(alpha = 0.82f),
                                    colors.primary.copy(alpha = 0.68f),
                                )
                            )
                        )
                        .semantics { contentDescription = avatarDescription }
                        .clickable(role = Role.Button, onClick = onAvatarClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = avatarInitials(profile.nickname),
                        color = colors.onPrimary,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(27.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .border(1.dp, colors.outlineVariant.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (!editing) {
                        Text(
                            text = profile.nickname,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClick = { startEditing() }),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 27.sp,
                            ),
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.profile_registered,
                                formatProfileDate(profile.createdAt),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    } else {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(24) },
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Text(stringResource(R.string.profile_nickname_label))
                            },
                            placeholder = {
                                Text(stringResource(R.string.profile_nickname_hint))
                            },
                            singleLine = true,
                            isError = showError,
                            supportingText = {
                                if (showError) {
                                    Text(stringResource(R.string.profile_nickname_error))
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { saveNickname() }),
                            shape = RoundedCornerShape(14.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = {
                                    draft = profile.nickname
                                    editing = false
                                },
                                enabled = !saving,
                            ) {
                                Text(stringResource(R.string.profile_nickname_cancel))
                            }
                            Spacer(Modifier.width(4.dp))
                            Button(
                                onClick = { saveNickname() },
                                enabled = normalized != null && !saving,
                                shape = RoundedCornerShape(13.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                ),
                            ) {
                                if (saving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.onPrimary,
                                    )
                                } else {
                                    Text(stringResource(R.string.profile_nickname_save))
                                }
                            }
                        }
                    }
                }

                if (!editing) {
                    val editDescription = stringResource(R.string.profile_edit_nickname_description)
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .semantics { contentDescription = editDescription }
                            .clickable(role = Role.Button, onClick = { startEditing() }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (!editing) {
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { startEditing() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.profile_edit_button),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppTimeCard(
    state: ProfileUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val activity = state.activity
    val totalSeconds = activity?.totalSeconds ?: 0L
    val caption = when (state.statsPeriod) {
        StatsPeriod.ALL_TIME -> stringResource(R.string.profile_period_all_time)
        StatsPeriod.WEEK -> stringResource(R.string.profile_period_week)
        StatsPeriod.MONTH -> stringResource(R.string.profile_period_month)
    }
    val labels = mapOf(
        StatsPeriod.ALL_TIME to stringResource(R.string.profile_period_short_all),
        StatsPeriod.WEEK to stringResource(R.string.profile_period_short_week),
        StatsPeriod.MONTH to stringResource(R.string.profile_period_short_month),
    )
    ProfileCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.profile_time_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            ProfileSegmentedControl(
                options = StatsPeriod.entries,
                selected = state.statsPeriod,
                label = { labels.getValue(it) },
                onSelect = onSelectPeriod,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = formatSpentTime(resources, totalSeconds),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 27.sp,
                    lineHeight = 33.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileMetric(
                    label = stringResource(R.string.profile_avg_session),
                    value = formatDuration(resources, activity?.averageSessionSeconds ?: 0L),
                    modifier = Modifier.weight(1f),
                )
                ProfileMetric(
                    label = stringResource(R.string.profile_sessions_label),
                    value = (activity?.sessionCount ?: 0).toString(),
                    modifier = Modifier.weight(1f),
                )
                ProfileMetric(
                    label = stringResource(R.string.profile_favorite_day),
                    value = activity?.favoriteWeekday?.let {
                        capitalized(weekdayName(resources, it))
                    } ?: stringResource(R.string.profile_value_empty),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WatchStatsCard(
    state: ProfileUiState,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val stats = state.watchStats
    ProfileCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.profile_watch_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileMetric(
                    label = stringResource(R.string.profile_watched_movies),
                    value = stats.completedCount.toString(),
                    modifier = Modifier.weight(1f),
                )
                ProfileMetric(
                    label = stringResource(R.string.profile_watch_time),
                    value = formatDuration(resources, stats.totalWatchSeconds),
                    modifier = Modifier.weight(1f),
                )
                ProfileMetric(
                    label = stringResource(R.string.profile_streak),
                    value = if (state.streakDays <= 0) {
                        stringResource(R.string.profile_streak_zero)
                    } else {
                        pluralStringResource(
                            R.plurals.profile_streak_days,
                            state.streakDays,
                            state.streakDays,
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.profile_top_genres),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            if (stats.topGenres.isEmpty()) {
                Text(
                    text = stringResource(R.string.profile_genres_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stats.topGenres.joinToString(" · ") { it.name },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.primary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.profile_watch_time_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.82f),
            )
        }
    }
}

@Composable
private fun DataManagementCard(
    state: ProfileUiState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onAutoDelete: () -> Unit,
    onClearHistory: () -> Unit,
    onWipe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val autoDeleteSummary = if (state.settings.autoDeleteHistoryDays <= 0) {
        stringResource(R.string.profile_autodelete_off)
    } else {
        stringResource(
            R.string.profile_autodelete_days_short,
            state.settings.autoDeleteHistoryDays,
        )
    }
    ProfileCard(modifier = modifier) {
        Column {
            Text(
                text = stringResource(R.string.profile_data_title),
                modifier = Modifier.padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 6.dp),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            ManagementRow(
                icon = Icons.Outlined.Shield,
                title = stringResource(R.string.profile_privacy_row),
                description = stringResource(R.string.profile_privacy_row_desc),
                onClick = onOpenPrivacy,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.FileUpload,
                title = stringResource(R.string.profile_export),
                description = stringResource(R.string.profile_export_desc),
                onClick = onExport,
                enabled = !state.isBusy,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.FileDownload,
                title = stringResource(R.string.profile_import),
                description = stringResource(R.string.profile_import_desc),
                onClick = onImport,
                enabled = !state.isBusy,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.AutoDelete,
                title = stringResource(R.string.profile_autodelete),
                description = autoDeleteSummary,
                onClick = onAutoDelete,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.DeleteSweep,
                title = stringResource(R.string.profile_clear_history),
                description = stringResource(R.string.profile_clear_history_desc),
                onClick = onClearHistory,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.DeleteForever,
                title = stringResource(R.string.profile_wipe),
                description = stringResource(R.string.profile_wipe_desc),
                onClick = onWipe,
                tint = colors.error,
            )
            Text(
                text = stringResource(
                    R.string.profile_storage_used,
                    formatStorageSize(resources, state.storageBytes),
                ),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppSettingsCard(
    onOpenAppearance: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    ProfileCard(modifier = modifier) {
        Column {
            Text(
                text = stringResource(R.string.profile_app_section_title),
                modifier = Modifier.padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 6.dp),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            ManagementRow(
                icon = Icons.Outlined.Palette,
                title = stringResource(R.string.profile_app_appearance),
                description = stringResource(R.string.profile_app_appearance_desc),
                onClick = onOpenAppearance,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.Settings,
                title = stringResource(R.string.profile_app_settings),
                description = stringResource(R.string.profile_app_settings_desc),
                onClick = onOpenSettings,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.SystemUpdate,
                title = stringResource(R.string.profile_app_update),
                description = stringResource(R.string.profile_app_update_desc),
                onClick = onOpenUpdates,
            )
            ManagementDivider()
            ManagementRow(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.profile_app_about),
                description = stringResource(R.string.profile_app_about_desc),
                onClick = onOpenAbout,
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ManagementRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tint.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = (if (tint == colors.error) colors.error else colors.onSurface)
                    .copy(alpha = if (enabled) 1f else 0.5f),
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ManagementDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f),
    )
}

@Composable
private fun UpcomingCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    ProfileCard(modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.profile_upcoming_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            Spacer(Modifier.height(14.dp))
            UpcomingRow(
                icon = Icons.Outlined.Person,
                title = stringResource(R.string.profile_upcoming_account),
                description = stringResource(R.string.profile_upcoming_account_desc),
            )
            Spacer(Modifier.height(14.dp))
            UpcomingRow(
                icon = Icons.Outlined.Star,
                title = stringResource(R.string.profile_upcoming_subscription),
                description = stringResource(R.string.profile_upcoming_subscription_desc),
            )
            Spacer(Modifier.height(14.dp))
            UpcomingRow(
                icon = Icons.Outlined.Sync,
                title = stringResource(R.string.profile_upcoming_sync),
                description = stringResource(R.string.profile_upcoming_sync_desc),
            )
        }
    }
}

@Composable
private fun UpcomingRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = colors.primary.copy(alpha = 0.13f),
            contentColor = colors.primary,
        ) {
            Text(
                text = stringResource(R.string.profile_soon),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun avatarInitials(nickname: String): String {
    val words = nickname.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words.first().take(1).uppercase(Locale.getDefault())
        else -> words.take(2).joinToString("") { word ->
            word.take(1).uppercase(Locale.getDefault())
        }
    }
}

internal fun profileMessageText(
    resources: Resources,
    event: ProfileEvent.Message,
): String {
    val title = event.title?.takeIf { it.isNotBlank() }
        ?: resources.getString(R.string.profile_film_untitled)
    return when (event.kind) {
        ProfileMessage.NICKNAME_SAVED -> resources.getString(R.string.profile_nickname_saved)
        ProfileMessage.NICKNAME_INVALID -> resources.getString(R.string.profile_nickname_error)
        ProfileMessage.NICKNAME_FAILED -> resources.getString(R.string.profile_action_failed)
        ProfileMessage.FAVORITE_REMOVED -> resources.getString(R.string.profile_favorite_removed, title)
        ProfileMessage.FAVORITE_RESTORED -> resources.getString(R.string.profile_favorite_restored, title)
        ProfileMessage.FAVORITE_ACTION_FAILED -> resources.getString(R.string.profile_action_failed)
        ProfileMessage.HISTORY_ITEM_CLEARED -> resources.getString(R.string.profile_history_item_cleared, title)
        ProfileMessage.HISTORY_CLEARED -> resources.getString(R.string.profile_history_cleared)
        ProfileMessage.HISTORY_ACTION_FAILED -> resources.getString(R.string.profile_action_failed)
        ProfileMessage.AUTO_DELETE_SAVED -> {
            val days = event.count ?: 0
            if (days <= 0) resources.getString(R.string.profile_autodelete_saved_off)
            else resources.getString(R.string.profile_autodelete_saved_days, days)
        }

        ProfileMessage.SETTINGS_UPDATE_FAILED -> resources.getString(R.string.profile_action_failed)
        ProfileMessage.EXPORT_FAILED -> resources.getString(R.string.profile_export_failed)
        ProfileMessage.IMPORT_INVALID -> profileFailureText(resources, event.failure)
        ProfileMessage.IMPORT_FAILED -> if (event.failure != null) {
            profileFailureText(resources, event.failure)
        } else {
            resources.getString(R.string.profile_import_error_generic)
        }

        ProfileMessage.IMPORT_FILE_TOO_LARGE -> resources.getString(R.string.profile_import_too_large)
        ProfileMessage.WIPE_SUCCEEDED -> resources.getString(R.string.profile_wipe_success)
        ProfileMessage.WIPE_FAILED -> resources.getString(R.string.profile_wipe_failed)
    }
}

internal sealed interface ImportReadResult {
    data class Success(val text: String) : ImportReadResult
    data object TooLarge : ImportReadResult
    data object Failed : ImportReadResult
}

internal fun readImportFile(context: Context, uri: Uri): ImportReadResult {
    return try {
        val limit = 5 * 1024 * 1024
        val input = context.contentResolver.openInputStream(uri) ?: return ImportReadResult.Failed
        input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) return ImportReadResult.TooLarge
                output.write(buffer, 0, read)
            }
            val text = output.toByteArray().toString(Charsets.UTF_8)
            return if (text.length > ProfileRules.MAX_BACKUP_CHARS) {
                ImportReadResult.TooLarge
            } else {
                ImportReadResult.Success(text)
            }
        }
    } catch (_: Throwable) {
        ImportReadResult.Failed
    }
}
