package com.example.data.compat

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.model.CompatibilityCheckItem
import com.example.data.model.CompatibilityReport
import com.example.data.model.CompatibilityStatus
import com.example.data.model.DeviceProfile
import com.example.data.model.ManagerInfo
import com.example.data.model.ModuleItem
import java.io.File

/**
 * Detects real device characteristics available without root privileges and compares
 * them transparently against repository-provided module metadata.
 * Never guesses compatibility or claims conflicting module detection.
 */
class DeviceCompatibilityEngine(private val context: Context) {

    companion object {
        const val PKG_KERNELSU = "me.weishu.kernelsu"
        const val PKG_KERNELSU_NEXT = "com.rifsxd.ksunext"
        const val PKG_KERNELSU_NEXT_ALT = "org.kernelsu.next"
    }

    fun detectDeviceProfile(): DeviceProfile {
        val abis = Build.SUPPORTED_ABIS?.toList()?.filter { it.isNotBlank() } ?: emptyList()
        val primaryAbi = abis.firstOrNull() ?: "Unknown"
        val kernelVersion = readKernelVersion()
        val ksu = queryManagerPackage(PKG_KERNELSU, "KernelSU")
        val ksuNextPrimary = queryManagerPackage(PKG_KERNELSU_NEXT, "KernelSU Next")
        val ksuNext = if (ksuNextPrimary.installed) {
            ksuNextPrimary
        } else {
            val alt = queryManagerPackage(PKG_KERNELSU_NEXT_ALT, "KernelSU Next")
            if (alt.installed) alt else ksuNextPrimary
        }

        return DeviceProfile(
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            primaryAbi = primaryAbi,
            supportedAbis = abis,
            kernelVersion = kernelVersion,
            kernelSuManager = ksu,
            kernelSuNextManager = ksuNext,
            deviceModel = Build.MODEL ?: "Unknown",
            manufacturer = Build.MANUFACTURER ?: "Unknown"
        )
    }

    fun evaluate(module: ModuleItem, device: DeviceProfile): CompatibilityReport {
        val checks = mutableListOf<CompatibilityCheckItem>()

        // 1. Android / SDK check
        val androidCheck = evaluateAndroid(module, device)
        checks.add(androidCheck)

        // 2. CPU architecture check
        val archCheck = evaluateArchitecture(module, device)
        checks.add(archCheck)

        // 3. KernelSU / KernelSU Next manager check
        val managerCheck = evaluateManagers(module, device)
        checks.add(managerCheck)

        val overall = when {
            checks.any { it.status == CompatibilityStatus.INCOMPATIBLE } -> CompatibilityStatus.INCOMPATIBLE
            checks.all { it.status == CompatibilityStatus.UNKNOWN } -> CompatibilityStatus.UNKNOWN
            checks.any { it.status == CompatibilityStatus.UNKNOWN || it.status == CompatibilityStatus.POSSIBLY_COMPATIBLE } ->
                CompatibilityStatus.POSSIBLY_COMPATIBLE
            else -> CompatibilityStatus.COMPATIBLE
        }

        return CompatibilityReport(overall = overall, checks = checks)
    }

    private fun evaluateAndroid(module: ModuleItem, device: DeviceProfile): CompatibilityCheckItem {
        val requiredText = when {
            module.minSdk != null && !module.androidCompat.isNullOrBlank() ->
                "${module.androidCompat} (API ${module.minSdk}+)"
            module.minSdk != null -> "API ${module.minSdk}+"
            !module.androidCompat.isNullOrBlank() -> module.androidCompat
            else -> "Not specified"
        }

        if (module.minSdk != null) {
            val status = if (device.sdkInt >= module.minSdk) {
                CompatibilityStatus.COMPATIBLE
            } else {
                CompatibilityStatus.INCOMPATIBLE
            }
            return CompatibilityCheckItem(
                dimension = "Android Version",
                detected = "Android ${device.androidVersion} (API ${device.sdkInt})",
                required = requiredText,
                status = status
            )
        }

        val parsedMinMajor = module.androidCompat?.let { extractMinAndroidMajor(it) }
        val deviceMajor = device.androidVersion.substringBefore(".").toIntOrNull()

        return if (parsedMinMajor != null && deviceMajor != null) {
            val status = if (deviceMajor >= parsedMinMajor) {
                CompatibilityStatus.COMPATIBLE
            } else {
                CompatibilityStatus.INCOMPATIBLE
            }
            CompatibilityCheckItem(
                dimension = "Android Version",
                detected = "Android ${device.androidVersion} (API ${device.sdkInt})",
                required = requiredText,
                status = status,
                note = "Parsed from repository text \"$requiredText\"."
            )
        } else {
            CompatibilityCheckItem(
                dimension = "Android Version",
                detected = "Android ${device.androidVersion} (API ${device.sdkInt})",
                required = requiredText,
                status = CompatibilityStatus.UNKNOWN,
                note = "Repository did not supply a structured SDK requirement."
            )
        }
    }

