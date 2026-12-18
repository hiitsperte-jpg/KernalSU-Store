package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RepositoryDao {
    @Query("SELECT * FROM repositories ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<RepositoryEntity>>

    @Query("SELECT * FROM repositories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RepositoryEntity?

    @Query("SELECT * FROM repositories WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): RepositoryEntity?

    @Query("SELECT * FROM repositories")
    suspend fun getAllOnce(): List<RepositoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(repo: RepositoryEntity): Long

    @Query("UPDATE repositories SET name = :name, owner = :owner, description = :description, trustLevel = :trustLevel, lastRefreshedAt = :refreshedAt, lastError = NULL, lastHttpStatus = :httpStatus, moduleCount = :moduleCount WHERE id = :id")
    suspend fun markRefreshSuccess(
        id: Long,
        name: String,
        owner: String?,
        description: String?,
        trustLevel: String,
        refreshedAt: Long,
        httpStatus: Int,
        moduleCount: Int
    )

    @Query("UPDATE repositories SET lastError = :error, lastHttpStatus = :httpStatus WHERE id = :id")
    suspend fun markRefreshError(id: Long, error: String, httpStatus: Int?)

    @Query("UPDATE repositories SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM repositories WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ModuleDao {
    @Query("SELECT m.* FROM modules m INNER JOIN repositories r ON m.repoId = r.id WHERE r.isEnabled = 1 ORDER BY m.name COLLATE NOCASE ASC")
    fun observeEnabledModules(): Flow<List<ModuleEntity>>

    @Query("SELECT * FROM modules WHERE compositeKey = :compositeKey LIMIT 1")
    suspend fun getByKey(compositeKey: String): ModuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(modules: List<ModuleEntity>)

    @Query("DELETE FROM modules WHERE repoId = :repoId")
    suspend fun deleteByRepoId(repoId: Long)

    @Transaction
    suspend fun replaceRepoModules(repoId: Long, modules: List<ModuleEntity>) {
        deleteByRepoId(repoId)
        if (modules.isNotEmpty()) {
            insertAll(modules)
        }
    }
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity): Long

    @Query("UPDATE downloads SET status = :status, bytesDownloaded = :bytesDownloaded, fileSizeBytes = :totalBytes WHERE id = :id")
    suspend fun updateProgress(id: Long, status: String, bytesDownloaded: Long, totalBytes: Long)

    @Query("UPDATE downloads SET status = :status, verificationStatus = :verificationStatus, actualSha256 = :actualSha256, zipValid = :zipValid, zipValidationMessage = :zipMessage, localPath = :localPath, fileSizeBytes = :totalBytes, bytesDownloaded = :bytesDownloaded, errorMessage = :errorMessage, completedAt = :completedAt WHERE id = :id")
    suspend fun updateFinalState(
        id: Long,
        status: String,
        verificationStatus: String,
        actualSha256: String?,
        zipValid: Boolean?,
        zipMessage: String?,
        localPath: String?,
        totalBytes: Long,
        bytesDownloaded: Long,
        errorMessage: String?,
        completedAt: Long?
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearHistory()
}

@Dao
interface FavoriteDao {
    @Query("SELECT compositeModuleKey FROM favorites ORDER BY addedAt DESC")
    fun observeKeys(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE compositeModuleKey = :key")
    suspend fun delete(key: String)
}

@Dao
interface RecentlyViewedDao {
    @Query("SELECT compositeModuleKey FROM recently_viewed ORDER BY viewedAt DESC LIMIT 20")
    fun observeKeys(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentlyViewedEntity)

    @Query("DELETE FROM recently_viewed WHERE compositeModuleKey NOT IN (SELECT compositeModuleKey FROM recently_viewed ORDER BY viewedAt DESC LIMIT 20)")
    suspend fun trimToLimit()
}

@Dao
interface TrackedInstalledDao {
    @Query("SELECT * FROM tracked_installed ORDER BY trackedAt DESC")
    fun observeAll(): Flow<List<TrackedInstalledEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TrackedInstalledEntity)

    @Query("UPDATE tracked_installed SET notes = :notes, version = :version WHERE compositeModuleKey = :key")
    suspend fun updateNotesAndVersion(key: String, notes: String, version: String?)

    @Query("DELETE FROM tracked_installed WHERE compositeModuleKey = :key")
    suspend fun deleteByKey(key: String)
}
