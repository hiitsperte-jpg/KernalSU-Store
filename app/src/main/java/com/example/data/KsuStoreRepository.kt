package com.example.data

import com.example.data.download.ModuleDownloadManager
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.FavoriteDao
import com.example.data.local.FavoriteEntity
import com.example.data.local.ModuleDao
import com.example.data.local.ModuleEntity
import com.example.data.local.RecentlyViewedDao
import com.example.data.local.RecentlyViewedEntity
import com.example.data.local.RepositoryDao
import com.example.data.local.RepositoryEntity
import com.example.data.local.TrackedInstalledDao
import com.example.data.local.TrackedInstalledEntity
import com.example.data.model.DownloadRecord
import com.example.data.model.DownloadStatus
import com.example.data.model.ModuleItem
import com.example.data.model.ParsedModuleEntry
import com.example.data.model.RepoRefreshResult
import com.example.data.model.RepoTrustLevel
import com.example.data.model.RepositoryInfo
import com.example.data.model.TrackedModule
import com.example.data.model.VerificationStatus
import com.example.data.remote.FetchManifestResult
import com.example.data.remote.RepositoryFetcher
import com.example.data.remote.RepositoryParser
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class KsuStoreRepository(
    private val repositoryDao: RepositoryDao,
    private val moduleDao: ModuleDao,
    private val downloadDao: DownloadDao,
    private val favoriteDao: FavoriteDao,
    private val recentlyViewedDao: RecentlyViewedDao,
    private val trackedInstalledDao: TrackedInstalledDao,
    private val fetcher: RepositoryFetcher,
    val downloadManager: ModuleDownloadManager
) {
    private val _refreshingRepoIds = MutableStateFlow<Set<Long>>(emptySet())
    val refreshingRepoIds: StateFlow<Set<Long>> = _refreshingRepoIds.asStateFlow()

    val repositories: Flow<List<RepositoryInfo>> = combine(
        repositoryDao.observeAll(),
        _refreshingRepoIds
    ) { entities, refreshing ->
        entities.map { entity ->
            RepositoryInfo(
                id = entity.id,
                url = entity.url,
                name = entity.name,
                owner = entity.owner,
                description = entity.description,
                trustLevel = enumOrDefault(entity.trustLevel, RepoTrustLevel.CUSTOM_HTTPS),
                lastRefreshedAt = entity.lastRefreshedAt,
                lastError = entity.lastError,
                lastHttpStatus = entity.lastHttpStatus,
                moduleCount = entity.moduleCount,
                addedAt = entity.addedAt,
                isEnabled = entity.isEnabled,
                isRefreshing = entity.id in refreshing
            )
        }
    }

    val modules: Flow<List<ModuleItem>> = combine(
        moduleDao.observeEnabledModules(),
        favoriteDao.observeKeys(),
        trackedInstalledDao.observeAll()
    ) { entities, favoriteKeys, trackedList ->
        val favSet = favoriteKeys.toSet()
        val trackedSet = trackedList.map { it.compositeModuleKey }.toSet()

        // Duplicate detection across distinct repositories sharing the same module ID
        val reposByModuleId = entities.groupBy { it.moduleId }
            .mapValues { (_, list) -> list.map { it.repoName }.distinct() }

        entities.map { entity ->
            ModuleItem(
                compositeKey = entity.compositeKey,
                repoId = entity.repoId,
                repoName = entity.repoName,
                repoUrl = entity.repoUrl,
                repoTrustLevel = enumOrDefault(entity.repoTrustLevel, RepoTrustLevel.CUSTOM_HTTPS),
                id = entity.moduleId,
                name = entity.name,
                developer = entity.developer,
                description = entity.description,
                version = entity.version,
                categoryRaw = entity.categoryRaw,
                downloadUrl = entity.downloadUrl,
                sha256 = entity.sha256,
                githubUrl = entity.githubUrl,
                iconUrl = entity.iconUrl,
                screenshots = RepositoryParser.decodeStringList(entity.screenshotsJson),
                androidCompat = entity.androidCompat,
                minSdk = entity.minSdk,
                architectures = RepositoryParser.decodeStringList(entity.architecturesJson),
                kernelSuCompat = entity.kernelSuCompat,
                kernelSuNextCompat = entity.kernelSuNextCompat,
                changelog = entity.changelog,
                dependencies = RepositoryParser.decodeStringList(entity.dependenciesJson),
                installInstructions = entity.installInstructions,
                removalInstructions = entity.removalInstructions,
                license = entity.license,
                sizeBytes = entity.sizeBytes,
                updatedAt = entity.updatedAt,
                updatedAtEpoch = entity.updatedAtEpoch,
                isFeatured = entity.isFeatured,
                isPopular = entity.isPopular,
                isRecommended = entity.isRecommended,
                duplicateRepoNames = reposByModuleId[entity.moduleId].orEmpty(),
                isFavorite = entity.compositeKey in favSet,
                isManuallyTracked = entity.compositeKey in trackedSet
            )
        }
    }

    val downloads: Flow<List<DownloadRecord>> = downloadDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val recentlyViewedKeys: Flow<List<String>> = recentlyViewedDao.observeKeys()

    val trackedModules: Flow<List<TrackedModule>> = trackedInstalledDao.observeAll().map { list ->
        list.map {
            TrackedModule(
                compositeModuleKey = it.compositeModuleKey,
                moduleId = it.moduleId,
                moduleName = it.moduleName,
                version = it.version,
                repoName = it.repoName,
                repoUrl = it.repoUrl,
                notes = it.notes,
                trackedAt = it.trackedAt
            )
        }
    }

    suspend fun addRepository(rawUrl: String, requireHttps: Boolean): RepoRefreshResult {
        val validation = SecurityUtils.validateAndNormalizeUrl(rawUrl, requireHttps = requireHttps)
        if (!validation.isValid || validation.normalizedUrl == null) {
            return RepoRefreshResult.Error(validation.error ?: "Invalid repository URL.")
        }

        val normalizedUrl = validation.normalizedUrl
        val existing = repositoryDao.getByUrl(normalizedUrl)
        if (existing != null) {
            return refreshRepository(existing.id, requireHttps)
        }

        // Fetch BEFORE adding so invalid manifests are rejected clearly with actionable errors
        val fetchResult = fetcher.fetch(normalizedUrl, requireHttps = requireHttps)
        return when (fetchResult) {
            is FetchManifestResult.Error -> {
                RepoRefreshResult.Error(fetchResult.message, fetchResult.httpStatus)
            }
            is FetchManifestResult.Success -> {
                val manifest = fetchResult.manifest
                val now = System.currentTimeMillis()
                val trust = SecurityUtils.classifyTrust(fetchResult.finalUrl)
                val repoId = repositoryDao.insert(
                    RepositoryEntity(
                        url = fetchResult.finalUrl,
                        name = manifest.name,
                        owner = manifest.owner,
                        description = manifest.description,
                        trustLevel = trust.name,
                        lastRefreshedAt = now,
                        lastError = null,
                        lastHttpStatus = fetchResult.httpStatus,
                        moduleCount = manifest.modules.size,
                        addedAt = now,
                        isEnabled = true
                    )
                )
                val entities = manifest.modules.map { it.toEntity(repoId, manifest.name, fetchResult.finalUrl, trust) }
                moduleDao.replaceRepoModules(repoId, entities)
                RepoRefreshResult.Success(manifest.name, manifest.modules.size, manifest.warnings)
            }
        }
    }

    suspend fun refreshRepository(repoId: Long, requireHttps: Boolean): RepoRefreshResult {
        val repo = repositoryDao.getById(repoId)
            ?: return RepoRefreshResult.Error("Repository not found.")

        _refreshingRepoIds.update { it + repoId }
        return try {
            when (val result = fetcher.fetch(repo.url, requireHttps = requireHttps)) {
                is FetchManifestResult.Error -> {
                    repositoryDao.markRefreshError(repoId, result.message, result.httpStatus)
                    RepoRefreshResult.Error(result.message, result.httpStatus)
                }
                is FetchManifestResult.Success -> {
                    val manifest = result.manifest
                    val trust = SecurityUtils.classifyTrust(result.finalUrl)
                    val now = System.currentTimeMillis()
                    repositoryDao.markRefreshSuccess(
                        id = repoId,
                        name = manifest.name,
                        owner = manifest.owner,
                        description = manifest.description,
                        trustLevel = trust.name,
                        refreshedAt = now,
                        httpStatus = result.httpStatus,
                        moduleCount = manifest.modules.size
                    )
                    val entities = manifest.modules.map { it.toEntity(repoId, manifest.name, result.finalUrl, trust) }
                    moduleDao.replaceRepoModules(repoId, entities)
                    RepoRefreshResult.Success(manifest.name, manifest.modules.size, manifest.warnings)
                }
            }
        } finally {
            _refreshingRepoIds.update { it - repoId }
        }
    }

    suspend fun refreshAllRepositories(requireHttps: Boolean): Map<String, RepoRefreshResult> {
        val repos = repositoryDao.getAllOnce().filter { it.isEnabled }
        val results = mutableMapOf<String, RepoRefreshResult>()
        for (repo in repos) {
            results[repo.name] = refreshRepository(repo.id, requireHttps)
        }
        return results
    }

    /**
     * Inserts the curated real community repositories with empty module caches so
     * they can be synced live via [refreshAllRepositories] without inventing modules.
     */
    suspend fun insertMissingDefaultRepositories(): Int {
        var added = 0
        val now = System.currentTimeMillis()
        for (seed in DefaultRepositories.entries) {
            if (repositoryDao.getByUrl(seed.url) == null) {
                val trust = SecurityUtils.classifyTrust(seed.url)
                repositoryDao.insert(
                    RepositoryEntity(
                        url = seed.url,
                        name = seed.name,
                        owner = seed.owner,
                        description = seed.description,
                        trustLevel = trust.name,
                        lastRefreshedAt = null,
                        lastError = null,
                        lastHttpStatus = null,
                        moduleCount = 0,
                        addedAt = now + added,
                        isEnabled = true
                    )
                )
                added++
            }
        }
        return added
    }

    suspend fun removeDeprecatedRepositories(): Int {
        var removed = 0
        for (url in DefaultRepositories.deprecatedUrls) {
            val existing = repositoryDao.getByUrl(url)
            if (existing != null) {
                repositoryDao.deleteById(existing.id)
                removed++
            }
        }
        return removed
    }

    suspend fun setRepositoryEnabled(repoId: Long, enabled: Boolean) {
        repositoryDao.setEnabled(repoId, enabled)
    }

    suspend fun removeRepository(repoId: Long) {
        repositoryDao.deleteById(repoId)
    }

    suspend fun toggleFavorite(module: ModuleItem) {
        if (module.isFavorite) {
            favoriteDao.delete(module.compositeKey)
        } else {
            favoriteDao.insert(FavoriteEntity(compositeModuleKey = module.compositeKey))
        }
    }

    suspend fun markViewed(compositeModuleKey: String) {
        recentlyViewedDao.upsert(RecentlyViewedEntity(compositeModuleKey = compositeModuleKey))
        recentlyViewedDao.trimToLimit()
    }

    suspend fun trackModuleInstalled(module: ModuleItem, notes: String = "") {
        trackedInstalledDao.upsert(
            TrackedInstalledEntity(
                compositeModuleKey = module.compositeKey,
                moduleId = module.id,
                moduleName = module.name,
                version = module.version,
                repoName = module.repoName,
                repoUrl = module.repoUrl,
                notes = notes.trim()
            )
        )
    }

    suspend fun addManualTrackedEntry(
        name: String,
        version: String?,
        repoSource: String,
        notes: String
    ) {
        val cleanId = name.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(64).ifBlank { "manual" }
        val key = "manual::${cleanId}_${System.currentTimeMillis()}"
        trackedInstalledDao.upsert(
            TrackedInstalledEntity(
                compositeModuleKey = key,
                moduleId = cleanId,
                moduleName = name.trim(),
                version = version?.trim()?.takeIf { it.isNotBlank() },
                repoName = repoSource.trim().ifBlank { "Manual Entry" },
                repoUrl = "",
                notes = notes.trim()
            )
        )
    }

    suspend fun updateTrackedNotes(compositeKey: String, notes: String, version: String?) {
        trackedInstalledDao.updateNotesAndVersion(
            key = compositeKey,
            notes = notes.trim(),
            version = version?.trim()?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun untrackModule(compositeKey: String) {
        trackedInstalledDao.deleteByKey(compositeKey)
    }

    private fun ParsedModuleEntry.toEntity(
        repoId: Long,
        repoName: String,
        repoUrl: String,
        trustLevel: RepoTrustLevel
    ): ModuleEntity {
        return ModuleEntity(
            compositeKey = "$repoId::$id",
            repoId = repoId,
            repoName = repoName,
            repoUrl = repoUrl,
            repoTrustLevel = trustLevel.name,
            moduleId = id,
            name = name,
            developer = developer,
            description = description,
            version = version,
            categoryRaw = categoryRaw,
            downloadUrl = downloadUrl,
            sha256 = sha256,
            githubUrl = githubUrl,
            iconUrl = iconUrl,
            screenshotsJson = RepositoryParser.encodeStringList(screenshots),
            androidCompat = androidCompat,
            minSdk = minSdk,
            architecturesJson = RepositoryParser.encodeStringList(architectures),
            kernelSuCompat = kernelSuCompat,
            kernelSuNextCompat = kernelSuNextCompat,
            changelog = changelog,
            dependenciesJson = RepositoryParser.encodeStringList(dependencies),
            installInstructions = installInstructions,
            removalInstructions = removalInstructions,
            license = license,
            sizeBytes = sizeBytes,
            updatedAt = updatedAt,
            updatedAtEpoch = updatedAtEpoch,
            isFeatured = isFeatured,
            isPopular = isPopular,
            isRecommended = isRecommended
        )
    }

    private fun DownloadEntity.toDomain(): DownloadRecord {
        return DownloadRecord(
            id = id,
            compositeModuleKey = compositeModuleKey,
            moduleId = moduleId,
            moduleName = moduleName,
            moduleVersion = moduleVersion,
            repoName = repoName,
            repoUrl = repoUrl,
            downloadUrl = downloadUrl,
            localPath = localPath,
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            bytesDownloaded = bytesDownloaded,
            expectedSha256 = expectedSha256,
            actualSha256 = actualSha256,
            verificationStatus = enumOrDefault(verificationStatus, VerificationStatus.PENDING),
            zipValid = zipValid,
            zipValidationMessage = zipValidationMessage,
            status = enumOrDefault(status, DownloadStatus.FAILED),
            errorMessage = errorMessage,
            createdAt = createdAt,
            completedAt = completedAt
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return enumValues<T>().firstOrNull { it.name == name } ?: default
    }
}
