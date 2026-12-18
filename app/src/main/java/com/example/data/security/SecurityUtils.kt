package com.example.data.security

import com.example.data.model.RepoTrustLevel
import java.io.File
import java.io.FileInputStream
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

data class UrlValidationResult(
    val isValid: Boolean,
    val normalizedUrl: String? = null,
    val error: String? = null,
    val warning: String? = null,
    val trustLevel: RepoTrustLevel = RepoTrustLevel.INVALID_URL
)

data class ZipValidationResult(
    val isValid: Boolean,
    val message: String,
    val entryCount: Int = 0,
    val hasModuleProp: Boolean = false
)

object SecurityUtils {
    private const val MAX_ZIP_ENTRIES = 10_000
    private const val MAX_UNCOMPRESSED_BYTES = 2L * 1024L * 1024L * 1024L // 2 GB zip-bomb safety ceiling
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")
    private val SAFE_FILENAME_REGEX = Regex("[^a-zA-Z0-9._-]")

    /**
     * Converts standard GitHub blob links to raw.githubusercontent.com HTTPS links
     * and validates schemes, hosts, and private/metadata IP restrictions.
     */
    fun validateAndNormalizeUrl(rawInput: String, requireHttps: Boolean = true): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult(isValid = false, error = "URL cannot be empty.")
        }

        val candidate = convertGitHubBlobToRaw(trimmed)
        val uri = try {
            URI(candidate)
        } catch (e: Exception) {
            return UrlValidationResult(isValid = false, error = "Malformed URL syntax.")
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme == null || (scheme != "https" && scheme != "http")) {
            return UrlValidationResult(
                isValid = false,
                error = "Only HTTPS (or explicitly allowed HTTP) URLs are supported."
            )
        }

        val host = uri.host?.lowercase(Locale.ROOT)
        if (host.isNullOrBlank()) {
            return UrlValidationResult(isValid = false, error = "URL is missing a valid host name.")
        }

        if (isBlockedLocalOrMetadataHost(host)) {
            return UrlValidationResult(
                isValid = false,
                error = "Local, loopback, and cloud metadata addresses are blocked for security."
            )
        }

        if (scheme == "http" && requireHttps) {
            return UrlValidationResult(
                isValid = false,
                error = "HTTPS is required by default. Use an https:// repository URL.",
                trustLevel = RepoTrustLevel.INSECURE_HTTP
            )
        }

        val trustLevel = when {
            scheme == "http" -> RepoTrustLevel.INSECURE_HTTP
            host == "raw.githubusercontent.com" || host == "gist.githubusercontent.com" -> RepoTrustLevel.GITHUB_RAW_HTTPS
            else -> RepoTrustLevel.CUSTOM_HTTPS
        }

        val warning = when {
            scheme == "http" -> "Unencrypted HTTP source. Manifest and downloads could be tampered with."
            candidate != trimmed -> "Converted GitHub link to raw content URL automatically."
            else -> null
        }

        return UrlValidationResult(
            isValid = true,
            normalizedUrl = uri.toASCIIString(),
            warning = warning,
            trustLevel = trustLevel
        )
    }

    /**
     * Validates an optional external link (e.g., GitHub repo, icon, screenshot).
     * Rejects non-HTTP(S) schemes like javascript:, file:, content:, data:.
     */
    fun sanitizeExternalUrl(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host?.lowercase(Locale.ROOT)
            if ((scheme == "https" || scheme == "http") && !host.isNullOrBlank() && !isBlockedLocalOrMetadataHost(host)) {
                uri.toASCIIString()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun convertGitHubBlobToRaw(url: String): String {
        val githubBlob = Regex("^https://github\\.com/([^/]+)/([^/]+)/blob/(.+)$")
        val match = githubBlob.find(url) ?: return url
        val (owner, repo, path) = match.destructured
        return "https://raw.githubusercontent.com/$owner/$repo/$path"
    }

    fun classifyTrust(url: String): RepoTrustLevel {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
            when {
                scheme == "http" -> RepoTrustLevel.INSECURE_HTTP
                scheme == "https" && (host == "raw.githubusercontent.com" || host == "gist.githubusercontent.com") ->
                    RepoTrustLevel.GITHUB_RAW_HTTPS
                scheme == "https" -> RepoTrustLevel.CUSTOM_HTTPS
                else -> RepoTrustLevel.INVALID_URL
            }
        } catch (_: Exception) {
            RepoTrustLevel.INVALID_URL
        }
    }

    private fun isBlockedLocalOrMetadataHost(host: String): Boolean {
        if (host == "localhost" || host == "0.0.0.0" || host == "::1" || host.endsWith(".local")) {
            return true
        }
        if (host == "169.254.169.254" || host == "metadata.google.internal") {
            return true
        }
        // Only check numeric IP literals directly to avoid blocking DNS lookups on the main thread
        val ipv4Match = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").matchEntire(host)
        if (ipv4Match != null) {
            val octets = ipv4Match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
            if (octets.size == 4 && octets.all { it in 0..255 }) {
                val (a, b) = octets[0] to octets[1]
                if (a == 127 || a == 0) return true
                if (a == 10) return true
                if (a == 172 && b in 16..31) return true
                if (a == 192 && b == 168) return true
                if (a == 169 && b == 254) return true
            }
        }
        return false
    }

    /**
     * Checks resolved IP address before executing HTTP connection to mitigate DNS rebinding.
     */
    fun isSafeResolvedAddress(address: InetAddress): Boolean {
        return !(address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress)
    }

    fun normalizeSha256(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().removePrefix("sha256:").removePrefix("SHA256:").trim()
        return if (SHA256_REGEX.matches(cleaned)) cleaned.lowercase(Locale.ROOT) else null
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            var read = input.read(buffer)
            while (read != -1) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Validates that a downloaded file is a well-formed ZIP archive without path traversal
     * or zip-bomb characteristics. Never extracts or executes any entry!
     */
    fun validateZipFile(file: File): ZipValidationResult {
        if (!file.exists() || file.length() < 22L) {
            return ZipValidationResult(false, "File is missing or too small to be a valid ZIP archive.")
        }

        // Verify ZIP local file header magic bytes (PK\x03\x04) or empty archive (PK\x05\x06)
        val header = ByteArray(4)
        val bytesRead = FileInputStream(file).use { it.read(header) }
        val isZipMagic = bytesRead == 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            (header[2] == 0x03.toByte() || header[2] == 0x05.toByte()) &&
            (header[3] == 0x04.toByte() || header[3] == 0x06.toByte())

        if (!isZipMagic) {
            return ZipValidationResult(false, "File header does not match a valid ZIP archive.")
        }

        return try {
            var count = 0
            var totalRead = 0L
            var hasModuleProp = false
            val buffer = ByteArray(8 * 1024)

            ZipInputStream(FileInputStream(file)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    count++
                    if (count > MAX_ZIP_ENTRIES) {
                        return ZipValidationResult(false, "Archive exceeds safe entry limit ($MAX_ZIP_ENTRIES).")
                    }
                    val name = entry.name
                    if (name.startsWith("/") || name.startsWith("\\") || name.contains("../") || name.contains("..\\") || name == "..") {
                        return ZipValidationResult(false, "Unsafe archive path detected: $name")
                    }
                    val normalizedName = name.removePrefix("./")
                    if (normalizedName.equals("module.prop", ignoreCase = true)) {
                        hasModuleProp = true
                    }
                    if (!entry.isDirectory) {
                        var read = zis.read(buffer)
                        while (read != -1) {
                            totalRead += read
                            if (totalRead > MAX_UNCOMPRESSED_BYTES) {
                                return ZipValidationResult(false, "Archive exceeds safe uncompressed size limit.")
                            }
                            read = zis.read(buffer)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (count == 0) {
                ZipValidationResult(false, "ZIP archive is empty.")
            } else {
                val note = if (hasModuleProp) {
                    "Valid ZIP ($count entries, module.prop present)"
                } else {
                    "Valid ZIP ($count entries, no root-level module.prop detected)"
                }
                ZipValidationResult(
                    isValid = true,
                    message = note,
                    entryCount = count,
                    hasModuleProp = hasModuleProp
                )
            }
        } catch (e: Exception) {
            ZipValidationResult(false, "Corrupted or unreadable ZIP archive: ${e.message ?: "unknown error"}")
        }
    }

    fun sanitizeFileName(moduleId: String, version: String?): String {
        val base = moduleId.replace(SAFE_FILENAME_REGEX, "_").take(64).ifBlank { "ksu_module" }
        val ver = version?.replace(SAFE_FILENAME_REGEX, "_")?.take(24)?.takeIf { it.isNotBlank() }
        return if (ver != null) "${base}-${ver}.zip" else "${base}.zip"
    }

    fun sanitizeText(raw: String?, maxLength: Int = 4000): String? {
        if (raw.isNullOrBlank()) return null
        // Strip ASCII control characters except newline/tab to safely render untrusted repo text
        val cleaned = buildString(raw.length.coerceAtMost(maxLength)) {
            for (ch in raw) {
                if (length >= maxLength) break
                if (ch == '\n' || ch == '\t' || ch.code >= 0x20) {
                    append(ch)
                }
            }
        }.trim()
        return cleaned.ifEmpty { null }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "Unknown"
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "%.1f KB".format(Locale.US, kb)
        val mb = kb / 1024.0
        if (mb < 1024) return "%.2f MB".format(Locale.US, mb)
        val gb = mb / 1024.0
        return "%.2f GB".format(Locale.US, gb)
    }

    fun isSameHost(urlA: String, urlB: String): Boolean {
        return try {
            val hostA = URI(urlA).host?.lowercase(Locale.ROOT)
            val hostB = URI(urlB).host?.lowercase(Locale.ROOT)
            !hostA.isNullOrBlank() && hostA == hostB
        } catch (_: Exception) {
            false
        }
    }
}
