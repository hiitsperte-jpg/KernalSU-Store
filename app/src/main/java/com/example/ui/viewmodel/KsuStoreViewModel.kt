package com.example.ui.viewmodel

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.KsuStoreRepository
import com.example.data.compat.DeviceCompatibilityEngine
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.CompatibilityReport
import com.example.data.model.CompatibilityStatus
import com.example.data.model.DeviceProfile
import com.example.data.model.DownloadRecord
import com.example.data.model.ExploreSort
import com.example.data.model.ModuleCategory
import com.example.data.model.ModuleItem
import com.example.data.model.RepoRefreshResult
import com.example.data.model.RepositoryInfo
import com.example.data.model.ThemeMode
import com.example.data.model.TrackedModule
import com.example.data.model.UiThemeStyle
import com.example.data.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StoreUiState(
    val repositories: List<RepositoryInfo> = emptyList(),
    val modules: List<ModuleItem> = emptyList(),
    val downloads: List<DownloadRecord> = emptyList(),
    val trackedModules: List<TrackedModule> = emptyList(),
    val recentlyViewedKeys: List<String> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val deviceProfile: DeviceProfile? = null,
    val isGlobalRefreshing: Boolean = false,
    val storageUsedBytes: Long = 0L,
    val searchQuery: String = "",
    val selectedCategory: ModuleCategory? = null,
    val selectedRepoId: Long? = null,
    val selectedCompatibilityFilter: CompatibilityStatus? = null,
    val exploreSort: ExploreSort = ExploreSort.NAME_ASC,
    val favoritesOnly: Boolean = false
)

