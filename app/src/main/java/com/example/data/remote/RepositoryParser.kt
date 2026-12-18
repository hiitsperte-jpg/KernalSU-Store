package com.example.data.remote

import com.example.data.model.ParsedModuleEntry
import com.example.data.model.ParsedRepositoryManifest
import com.example.data.security.SecurityUtils
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

sealed interface ParseResult {
    data class Success(val manifest: ParsedRepositoryManifest) : ParseResult
    data class Error(val message: String) : ParseResult
}

/**
 * Parses and strictly validates untrusted remote repository JSON manifests.
 * Supports:
 *  1. KSU Store native schema ({ name, owner?, description?, modules: [{ id, name, download, ... }] })
 *  2. MMRL / Magisk-Modules-Alt-Repo json-v2 / GMR schema
 *     ({ name, modules: [{ id, name, author, minApi, categories, versions: [{ zipUrl, version, changelog, timestamp }] }] })
 *  3. KernelSU-Next Modules Repo root JSON array schema
 *     ([{ name, description, author, repoUrl, license, bannerUrl }])
 */
object RepositoryParser {
    private const val MAX_MODULES_PER_REPO = 2_000
    private val DATE_FORMATS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd"
    )

    fun parse(
        jsonText: String,
        requireHttps: Boolean = true,
        sourceUrl: String? = null
    ): ParseResult {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) {
            return ParseResult.Error("Repository response is empty.")
        }

        // Format C: Root JSON array (e.g., KernelSU-Next-Modules-Repo modules.json)
        if (trimmed.startsWith("[")) {
            return parseRootArrayManifest(trimmed, requireHttps = requireHttps, sourceUrl = sourceUrl)
        }

        if (!trimmed.startsWith("{")) {
            return ParseResult.Error("Invalid JSON manifest: expected a JSON object or array.")
        }

        val root = try {
            JSONObject(trimmed)
        } catch (e: JSONException) {
            return ParseResult.Error("Invalid JSON syntax: ${e.message ?: "unable to parse"}")
        }

        val warnings = mutableListOf<String>()
        val repoName = SecurityUtils.sanitizeText(root.optNullableString("name"), maxLength = 120)
            ?: return ParseResult.Error("Manifest is missing required field: \"name\".")

        val owner = SecurityUtils.sanitizeText(
            root.optNullableString("owner") ?: inferOwnerFromUrl(root.optNullableString("website") ?: sourceUrl),
            maxLength = 120
        )
        val description = SecurityUtils.sanitizeText(root.optNullableString("description"), maxLength = 600)

        val modulesArray = root.optJSONArray("modules")
            ?: return ParseResult.Error("Manifest is missing required array field: \"modules\".")

        val count = modulesArray.length()
        if (count > MAX_MODULES_PER_REPO) {
            warnings.add("Repository contains $count modules; capped at $MAX_MODULES_PER_REPO for safety.")
        }

        val parsedModules = mutableListOf<ParsedModuleEntry>()
        val seenIdsInRepo = mutableSetOf<String>()
        val limit = count.coerceAtMost(MAX_MODULES_PER_REPO)

        for (i in 0 until limit) {
            val obj = modulesArray.optJSONObject(i)
            if (obj == null) {
                warnings.add("Skipped module entry #$i: expected JSON object.")
                continue
            }

            val parsed = parseModuleObject(obj, i, seenIdsInRepo, requireHttps, warnings)
            if (parsed != null) {
                parsedModules.add(parsed)
            }
        }

        return ParseResult.Success(
            ParsedRepositoryManifest(
                name = repoName,
                owner = owner,
                description = description,
                modules = parsedModules,
                warnings = warnings
            )
        )
    }

    private fun parseRootArrayManifest(
        trimmed: String,
        requireHttps: Boolean,
        sourceUrl: String?
    ): ParseResult {
        val array = try {
            JSONArray(trimmed)
        } catch (e: JSONException) {
            return ParseResult.Error("Invalid JSON array syntax: ${e.message ?: "unable to parse"}")
        }

        val warnings = mutableListOf<String>()
        val parsedModules = mutableListOf<ParsedModuleEntry>()
        val seenIds = mutableSetOf<String>()
        val limit = array.length().coerceAtMost(MAX_MODULES_PER_REPO)

        for (i in 0 until limit) {
            val obj = array.optJSONObject(i) ?: continue
            val name = SecurityUtils.sanitizeText(obj.optNullableString("name"), 140) ?: continue
            val repoUrl = SecurityUtils.sanitizeExternalUrl(
                obj.optNullableString("repoUrl") ?: obj.optNullableString("github") ?: obj.optNullableString("source")
            )
            val directDownload = SecurityUtils.sanitizeExternalUrl(
                obj.optNullableString("download") ?: obj.optNullableString("zipUrl")
            )
            val targetUrl = directDownload ?: repoUrl ?: continue

            val validation = SecurityUtils.validateAndNormalizeUrl(targetUrl, requireHttps = requireHttps)
            if (!validation.isValid || validation.normalizedUrl == null) {
                warnings.add("Skipped \"$name\": invalid URL (${validation.error}).")
                continue
            }

            val idBase = obj.optNullableString("id")
                ?: repoUrl?.substringAfterLast("/")?.takeIf { it.isNotBlank() }
                ?: name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_-]"), "_")
            val id = SecurityUtils.sanitizeText(idBase, 100) ?: continue
            if (!seenIds.add(id)) continue

            val bannerUrl = SecurityUtils.sanitizeExternalUrl(obj.optNullableString("bannerUrl"))
            val iconUrl = SecurityUtils.sanitizeExternalUrl(obj.optNullableString("icon"))
            val screenshots = buildList {
                addAll(obj.optStringList("screenshots").mapNotNull { SecurityUtils.sanitizeExternalUrl(it) })
                if (bannerUrl != null && bannerUrl !in this) add(bannerUrl)
            }.take(12)

            val category = SecurityUtils.sanitizeText(
                obj.optNullableString("category") ?: obj.optStringList("categories").firstOrNull(),
                80
            )
            val isNextRepo = sourceUrl?.contains("KernelSU-Next", ignoreCase = true) == true

            parsedModules.add(
                ParsedModuleEntry(
                    id = id,
                    name = name,
                    developer = SecurityUtils.sanitizeText(
                        obj.optNullableString("developer") ?: obj.optNullableString("author"),
                        120
                    ),
                    description = SecurityUtils.sanitizeText(obj.optNullableString("description"), 4000),
                    version = SecurityUtils.sanitizeText(obj.optNullableString("version"), 60),
                    categoryRaw = category,
                    downloadUrl = validation.normalizedUrl,
                    sha256 = SecurityUtils.normalizeSha256(obj.optNullableString("sha256")),
                    githubUrl = repoUrl,
                    iconUrl = iconUrl ?: bannerUrl,
                    screenshots = screenshots,
                    androidCompat = SecurityUtils.sanitizeText(obj.optNullableString("android"), 80),
                    minSdk = obj.optNullableInt("min_sdk") ?: obj.optNullableInt("minApi"),
                    architectures = obj.optStringList("architectures"),
                    kernelSuCompat = obj.optNullableBoolean("kernelsu"),
                    kernelSuNextCompat = obj.optNullableBoolean("kernelsu_next") ?: if (isNextRepo) true else null,
                    changelog = SecurityUtils.sanitizeText(obj.optNullableString("changelog"), 4000),
                    dependencies = obj.optStringList("dependencies"),
                    installInstructions = null,
                    removalInstructions = null,
                    license = SecurityUtils.sanitizeText(obj.optNullableString("license"), 60),
                    sizeBytes = obj.optNullableLong("size")?.takeIf { it >= 0L },
                    updatedAt = null,
                    updatedAtEpoch = null,
                    isFeatured = false,
                    isPopular = false,
                    isRecommended = false
                )
            )
        }

        if (parsedModules.isEmpty()) {
            return ParseResult.Error("JSON array contained no valid module entries.")
        }

        val (inferredName, inferredOwner) = inferRepoIdentityFromUrl(sourceUrl)
        return ParseResult.Success(
            ParsedRepositoryManifest(
                name = inferredName,
                owner = inferredOwner,
                description = "Community module index loaded directly from GitHub.",
                modules = parsedModules,
                warnings = warnings
            )
        )
    }

    private fun parseModuleObject(
        obj: JSONObject,
        index: Int,
        seenIdsInRepo: MutableSet<String>,
        requireHttps: Boolean,
        warnings: MutableList<String>
    ): ParsedModuleEntry? {
        val id = SecurityUtils.sanitizeText(obj.optNullableString("id"), maxLength = 100)
        val name = SecurityUtils.sanitizeText(obj.optNullableString("name"), maxLength = 140)
            ?: id

        // Extract latest version object if MMRL json-v2 `versions` array is present
        val latestVersionObj = pickLatestVersionObject(obj.optJSONArray("versions"))

        val rawDownload = obj.optNullableString("download")
            ?: obj.optNullableString("download_url")
            ?: obj.optNullableString("zipUrl")
            ?: latestVersionObj?.optNullableString("zipUrl")
            ?: latestVersionObj?.optNullableString("download")

        if (id == null || name == null || rawDownload == null) {
            warnings.add("Skipped entry #$index: missing required id, name, or download URL.")
            return null
        }

        if (!seenIdsInRepo.add(id)) {
            warnings.add("Duplicate module id \"$id\" within the same repository; keeping first entry.")
            return null
        }

        val downloadValidation = SecurityUtils.validateAndNormalizeUrl(rawDownload, requireHttps = requireHttps)
        if (!downloadValidation.isValid || downloadValidation.normalizedUrl == null) {
            warnings.add("Skipped \"$name\": invalid download URL (${downloadValidation.error}).")
            return null
        }

        val rawSha = obj.optNullableString("sha256") ?: latestVersionObj?.optNullableString("sha256")
        val normalizedSha = SecurityUtils.normalizeSha256(rawSha)
        if (!rawSha.isNullOrBlank() && normalizedSha == null) {
            warnings.add("Module \"$name\" has a malformed SHA-256 checksum; treated as unverified.")
        }

        val developer = SecurityUtils.sanitizeText(
            obj.optNullableString("developer") ?: obj.optNullableString("author"),
            maxLength = 120
        )
        val moduleDesc = SecurityUtils.sanitizeText(obj.optNullableString("description"), maxLength = 4000)
        val version = SecurityUtils.sanitizeText(
            obj.optNullableString("version") ?: latestVersionObj?.optNullableString("version"),
            maxLength = 60
        )

        val category = SecurityUtils.sanitizeText(
            obj.optNullableString("category") ?: obj.optStringList("categories").firstOrNull(),
            maxLength = 80
        )

        val trackObj = obj.optJSONObject("track")
        val rawGithub = obj.optNullableString("github")
            ?: obj.optNullableString("source")
            ?: trackObj?.optNullableString("source")
            ?: obj.optNullableString("repoUrl")
            ?: obj.optNullableString("support")
        val githubUrl = SecurityUtils.sanitizeExternalUrl(rawGithub)

        val iconUrl = SecurityUtils.sanitizeExternalUrl(
            obj.optNullableString("icon") ?: obj.optNullableString("cover")
        )
        val screenshots = buildList {
            addAll(obj.optStringList("screenshots").mapNotNull { SecurityUtils.sanitizeExternalUrl(it) })
            val cover = SecurityUtils.sanitizeExternalUrl(obj.optNullableString("cover"))
            if (cover != null && cover !in this) add(0, cover)
        }.take(12)

        val minSdk = obj.optNullableInt("min_sdk")
            ?: obj.optNullableInt("minSdk")
            ?: obj.optNullableInt("minApi")
            ?: obj.optJSONObject("requires")?.optNullableInt("minApi")

        val androidCompat = SecurityUtils.sanitizeText(
            obj.optNullableString("android")
                ?: obj.optNullableString("android_compatibility")
                ?: minSdk?.let { sdkToAndroidLabel(it) },
            maxLength = 80
        )

        val architectures = obj.optStringList("architectures")
            .ifEmpty { obj.optStringList("arch") }
            .mapNotNull { SecurityUtils.sanitizeText(it, 32) }
            .take(12)

        val ksuCompat = obj.optNullableBoolean("kernelsu") ?: obj.optNullableBoolean("ksu")
        val ksuNextCompat = obj.optNullableBoolean("kernelsu_next") ?: obj.optNullableBoolean("ksu_next")

        val rawChangelog = latestVersionObj?.optNullableString("changelog")
            ?: obj.optNullableString("changelog")
        val changelog = SecurityUtils.sanitizeText(rawChangelog, maxLength = 6000)

        val dependencies = obj.optStringList("dependencies")
            .mapNotNull { SecurityUtils.sanitizeText(it, 120) }
            .take(20)
        val installInstructions = SecurityUtils.sanitizeText(obj.optNullableString("install_instructions"), maxLength = 3000)
        val removalInstructions = SecurityUtils.sanitizeText(obj.optNullableString("removal_instructions"), maxLength = 3000)
        val license = SecurityUtils.sanitizeText(obj.optNullableString("license"), maxLength = 60)

        val sizeBytes = (latestVersionObj?.optNullableLong("size")
            ?: obj.optNullableLong("size")
            ?: obj.optNullableLong("size_bytes"))
            ?.takeIf { it > 0L }

        val rawTimestamp = latestVersionObj?.optNullableDouble("timestamp")
            ?: obj.optNullableDouble("timestamp")
        val updatedAtEpochFromTs = rawTimestamp?.let { ts ->
            val ms = if (ts > 0 && ts < 10_000_000_000.0) (ts * 1000.0).toLong() else ts.toLong()
            ms.takeIf { it > 946_684_800_000L } // after year 2000
        }

        val updatedAtString = SecurityUtils.sanitizeText(
            obj.optNullableString("updated_at") ?: obj.optNullableString("updated"),
            maxLength = 60
        )
        val updatedAtEpoch = updatedAtString?.let { parseIsoDate(it) } ?: updatedAtEpochFromTs
        val updatedAtDisplay = updatedAtString ?: updatedAtEpochFromTs?.let { formatIsoDate(it) }

        val isFeatured = obj.optNullableBoolean("featured") == true || obj.optNullableBoolean("verified") == true
        val isPopular = obj.optNullableBoolean("popular") == true
        val isRecommended = obj.optNullableBoolean("recommended") == true

        return ParsedModuleEntry(
            id = id,
            name = name,
            developer = developer,
            description = moduleDesc,
            version = version,
            categoryRaw = category,
            downloadUrl = downloadValidation.normalizedUrl,
            sha256 = normalizedSha,
            githubUrl = githubUrl,
            iconUrl = iconUrl,
            screenshots = screenshots,
            androidCompat = androidCompat,
            minSdk = minSdk,
            architectures = architectures,
            kernelSuCompat = ksuCompat,
            kernelSuNextCompat = ksuNextCompat,
            changelog = changelog,
            dependencies = dependencies,
            installInstructions = installInstructions,
            removalInstructions = removalInstructions,
            license = license,
            sizeBytes = sizeBytes,
            updatedAt = updatedAtDisplay,
            updatedAtEpoch = updatedAtEpoch,
            isFeatured = isFeatured,
            isPopular = isPopular,
            isRecommended = isRecommended
        )
    }

    private fun pickLatestVersionObject(versions: JSONArray?): JSONObject? {
        if (versions == null || versions.length() == 0) return null
        var best: JSONObject? = null
        var bestScore = Long.MIN_VALUE
        for (i in 0 until versions.length()) {
            val candidate = versions.optJSONObject(i) ?: continue
            val ts = candidate.optNullableDouble("timestamp")?.toLong() ?: 0L
            val vc = candidate.optNullableLong("versionCode") ?: 0L
            val score = if (vc > 0) vc else ts
            if (best == null || score >= bestScore) {
                best = candidate
                bestScore = score
            }
        }
        return best
    }

    private fun sdkToAndroidLabel(sdk: Int): String {
        val release = when (sdk) {
            24 -> "7.0"
            25 -> "7.1"
            26 -> "8.0"
            27 -> "8.1"
            28 -> "9"
            29 -> "10"
            30 -> "11"
            31 -> "12"
            32 -> "12L"
            33 -> "13"
            34 -> "14"
            35 -> "15"
            36 -> "16"
            else -> return "API $sdk+"
        }
        return "Android $release+"
    }

    private fun inferRepoIdentityFromUrl(url: String?): Pair<String, String?> {
        if (url.isNullOrBlank()) return "Community Modules" to null
        val lower = url.lowercase(Locale.ROOT)
        return when {
            lower.contains("kernelsu-next") && lower.contains("meta_modules") ->
                "KernelSU Next Meta Modules" to "KernelSU-Next"
            lower.contains("kernelsu-next") ->
                "KernelSU Next Modules" to "KernelSU-Next"
            else -> {
                val host = inferOwnerFromUrl(url)
                val file = url.substringAfterLast('/').removeSuffix(".json")
                    .replace('_', ' ').replace('-', ' ')
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                (file.ifBlank { "Community Repository" }) to host
            }
        }
    }

    private fun inferOwnerFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return try {
            val uri = URI(url)
            val host = uri.host ?: return null
            if (host.contains("githubusercontent.com")) {
                uri.path.trim('/').split('/').firstOrNull()?.takeIf { it.isNotBlank() }
            } else {
                host
            }
        } catch (_: Exception) {
            null
        }
    }

    fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseIsoDate(raw: String): Long? {
        for (pattern in DATE_FORMATS) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val date = sdf.parse(raw)
                if (date != null) return date.time
            } catch (_: Exception) {
                // try next format
            }
        }
        return null
    }

    private fun formatIsoDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMs))
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        return when (value) {
            is String -> value.takeIf { it.isNotBlank() }
            is Number -> value.toString()
            else -> null
        }
    }

    private fun JSONObject.optNullableBoolean(key: String): Boolean? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        return when (value) {
            is Boolean -> value
            is String -> when (value.trim().lowercase(Locale.ROOT)) {
                "true", "yes", "1" -> true
                "false", "no", "0" -> false
                else -> null
            }
            else -> null
        }
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull()
            else -> null
        }
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        return when (value) {
            is Number -> value.toLong()
            is String -> value.trim().toLongOrNull()
            else -> null
        }
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        if (!has(key) || isNull(key)) return emptyList()
        val value = opt(key)
        return when (value) {
            is JSONArray -> buildList {
                for (i in 0 until value.length()) {
                    val item = value.opt(i)
                    if (item is String && item.isNotBlank()) add(item.trim())
                }
            }
            is String -> if (value.isNotBlank()) listOf(value.trim()) else emptyList()
            else -> emptyList()
        }
    }
}