    private fun evaluateArchitecture(module: ModuleItem, device: DeviceProfile): CompatibilityCheckItem {
        if (module.architectures.isEmpty()) {
            return CompatibilityCheckItem(
                dimension = "Architecture",
                detected = device.primaryAbi,
                required = "Not specified",
                status = CompatibilityStatus.UNKNOWN,
                note = "No architecture list provided by repository."
            )
        }

        val normalizedReq = module.architectures.map { it.trim().lowercase() }
        val isUniversal = normalizedReq.any { it == "all" || it == "universal" || it == "any" || it == "noarch" }
        if (isUniversal) {
            return CompatibilityCheckItem(
                dimension = "Architecture",
                detected = device.supportedAbis.joinToString(", ").ifEmpty { device.primaryAbi },
                required = module.architectures.joinToString(", "),
                status = CompatibilityStatus.COMPATIBLE
            )
        }

        val deviceAbisLower = device.supportedAbis.map { it.lowercase() }
        val matched = normalizedReq.any { it in deviceAbisLower }
        val status = if (matched) CompatibilityStatus.COMPATIBLE else CompatibilityStatus.INCOMPATIBLE

        return CompatibilityCheckItem(
            dimension = "Architecture",
            detected = device.supportedAbis.joinToString(", ").ifEmpty { device.primaryAbi },
            required = module.architectures.joinToString(", "),
            status = status
        )
    }

    private fun evaluateManagers(module: ModuleItem, device: DeviceProfile): CompatibilityCheckItem {
        val ksuFlag = module.kernelSuCompat
        val ksuNextFlag = module.kernelSuNextCompat

        val reqParts = mutableListOf<String>()
        when (ksuFlag) {
            true -> reqParts.add("KernelSU")
            false -> reqParts.add("No KernelSU")
            null -> Unit
        }
        when (ksuNextFlag) {
            true -> reqParts.add("KernelSU Next")
            false -> reqParts.add("No KernelSU Next")
            null -> Unit
        }

        val detectedParts = mutableListOf<String>()
        if (device.kernelSuManager.installed) {
            detectedParts.add("KernelSU ${device.kernelSuManager.versionName ?: "(installed)"}")
        }
        if (device.kernelSuNextManager.installed) {
            detectedParts.add("KernelSU Next ${device.kernelSuNextManager.versionName ?: "(installed)"}")
        }
        val detectedStr = if (detectedParts.isEmpty()) "No manager detected" else detectedParts.joinToString(" · ")
        val requiredStr = if (reqParts.isEmpty()) "Not specified" else reqParts.joinToString(" / ")

        if (ksuFlag == null && ksuNextFlag == null) {
            return CompatibilityCheckItem(
                dimension = "Root Manager",
                detected = detectedStr,
                required = requiredStr,
                status = CompatibilityStatus.UNKNOWN,
                note = "Repository did not specify KernelSU or KernelSU Next compatibility."
            )
        }

        val matchesKsu = ksuFlag == true && device.kernelSuManager.installed
        val matchesNext = ksuNextFlag == true && device.kernelSuNextManager.installed

        return when {
            matchesKsu || matchesNext -> CompatibilityCheckItem(
                dimension = "Root Manager",
                detected = detectedStr,
                required = requiredStr,
                status = CompatibilityStatus.COMPATIBLE
            )
            !device.hasAnyKernelSuManager -> CompatibilityCheckItem(
                dimension = "Root Manager",
                detected = detectedStr,
                required = requiredStr,
                status = CompatibilityStatus.POSSIBLY_COMPATIBLE,
                note = "Manager package not detected on this device (may be hidden or not installed)."
            )
            (ksuFlag == false && device.kernelSuManager.installed && !device.kernelSuNextManager.installed) ||
                (ksuNextFlag == false && device.kernelSuNextManager.installed && !device.kernelSuManager.installed) ->
                CompatibilityCheckItem(
                    dimension = "Root Manager",
                    detected = detectedStr,
                    required = requiredStr,
                    status = CompatibilityStatus.INCOMPATIBLE
                )
            else -> CompatibilityCheckItem(
                dimension = "Root Manager",
                detected = detectedStr,
                required = requiredStr,
                status = CompatibilityStatus.POSSIBLY_COMPATIBLE,
                note = "Verify manager version before flashing."
            )
        }
    }

    private fun extractMinAndroidMajor(text: String): Int? {
        val match = Regex("(?:android\\s*)?(\\d{1,2})(?:\\.\\d+)?\\s*\\+?", RegexOption.IGNORE_CASE).find(text)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 5..25 }
    }

    private fun readKernelVersion(): String {
        return try {
            val procFile = File("/proc/version")
            if (procFile.canRead()) {
                val content = procFile.readText().trim()
                if (content.isNotBlank()) return content.take(180)
            }
            System.getProperty("os.version")?.takeIf { it.isNotBlank() } ?: "Unknown"
        } catch (_: Exception) {
            System.getProperty("os.version")?.takeIf { it.isNotBlank() } ?: "Unknown"
        }
    }

    @Suppress("DEPRECATION")
    private fun queryManagerPackage(packageName: String, displayName: String): ManagerInfo {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getPackageInfo(packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                info.versionCode.toLong()
            }
            ManagerInfo(
                packageName = packageName,
                name = displayName,
                installed = true,
                versionName = info.versionName,
                versionCode = code
            )
        } catch (_: PackageManager.NameNotFoundException) {
            ManagerInfo(
                packageName = packageName,
                name = displayName,
                installed = false
            )
        } catch (_: Exception) {
            ManagerInfo(
                packageName = packageName,
                name = displayName,
                installed = false
            )
        }
    }
}
