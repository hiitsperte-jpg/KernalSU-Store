package com.example.data.download

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadRecord
import com.example.data.model.DownloadStatus
import com.example.data.model.ModuleItem
import com.example.data.model.VerificationStatus
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Handles real streaming ZIP module downloads, progress tracking, cancellation,
 * SHA-256 verification, ZIP structural checks, optional SAF copy, and Android
 * FileProvider handoff to KernelSU / KernelSU Next managers or the Share Sheet.
 * Never extracts, executes, or silently flashes any downloaded file.
 */
class ModuleDownloadManager(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val downloadDao: DownloadDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeCalls = ConcurrentHashMap<Long, Call>()

    companion object {
        const val CHANNEL_ID = "ksu_store_downloads"
        private const val MAX_ZIP_DOWNLOAD_BYTES = 1024L * 1024L * 1024L // 1 GB safety limit
        private const val PROGRESS_EMIT_INTERVAL_MS = 180L
    }

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.download_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun getDownloadsDirectory(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "downloads")
        if (!base.exists()) {
            base.mkdirs()
        }
        return base
    }

    fun getDownloadsStorageBytes(): Long {
        val dir = getDownloadsDirectory()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearDownloadedFiles(): Int {
        val dir = getDownloadsDirectory()
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) deleted++
        }
        return deleted
    }

    fun enqueueDownload(
        module: ModuleItem,
        requireHttps: Boolean,
        notificationsEnabled: Boolean,
        safTreeUri: String?
    ) {
        scope.launch {
            val safeFileName = SecurityUtils.sanitizeFileName(module.id, module.version)
            val entityId = downloadDao.insert(
                DownloadEntity(
                    compositeModuleKey = module.compositeKey,
                    moduleId = module.id,
                    moduleName = module.name,
                    moduleVersion = module.version,
                    repoName = module.repoName,
                    repoUrl = module.repoUrl,
                    downloadUrl = module.downloadUrl,
                    fileName = safeFileName,
                    fileSizeBytes = module.sizeBytes ?: -1L,
                    bytesDownloaded = 0L,
                    expectedSha256 = SecurityUtils.normalizeSha256(module.sha256),
                    verificationStatus = VerificationStatus.PENDING.name,
                    status = DownloadStatus.QUEUED.name
                )
            )
            executeDownload(
                downloadId = entityId,
                url = module.downloadUrl,
                fileName = safeFileName,
                moduleName = module.name,
                expectedSha256 = SecurityUtils.normalizeSha256(module.sha256),
                requireHttps = requireHttps,
                notificationsEnabled = notificationsEnabled,
                safTreeUri = safTreeUri
            )
        }
    }

    fun retryDownload(
        record: DownloadRecord,
        requireHttps: Boolean,
        notificationsEnabled: Boolean,
        safTreeUri: String?
    ) {
        scope.launch {
            downloadDao.updateFinalState(
                id = record.id,
                status = DownloadStatus.QUEUED.name,
                verificationStatus = VerificationStatus.PENDING.name,
                actualSha256 = null,
                zipValid = null,
                zipMessage = null,
                localPath = null,
                totalBytes = record.fileSizeBytes,
                bytesDownloaded = 0L,
                errorMessage = null,
                completedAt = null
            )
            executeDownload(
                downloadId = record.id,
                url = record.downloadUrl,
                fileName = record.fileName,
                moduleName = record.moduleName,
                expectedSha256 = SecurityUtils.normalizeSha256(record.expectedSha256),
                requireHttps = requireHttps,
                notificationsEnabled = notificationsEnabled,
                safTreeUri = safTreeUri
            )
        }
    }

    fun cancelDownload(downloadId: Long) {
        activeCalls.remove(downloadId)?.cancel()
        scope.launch {
            val current = downloadDao.getById(downloadId) ?: return@launch
            downloadDao.updateFinalState(
                id = downloadId,
                status = DownloadStatus.CANCELLED.name,
                verificationStatus = VerificationStatus.PENDING.name,
                actualSha256 = null,
                zipValid = null,
                zipMessage = "Download cancelled by user.",
                localPath = null,
                totalBytes = current.fileSizeBytes,
                bytesDownloaded = current.bytesDownloaded,
                errorMessage = "Cancelled",
                completedAt = System.currentTimeMillis()
            )
        }
    }

    fun deleteDownloadRecord(record: DownloadRecord) {
        activeCalls.remove(record.id)?.cancel()
        scope.launch {
            record.localPath?.let { path ->
                val f = File(path)
                if (f.exists() && isInsideDownloadsDir(f)) {
                    f.delete()
                }
            }
            downloadDao.deleteById(record.id)
        }
    }

    fun clearHistoryKeepFiles(deleteFiles: Boolean) {
        scope.launch {
            if (deleteFiles) {
                clearDownloadedFiles()
            }
            downloadDao.clearHistory()
        }
    }

    private suspend fun executeDownload(
        downloadId: Long,
        url: String,
        fileName: String,
        moduleName: String,
        expectedSha256: String?,
        requireHttps: Boolean,
        notificationsEnabled: Boolean,
        safTreeUri: String?
    ) {
        val validation = SecurityUtils.validateAndNormalizeUrl(url, requireHttps = requireHttps)
        if (!validation.isValid || validation.normalizedUrl == null) {
            markFailed(downloadId, moduleName, validation.error ?: "Invalid download URL.", notificationsEnabled)
            return
        }

        val dir = getDownloadsDirectory()
        val uniqueName = resolveUniqueFileName(dir, fileName)
        val partFile = File(dir, "$uniqueName.part")
        val finalFile = File(dir, uniqueName)

        // Ensure canonical containment inside downloads directory
        if (!isInsideDownloadsDir(partFile) || !isInsideDownloadsDir(finalFile)) {
            markFailed(downloadId, moduleName, "Unsafe output file path.", notificationsEnabled)
            return
        }

        val request = Request.Builder()
            .url(validation.normalizedUrl)
            .header("User-Agent", "KSU-Store-Android/1.0")
            .build()

        val call = httpClient.newCall(request)
        activeCalls[downloadId] = call

        try {
            downloadDao.updateProgress(downloadId, DownloadStatus.DOWNLOADING.name, 0L, -1L)

            call.execute().use { response ->
                val finalUrl = response.request.url.toString()
                val redirectValidation = SecurityUtils.validateAndNormalizeUrl(finalUrl, requireHttps)
                if (!redirectValidation.isValid) {
                    markFailed(
                        downloadId,
                        moduleName,
                        "Download redirect blocked: ${redirectValidation.error}",
                        notificationsEnabled
                    )
                    return
                }

                if (!response.isSuccessful) {
                    markFailed(
                        downloadId,
                        moduleName,
                        "Download failed (HTTP ${response.code}: ${response.message}).",
                        notificationsEnabled
                    )
                    return
                }

                val body = response.body ?: run {
                    markFailed(downloadId, moduleName, "Download response was empty.", notificationsEnabled)
                    return
                }

                val totalBytes = body.contentLength()
                if (totalBytes > MAX_ZIP_DOWNLOAD_BYTES) {
                    markFailed(downloadId, moduleName, "Module file exceeds 1 GB safety limit.", notificationsEnabled)
                    return
                }

                var downloaded = 0L
                var lastEmit = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        var read = input.read(buffer)
                        while (read != -1) {
                            if (call.isCanceled()) {
                                throw IOException("Download cancelled")
                            }
                            downloaded += read
                            if (downloaded > MAX_ZIP_DOWNLOAD_BYTES) {
                                throw IOException("File exceeded 1 GB safety limit")
                            }
                            output.write(buffer, 0, read)
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= PROGRESS_EMIT_INTERVAL_MS) {
                                downloadDao.updateProgress(downloadId, DownloadStatus.DOWNLOADING.name, downloaded, totalBytes)
                                lastEmit = now
                            }
                            read = input.read(buffer)
                        }
                        output.flush()
                    }
                }

                downloadDao.updateProgress(downloadId, DownloadStatus.VERIFYING.name, downloaded, totalBytes.takeIf { it > 0 } ?: downloaded)

                // Compute SHA-256 and validate ZIP integrity without executing any content
                val actualSha = SecurityUtils.computeSha256(partFile)
                val verification = when {
                    expectedSha256 == null -> VerificationStatus.UNVERIFIED_NO_HASH
                    actualSha.equals(expectedSha256, ignoreCase = true) -> VerificationStatus.VERIFIED
                    else -> VerificationStatus.MISMATCH
                }

                val zipResult = SecurityUtils.validateZipFile(partFile)

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                // Optionally copy verified ZIP to user-selected SAF directory
                val safNote = if (!safTreeUri.isNullOrBlank() && verification != VerificationStatus.MISMATCH && zipResult.isValid) {
                    val copied = copyToSafTree(finalFile, uniqueName, safTreeUri)
                    if (copied) " · Saved copy to custom folder" else " · Custom folder copy skipped"
                } else {
                    ""
                }

                downloadDao.updateFinalState(
                    id = downloadId,
                    status = DownloadStatus.COMPLETED.name,
                    verificationStatus = verification.name,
                    actualSha256 = actualSha,
                    zipValid = zipResult.isValid,
                    zipMessage = zipResult.message + safNote,
                    localPath = finalFile.absolutePath,
                    totalBytes = finalFile.length(),
                    bytesDownloaded = finalFile.length(),
                    errorMessage = if (verification == VerificationStatus.MISMATCH) {
                        "SHA-256 mismatch! Do not flash this file."
                    } else if (!zipResult.isValid) {
                        zipResult.message
                    } else {
                        null
                    },
                    completedAt = System.currentTimeMillis()
                )

                if (notificationsEnabled) {
                    val note = when {
                        verification == VerificationStatus.MISMATCH -> "WARNING: SHA-256 mismatch!"
                        !zipResult.isValid -> "WARNING: Invalid ZIP archive"
                        verification == VerificationStatus.VERIFIED -> "Verified & ready (${SecurityUtils.formatBytes(finalFile.length())})"
                        else -> "Downloaded (no checksum supplied)"
                    }
                    postNotification(downloadId.toInt(), "$moduleName downloaded", note)
                }
            }
        } catch (e: IOException) {
            if (partFile.exists()) partFile.delete()
            if (call.isCanceled()) {
                // Already updated by cancelDownload()
                return
            }
            markFailed(downloadId, moduleName, e.message ?: "Network error during download.", notificationsEnabled)
        } catch (e: Exception) {
            if (partFile.exists()) partFile.delete()
            markFailed(downloadId, moduleName, e.message ?: "Unexpected download error.", notificationsEnabled)
        } finally {
            activeCalls.remove(downloadId)
        }
    }

    private suspend fun markFailed(
        downloadId: Long,
        moduleName: String,
        reason: String,
        notificationsEnabled: Boolean
    ) {
        downloadDao.updateFinalState(
            id = downloadId,
            status = DownloadStatus.FAILED.name,
            verificationStatus = VerificationStatus.ERROR.name,
            actualSha256 = null,
            zipValid = null,
            zipMessage = null,
            localPath = null,
            totalBytes = -1L,
            bytesDownloaded = 0L,
            errorMessage = reason,
            completedAt = System.currentTimeMillis()
        )
        if (notificationsEnabled) {
            postNotification(downloadId.toInt(), "$moduleName failed", reason)
        }
    }

    private fun copyToSafTree(sourceFile: File, displayName: String, treeUriString: String): Boolean {
        return try {
            val treeUri = Uri.parse(treeUriString)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri)
            )
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/zip",
                displayName
            ) ?: return false

            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            } ?: return false
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveUniqueFileName(dir: File, requested: String): String {
        val candidate = File(dir, requested)
        if (!candidate.exists()) return requested
        val base = requested.removeSuffix(".zip")
        var idx = 1
        while (idx < 100) {
            val next = "${base}_($idx).zip"
            if (!File(dir, next).exists()) return next
            idx++
        }
        return "${base}_${System.currentTimeMillis()}.zip"
    }

    private fun isInsideDownloadsDir(file: File): Boolean {
        return try {
            val baseCanonical = getDownloadsDirectory().canonicalPath + File.separator
            file.canonicalPath.startsWith(baseCanonical)
        } catch (_: Exception) {
            false
        }
    }

    fun getFileContentUri(record: DownloadRecord): Uri? {
        val path = record.localPath ?: return null
        val file = File(path)
        if (!file.exists() || !isInsideDownloadsDir(file)) return null
        return try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    fun buildShareIntent(record: DownloadRecord): Intent? {
        val uri = getFileContentUri(record) ?: return null
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${record.moduleName} ${record.moduleVersion.orEmpty()}".trim())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildOpenWithManagerIntent(record: DownloadRecord, targetPackage: String? = null): Intent? {
        val uri = getFileContentUri(record) ?: return null
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/zip")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
    }

    private fun postNotification(id: Int, title: String, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Ignored gracefully when notifications are denied
        }
    }
}
