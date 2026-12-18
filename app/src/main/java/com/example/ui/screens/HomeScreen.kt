package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CompatibilityReport
import com.example.data.model.DeviceProfile
import com.example.data.model.ModuleItem
import com.example.ui.components.EmptyIllustrationCard
import com.example.ui.components.FeaturedModuleTile
import com.example.ui.components.GlassSurface
import com.example.ui.components.KsuSearchBar
import com.example.ui.components.ModuleListCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.glassPillBorder
import com.example.ui.viewmodel.StoreUiState

@Composable
fun HomeScreen(
    state: StoreUiState,
    evaluateCompatibility: (ModuleItem) -> CompatibilityReport,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmitJump: () -> Unit,
    onModuleClick: (ModuleItem) -> Unit,
    onToggleFavorite: (ModuleItem) -> Unit,
    onAddRepository: () -> Unit,
    onRefreshAll: () -> Unit,
    onExploreAll: () -> Unit,
    onOpenSettings: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    modifier: Modifier = Modifier
) {
    val featured = remember(state.modules) { state.modules.filter { it.isFeatured } }
    val popular = remember(state.modules) { state.modules.filter { it.isPopular } }
    val recommended = remember(state.modules) { state.modules.filter { it.isRecommended } }
    val recentlyUpdated = remember(state.modules) {
        state.modules
            .filter { it.updatedAtEpoch != null }
            .sortedByDescending { it.updatedAtEpoch }
            .take(10)
    }
    val newReleases = remember(state.modules) {
        val dated = state.modules.filter { it.updatedAtEpoch != null }.sortedByDescending { it.updatedAtEpoch }
        if (dated.isNotEmpty()) dated.take(6) else state.modules.take(6)
    }
    val recentlyViewed = remember(state.modules, state.recentlyViewedKeys) {
        val map = state.modules.associateBy { it.compositeKey }
        state.recentlyViewedKeys.mapNotNull { map[it] }.take(8)
    }

    val searchMatches = remember(state.modules, state.searchQuery) {
        val q = state.searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else state.modules.filter { m ->
            m.name.lowercase().contains(q) ||
                m.id.lowercase().contains(q) ||
                (m.developer?.lowercase()?.contains(q) == true) ||
                (m.description?.lowercase()?.contains(q) == true) ||
                m.repoName.lowercase().contains(q)
        }.take(8)
    }

    val failedRepos = remember(state.repositories) { state.repositories.filter { it.lastError != null } }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Banner
            item(key = "hero") {
                HeroBannerCard(
                    repoCount = state.repositories.size,
                    moduleCount = state.modules.size,
                    isRefreshing = state.isGlobalRefreshing,
                    onAddRepo = onAddRepository,
                    onRefreshAll = onRefreshAll
                )
            }

            // Refresh indicator
            item(key = "refresh_bar") {
                AnimatedVisibility(visible = state.isGlobalRefreshing, enter = fadeIn(), exit = fadeOut()) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            // Search bar
            item(key = "home_search") {
                KsuSearchBar(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Search modules across repositories…"
                )
            }

            // Live search preview directly on Home
            if (state.searchQuery.isNotBlank()) {
                item(key = "search_header") {
                    SectionHeader(
                        title = "Search Results",
                        subtitle = "${searchMatches.size} match(es)",
                        actionLabel = "Open Explore",
                        onAction = onSearchSubmitJump
                    )
                }
                if (searchMatches.isEmpty()) {
                    item(key = "search_empty") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No modules match \"${state.searchQuery}\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(searchMatches, key = { "hs_${it.compositeKey}" }) { module ->
                        ModuleListCard(
                            module = module,
                            compatibility = evaluateCompatibility(module).overall,
                            onClick = { onModuleClick(module) },
                            onToggleFavorite = { onToggleFavorite(module) }
                        )
                    }
                }
            }

            // Error banner if any repository failed to refresh
            if (failedRepos.isNotEmpty()) {
                item(key = "repo_error_banner") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${failedRepos.size} repository(ies) failed to refresh",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = failedRepos.first().lastError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FilledTonalButton(onClick = onOpenSettings) {
                                Text("Manage")
                            }
                        }
                    }
                }
            }

            // Device snapshot card
            state.deviceProfile?.let { profile ->
                item(key = "device_snapshot") {
                    DeviceSnapshotCard(profile = profile)
                }
            }

            // Skeleton while loading first refresh
            if (state.isGlobalRefreshing && state.modules.isEmpty()) {
                items(3) { ShimmerSkeletonCard() }
            }

            // Honest empty state when no repositories are connected
            if (state.repositories.isEmpty() && !state.isGlobalRefreshing) {
                item(key = "empty_repos") {
                    EmptyIllustrationCard(
                        imageRes = R.drawable.img_empty_repos,
                        title = "No Repositories Added",
                        body = "KSU Store is completely serverless and never bundles fake modules. Add any HTTPS GitHub raw JSON repository URL to discover, verify, and download real KernelSU and KernelSU Next modules.",
                        primaryActionLabel = "Add Repository URL",
                        onPrimaryAction = onAddRepository,
                        secondaryActionLabel = "Open Repository Manager",
                        onSecondaryAction = onOpenSettings
                    )
                }
            }

            // Repo-supplied sections (only displayed when real data exists!)
            if (state.searchQuery.isBlank() && state.modules.isNotEmpty()) {
                if (recentlyViewed.isNotEmpty()) {
                    item(key = "recent_viewed_header") {
                        SectionHeader(title = "Recently Viewed")
                    }
                    item(key = "recent_viewed_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentlyViewed, key = { "rv_${it.compositeKey}" }) { module ->
                                FeaturedModuleTile(
                                    module = module,
                                    compatibility = evaluateCompatibility(module).overall,
                                    onClick = { onModuleClick(module) }
                                )
                            }
                        }
                    }
                }

                if (featured.isNotEmpty()) {
                    item(key = "featured_header") {
                        SectionHeader(
                            title = "Featured Modules",
                            subtitle = "Marked featured by connected repositories"
                        )
                    }
                    item(key = "featured_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(featured, key = { "ft_${it.compositeKey}" }) { module ->
                                FeaturedModuleTile(
                                    module = module,
                                    compatibility = evaluateCompatibility(module).overall,
                                    onClick = { onModuleClick(module) }
                                )
                            }
                        }
                    }
                }

                if (recentlyUpdated.isNotEmpty()) {
                    item(key = "updated_header") {
                        SectionHeader(
                            title = "Recently Updated",
                            subtitle = "Sorted by repository updated_at timestamp",
                            actionLabel = "See All",
                            onAction = onExploreAll
                        )
                    }
                    items(recentlyUpdated.take(5), key = { "ru_${it.compositeKey}" }) { module ->
                        ModuleListCard(
                            module = module,
                            compatibility = evaluateCompatibility(module).overall,
                            onClick = { onModuleClick(module) },
                            onToggleFavorite = { onToggleFavorite(module) }
                        )
                    }
                }

                if (popular.isNotEmpty()) {
                    item(key = "popular_header") {
                        SectionHeader(
                            title = "Popular Modules",
                            subtitle = "Flagged popular by repository manifests"
                        )
                    }
                    item(key = "popular_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(popular, key = { "pop_${it.compositeKey}" }) { module ->
                                FeaturedModuleTile(
                                    module = module,
                                    compatibility = evaluateCompatibility(module).overall,
                                    onClick = { onModuleClick(module) }
                                )
                            }
                        }
                    }
                }

                if (recommended.isNotEmpty()) {
                    item(key = "recommended_header") {
                        SectionHeader(
                            title = "Recommended",
                            subtitle = "Highlighted by repository maintainers"
                        )
                    }
                    items(recommended.take(5), key = { "rec_${it.compositeKey}" }) { module ->
                        ModuleListCard(
                            module = module,
                            compatibility = evaluateCompatibility(module).overall,
                            onClick = { onModuleClick(module) },
                            onToggleFavorite = { onToggleFavorite(module) }
                        )
                    }
                }

                item(key = "new_releases_header") {
                    SectionHeader(
                        title = "New Releases & Catalog",
                        subtitle = "All modules loaded from your connected sources",
                        actionLabel = "Explore All",
                        onAction = onExploreAll
                    )
                }
                items(newReleases, key = { "nr_${it.compositeKey}" }) { module ->
                    ModuleListCard(
                        module = module,
                        compatibility = evaluateCompatibility(module).overall,
                        onClick = { onModuleClick(module) },
                        onToggleFavorite = { onToggleFavorite(module) }
                    )
                }
            }

            // Security trust footer
            item(key = "security_note") {
                GlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "No auto-flashing · No script execution · SHA-256 verification before handoff to your KernelSU manager.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(4.dp)) }
        }
    }
}