class KsuStoreViewModel(
    private val storeRepository: KsuStoreRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val compatibilityEngine: DeviceCompatibilityEngine
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<ModuleCategory?>(null)
    private val _selectedRepoId = MutableStateFlow<Long?>(null)
    private val _selectedCompatibilityFilter = MutableStateFlow<CompatibilityStatus?>(null)
    private val _exploreSort = MutableStateFlow(ExploreSort.NAME_ASC)
    private val _favoritesOnly = MutableStateFlow(false)
    private val _isGlobalRefreshing = MutableStateFlow(false)
    private val _storageUsedBytes = MutableStateFlow(0L)
    private val _deviceProfile = MutableStateFlow<DeviceProfile?>(null)

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _addRepoInProgress = MutableStateFlow(false)
    val addRepoInProgress: StateFlow<Boolean> = _addRepoInProgress.asStateFlow()

    private val _addRepoError = MutableStateFlow<String?>(null)
    val addRepoError: StateFlow<String?> = _addRepoError.asStateFlow()

    private val _showAddRepoDialog = MutableStateFlow(false)
    val showAddRepoDialog: StateFlow<Boolean> = _showAddRepoDialog.asStateFlow()

    private val coreDataFlow = combine(
        storeRepository.repositories,
        storeRepository.modules,
        storeRepository.downloads,
        storeRepository.trackedModules,
        storeRepository.recentlyViewedKeys
    ) { repos, mods, dls, tracked, recent ->
        CoreDataBundle(repos, mods, dls, tracked, recent)
    }

    private val filterFlow = combine(
        _searchQuery,
        _selectedCategory,
        _selectedRepoId,
        _selectedCompatibilityFilter,
        _exploreSort,
    ) { q, cat, repoId, compat, sort ->
        FilterBundle(q, cat, repoId, compat, sort)
    }

    private val metaFlow = combine(
        preferencesRepository.preferencesFlow,
        _deviceProfile,
        _isGlobalRefreshing,
        _storageUsedBytes,
        _favoritesOnly
    ) { prefs, profile, refreshing, storage, favOnly ->
        MetaBundle(prefs, profile, refreshing, storage, favOnly)
    }

    val uiState: StateFlow<StoreUiState> = combine(
        coreDataFlow,
        filterFlow,
        metaFlow
    ) { core, filter, meta ->
        StoreUiState(
            repositories = core.repositories,
            modules = core.modules,
            downloads = core.downloads,
            trackedModules = core.trackedModules,
            recentlyViewedKeys = core.recentlyViewedKeys,
            preferences = meta.preferences,
            deviceProfile = meta.deviceProfile,
            isGlobalRefreshing = meta.isGlobalRefreshing,
            storageUsedBytes = meta.storageUsedBytes,
            searchQuery = filter.searchQuery,
            selectedCategory = filter.selectedCategory,
            selectedRepoId = filter.selectedRepoId,
            selectedCompatibilityFilter = filter.selectedCompatibilityFilter,
            exploreSort = filter.exploreSort,
            favoritesOnly = meta.favoritesOnly
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StoreUiState()
    )

    init {
        viewModelScope.launch {
            val profile = withContext(Dispatchers.IO) {
                compatibilityEngine.detectDeviceProfile()
            }
            _deviceProfile.value = profile
            refreshStorageUsage()

            // Always remove any previously seeded faulty/404 default repo URLs
            storeRepository.removeDeprecatedRepositories()

            val prefs = preferencesRepository.preferencesFlow.first()
            val alreadySeeded = preferencesRepository.areDefaultReposSeeded()
            var seededNow = false
            if (!alreadySeeded) {
                val added = storeRepository.insertMissingDefaultRepositories()
                preferencesRepository.markDefaultReposSeeded()
                seededNow = added > 0
            }

            if (seededNow || prefs.autoRefreshOnLaunch) {
                val repos = storeRepository.repositories.first()
                if (repos.any { it.isEnabled }) {
                    refreshAllRepositories(silentIfEmpty = true)
                }
            }
        }
    }

    fun evaluateCompatibility(module: ModuleItem): CompatibilityReport {
        val profile = uiState.value.deviceProfile ?: return CompatibilityReport(
            overall = CompatibilityStatus.UNKNOWN,
            checks = emptyList()
        )
        return compatibilityEngine.evaluate(module, profile)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: ModuleCategory?) {
        _selectedCategory.value = category
    }

    fun setSelectedRepoId(repoId: Long?) {
        _selectedRepoId.value = repoId
    }

    fun setCompatibilityFilter(status: CompatibilityStatus?) {
        _selectedCompatibilityFilter.value = status
    }

    fun setExploreSort(sort: ExploreSort) {
        _exploreSort.value = sort
    }

    fun setFavoritesOnly(only: Boolean) {
        _favoritesOnly.value = only
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _selectedRepoId.value = null
        _selectedCompatibilityFilter.value = null
        _favoritesOnly.value = false
    }

    fun openAddRepoDialog() {
        _addRepoError.value = null
        _showAddRepoDialog.value = true
    }

    fun dismissAddRepoDialog() {
        _showAddRepoDialog.value = false
        _addRepoError.value = null
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun addRepository(url: String) {
        viewModelScope.launch {
            _addRepoInProgress.value = true
            _addRepoError.value = null
            val requireHttps = uiState.value.preferences.requireHttps
            when (val result = storeRepository.addRepository(url, requireHttps = requireHttps)) {
                is RepoRefreshResult.Success -> {
                    _showAddRepoDialog.value = false
                    val warnSuffix = if (result.warnings.isNotEmpty()) {
                        " (${result.warnings.size} warning(s))"
                    } else ""
                    _snackbarMessage.value = "Added \"${result.repoName}\" · ${result.moduleCount} module(s)$warnSuffix"
                }
                is RepoRefreshResult.Error -> {
                    _addRepoError.value = result.message
                }
            }
            _addRepoInProgress.value = false
        }
    }

    fun refreshRepository(repoId: Long) {
        viewModelScope.launch {
            val requireHttps = uiState.value.preferences.requireHttps
            when (val result = storeRepository.refreshRepository(repoId, requireHttps = requireHttps)) {
                is RepoRefreshResult.Success -> {
                    val warnSuffix = if (result.warnings.isNotEmpty()) {
                        " · ${result.warnings.size} warning(s)"
                    } else ""
                    _snackbarMessage.value = "Refreshed \"${result.repoName}\" (${result.moduleCount} modules$warnSuffix)"
                }
                is RepoRefreshResult.Error -> {
                    _snackbarMessage.value = "Refresh failed: ${result.message}"
                }
            }
        }
    }

    fun refreshAllRepositories(silentIfEmpty: Boolean = false) {
        viewModelScope.launch {
            val repos = uiState.value.repositories
            if (repos.isEmpty()) {
                if (!silentIfEmpty) {
                    _snackbarMessage.value = "Add a repository first to refresh."
                }
                return@launch
            }
            _isGlobalRefreshing.value = true
            val requireHttps = uiState.value.preferences.requireHttps
            val results = storeRepository.refreshAllRepositories(requireHttps = requireHttps)
            _isGlobalRefreshing.value = false

            val failures = results.count { it.value is RepoRefreshResult.Error }
            val successes = results.count { it.value is RepoRefreshResult.Success }
            if (!silentIfEmpty || failures > 0) {
                _snackbarMessage.value = when {
                    failures == 0 && successes > 0 -> "Refreshed $successes repository(ies)."
                    successes == 0 && failures > 0 -> "Failed to refresh $failures repository(ies). Check connection."
                    else -> "Refreshed $successes, failed $failures."
                }
            }
        }
    }

    fun restoreDefaultRepositories() {
        viewModelScope.launch {
            val added = storeRepository.insertMissingDefaultRepositories()
            if (added > 0) {
                _snackbarMessage.value = "Added $added default repository(ies). Syncing…"
                refreshAllRepositories(silentIfEmpty = true)
            } else {
                _snackbarMessage.value = "All default repositories are already added."
            }
        }
    }

    fun setRepositoryEnabled(repoId: Long, enabled: Boolean) {
        viewModelScope.launch {
            storeRepository.setRepositoryEnabled(repoId, enabled)
        }
    }

    fun removeRepository(repo: RepositoryInfo) {
        viewModelScope.launch {
            storeRepository.removeRepository(repo.id)
            if (_selectedRepoId.value == repo.id) _selectedRepoId.value = null
            _snackbarMessage.value = "Removed \"${repo.name}\""
        }
    }

    fun toggleFavorite(module: ModuleItem) {
        viewModelScope.launch {
            storeRepository.toggleFavorite(module)
        }
    }

    fun markModuleViewed(compositeKey: String) {
        viewModelScope.launch {
            storeRepository.markViewed(compositeKey)
        }
    }

    fun trackModuleInstalled(module: ModuleItem, notes: String = "") {
        viewModelScope.launch {
            storeRepository.trackModuleInstalled(module, notes)
            _snackbarMessage.value = "Marked \"${module.name}\" as manually tracked."
        }
    }

    fun addManualTrackedEntry(name: String, version: String?, repoSource: String, notes: String) {
        viewModelScope.launch {
            storeRepository.addManualTrackedEntry(name, version, repoSource, notes)
            _snackbarMessage.value = "Added manual tracking entry."
        }
    }

    fun updateTrackedNotes(compositeKey: String, notes: String, version: String?) {
        viewModelScope.launch {
            storeRepository.updateTrackedNotes(compositeKey, notes, version)
            _snackbarMessage.value = "Updated tracking notes."
        }
    }

    fun untrackModule(compositeKey: String) {
        viewModelScope.launch {
            storeRepository.untrackModule(compositeKey)
            _snackbarMessage.value = "Removed from local tracking list."
        }
    }

    fun startDownload(module: ModuleItem) {
        val prefs = uiState.value.preferences
        storeRepository.downloadManager.enqueueDownload(
            module = module,
            requireHttps = prefs.requireHttps,
            notificationsEnabled = prefs.notificationsEnabled,
            safTreeUri = prefs.downloadTreeUri
        )
        _snackbarMessage.value = "Downloading ${module.name}…"
    }

    fun retryDownload(record: DownloadRecord) {
        val prefs = uiState.value.preferences
        storeRepository.downloadManager.retryDownload(
            record = record,
            requireHttps = prefs.requireHttps,
            notificationsEnabled = prefs.notificationsEnabled,
            safTreeUri = prefs.downloadTreeUri
        )
        _snackbarMessage.value = "Retrying ${record.moduleName}…"
    }

    fun cancelDownload(downloadId: Long) {
        storeRepository.downloadManager.cancelDownload(downloadId)
        _snackbarMessage.value = "Download cancelled."
    }

    fun deleteDownload(record: DownloadRecord) {
        storeRepository.downloadManager.deleteDownloadRecord(record)
        viewModelScope.launch {
            refreshStorageUsage()
        }
        _snackbarMessage.value = "Removed download entry."
    }

    fun clearDownloadHistory(deleteFiles: Boolean) {
        storeRepository.downloadManager.clearHistoryKeepFiles(deleteFiles)
        viewModelScope.launch {
            refreshStorageUsage()
        }
        _snackbarMessage.value = if (deleteFiles) {
            "Cleared download history and files."
        } else {
            "Cleared download history."
        }
    }

    fun clearAllDownloadedFilesOnly() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = storeRepository.downloadManager.clearDownloadedFiles()
            val bytes = storeRepository.downloadManager.getDownloadsStorageBytes()
            _storageUsedBytes.value = bytes
            _snackbarMessage.value = "Removed $count file(s) from KSU Store storage."
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageUsedBytes.value = storeRepository.downloadManager.getDownloadsStorageBytes()
        }
    }

    fun buildShareIntent(record: DownloadRecord): Intent? =
        storeRepository.downloadManager.buildShareIntent(record)

    fun buildOpenWithManagerIntent(record: DownloadRecord, targetPackage: String? = null): Intent? =
        storeRepository.downloadManager.buildOpenWithManagerIntent(record, targetPackage)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setUiThemeStyle(style: UiThemeStyle) {
        viewModelScope.launch { preferencesRepository.setUiThemeStyle(style) }
    }

    fun setDynamicColors(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColors(enabled) }
    }

    fun setAutoRefreshOnLaunch(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoRefreshOnLaunch(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationsEnabled(enabled) }
    }

    fun setRequireHttps(required: Boolean) {
        viewModelScope.launch { preferencesRepository.setRequireHttps(required) }
    }

    fun setDownloadLocation(treeUri: String?, label: String) {
        viewModelScope.launch {
            preferencesRepository.setDownloadLocation(treeUri, label)
            _snackbarMessage.value = "Download folder updated."
        }
    }

    private data class CoreDataBundle(
        val repositories: List<RepositoryInfo>,
        val modules: List<ModuleItem>,
        val downloads: List<DownloadRecord>,
        val trackedModules: List<TrackedModule>,
        val recentlyViewedKeys: List<String>
    )

    private data class FilterBundle(
        val searchQuery: String,
        val selectedCategory: ModuleCategory?,
        val selectedRepoId: Long?,
        val selectedCompatibilityFilter: CompatibilityStatus?,
        val exploreSort: ExploreSort
    )

    private data class MetaBundle(
        val preferences: UserPreferences,
        val deviceProfile: DeviceProfile?,
        val isGlobalRefreshing: Boolean,
        val storageUsedBytes: Long,
        val favoritesOnly: Boolean
    )

    class Factory(
        private val storeRepository: KsuStoreRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val compatibilityEngine: DeviceCompatibilityEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KsuStoreViewModel(
                storeRepository = storeRepository,
                preferencesRepository = preferencesRepository,
                compatibilityEngine = compatibilityEngine
            ) as T
        }
    }
}
