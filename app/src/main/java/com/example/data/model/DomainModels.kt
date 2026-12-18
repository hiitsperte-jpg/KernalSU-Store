package com.example.data.model

import androidx.compose.runtime.Immutable

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class UiThemeStyle(val label: String, val subtitle: String) {
    ONE_UI("One UI", "Bold rounded solid cards & Samsung blue accents"),
    PIXEL("pixel", "Clean Material You tonal surfaces"),
    LIQUID_GLASS("Liquid Gl-ass", "Translucent aurora backdrop & frosted glass")
}

enum class CompatibilityStatus(val label: String) {
    COMPATIBLE("Compatible"),
    POSSIBLY_COMPATIBLE("Possibly compatible"),
    INCOMPATIBLE("Incompatible"),
    UNKNOWN("Unknown")
}

@Immutable
data class CompatibilityCheckItem(
    val dimension: String,
    val detected: String,
    val required: String,
    val status: CompatibilityStatus,
    val note: String? = null
)

@Immutable
data class CompatibilityReport(
    val overall: CompatibilityStatus,
    val checks: List<CompatibilityCheckItem>
)

@Immutable
data class ManagerInfo(
    val packageName: String,
    val name: String,
    val installed: Boolean,
    val versionName: String? = null,
    val versionCode: Long? = null
)

@Immutable
data class DeviceProfile(
    val androidVersion: String,
    val sdkInt: Int,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val kernelVersion: String,
    val kernelSuManager: ManagerInfo,
    val kernelSuNextManager: ManagerInfo,
    val deviceModel: String,
    val manufacturer: String
) {
    val hasAnyKernelSuManager: Boolean
        get() = kernelSuManager.installed || kernelSuNextManager.installed
}

enum class RepoTrustLevel(val label: String, val isWarning: Boolean) {
    GITHUB_RAW_HTTPS("HTTPS · GitHub Raw", false),
    CUSTOM_HTTPS("HTTPS · Custom Source", false),
    INSECURE_HTTP("HTTP · Unencrypted", true),
    INVALID_URL("Invalid URL", true)
}