@Composable
private fun HeroBannerCard(
    repoCount: Int,
    moduleCount: Int,
    isRefreshing: Boolean,
    onAddRepo: () -> Unit,
    onRefreshAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .border(1.dp, glassPillBorder(), RoundedCornerShape(30.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_ksu),
            contentDescription = "KSU Store banner art",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xEE091117),
                            Color(0xCC091117),
                            Color(0x44091117)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "KSU Store",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Root customisation, made simple.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD1EAE1)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "$repoCount repo(s) · $moduleCount module(s) indexed locally",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF7BFFCA)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAddRepo,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF5CE6AA),
                        contentColor = Color(0xFF003824)
                    ),
                    modifier = Modifier.testTag("hero_add_repo_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Add Repo")
                }
                if (repoCount > 0) {
                    FilledTonalButton(
                        onClick = onRefreshAll,
                        enabled = !isRefreshing,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0x33FFFFFF),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("hero_refresh_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Sync")
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceSnapshotCard(profile: DeviceProfile) {
    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        cornerRadius = 24.dp,
        elevated = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.DeveloperBoard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text("Detected Environment", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.weight(1f))
                Text(
                    text = profile.primaryAbi,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EnvPill(
                    label = "Android ${profile.androidVersion} · API ${profile.sdkInt}",
                    modifier = Modifier.weight(1f)
                )
                EnvPill(
                    label = when {
                        profile.kernelSuNextManager.installed ->
                            "KSU Next ${profile.kernelSuNextManager.versionName ?: "installed"}"
                        profile.kernelSuManager.installed ->
                            "KernelSU ${profile.kernelSuManager.versionName ?: "installed"}"
                        else -> "No KSU Manager detected"
                    },
                    highlighted = profile.hasAnyKernelSuManager,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EnvPill(
    label: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (highlighted) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
