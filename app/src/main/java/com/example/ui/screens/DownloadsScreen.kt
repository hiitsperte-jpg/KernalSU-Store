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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DownloadRecord
import com.example.data.model.DownloadStatus
import com.example.data.model.VerificationStatus
import com.example.data.security.SecurityUtils
import com.example.ui.components.EmptyIllustrationCard
import com.example.ui.components.OpenWithManagerDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.components.verificationColors
import com.example.ui.viewmodel.StoreUiState

@Composable
fun DownloadsScreen(
    state: StoreUiState,
    onCancel: (Long) -> Unit,
    onRetry: (DownloadRecord) -> Unit,
    onDelete: (DownloadRecord) -> Unit,
    onShare: (DownloadRecord) -> Unit,
    onOpenWithPackage: (DownloadRecord, String?) -> Unit,
    onClearHistory: (deleteFiles: Boolean) -> Unit,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    modifier: Modifier = Modifier
) {
    var pendingOpenRecord by remember { mutableStateOf<DownloadRecord?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val active = remember(state.downloads) {
        state.downloads.filter {
            it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.VERIFYING
        }
    }
    val completed = remember(state.downloads) {
        state.downloads.filter { it.status == DownloadStatus.COMPLETED }
    }
    val failed = remember(state.downloads) {
        state.downloads.filter { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED }
    }

    pendingOpenRecord?.let { record ->
        OpenWithManagerDialog(
            deviceProfile = state.deviceProfile,
            onSelectPackage = { pkg ->
                pendingOpenRecord = null
                onOpenWithPackage(record, pkg)
            },
            onDismiss = { pendingOpenRecord = null }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Download History") },
            text = { Text("Remove history records only, or also delete saved ZIP files from KSU Store storage?") },
            confirmButton = {
                Button(onClick = {
                    showClearDialog = false
                    onClearHistory(true)
                }) { Text("Clear + Delete Files") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showClearDialog = false
                        onClearHistory(false)
                    }) { Text("History Only") }
                    TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (completed.isNotEmpty() || failed.isNotEmpty()) {
                item(key = "clear_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${state.downloads.size} item(s)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("downloads_clear_history_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear History")
                        }
                    }
                }
            }

            if (state.downloads.isEmpty()) {
                item(key = "downloads_empty") {
                    EmptyIllustrationCard(
                        imageRes = R.drawable.img_verify_shield,
                        title = "No Downloads Yet",
                        body = "Downloaded module ZIPs will appear here with real-time progress, ZIP archive integrity checks, SHA-256 verification status, and direct handoff to your KernelSU manager."
                    )
                }
            }

            if (active.isNotEmpty()) {
                item(key = "active_hdr") {
                    SectionHeader(title = "Active Downloads", subtitle = "${active.size} in progress")
                }
                items(active, key = { "dl_a_${it.id}" }) { record ->
                    DownloadItemCard(
                        record = record,
                        onCancel = { onCancel(record.id) },
                        onRetry = { onRetry(record) },
                        onDelete = { onDelete(record) },
                        onShare = { onShare(record) },
                        onOpen = { pendingOpenRecord = record }
                    )
                }
            }

            if (failed.isNotEmpty()) {
                item(key = "failed_hdr") {
                    SectionHeader(title = "Failed & Cancelled", subtitle = "${failed.size} item(s)")
                }
                items(failed, key = { "dl_f_${it.id}" }) { record ->
                    DownloadItemCard(
                        record = record,
                        onCancel = { onCancel(record.id) },
                        onRetry = { onRetry(record) },
                        onDelete = { onDelete(record) },
                        onShare = { onShare(record) },
                        onOpen = { pendingOpenRecord = record }
                    )
                }
            }

            if (completed.isNotEmpty()) {
                item(key = "completed_hdr") {
                    SectionHeader(title = "Completed", subtitle = "${completed.size} downloaded ZIP(s)")
                }
                items(completed, key = { "dl_c_${it.id}" }) { record ->
                    DownloadItemCard(
                        record = record,
                        onCancel = { onCancel(record.id) },
                        onRetry = { onRetry(record) },
                        onDelete = { onDelete(record) },
                        onShare = { onShare(record) },
                        onOpen = { pendingOpenRecord = record }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun DownloadItemCard(
    record: DownloadRecord,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit
) {
    com.example.ui.components.GlassSurface(
        shape = RoundedCornerShape(24.dp),
        cornerRadius = 24.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_card_${record.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.moduleName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildString {
                            record.moduleVersion?.let { append("v${it.removePrefix("v")} · ") }
                            append(record.repoName)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        record.fileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (record.status != DownloadStatus.DOWNLOADING && record.status != DownloadStatus.VERIFYING) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete download", modifier = Modifier.size(20.dp))
                    }
                }
            }

            when (record.status) {
                DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.VERIFYING -> {
                    Text(
                        text = if (record.status == DownloadStatus.VERIFYING) {
                            "Verifying SHA-256 & ZIP structure…"
                        } else {
                            "${record.status.label} · ${SecurityUtils.formatBytes(record.bytesDownloaded)}" +
                                if (record.fileSizeBytes > 0) " / ${SecurityUtils.formatBytes(record.fileSizeBytes)}" else ""
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (record.fileSizeBytes > 0 && record.status == DownloadStatus.DOWNLOADING) {
                        LinearProgressIndicator(
                            progress = { record.progressFraction },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
                    }
                    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }

                DownloadStatus.COMPLETED -> {
                    val (vFg, vBg) = verificationColors(record.verificationStatus)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            label = record.verificationStatus.label,
                            foreground = vFg,
                            background = vBg,
                            icon = when (record.verificationStatus) {
                                VerificationStatus.VERIFIED -> Icons.Rounded.VerifiedUser
                                VerificationStatus.MISMATCH, VerificationStatus.ERROR -> Icons.Rounded.WarningAmber
                                else -> Icons.Rounded.CheckCircle
                            }
                        )
                        Text(
                            SecurityUtils.formatBytes(record.fileSizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    record.zipValidationMessage?.let { zipMsg ->
                        Text(
                            zipMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (record.zipValid == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    record.errorMessage?.let { err ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(
                                err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpen,
                            enabled = record.verificationStatus != VerificationStatus.MISMATCH && record.zipValid != false,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Open in Manager")
                        }
                        FilledTonalButton(onClick = onShare) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share ZIP", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            record.errorMessage ?: record.status.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry Download")
                    }
                }
            }

            Text(
                text = "Downloaded: ${formatTimestamp(record.completedAt ?: record.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}
