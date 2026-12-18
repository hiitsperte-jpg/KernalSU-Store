package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.RepositoryInfo
import com.example.data.model.ThemeMode
import com.example.data.model.UiThemeStyle
import com.example.data.security.SecurityUtils
import com.example.ui.components.TrustBadge
import com.example.ui.components.formatTimestamp
import com.example.ui.viewmodel.StoreUiState

private const val EXAMPLE_SCHEMA_JSON = """{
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
      "sha256": "EXPECTED_SHA256",
      "github": "https://github.com/example/module",
      "android": "Android 14+",
      "architectures": ["arm64-v8a"],
      "kernelsu": true,
      "kernelsu_next": true,
      "changelog": "Initial release"
    }
  ]
}"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: StoreUiState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onUiThemeStyleChange: (UiThemeStyle) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onAutoRefreshChange: (Boolean) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onDownloadLocationSelected: (treeUri: String?, label: String) -> Unit,
    onAddRepository: () -> Unit,
    onRestoreDefaults: () -> Unit,
    onRefreshRepository: (Long) -> Unit,
    onRefreshAll: () -> Unit,
    onToggleRepoEnabled: (Long, Boolean) -> Unit,
    onRemoveRepository: (RepositoryInfo) -> Unit,
    onClearDownloadedFiles: () -> Unit,
    onShowMessage: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var showSchemaDialog by remember { mutableStateOf(false) }
    var showLicencesDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Persistable permission may not be granted on all providers
            }
            val label = uri.lastPathSegment?.substringAfter(':')?.ifBlank { null } ?: "Custom Folder"
            onDownloadLocationSelected(uri.toString(), label)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationsChange(granted)
        if (!granted) {
            onShowMessage("Notification permission denied. Enable in system settings for download alerts.")
        }
    }

    if (showSchemaDialog) {
        AlertDialog(
            onDismissRequest = { showSchemaDialog = false },
            title = { Text("Repository JSON Schema") },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        EXAMPLE_SCHEMA_JSON,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(EXAMPLE_SCHEMA_JSON))
                    onShowMessage("Example JSON schema copied.")
                    showSchemaDialog = false
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSchemaDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About KSU Store") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("KSU Store v1.0", style = MaterialTheme.typography.titleSmall)
                    Text("Root customisation, made simple.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "A native, serverless Android marketplace for discovering, verifying, and downloading KernelSU and KernelSU Next modules directly from GitHub and HTTPS JSON repositories.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Device: ${state.deviceProfile?.manufacturer.orEmpty()} ${state.deviceProfile?.deviceModel.orEmpty()}\nKernel: ${state.deviceProfile?.kernelVersion ?: "Unknown"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Security") },
            text = {
                Text(
                    "• No backend server, accounts, analytics, or tracking.\n" +
                        "• Requests go directly from your device to repository URLs you add.\n" +
                        "• HTTPS is strictly enforced by Android network security config.\n" +
                        "• Downloaded ZIPs are SHA-256 hashed and checked for safe ZIP structure.\n" +
                        "• KSU Store never extracts scripts, requests root access, or silently flashes modules.\n" +
                        "• All data (repos, downloads, favourites, manual tracking) stays locally in Room & DataStore.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") } }
        )
    }

    if (showLicencesDialog) {
        AlertDialog(
            onDismissRequest = { showLicencesDialog = false },
            title = { Text("Open-Source Licences") },
            text = {
                Text(
                    "• Kotlin & Coroutines — Apache License 2.0\n" +
                        "• Jetpack Compose, Material 3, Room, DataStore, Navigation — Apache License 2.0\n" +
                        "• OkHttp & Okio — Apache License 2.0\n" +
                        "• Coil Image Loader — Apache License 2.0\n" +
                        "• Moshi — Apache License 2.0\n" +
                        "• Plus Jakarta Sans & JetBrains Mono — SIL Open Font License 1.1",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { TextButton(onClick = { showLicencesDialog = false }) { Text("Close") } }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance
            item(key = "appearance") {
                var styleMenuExpanded by remember { mutableStateOf(false) }

                SettingsGroupCard(title = "Appearance", icon = Icons.Rounded.Palette) {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    ExposedDropdownMenuBox(
                        expanded = styleMenuExpanded,
                        onExpandedChange = { styleMenuExpanded = it },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = state.preferences.uiThemeStyle.label,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            supportingText = {
                                Text(
                                    text = state.preferences.uiThemeStyle.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = styleMenuExpanded)
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTrailingIconColor = MaterialTheme.colorScheme.primary,
                                unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("theme_style_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = styleMenuExpanded,
                            onDismissRequest = { styleMenuExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            UiThemeStyle.entries.forEach { style ->
                                val selected = state.preferences.uiThemeStyle == style
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = style.label,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = style.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onUiThemeStyleChange(style)
                                        styleMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("theme_style_option_${style.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Text("Colour Mode", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = state.preferences.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        state.preferences.uiThemeStyle != UiThemeStyle.ONE_UI
                    ) {
                        SettingsSwitchRow(
                            title = "Dynamic Wallpaper Colours",
                            subtitle = "Use Android Material You wallpaper palette",
                            checked = state.preferences.dynamicColors,
                            onCheckedChange = onDynamicColorsChange
                        )
                    }
                }
            }

            // Repository Manager
            item(key = "repos_header") {
                SettingsGroupCard(title = "Repository Manager", icon = Icons.Rounded.Code) {
                    Text(
                        "Manage GitHub raw and HTTPS JSON manifests. KSU Store never pretends a failed refresh succeeded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onAddRepository,
                            modifier = Modifier.weight(1f).testTag("settings_add_repo_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add URL")
                        }
                        if (state.repositories.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = onRefreshAll,
                                enabled = !state.isGlobalRefreshing
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sync All")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onRestoreDefaults,
                            modifier = Modifier.weight(1f).testTag("settings_restore_defaults_button")
                        ) {
                            Text("Add Default Repos")
                        }
                        OutlinedButton(
                            onClick = { showSchemaDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("JSON Format")
                        }
                    }
                    SettingsSwitchRow(
                        title = "Auto-Refresh on Launch",
                        subtitle = "Fetch enabled repositories when opening KSU Store",
                        checked = state.preferences.autoRefreshOnLaunch,
                        onCheckedChange = onAutoRefreshChange
                    )
                }
            }

            items(state.repositories, key = { "repo_mgr_${it.id}" }) { repo ->
                RepositoryManagerCard(
                    repo = repo,
                    onRefresh = { onRefreshRepository(repo.id) },
                    onToggleEnabled = { onToggleRepoEnabled(repo.id, it) },
                    onRemove = { onRemoveRepository(repo) }
                )
            }

            // Downloads & Notifications
            item(key = "downloads_settings") {
                SettingsGroupCard(title = "Downloads & Alerts", icon = Icons.Rounded.FolderOpen) {
                    Text("Default Download Location", style = MaterialTheme.typography.titleSmall)
                    Text(
                        state.preferences.downloadLocationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { folderPicker.launch(null) }) {
                            Text("Choose Folder")
                        }
                        if (state.preferences.downloadTreeUri != null) {
                            TextButton(onClick = {
                                onDownloadLocationSelected(null, "App Downloads (Private + Shareable)")
                            }) {
                                Text("Reset Default")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(
                        title = "Download Notifications",
                        subtitle = "Notify when downloads finish or fail verification",
                        checked = state.preferences.notificationsEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onNotificationsChange(true)
                                } else {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onNotificationsChange(wantEnable)
                            }
                        }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            "HTTPS-only repository policy is strictly enforced by Android network configuration.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Storage management
            item(key = "storage") {
                SettingsGroupCard(title = "Storage Management", icon = Icons.Rounded.Storage) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Downloaded Module ZIPs", style = MaterialTheme.typography.titleSmall)
                            Text(
                                SecurityUtils.formatBytes(state.storageUsedBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(onClick = onClearDownloadedFiles) {
                            Text("Clear Files")
                        }
                    }
                }
            }

            // About / Privacy / Licences
            item(key = "info") {
                SettingsGroupCard(title = "About & Legal", icon = Icons.Rounded.Info) {
                    InfoRowButton("About KSU Store", Icons.Rounded.Info) { showAboutDialog = true }
                    InfoRowButton("Privacy & Security Information", Icons.Rounded.Policy) { showPrivacyDialog = true }
                    InfoRowButton("Open-Source Licences", Icons.Rounded.Notifications) { showLicencesDialog = true }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun RepositoryManagerCard(
    repo: RepositoryInfo,
    onRefresh: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    com.example.ui.components.GlassSurface(
        shape = RoundedCornerShape(22.dp),
        cornerRadius = 22.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repo_card_${repo.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(repo.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    repo.owner?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = repo.isEnabled, onCheckedChange = onToggleEnabled)
            }
            Text(
                repo.url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TrustBadge(repo.trustLevel)
                Text(
                    "${repo.moduleCount} module(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                "Last refreshed: ${formatTimestamp(repo.lastRefreshedAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            repo.lastError?.let { err ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        "Error: $err",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (repo.isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                } else {
                    TextButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh")
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove repository", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    com.example.ui.components.GlassSurface(
        shape = RoundedCornerShape(26.dp),
        cornerRadius = 26.dp,
        elevated = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRowButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
