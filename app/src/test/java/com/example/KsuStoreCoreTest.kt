package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.compat.DeviceCompatibilityEngine
import com.example.data.model.CompatibilityStatus
import com.example.data.model.DeviceProfile
import com.example.data.model.ManagerInfo
import com.example.data.model.ModuleCategory
import com.example.data.model.ModuleItem
import com.example.data.model.RepoTrustLevel
import com.example.data.remote.ParseResult
import com.example.data.remote.RepositoryParser
import com.example.data.security.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KsuStoreCoreTest {

    @Test
    fun `github blob url normalizes to raw content https`() {
        val result = SecurityUtils.validateAndNormalizeUrl(
            "https://github.com/example/ksu-repo/blob/main/repo.json",
            requireHttps = true
        )
        assertTrue(result.isValid)
        assertEquals("https://raw.githubusercontent.com/example/ksu-repo/main/repo.json", result.normalizedUrl)
        assertEquals(RepoTrustLevel.GITHUB_RAW_HTTPS, result.trustLevel)
    }

    @Test
    fun `blocks localhost metadata and http when https required`() {
        assertFalse(SecurityUtils.validateAndNormalizeUrl("http://example.com/repo.json", requireHttps = true).isValid)
        assertFalse(SecurityUtils.validateAndNormalizeUrl("https://127.0.0.1/repo.json", requireHttps = true).isValid)
        assertFalse(SecurityUtils.validateAndNormalizeUrl("https://localhost/repo.json", requireHttps = true).isValid)
        assertFalse(SecurityUtils.validateAndNormalizeUrl("https://169.254.169.254/latest/meta-data", requireHttps = true).isValid)
        assertFalse(SecurityUtils.validateAndNormalizeUrl("javascript:alert(1)", requireHttps = true).isValid)
    }

    @Test
    fun `zip validation rejects traversal and accepts valid module zip`() {
        val tempDir = java.nio.file.Files.createTempDirectory("ksu_test").toFile()
        try {
            val validZip = File(tempDir, "valid.zip")
            ZipOutputStream(FileOutputStream(validZip)).use { zos ->
                zos.putNextEntry(ZipEntry("module.prop"))
                zos.write("id=test\nname=Test\n".toByteArray())
                zos.closeEntry()
            }
            val validRes = SecurityUtils.validateZipFile(validZip)
            assertTrue(validRes.isValid)
            assertTrue(validRes.hasModuleProp)

            val sha = SecurityUtils.computeSha256(validZip)
            assertEquals(64, sha.length)

            val slipZip = File(tempDir, "slip.zip")
            ZipOutputStream(FileOutputStream(slipZip)).use { zos ->
                zos.putNextEntry(ZipEntry("../../etc/passwd"))
                zos.write("bad".toByteArray())
                zos.closeEntry()
            }
            val slipRes = SecurityUtils.validateZipFile(slipZip)
            assertFalse(slipRes.isValid)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `repository parser validates documented schema and handles bad json`() {
        val validJson = """
            {
              "name": "Example KSU Repository",
              "owner": "Example Developer",
              "description": "Example module repository",
              "modules": [
                {
                  "id": "example-module",
                  "name": "Example Module",
                  "developer": "Example Developer",
                  "description": "An example module.",
                  "version": "1.0.0",
                  "category": "SystemUI",
                  "download": "https://example.com/module.zip",
                  "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                  "github": "https://github.com/example/module",
                  "android": "Android 14+",
                  "architectures": ["arm64-v8a"],
                  "kernelsu": true,
                  "kernelsu_next": true,
                  "changelog": "Initial release"
                }
              ]
            }
        """.trimIndent()

        val parsed = RepositoryParser.parse(validJson, requireHttps = true)
        assertTrue(parsed is ParseResult.Success)
        val manifest = (parsed as ParseResult.Success).manifest
        assertEquals("Example KSU Repository", manifest.name)
        assertEquals(1, manifest.modules.size)
        assertEquals("example-module", manifest.modules.first().id)

        assertTrue(RepositoryParser.parse("{bad json", true) is ParseResult.Error)
        assertTrue(RepositoryParser.parse("""{"owner":"only"}""", true) is ParseResult.Error)
    }

    @Test
    fun `repository parser supports mmrl json-v2 and kernelsu-next array formats`() {
        val mmrlJson = """
            {
              "id": "alt_repo",
              "name": "Magisk Modules Alt Repo",
              "modules": [
                {
                  "id": "demo_mmrl",
                  "name": "Demo MMRL Module",
                  "author": "Community",
                  "description": "Parsed from MMRL json-v2.",
                  "minApi": 33,
                  "categories": ["Audio"],
                  "verified": true,
                  "versions": [
                    {
                      "timestamp": 1710000000,
                      "version": "1.0",
                      "versionCode": 100,
                      "zipUrl": "https://example.com/demo-1.0.zip",
                      "changelog": "Old"
                    },
                    {
                      "timestamp": 1720000000,
                      "version": "2.0",
                      "versionCode": 200,
                      "zipUrl": "https://example.com/demo-2.0.zip",
                      "changelog": "New"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val mmrlParsed = RepositoryParser.parse(mmrlJson, requireHttps = true)
        assertTrue(mmrlParsed is ParseResult.Success)
        val mmrlMod = (mmrlParsed as ParseResult.Success).manifest.modules.single()
        assertEquals("2.0", mmrlMod.version)
        assertEquals("https://example.com/demo-2.0.zip", mmrlMod.downloadUrl)
        assertEquals(33, mmrlMod.minSdk)
        assertEquals("Audio", mmrlMod.categoryRaw)
        assertTrue(mmrlMod.isFeatured)

        val ksuNextArray = """
            [
              {
                "name": "Sample Next Mod",
                "description": "Linked from KernelSU-Next index",
                "author": "NextDev",
                "repoUrl": "https://github.com/NextDev/sample-next-mod",
                "license": "GPL-3.0"
              }
            ]
        """.trimIndent()

        val nextParsed = RepositoryParser.parse(
            ksuNextArray,
            requireHttps = true,
            sourceUrl = "https://raw.githubusercontent.com/KernelSU-Next/KernelSU-Next-Modules-Repo/main/modules.json"
        )
        assertTrue(nextParsed is ParseResult.Success)
        val nextManifest = (nextParsed as ParseResult.Success).manifest
        assertEquals("KernelSU Next Modules", nextManifest.name)
        assertEquals(1, nextManifest.modules.size)
        assertEquals("https://github.com/NextDev/sample-next-mod", nextManifest.modules.single().githubUrl)
        assertEquals(true, nextManifest.modules.single().kernelSuNextCompat)
    }

    @Test
    fun `compatibility engine compares android arch and managers honestly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = DeviceCompatibilityEngine(context)
        val device = DeviceProfile(
            androidVersion = "15",
            sdkInt = 35,
            primaryAbi = "arm64-v8a",
            supportedAbis = listOf("arm64-v8a"),
            kernelVersion = "6.1.0",
            kernelSuManager = ManagerInfo("me.weishu.kernelsu", "KernelSU", installed = true, versionName = "1.0"),
            kernelSuNextManager = ManagerInfo("com.rifsxd.ksunext", "KernelSU Next", installed = false),
            deviceModel = "Pixel",
            manufacturer = "Google"
        )

        val compatMod = ModuleItem(
            compositeKey = "1::m1",
            repoId = 1,
            repoName = "Repo",
            repoUrl = "https://example.com/repo.json",
            repoTrustLevel = RepoTrustLevel.CUSTOM_HTTPS,
            id = "m1",
            name = "Mod 1",
            developer = "Dev",
            description = "Desc",
            version = "1.0",
            categoryRaw = "Pixel UI",
            downloadUrl = "https://example.com/m1.zip",
            sha256 = null,
            githubUrl = null,
            iconUrl = null,
            screenshots = emptyList(),
            androidCompat = "Android 14+",
            minSdk = 34,
            architectures = listOf("arm64-v8a"),
            kernelSuCompat = true,
            kernelSuNextCompat = true,
            changelog = null,
            dependencies = emptyList(),
            installInstructions = null,
            removalInstructions = null,
            license = null,
            sizeBytes = null,
            updatedAt = null,
            updatedAtEpoch = null,
            isFeatured = false,
            isPopular = false,
            isRecommended = false
        )

        assertEquals(CompatibilityStatus.COMPATIBLE, engine.evaluate(compatMod, device).overall)
        assertEquals(CompatibilityStatus.INCOMPATIBLE, engine.evaluate(compatMod.copy(minSdk = 37), device).overall)
        assertEquals(
            CompatibilityStatus.UNKNOWN,
            engine.evaluate(
                compatMod.copy(
                    androidCompat = null,
                    minSdk = null,
                    architectures = emptyList(),
                    kernelSuCompat = null,
                    kernelSuNextCompat = null
                ),
                device
            ).overall
        )
        assertNotNull(ModuleCategory.match("SystemUI customisation"))
        assertEquals(14, ModuleCategory.entries.size)
    }
}
