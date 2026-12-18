package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CompatibilityReport
import com.example.data.model.CompatibilityStatus
import com.example.data.model.DownloadRecord
import com.example.data.model.DownloadStatus
import com.example.data.model.ExploreSort
import com.example.data.model.ModuleCategory
import com.example.data.model.ModuleItem
import com.example.data.model.RepositoryInfo
import com.example.data.model.ThemeMode
import com.example.ui.components.AddRepositoryDialog
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.glassPillBorder
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InstalledScreen
import com.example.ui.screens.ModuleDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.KsuStoreTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.KsuStoreViewModel
import com.example.ui.viewmodel.StoreUiState

enum class MainDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    EXPLORE("explore", "Explore", Icons.Rounded.Explore, Icons.Outlined.Explore),
    CATEGORIES("categories", "Categories", Icons.Rounded.Category, Icons.Outlined.Category),
    INSTALLED("installed", "Installed", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    DOWNLOADS("downloads", "Downloads", Icons.Rounded.Download, Icons.Outlined.Download),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

private val PHONE_BOTTOM_DESTINATIONS = listOf(
    MainDestination.HOME,
    MainDestination.EXPLORE,
    MainDestination.CATEGORIES,
    MainDestination.INSTALLED,
    MainDestination.DOWNLOADS
)

@Composable
fun KsuStoreAppRoot(viewModel: KsuStoreViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val showAddRepoDialog by viewModel.showAddRepoDialog.collectAsStateWithLifecycle()
    val addRepoInProgress by viewModel.addRepoInProgress.collectAsStateWithLifecycle()
    val addRepoError by viewModel.addRepoError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    fun launchShare(record: DownloadRecord) {
        val intent = viewModel.buildShareIntent(record)
        if (intent == null) {
            viewModel.showMessage("Downloaded file is no longer available on disk.")
            return
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Share ${record.fileName}"))
        } catch (_: Exception) {
            viewModel.showMessage("No app available to share ZIP file.")
        }
    }

    fun launchOpenWithPackage(record: DownloadRecord, targetPackage: String?) {
        val intent = viewModel.buildOpenWithManagerIntent(record, targetPackage)
        if (intent == null) {
            viewModel.showMessage("Downloaded file is no longer available on disk.")
            return
        }
        try {
            if (targetPackage != null) {
                context.startActivity(intent)
            } else {
                context.startActivity(Intent.createChooser(intent, "Open ${record.fileName}"))
            }
        } catch (_: Exception) {
            viewModel.showMessage("Target manager could not open this ZIP. Try sharing or opening via system chooser.")
        }
    }

    KsuStoreShell(
        state = state,
        snackbarHostState = snackbarHostState,
        showAddRepoDialog = showAddRepoDialog,
        addRepoInProgress = addRepoInProgress,
        addRepoError = addRepoError,
        evaluateCompatibility = viewModel::evaluateCompatibility,
        onSearchQueryChange = viewModel::setSearchQuery,
        onSelectCategory = viewModel::setSelectedCategory,
        onSelectRepo = viewModel::setSelectedRepoId,
        onSelectCompat = viewModel::setCompatibilityFilter,
        onSelectSort = viewModel::setExploreSort,
        onToggleFavoritesOnly = viewModel::setFavoritesOnly,
        onClearFilters = viewModel::clearFilters,
        onToggleFavorite = viewModel::toggleFavorite,
        onMarkViewed = viewModel::markModuleViewed,
        onOpenAddRepo = viewModel::openAddRepoDialog,
        onDismissAddRepo = viewModel::dismissAddRepoDialog,
        onConfirmAddRepo = viewModel::addRepository,
        onRestoreDefaults = viewModel::restoreDefaultRepositories,
        onRefreshRepository = viewModel::refreshRepository,
        onRefreshAll = { viewModel.refreshAllRepositories() },
        onToggleRepoEnabled = viewModel::setRepositoryEnabled,
        onRemoveRepository = viewModel::removeRepository,
        onStartDownload = viewModel::startDownload,
        onCancelDownload = viewModel::cancelDownload,
        onRetryDownload = viewModel::retryDownload,
        onDeleteDownload = viewModel::deleteDownload,
        onClearHistory = viewModel::clearDownloadHistory,
        onClearFilesOnly = viewModel::clearAllDownloadedFilesOnly,
        onShareDownload = ::launchShare,
        onOpenDownloadWithPackage = ::launchOpenWithPackage,
        onTrackModule = { viewModel.trackModuleInstalled(it) },
        onUntrackModule = viewModel::untrackModule,
        onAddManualTracked = viewModel::addManualTrackedEntry,
        onUpdateTrackedNotes = viewModel::updateTrackedNotes,
        onThemeModeChange = viewModel::setThemeMode,
        onUiThemeStyleChange = viewModel::setUiThemeStyle,
        onDynamicColorsChange = viewModel::setDynamicColors,
        onAutoRefreshChange = viewModel::setAutoRefreshOnLaunch,
        onNotificationsChange = viewModel::setNotificationsEnabled,
        onDownloadLocationSelected = viewModel::setDownloadLocation,
        onShowMessage = viewModel::showMessage
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KsuStoreShell(
    state: StoreUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    showAddRepoDialog: Boolean = false,
    addRepoInProgress: Boolean = false,
    addRepoError: String? = null,
    evaluateCompatibility: (ModuleItem) -> CompatibilityReport,
    onSearchQueryChange: (String) -> Unit = {},
    onSelectCategory: (ModuleCategory?) -> Unit = {},
    onSelectRepo: (Long?) -> Unit = {},
    onSelectCompat: (CompatibilityStatus?) -> Unit = {},
    onSelectSort: (ExploreSort) -> Unit = {},
    onToggleFavoritesOnly: (Boolean) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onToggleFavorite: (ModuleItem) -> Unit = {},
    onMarkViewed: (String) -> Unit = {},
    onOpenAddRepo: () -> Unit = {},
    onDismissAddRepo: () -> Unit = {},
    onConfirmAddRepo: (String) -> Unit = {},
    onRestoreDefaults: () -> Unit = {},
    onRefreshRepository: (Long) -> Unit = {},
    onRefreshAll: () -> Unit = {},
    onToggleRepoEnabled: (Long, Boolean) -> Unit = { _, _ -> },
    onRemoveRepository: (RepositoryInfo) -> Unit = {},
    onStartDownload: (ModuleItem) -> Unit = {},
    onCancelDownload: (Long) -> Unit = {},
    onRetryDownload: (DownloadRecord) -> Unit = {},
    onDeleteDownload: (DownloadRecord) -> Unit = {},
    onClearHistory: (Boolean) -> Unit = {},
    onClearFilesOnly: () -> Unit = {},
    onShareDownload: (DownloadRecord) -> Unit = {},
    onOpenDownloadWithPackage: (DownloadRecord, String?) -> Unit = { _, _ -> },
    onTrackModule: (ModuleItem) -> Unit = {},
    onUntrackModule: (String) -> Unit = {},
    onAddManualTracked: (String, String?, String, String) -> Unit = { _, _, _, _ -> },
    onUpdateTrackedNotes: (String, String, String?) -> Unit = { _, _, _ -> },
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onUiThemeStyleChange: (com.example.data.model.UiThemeStyle) -> Unit = {},
    onDynamicColorsChange: (Boolean) -> Unit = {},
    onAutoRefreshChange: (Boolean) -> Unit = {},
    onNotificationsChange: (Boolean) -> Unit = {},
    onDownloadLocationSelected: (String?, String) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit = {},
    initialDestination: MainDestination = MainDestination.HOME,
    initialSelectedModuleKey: String? = null
) {
    var currentDestination by rememberSaveable { mutableStateOf(initialDestination) }
    var selectedModuleKey by rememberSaveable { mutableStateOf(initialSelectedModuleKey) }

    BackHandler(enabled = selectedModuleKey != null || currentDestination != MainDestination.HOME) {
        if (selectedModuleKey != null) {
            selectedModuleKey = null
        } else {
            currentDestination = MainDestination.HOME
        }
    }

    val activeDownloadsCount = remember(state.downloads) {
        state.downloads.count {
            it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.VERIFYING
        }
    }

    val selectedModule = remember(selectedModuleKey, state.modules) {
        selectedModuleKey?.let { key -> state.modules.firstOrNull { it.compositeKey == key } }
    }

    KsuStoreTheme(
        themeMode = state.preferences.themeMode,
        uiThemeStyle = state.preferences.uiThemeStyle,
        dynamicColor = state.preferences.dynamicColors
    ) {
        if (showAddRepoDialog) {
            AddRepositoryDialog(
                isLoading = addRepoInProgress,
                error = addRepoError,
                requireHttps = state.preferences.requireHttps,
                onDismiss = onDismissAddRepo,
                onConfirm = onConfirmAddRepo
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            // Full-bleed ambient aurora mesh behind transparent Scaffold
            LiquidGlassBackdrop(modifier = Modifier.fillMaxSize())

            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (selectedModule == null) {
                        LiquidGlassHeaderBar(
                            title = if (currentDestination == MainDestination.HOME) "KSU Store"
                            else currentDestination.label,
                            subtitle = if (currentDestination == MainDestination.HOME) {
                                "Root customisation, made simple."
                            } else null,
                            showRefresh = currentDestination == MainDestination.HOME ||
                                currentDestination == MainDestination.EXPLORE,
                            isRefreshing = state.isGlobalRefreshing,
                            showSettings = !useRail && currentDestination != MainDestination.SETTINGS,
                            onRefresh = onRefreshAll,
                            onOpenSettings = { currentDestination = MainDestination.SETTINGS }
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && selectedModule == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassBottomPill(
                                currentDestination = currentDestination,
                                activeDownloadsCount = activeDownloadsCount,
                                onSelect = { currentDestination = it }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                val layoutDir = LocalLayoutDirection.current
                val startPad = innerPadding.calculateStartPadding(layoutDir)
                val endPad = innerPadding.calculateEndPadding(layoutDir)
                val topPad = innerPadding.calculateTopPadding()
                val bottomPad = innerPadding.calculateBottomPadding()

                // Pass bottom padding INTO scrollable content so cards cleanly refract behind
                // the floating glass pill while ALWAYS clearing fully above it when scrolled down.
                val listBottomClearance: Dp = if (!useRail && selectedModule == null) {
                    bottomPad + 16.dp
                } else {
                    bottomPad + 16.dp
                }

                if (selectedModule != null) {
                    ModuleDetailScreen(
                        module = selectedModule,
                        compatibility = evaluateCompatibility(selectedModule),
                        deviceProfile = state.deviceProfile,
                        latestDownload = state.downloads.firstOrNull {
                            it.compositeModuleKey == selectedModule.compositeKey
                        },
                        onBack = { selectedModuleKey = null },
                        onViewed = { onMarkViewed(selectedModule.compositeKey) },
                        onToggleFavorite = { onToggleFavorite(selectedModule) },
                        onDownload = { onStartDownload(selectedModule) },
                        onCancelDownload = onCancelDownload,
                        onTrackInstalled = { onTrackModule(selectedModule) },
                        onUntrackInstalled = { onUntrackModule(selectedModule.compositeKey) },
                        onShareDownload = onShareDownload,
                        onOpenDownloadWithPackage = onOpenDownloadWithPackage,
                        onShowMessage = onShowMessage,
                        contentBottomPadding = listBottomClearance,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = startPad, end = endPad)
                            .windowInsetsPadding(WindowInsets.statusBars)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topPad, start = startPad, end = endPad)
                    ) {
                        if (useRail) {
                            LiquidGlassRail(
                                currentDestination = currentDestination,
                                activeDownloadsCount = activeDownloadsCount,
                                onSelect = { currentDestination = it },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(start = 12.dp, top = 4.dp, bottom = bottomPad + 12.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        ) {
                            val screenBottomPad = if (useRail) bottomPad + 16.dp else listBottomClearance
                            AnimatedContent(
                                targetState = currentDestination,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "nav_transition"
                            ) { destination ->
                                when (destination) {
                                    MainDestination.HOME -> HomeScreen(
                                        state = state,
                                        evaluateCompatibility = evaluateCompatibility,
                                        onSearchQueryChange = onSearchQueryChange,
                                        onSearchSubmitJump = { currentDestination = MainDestination.EXPLORE },
                                        onModuleClick = { selectedModuleKey = it.compositeKey },
                                        onToggleFavorite = onToggleFavorite,
                                        onAddRepository = onOpenAddRepo,
                                        onRefreshAll = onRefreshAll,
                                        onExploreAll = { currentDestination = MainDestination.EXPLORE },
                                        onOpenSettings = { currentDestination = MainDestination.SETTINGS },
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = screenBottomPad
                                        )
                                    )

                                    MainDestination.EXPLORE -> ExploreScreen(
                                        state = state,
                                        evaluateCompatibility = evaluateCompatibility,
                                        onSearchQueryChange = onSearchQueryChange,
                                        onSelectCategory = onSelectCategory,
                                        onSelectRepo = onSelectRepo,
                                        onSelectCompat = onSelectCompat,
                                        onSelectSort = onSelectSort,
                                        onToggleFavoritesOnly = onToggleFavoritesOnly,
                                        onClearFilters = onClearFilters,
                                        onModuleClick = { selectedModuleKey = it.compositeKey },
                                        onToggleFavorite = onToggleFavorite,
                                        onAddRepository = onOpenAddRepo,
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = screenBottomPad
                                        )
                                    )

                                    MainDestination.CATEGORIES -> CategoriesScreen(
                                        state = state,
                                        onSelectCategory = { cat ->
                                            onSelectCategory(cat)
                                            currentDestination = MainDestination.EXPLORE
                                        },
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = screenBottomPad
                                        )
                                    )

                                    MainDestination.INSTALLED -> InstalledScreen(
                                        state = state,
                                        onAddManual = onAddManualTracked,
                                        onUpdateNotes = onUpdateTrackedNotes,
                                        onRemove = onUntrackModule,
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = screenBottomPad
                                        )
                                    )

                                    MainDestination.DOWNLOADS -> DownloadsScreen(
                                        state = state,
                                        onCancel = onCancelDownload,
                                        onRetry = onRetryDownload,
                                        onDelete = onDeleteDownload,
                                        onShare = onShareDownload,
                                        onOpenWithPackage = onOpenDownloadWithPackage,
                                        onClearHistory = onClearHistory,
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = screenBottomPad
                                        )
                                    )

                                    MainDestination.SETTINGS -> SettingsScreen(
                                        state = state,
                                        onThemeModeChange = onThemeModeChange,
                                        onUiThemeStyleChange = onUiThemeStyleChange,
                                        onDynamicColorsChange = onDynamicColorsChange,
                                        onAutoRefreshChange = onAutoRefreshChange,
                                        onNotificationsChange = onNotificationsChange,
                                        onDownloadLocationSelected = onDownloadLocationSelected,
                                        onAddRepository = onOpenAddRepo,
                                        onRestoreDefaults = onRestoreDefaults,
                                        onRefreshRepository = onRefreshRepository,
                                        onRefreshAll = onRefreshAll,
                                        onToggleRepoEnabled = onToggleRepoEnabled,
                                        onRemoveRepository = onRemoveRepository,
                                        onClearDownloadedFiles = onClearFilesOnly,
                                        onShowMessage = onShowMessage,
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 8.dp,
                                            bottom = screenBottomPad
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassHeaderBar(
    title: String,
    subtitle: String?,
    showRefresh: Boolean,
    isRefreshing: Boolean,
    showSettings: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showRefresh) {
                GlassIconCircleButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh repositories",
                    modifier = Modifier.testTag("topbar_refresh_button")
                )
            }
            if (showSettings) {
                GlassIconCircleButton(
                    onClick = onOpenSettings,
                    icon = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        }
    }
}

@Composable
private fun GlassIconCircleButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val style = com.example.ui.theme.LocalUiThemeStyle.current
    val borderBrush = glassPillBorder()
    val bgColor = if (style == com.example.data.model.UiThemeStyle.LIQUID_GLASS) {
        if (isDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderBrush, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun LiquidGlassBottomPill(
    currentDestination: MainDestination,
    activeDownloadsCount: Int,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val pillShape = RoundedCornerShape(34.dp)

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .height(66.dp)
            .shadow(
                elevation = if (isDark) 18.dp else 10.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
            )
            .testTag("bottom_nav_pill"),
        shape = pillShape,
        cornerRadius = 34.dp,
        heavyFrost = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PHONE_BOTTOM_DESTINATIONS.forEach { dest ->
                val selected = currentDestination == dest
                val tabWeight by animateFloatAsState(
                    targetValue = if (selected) 1.75f else 1f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                    label = "pill_weight"
                )
                val bubbleBg by animateColorAsState(
                    targetValue = when {
                        selected && isDark -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else -> Color.Transparent
                    },
                    animationSpec = spring(),
                    label = "pill_bg"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(),
                    label = "pill_tint"
                )

                Box(
                    modifier = Modifier
                        .weight(tabWeight)
                        .height(54.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(bubbleBg)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    width = 1.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(28.dp)
                                )
                            } else Modifier
                        )
                        .clickable { onSelect(dest) }
                        .testTag("nav_${dest.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (selected) 10.dp else 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (dest == MainDestination.DOWNLOADS && activeDownloadsCount > 0) {
                            BadgedBox(badge = { Badge { Text("$activeDownloadsCount") } }) {
                                Icon(
                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = contentTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Icon(
                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = contentTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (selected) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = dest.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = contentTint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassRail(
    currentDestination: MainDestination,
    activeDownloadsCount: Int,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    GlassSurface(
        modifier = modifier
            .widthIn(min = 84.dp)
            .testTag("tablet_nav_rail"),
        shape = RoundedCornerShape(30.dp),
        cornerRadius = 30.dp,
        heavyFrost = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MainDestination.entries.forEach { dest ->
                val selected = currentDestination == dest
                val bg = when {
                    selected && isDark -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                    selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else -> Color.Transparent
                }
                val tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 56.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(bg)
                        .then(
                            if (selected) Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                RoundedCornerShape(20.dp)
                            ) else Modifier
                        )
                        .clickable { onSelect(dest) }
                        .testTag("rail_${dest.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (dest == MainDestination.DOWNLOADS && activeDownloadsCount > 0) {
                            BadgedBox(badge = { Badge { Text("$activeDownloadsCount") } }) {
                                Icon(
                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = tint,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        } else {
                            Icon(
                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = dest.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = tint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
