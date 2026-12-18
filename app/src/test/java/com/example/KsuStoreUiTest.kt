package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.data.model.CompatibilityReport
import com.example.data.model.CompatibilityStatus
import com.example.data.model.DeviceProfile
import com.example.data.model.ManagerInfo
import com.example.data.model.ModuleItem
import com.example.data.model.RepoTrustLevel
import com.example.data.model.RepositoryInfo
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.ui.KsuStoreShell
import com.example.ui.MainDestination
import com.example.ui.viewmodel.StoreUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class KsuStoreUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleState(themeMode: ThemeMode = ThemeMode.DARK): StoreUiState {
        val repo = RepositoryInfo(
            id = 1L,
            url = "https://magisk-modules-alt-repo.github.io/json-v2/json/modules.json",
            name = "Magisk Modules Alt Repo",
            owner = "Magisk-Modules-Alt-Repo",
            description = "Community repo",
            trustLevel = RepoTrustLevel.CUSTOM_HTTPS,
            lastRefreshedAt = 1720000000000L,
            lastError = null,
            lastHttpStatus = 200,
            moduleCount = 2,
            addedAt = 1720000000000L,
            isEnabled = true
        )
        val zipMod = ModuleItem(
            compositeKey = "1::zip_mod",
            repoId = 1L,
            repoName = repo.name,
            repoUrl = repo.url,
            repoTrustLevel = RepoTrustLevel.CUSTOM_HTTPS,
            id = "zip_mod",
            name = "Direct Zip Module",
            developer = "TestDev",
            description = "A module with a direct ZIP download link.",
            version = "1.2.3",
            categoryRaw = "Pixel UI",
            downloadUrl = "https://example.com/direct-zip-module.zip",
            sha256 = "a".repeat(64),
            githubUrl = "https://github.com/testdev/direct-zip-module",
            iconUrl = null,
            screenshots = emptyList(),
            androidCompat = "Android 14+",
            minSdk = 34,
            architectures = listOf("arm64-v8a"),
            kernelSuCompat = true,
            kernelSuNextCompat = true,
            changelog = "Bug fixes",
            dependencies = emptyList(),
            installInstructions = "Flash in manager.",
            removalInstructions = "Remove in manager.",
            license = "MIT",
            sizeBytes = 204800L,
            updatedAt = "2026-12-01",
            updatedAtEpoch = 1796126400000L,
            isFeatured = true,
            isPopular = true,
            isRecommended = true
        )
        val ghOnlyMod = zipMod.copy(
            compositeKey = "1::gh_only",
            id = "gh_only",
            name = "GitHub Index Module",
            downloadUrl = "https://github.com/testdev/gh-only-module",
            githubUrl = "https://github.com/testdev/gh-only-module"
        )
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
        return StoreUiState(
            repositories = listOf(repo),
            modules = listOf(zipMod, ghOnlyMod),
            deviceProfile = device,
            preferences = UserPreferences(themeMode = themeMode, dynamicColors = false)
        )
    }

    private fun stubCompat(module: ModuleItem) = CompatibilityReport(
        overall = CompatibilityStatus.COMPATIBLE,
        checks = emptyList()
    )

    @Test
    fun phoneBottomPillHasValidTouchTargetsAndNoOverlap() {
        composeRule.setContent {
            KsuStoreShell(
                state = sampleState(),
                evaluateCompatibility = ::stubCompat
            )
        }

        val pillBounds = composeRule.onNodeWithTag("bottom_nav_pill").getUnclippedBoundsInRoot()
        val navTags = listOf("nav_home", "nav_explore", "nav_categories", "nav_installed", "nav_downloads")

        var prevRight = (-1).dp
        for (tag in navTags) {
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            val b = node.getUnclippedBoundsInRoot()
            assertTrue("Expected >= 48.dp touch height for $tag, was ${b.bottom - b.top}", (b.bottom - b.top) >= 48.dp)
            assertTrue("Expected $tag to sit inside pill horizontally", b.left >= pillBounds.left - 1.dp && b.right <= pillBounds.right + 1.dp)
            if (prevRight >= 0.dp) {
                assertTrue("Expected $tag not to overlap previous item ($prevRight vs ${b.left})", b.left >= prevRight - 1.dp)
            }
            prevRight = b.right
        }
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()
    }

    @Test
    fun phoneNavigationThroughAllSixScreensWorksCleanly() {
        composeRule.setContent {
            KsuStoreShell(
                state = sampleState(),
                evaluateCompatibility = ::stubCompat
            )
        }

        composeRule.onNodeWithTag("hero_add_repo_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_explore").performClick()
        composeRule.onNodeWithTag("search_input").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_categories").performClick()
        composeRule.onNodeWithTag("category_card_systemui").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_installed").performClick()
        composeRule.onNodeWithTag("installed_add_manual_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_downloads").performClick()
        composeRule.onNodeWithText("No Downloads Yet").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.onNodeWithTag("theme_light").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_restore_defaults_button").assertIsDisplayed()
    }

    @Test
    fun moduleDetailDistinguishesDirectZipFromGithubIndex() {
        composeRule.setContent {
            KsuStoreShell(
                state = sampleState(),
                evaluateCompatibility = ::stubCompat,
                initialSelectedModuleKey = "1::zip_mod"
            )
        }
        composeRule.onNodeWithTag("detail_download_button").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_track_button").assertIsDisplayed()
    }

    @Test
    fun moduleDetailShowsOpenReleasesForGithubIndexEntry() {
        composeRule.setContent {
            KsuStoreShell(
                state = sampleState(),
                evaluateCompatibility = ::stubCompat,
                initialSelectedModuleKey = "1::gh_only"
            )
        }
        composeRule.onNodeWithTag("detail_open_releases_button").assertIsDisplayed()
    }

    @Test
    fun bottomBarDoesNotOverlapScrolledContent() {
        val base = sampleState()
        val manyModules = (1..12).map { i ->
            val padded = i.toString().padStart(2, '0')
            base.modules.first().copy(
                compositeKey = "1::m$padded",
                id = "m$padded",
                name = "Module $padded"
            )
        }
        composeRule.setContent {
            KsuStoreShell(
                state = base.copy(modules = manyModules),
                evaluateCompatibility = ::stubCompat,
                initialDestination = MainDestination.EXPLORE
            )
        }

        val pillBounds = composeRule.onNodeWithTag("bottom_nav_pill").getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_list")
            .performScrollToNode(hasTestTag("module_card_m12"))

        val lastCard = composeRule.onNodeWithTag("module_card_m12")
        lastCard.assertIsDisplayed()
        val lastCardBounds = lastCard.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected last scrolled card bottom (${lastCardBounds.bottom}) <= bottom nav pill top (${pillBounds.top})",
            lastCardBounds.bottom <= pillBounds.top + 1.dp
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h1000dp-xhdpi")
    fun tabletLayoutShowsNavigationRailAndHidesBottomPill() {
        composeRule.setContent {
            KsuStoreShell(
                state = sampleState(),
                evaluateCompatibility = ::stubCompat
            )
        }
        composeRule.onNodeWithTag("tablet_nav_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_pill").assertDoesNotExist()
        listOf("rail_home", "rail_explore", "rail_categories", "rail_installed", "rail_downloads", "rail_settings").forEach { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }
    }

    @Test
    fun defaultRepositoriesExcludeFaultyIzzyOnDroidLink() {
        val urls = com.example.data.DefaultRepositories.entries.map { it.url }
        assertTrue(
            "Faulty apt.izzysoft.de link must be removed",
            urls.none { it.contains("apt.izzysoft.de") }
        )
        assertTrue(
            "Deprecated list should clean up existing apt.izzysoft.de rows",
            com.example.data.DefaultRepositories.deprecatedUrls.any { it.contains("apt.izzysoft.de") }
        )
        assertTrue("Expected at least 3 working starter repos", urls.size >= 3)
    }

    @Test
    fun settingsThemeStyleDropdownShowsExactRequestedOptions() {
        val selected = mutableListOf<com.example.data.model.UiThemeStyle>()
        composeRule.setContent {
            KsuStoreShell(
                state = sampleState(),
                initialDestination = MainDestination.SETTINGS,
                evaluateCompatibility = ::stubCompat,
                onUiThemeStyleChange = { selected.add(it) }
            )
        }

        val dropdown = composeRule.onNodeWithTag("theme_style_dropdown")
        dropdown.assertIsDisplayed()
        dropdown.performClick()

        composeRule.onNodeWithTag("theme_style_option_one_ui").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_style_option_pixel").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_style_option_liquid_glass").assertIsDisplayed()

        composeRule.onNodeWithText("One UI").assertIsDisplayed()
        composeRule.onNodeWithText("pixel").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_style_option_one_ui").performClick()

        assertTrue("Expected ONE_UI to be selected, got $selected", selected.lastOrNull() == com.example.data.model.UiThemeStyle.ONE_UI)
    }

    @Test
    fun themeContrastIsReadableAcrossAllStylesAndModes() {
        val pairs = mutableListOf<Triple<String, androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>>()
        composeRule.setContent {
            for (style in com.example.data.model.UiThemeStyle.entries) {
                for (mode in listOf(ThemeMode.DARK, ThemeMode.LIGHT)) {
                    com.example.ui.theme.KsuStoreTheme(
                        themeMode = mode,
                        uiThemeStyle = style,
                        dynamicColor = false
                    ) {
                        val bg = androidx.compose.material3.MaterialTheme.colorScheme.background
                        val rootContent = androidx.compose.material3.LocalContentColor.current
                        pairs.add(Triple("${style.label}/$mode root", rootContent, bg))
                        com.example.ui.components.GlassSurface {
                            val cardContent = androidx.compose.material3.LocalContentColor.current
                            val cardSurface = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow
                            pairs.add(Triple("${style.label}/$mode card", cardContent, cardSurface))
                        }
                        assertTrue(
                            "Expected opaque surfaceContainerHigh for ${style.label}/$mode",
                            androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh.alpha == 1f
                        )
                    }
                }
            }
        }
        composeRule.runOnIdle {
            for ((label, fg, bg) in pairs) {
                assertTrue("Text color unspecified for $label", fg != androidx.compose.ui.graphics.Color.Unspecified)
                val diff = kotlin.math.abs(fg.red - bg.red) + kotlin.math.abs(fg.green - bg.green) + kotlin.math.abs(fg.blue - bg.blue)
                assertTrue("Expected high contrast for $label (fg=$fg, bg=$bg, diff=$diff)", diff > 1.2f)
            }
        }
    }
}
