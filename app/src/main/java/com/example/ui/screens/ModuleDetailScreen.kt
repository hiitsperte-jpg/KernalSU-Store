package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CompatibilityReport
import com.example.data.model.DeviceProfile
import com.example.data.model.DownloadRecord
import com.example.data.model.DownloadStatus
import com.example.data.model.ModuleItem
import com.example.data.model.VerificationStatus
import com.example.data.security.SecurityUtils
import com.example.ui.components.CompatibilityBadge
import com.example.ui.components.ModuleIconBadge
import com.example.ui.components.OpenWithManagerDialog
import com.example.ui.components.TrustBadge
import com.example.ui.components.statusColors
import com.example.ui.components.verificationColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleDetailScreen(
    module: ModuleItem,
    compatibility: CompatibilityReport,
    deviceProfile: DeviceProfile?,
    latestDownload: DownloadRecord?,
    onBack: () -> Unit,
    onViewed: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: (Long) -> Unit,
    onTrackInstalled: () -> Unit,
    onUntrackInstalled: () -> Unit,
    onShareDownload: (DownloadRecord) -> Unit,
    onOpenDownloadWithPackage: (DownloadRecord, String?) -> Unit,
    onShowMessage: (String) -> Unit,
    contentBottomPadding: androidx.compose.ui.unit.Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var showManagerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(module.compositeKey) {
        onViewed()
    }

    if (showManagerDialog && latestDownload != null) {
        OpenWithManagerDialog(
            deviceProfile = deviceProfile,
            onSelectPackage = { pkg ->
                showManagerDialog = false
                onOpenDownloadWithPackage(latestDownload, pkg)
            },
            onDismiss = { showManagerDialog = false }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            title = {
                Text(
                    module.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("detail_favorite_button")
                ) {
                    Icon(
                        imageVector = if (module.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (module.isFavorite) "Remove from favourites" else "Add to favourites",
                        tint = if (module.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = contentBottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header card
                item(key = "header") {
                    com.example.ui.components.GlassSurface(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        elevated = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                ModuleIconBadge(
                                    iconUrl = module.iconUrl,
                                    category = module.matchedCategory,
                                    name = module.name,
                                    size = 72.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = module.name,
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Text(
                                        text = module.developer ?: "Developer not specified",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        module.version?.let {
                                            Text(
                                                text = "v${it.removePrefix("v")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        module.sizeBytes?.let {
                                            Text(
                                                text = SecurityUtils.formatBytes(it),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        module.license?.let {
                                            Text(
                                                text = it,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CompatibilityBadge(compatibility.overall)
                                TrustBadge(module.repoTrustLevel)
                            }
                            Spacer(Modifier.height(14.dp))
                            DetailActionBlock(
                                module = module,
                                latestDownload = latestDownload,
                                onDownload = onDownload,
                                onOpenReleases = {
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(module.preferredReleaseUrl)))
                                    } catch (_: Exception) {
                                        onShowMessage("Unable to open releases page.")
                                    }
                                },
                                onCancel = onCancelDownload,
                                onOpenManager = { showManagerDialog = true },
                                onShare = { latestDownload?.let(onShareDownload) },
                                onTrack = onTrackInstalled,
                                onUntrack = onUntrackInstalled
                            )
                        }
                    }
                }

                // Security / source warnings
                if (!module.hasChecksum || module.repoTrustLevel.isWarning || !SecurityUtils.isSameHost(module.repoUrl, module.downloadUrl) || module.hasDuplicateSources) {
                    item(key = "warnings") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        "Source & Verification Notices",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (!module.hasChecksum) {
                                    Text(
                                        "• This repository did not supply a valid SHA-256 checksum. Verify the file independently before flashing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (module.repoTrustLevel.isWarning) {
                                    Text(
                                        "• Source uses an unencrypted or untrusted URL format.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (!SecurityUtils.isSameHost(module.repoUrl, module.downloadUrl)) {
                                    Text(
                                        "• Download mirror host differs from the repository manifest host. Confirm you trust the download URL below.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (module.hasDuplicateSources) {
                                    Text(
                                        "• Duplicate module ID \"${module.id}\" detected across: ${module.duplicateRepoNames.joinToString(", ")}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Screenshots (only if repository supplied valid HTTPS/HTTP URLs)
                if (module.screenshots.isNotEmpty()) {
                    item(key = "screenshots") {
                        DetailSectionCard(title = "Screenshots") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(module.screenshots) { url ->
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "${module.name} screenshot",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(190.dp)
                                            .height(320.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                }
                            }
                        }
                    }
                }

                // Description
                if (!module.description.isNullOrBlank()) {
                    item(key = "description") {
                        DetailSectionCard(title = "About") {
                            Text(
                                text = module.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Compatibility Breakdown
                item(key = "compatibility") {
                    DetailSectionCard(title = "Device Compatibility") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            compatibility.checks.forEach { check ->
                                val (fg, bg) = statusColors(check.status)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = bg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(check.dimension, style = MaterialTheme.typography.titleSmall)
                                            Text(check.status.label, style = MaterialTheme.typography.labelMedium, color = fg)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Required: ${check.required}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "Detected: ${check.detected}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        check.note?.let {
                                            Text(
                                                it,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Metadata supplied by repository (only non-null values shown!)
                item(key = "specs") {
                    DetailSectionCard(title = "Module Metadata") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetaRow("Module ID", module.id, mono = true)
                            MetaRow("Repository", module.repoName)
                            module.categoryRaw?.let { MetaRow("Category", it) }
                            module.updatedAt?.let { MetaRow("Updated", it) }
                            module.androidCompat?.let { MetaRow("Android", it) }
                            module.kernelSuCompat?.let { MetaRow("KernelSU", if (it) "Supported" else "Not supported") }
                            module.kernelSuNextCompat?.let { MetaRow("KernelSU Next", if (it) "Supported" else "Not supported") }
                            if (module.architectures.isNotEmpty()) {
                                MetaRow("Architectures", module.architectures.joinToString(", "), mono = true)
                            }
                            if (module.dependencies.isNotEmpty()) {
                                MetaRow("Dependencies", module.dependencies.joinToString(", "))
                            }
                            MetaRow("Download Source", module.downloadUrl, mono = true)
                        }
                    }
                }

                // SHA-256 Checksum
                item(key = "sha256") {
                    DetailSectionCard(title = "SHA-256 Verification") {
                        if (module.hasChecksum) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = module.sha256.orEmpty(),
                                        style = com.example.ui.theme.MonoMetaStyle,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(module.sha256.orEmpty()))
                                        onShowMessage("SHA-256 checksum copied.")
                                    }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy SHA-256")
                                    }
                                }
                            }
                        } else {
                            Text(
                                "No SHA-256 checksum was provided by this repository.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Changelog
                if (!module.changelog.isNullOrBlank()) {
                    item(key = "changelog") {
                        DetailSectionCard(title = "Changelog") {
                            Text(module.changelog, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // Install / Removal instructions (only if supplied!)
                if (!module.installInstructions.isNullOrBlank()) {
                    item(key = "install_instructions") {
                        DetailSectionCard(title = "Installation Instructions") {
                            Text(module.installInstructions, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (!module.removalInstructions.isNullOrBlank()) {
                    item(key = "removal_instructions") {
                        DetailSectionCard(title = "Removal Instructions") {
                            Text(module.removalInstructions, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // GitHub Source
                module.githubUrl?.let { ghUrl ->
                    item(key = "github_source") {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ghUrl)))
                                } catch (_: Exception) {
                                    onShowMessage("Unable to open source URL.")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_github_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("View Source Repository")
                        }
                    }
                }

                item { Spacer(Modifier.height(18.dp)) }
            }
        }
    }
}

@Composable
private fun DetailActionBlock(
    module: ModuleItem,
    latestDownload: DownloadRecord?,
    onDownload: () -> Unit,
    onOpenReleases: () -> Unit,
    onCancel: (Long) -> Unit,
    onOpenManager: () -> Unit,
    onShare: () -> Unit,
    onTrack: () -> Unit,
    onUntrack: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (latestDownload?.status) {
            DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (latestDownload.status == DownloadStatus.VERIFYING) {
                                "Verifying SHA-256 & ZIP…"
                            } else {
                                "Downloading… ${SecurityUtils.formatBytes(latestDownload.bytesDownloaded)}" +
                                    if (latestDownload.fileSizeBytes > 0) " / ${SecurityUtils.formatBytes(latestDownload.fileSizeBytes)}" else ""
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (latestDownload.fileSizeBytes > 0 && latestDownload.status == DownloadStatus.DOWNLOADING) {
                        LinearProgressIndicator(
                            progress = { latestDownload.progressFraction },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
                    }
                    OutlinedButton(
                        onClick = { onCancel(latestDownload.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Cancel Download")
                    }
                }
            }

            DownloadStatus.COMPLETED -> {
                val (vFg, vBg) = verificationColors(latestDownload.verificationStatus)
                Surface(shape = RoundedCornerShape(14.dp), color = vBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (latestDownload.verificationStatus == VerificationStatus.VERIFIED) {
                                Icons.Rounded.VerifiedUser
                            } else if (latestDownload.verificationStatus == VerificationStatus.MISMATCH) {
                                Icons.Rounded.WarningAmber
                            } else {
                                Icons.Rounded.CheckCircle
                            },
                            contentDescription = null,
                            tint = vFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${latestDownload.verificationStatus.label} · ${SecurityUtils.formatBytes(latestDownload.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = vFg
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenManager,
                        enabled = latestDownload.verificationStatus != VerificationStatus.MISMATCH && latestDownload.zipValid != false,
                        modifier = Modifier.weight(1f).testTag("detail_open_manager_button")
                    ) {
                        Text("Open Manager")
                    }
                    FilledTonalButton(onClick = onShare, modifier = Modifier.testTag("detail_share_button")) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share ZIP", modifier = Modifier.size(18.dp))
                    }
                }
                OutlinedButton(
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download Again")
                }
            }

            else -> {
                if (module.isDirectZipDownload) {
                    Button(
                        onClick = onDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_download_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download ZIP")
                    }
                } else {
                    Button(
                        onClick = onOpenReleases,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_open_releases_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Releases Page")
                    }
                    Text(
                        "This repository index links to the module's GitHub repository rather than a direct ZIP asset.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Honest manual install tracking toggle
        OutlinedButton(
            onClick = { if (module.isManuallyTracked) onUntrack() else onTrack() },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("detail_track_button")
        ) {
            Icon(
                imageVector = if (module.isManuallyTracked) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (module.isManuallyTracked) "Manually Tracked (Tap to Remove)"
                else "Mark as Installed (Manual Tracking)"
            )
        }
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    com.example.ui.components.GlassSurface(
        shape = RoundedCornerShape(24.dp),
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String, mono: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = if (mono) com.example.ui.theme.MonoMetaStyle else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        HorizontalDivider(
            modifier = Modifier.padding(top = 6.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    }
}