enum class VerificationStatus(val label: String) {
    PENDING("Pending"),
    VERIFIED("SHA-256 Verified"),
    MISMATCH("Checksum Mismatch"),
    UNVERIFIED_NO_HASH("No Checksum Supplied"),
    ERROR("Verification Error")
}

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    VERIFYING("Verifying"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class ModuleCategory(
    val id: String,
    val displayName: String,
    val shortName: String,
    val aliases: List<String>
) {
    SYSTEMUI(
        id = "systemui",
        displayName = "SystemUI customisation",
        shortName = "SystemUI",
        aliases = listOf("systemui", "system ui", "systemui customisation", "systemui customization", "ui")
    ),
    BOOT_ANIMATIONS(
        id = "boot_animations",
        displayName = "Boot animations",
        shortName = "Boot",
        aliases = listOf("boot", "boot animation", "boot animations", "bootanimation")
    ),
    PERFORMANCE(
        id = "performance",
        displayName = "Performance",
        shortName = "Performance",
        aliases = listOf("performance", "kernel", "tweaks", "gaming", "speed")
    ),
    BATTERY(
        id = "battery",
        displayName = "Battery optimisation",
        shortName = "Battery",
        aliases = listOf("battery", "battery optimisation", "battery optimization", "power", "doze")
    ),
    AUDIO(
        id = "audio",
        displayName = "Audio enhancements",
        shortName = "Audio",
        aliases = listOf("audio", "sound", "audio enhancements", "dolby", "viper", "eq")
    ),
    FONTS_EMOJIS(
        id = "fonts_emojis",
        displayName = "Fonts and emojis",
        shortName = "Fonts",
        aliases = listOf("font", "fonts", "emoji", "emojis", "fonts and emojis", "typography")
    ),
    STATUS_BAR(
        id = "status_bar",
        displayName = "Status bar",
        shortName = "Status Bar",
        aliases = listOf("status bar", "statusbar", "notch", "icons", "indicator")
    ),
    QUICK_SETTINGS(
        id = "quick_settings",
        displayName = "Quick Settings",
        shortName = "Quick Settings",
        aliases = listOf("quick settings", "qs", "tiles", "control center")
    ),
    LOCKSCREEN(
        id = "lockscreen",
        displayName = "Lockscreen",
        shortName = "Lockscreen",
        aliases = listOf("lockscreen", "lock screen", "aod", "always on")
    ),
    PIXEL_UI(
        id = "pixel_ui",
        displayName = "Pixel UI",
        shortName = "Pixel UI",
        aliases = listOf("pixel", "pixel ui", "material", "google", "aosp")
    ),
    IOS_UI(
        id = "ios_ui",
        displayName = "iOS UI",
        shortName = "iOS UI",
        aliases = listOf("ios", "ios ui", "apple", "iphone")
    ),
    ONE_UI(
        id = "one_ui",
        displayName = "Samsung One UI",
        shortName = "One UI",
        aliases = listOf("one ui", "oneui", "samsung", "samsung one ui")
    ),
    PRIVACY_SECURITY(
        id = "privacy_security",
        displayName = "Privacy and security",
        shortName = "Security",
        aliases = listOf("privacy", "security", "privacy and security", "firewall", "adblock", "hosts")
    ),
    DEVELOPER_TOOLS(
        id = "developer_tools",
        displayName = "Developer tools",
        shortName = "Dev Tools",
        aliases = listOf("developer", "dev", "tools", "developer tools", "cli", "debug", "shell")
    );

    companion object {
        fun match(rawCategory: String?): ModuleCategory? {
            if (rawCategory.isNullOrBlank()) return null
            val norm = rawCategory.trim().lowercase()
            return entries.firstOrNull { cat ->
                cat.id == norm ||
                    cat.displayName.lowercase() == norm ||
                    cat.shortName.lowercase() == norm ||
                    cat.aliases.any { alias -> norm == alias || norm.contains(alias) }
            }
        }
    }
}

@Immutable
data class RepositoryInfo(
    val id: Long,
    val url: String,
    val name: String,
    val owner: String?,
    val description: String?,
    val trustLevel: RepoTrustLevel,
    val lastRefreshedAt: Long?,
    val lastError: String?,
    val lastHttpStatus: Int?,
    val moduleCount: Int,
    val addedAt: Long,
    val isEnabled: Boolean,
    val isRefreshing: Boolean = false
)

@Immutable
data class ModuleItem(
    val compositeKey: String,
    val repoId: Long,
    val repoName: String,
    val repoUrl: String,
    val repoTrustLevel: RepoTrustLevel,
    val id: String,
    val name: String,
    val developer: String?,
    val description: String?,
    val version: String?,
    val categoryRaw: String?,
    val downloadUrl: String,
    val sha256: String?,
    val githubUrl: String?,
    val iconUrl: String?,
    val screenshots: List<String>,
    val androidCompat: String?,
    val minSdk: Int?,
    val architectures: List<String>,
    val kernelSuCompat: Boolean?,
    val kernelSuNextCompat: Boolean?,
    val changelog: String?,
    val dependencies: List<String>,
    val installInstructions: String?,
    val removalInstructions: String?,
    val license: String?,
    val sizeBytes: Long?,
    val updatedAt: String?,
    val updatedAtEpoch: Long?,
    val isFeatured: Boolean,
    val isPopular: Boolean,
    val isRecommended: Boolean,
    val duplicateRepoNames: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val isManuallyTracked: Boolean = false
) {
    val matchedCategory: ModuleCategory?
        get() = ModuleCategory.match(categoryRaw)

    val hasChecksum: Boolean
        get() = !sha256.isNullOrBlank() && sha256.length == 64

    val hasDuplicateSources: Boolean
        get() = duplicateRepoNames.size > 1

    val isDirectZipDownload: Boolean
        get() {
            val lower = downloadUrl.lowercase()
            return lower.contains(".zip") ||
                lower.contains("/download/") ||
                lower.contains("zip") && !lower.matches(Regex("^https://github\\.com/[^/]+/[^/]+/?$"))
        }

    val preferredReleaseUrl: String
        get() {
            val gh = githubUrl?.trimEnd('/')
            return if (!gh.isNullOrBlank() && gh.matches(Regex("^https://github\\.com/[^/]+/[^/]+$"))) {
                "$gh/releases"
            } else {
                gh ?: downloadUrl
            }
        }
}

@Immutable
data class DownloadRecord(
    val id: Long,
    val compositeModuleKey: String,
    val moduleId: String,
    val moduleName: String,
    val moduleVersion: String?,
    val repoName: String,
    val repoUrl: String,
    val downloadUrl: String,
    val localPath: String?,
    val fileName: String,
    val fileSizeBytes: Long,
    val bytesDownloaded: Long,
    val expectedSha256: String?,
    val actualSha256: String?,
    val verificationStatus: VerificationStatus,
    val zipValid: Boolean?,
    val zipValidationMessage: String?,
    val status: DownloadStatus,
    val errorMessage: String?,
    val createdAt: Long,
    val completedAt: Long?
) {
    val progressFraction: Float
        get() = if (fileSizeBytes > 0L) {
            (bytesDownloaded.toFloat() / fileSizeBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

@Immutable
data class TrackedModule(
    val compositeModuleKey: String,
    val moduleId: String,
    val moduleName: String,
    val version: String?,
    val repoName: String,
    val repoUrl: String,
    val notes: String,
    val trackedAt: Long
)

@Immutable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val uiThemeStyle: UiThemeStyle = UiThemeStyle.LIQUID_GLASS,
    val dynamicColors: Boolean = true,
    val autoRefreshOnLaunch: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val requireHttps: Boolean = true,
    val downloadTreeUri: String? = null,
    val downloadLocationLabel: String = "App Downloads (Private + Shareable)"
)

enum class ExploreSort(val label: String) {
    NAME_ASC("Name (A–Z)"),
    UPDATED_DESC("Recently Updated"),
    REPO("Repository")
}

sealed interface RepoRefreshResult {
    data class Success(val repoName: String, val moduleCount: Int, val warnings: List<String>) : RepoRefreshResult
    data class Error(val message: String, val httpStatus: Int? = null) : RepoRefreshResult
}

data class ParsedRepositoryManifest(
    val name: String,
    val owner: String?,
    val description: String?,
    val modules: List<ParsedModuleEntry>,
    val warnings: List<String>
)

data class ParsedModuleEntry(
    val id: String,
    val name: String,
    val developer: String?,
    val description: String?,
    val version: String?,
    val categoryRaw: String?,
    val downloadUrl: String,
    val sha256: String?,
    val githubUrl: String?,
    val iconUrl: String?,
    val screenshots: List<String>,
    val androidCompat: String?,
    val minSdk: Int?,
    val architectures: List<String>,
    val kernelSuCompat: Boolean?,
    val kernelSuNextCompat: Boolean?,
    val changelog: String?,
    val dependencies: List<String>,
    val installInstructions: String?,
    val removalInstructions: String?,
    val license: String?,
    val sizeBytes: Long?,
    val updatedAt: String?,
    val updatedAtEpoch: Long?,
    val isFeatured: Boolean,
    val isPopular: Boolean,
    val isRecommended: Boolean
)
