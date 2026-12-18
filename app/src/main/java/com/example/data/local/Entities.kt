package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "repositories",
    indices = [Index(value = ["url"], unique = true)]
)
data class RepositoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val name: String,
    val owner: String? = null,
    val description: String? = null,
    val trustLevel: String,
    val lastRefreshedAt: Long? = null,
    val lastError: String? = null,
    val lastHttpStatus: Int? = null,
    val moduleCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val isEnabled: Boolean = true
)

@Entity(
    tableName = "modules",
    foreignKeys = [
        ForeignKey(
            entity = RepositoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["repoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["repoId"]), Index(value = ["moduleId"])]
)
data class ModuleEntity(
    @PrimaryKey val compositeKey: String,
    val repoId: Long,
    val repoName: String,
    val repoUrl: String,
    val repoTrustLevel: String,
    val moduleId: String,
    val name: String,
    val developer: String? = null,
    val description: String? = null,
    val version: String? = null,
    val categoryRaw: String? = null,
    val downloadUrl: String,
    val sha256: String? = null,
    val githubUrl: String? = null,
    val iconUrl: String? = null,
    val screenshotsJson: String = "[]",
    val androidCompat: String? = null,
    val minSdk: Int? = null,
    val architecturesJson: String = "[]",
    val kernelSuCompat: Boolean? = null,
    val kernelSuNextCompat: Boolean? = null,
    val changelog: String? = null,
    val dependenciesJson: String = "[]",
    val installInstructions: String? = null,
    val removalInstructions: String? = null,
    val license: String? = null,
    val sizeBytes: Long? = null,
    val updatedAt: String? = null,
    val updatedAtEpoch: Long? = null,
    val isFeatured: Boolean = false,
    val isPopular: Boolean = false,
    val isRecommended: Boolean = false
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val compositeModuleKey: String,
    val moduleId: String,
    val moduleName: String,
    val moduleVersion: String? = null,
    val repoName: String,
    val repoUrl: String,
    val downloadUrl: String,
    val localPath: String? = null,
    val fileName: String,
    val fileSizeBytes: Long = -1L,
    val bytesDownloaded: Long = 0L,
    val expectedSha256: String? = null,
    val actualSha256: String? = null,
    val verificationStatus: String,
    val zipValid: Boolean? = null,
    val zipValidationMessage: String? = null,
    val status: String,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val compositeModuleKey: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recently_viewed")
data class RecentlyViewedEntity(
    @PrimaryKey val compositeModuleKey: String,
    val viewedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tracked_installed")
data class TrackedInstalledEntity(
    @PrimaryKey val compositeModuleKey: String,
    val moduleId: String,
    val moduleName: String,
    val version: String? = null,
    val repoName: String,
    val repoUrl: String,
    val notes: String = "",
    val trackedAt: Long = System.currentTimeMillis()
)
