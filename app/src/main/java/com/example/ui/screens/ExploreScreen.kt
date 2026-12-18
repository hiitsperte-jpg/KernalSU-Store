package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CompatibilityReport
import com.example.data.model.CompatibilityStatus
import com.example.data.model.ExploreSort
import com.example.data.model.ModuleCategory
import com.example.data.model.ModuleItem
import com.example.ui.components.EmptyIllustrationCard
import com.example.ui.components.KsuSearchBar
import com.example.ui.components.ModuleListCard
import com.example.ui.viewmodel.StoreUiState

@Composable
fun ExploreScreen(
    state: StoreUiState,
    evaluateCompatibility: (ModuleItem) -> CompatibilityReport,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (ModuleCategory?) -> Unit,
    onSelectRepo: (Long?) -> Unit,
    onSelectCompat: (CompatibilityStatus?) -> Unit,
    onSelectSort: (ExploreSort) -> Unit,
    onToggleFavoritesOnly: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onModuleClick: (ModuleItem) -> Unit,
    onToggleFavorite: (ModuleItem) -> Unit,
    onAddRepository: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    modifier: Modifier = Modifier
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val filtered = remember(
        state.modules,
        state.searchQuery,
        state.selectedCategory,
        state.selectedRepoId,
        state.selectedCompatibilityFilter,
        state.exploreSort,
        state.favoritesOnly,
        state.deviceProfile
    ) {
        val q = state.searchQuery.trim().lowercase()
        val list = state.modules.filter { module ->
            val matchesQuery = q.isEmpty() ||
                module.name.lowercase().contains(q) ||
                module.id.lowercase().contains(q) ||
                (module.developer?.lowercase()?.contains(q) == true) ||
                (module.description?.lowercase()?.contains(q) == true) ||
                module.repoName.lowercase().contains(q) ||
                (module.categoryRaw?.lowercase()?.contains(q) == true)

            val matchesCategory = state.selectedCategory == null || module.matchedCategory == state.selectedCategory
            val matchesRepo = state.selectedRepoId == null || module.repoId == state.selectedRepoId
            val matchesFav = !state.favoritesOnly || module.isFavorite
            val matchesCompat = state.selectedCompatibilityFilter == null ||
                evaluateCompatibility(module).overall == state.selectedCompatibilityFilter

            matchesQuery && matchesCategory && matchesRepo && matchesFav && matchesCompat
        }

        when (state.exploreSort) {
            ExploreSort.NAME_ASC -> list.sortedBy { it.name.lowercase() }
            ExploreSort.UPDATED_DESC -> list.sortedByDescending { it.updatedAtEpoch ?: 0L }
            ExploreSort.REPO -> list.sortedWith(compareBy({ it.repoName.lowercase() }, { it.name.lowercase() }))
        }
    }

    val hasActiveFilters = state.searchQuery.isNotBlank() ||
        state.selectedCategory != null ||
        state.selectedRepoId != null ||
        state.selectedCompatibilityFilter != null ||
        state.favoritesOnly

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp)
                .testTag("explore_list"),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "explore_search") {
                KsuSearchBar(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Search across ${state.repositories.size} repository(ies)…"
                )
            }

            // Quick filter chips
            item(key = "explore_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = state.favoritesOnly,
                            onClick = { onToggleFavoritesOnly(!state.favoritesOnly) },
                            label = { Text("Favourites") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    modifier = Modifier.height(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("filter_favorites_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.selectedCompatibilityFilter == CompatibilityStatus.COMPATIBLE,
                            onClick = {
                                onSelectCompat(
                                    if (state.selectedCompatibilityFilter == CompatibilityStatus.COMPATIBLE) null
                                    else CompatibilityStatus.COMPATIBLE
                                )
                            },
                            label = { Text("Compatible") },
                            modifier = Modifier.testTag("filter_compatible_chip")
                        )
                    }
                    items(state.repositories, key = { "repo_chip_${it.id}" }) { repo ->
                        FilterChip(
                            selected = state.selectedRepoId == repo.id,
                            onClick = {
                                onSelectRepo(if (state.selectedRepoId == repo.id) null else repo.id)
                            },
                            label = { Text(repo.name) }
                        )
                    }
                    if (state.selectedCategory != null) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { onSelectCategory(null) },
                                label = { Text(state.selectedCategory.shortName) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear category", modifier = Modifier.height(16.dp))
                                }
                            )
                        }
                    }
                }
            }

            // Sort bar + count
            item(key = "explore_sort_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${filtered.size} module(s)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (hasActiveFilters) {
                            TextButton(
                                onClick = onClearFilters,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Clear filters")
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { sortMenuExpanded = true }) {
                            Icon(Icons.Rounded.FilterList, contentDescription = null)
                            Spacer(Modifier.padding(horizontal = 3.dp))
                            Text(state.exploreSort.label)
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            ExploreSort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.label) },
                                    onClick = {
                                        onSelectSort(sort)
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (state.repositories.isEmpty()) {
                item(key = "explore_no_repos") {
                    EmptyIllustrationCard(
                        imageRes = R.drawable.img_empty_repos,
                        title = "Connect a Repository",
                        body = "Add an HTTPS GitHub raw JSON repository URL to search and explore KernelSU and KernelSU Next modules.",
                        primaryActionLabel = "Add Repository URL",
                        onPrimaryAction = onAddRepository
                    )
                }
            } else if (filtered.isEmpty()) {
                item(key = "explore_empty") {
                    EmptyIllustrationCard(
                        imageRes = R.drawable.img_empty_repos,
                        title = "No Matching Modules",
                        body = "No modules matched your current search or filters. Try clearing filters or refreshing your repositories.",
                        primaryActionLabel = if (hasActiveFilters) "Clear Filters" else "Add Repository",
                        onPrimaryAction = if (hasActiveFilters) onClearFilters else onAddRepository
                    )
                }
            } else {
                items(filtered, key = { it.compositeKey }) { module ->
                    ModuleListCard(
                        module = module,
                        compatibility = evaluateCompatibility(module).overall,
                        onClick = { onModuleClick(module) },
                        onToggleFavorite = { onToggleFavorite(module) }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}
