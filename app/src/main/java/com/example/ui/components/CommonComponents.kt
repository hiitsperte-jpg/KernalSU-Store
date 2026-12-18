package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CompatibilityStatus
import com.example.data.model.DeviceProfile
import com.example.data.model.ModuleCategory
import com.example.data.model.ModuleItem
import com.example.data.model.RepoTrustLevel
import com.example.data.model.VerificationStatus
import com.example.data.security.SecurityUtils
import com.example.ui.theme.StatusDangerRedDark
import com.example.ui.theme.StatusDangerRedLight
import com.example.ui.theme.StatusNeutralDark
import com.example.ui.theme.StatusNeutralLight
import com.example.ui.theme.StatusVerifiedGreenDark
import com.example.ui.theme.StatusVerifiedGreenLight
import com.example.ui.theme.StatusWarnAmberDark
import com.example.ui.theme.StatusWarnAmberLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun categoryIcon(category: ModuleCategory?): ImageVector {
    return when (category) {
        ModuleCategory.SYSTEMUI -> Icons.Rounded.Widgets
        ModuleCategory.BOOT_ANIMATIONS -> Icons.Rounded.Animation
        ModuleCategory.PERFORMANCE -> Icons.Rounded.Speed
        ModuleCategory.BATTERY -> Icons.Rounded.BatteryChargingFull
        ModuleCategory.AUDIO -> Icons.Rounded.GraphicEq
        ModuleCategory.FONTS_EMOJIS -> Icons.Rounded.TextFields
        ModuleCategory.STATUS_BAR -> Icons.Rounded.SignalCellularAlt
        ModuleCategory.QUICK_SETTINGS -> Icons.Rounded.Tune
        ModuleCategory.LOCKSCREEN -> Icons.Rounded.Lock
        ModuleCategory.PIXEL_UI -> Icons.Rounded.PhoneAndroid
        ModuleCategory.IOS_UI -> Icons.Rounded.PhoneIphone
        ModuleCategory.ONE_UI -> Icons.Rounded.Smartphone
        ModuleCategory.PRIVACY_SECURITY -> Icons.Rounded.Security
        ModuleCategory.DEVELOPER_TOOLS -> Icons.Rounded.Code
        null -> Icons.Rounded.Extension
    }
}

@Composable
fun statusColors(status: CompatibilityStatus): Pair<Color, Color> {
    val dark = com.example.ui.theme.LocalIsDarkTheme.current
    val fg = when (status) {
        CompatibilityStatus.COMPATIBLE -> if (dark) StatusVerifiedGreenDark else StatusVerifiedGreenLight
        CompatibilityStatus.POSSIBLY_COMPATIBLE -> if (dark) StatusWarnAmberDark else StatusWarnAmberLight
        CompatibilityStatus.INCOMPATIBLE -> if (dark) StatusDangerRedDark else StatusDangerRedLight
        CompatibilityStatus.UNKNOWN -> if (dark) StatusNeutralDark else StatusNeutralLight
    }
    return fg to fg.copy(alpha = if (dark) 0.16f else 0.12f)
}

@Composable
fun verificationColors(status: VerificationStatus): Pair<Color, Color> {
    val dark = com.example.ui.theme.LocalIsDarkTheme.current
    val fg = when (status) {
        VerificationStatus.VERIFIED -> if (dark) StatusVerifiedGreenDark else StatusVerifiedGreenLight
        VerificationStatus.MISMATCH, VerificationStatus.ERROR -> if (dark) StatusDangerRedDark else StatusDangerRedLight
        VerificationStatus.UNVERIFIED_NO_HASH -> if (dark) StatusWarnAmberDark else StatusWarnAmberLight
        VerificationStatus.PENDING -> if (dark) StatusNeutralDark else StatusNeutralLight
    }
    return fg to fg.copy(alpha = if (dark) 0.16f else 0.12f)
}

@Composable
fun ModuleIconBadge(
    iconUrl: String?,
    category: ModuleCategory?,
    name: String,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val containerBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.secondaryContainer
        )
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(containerBrush),
        contentAlignment = Alignment.Center
    ) {
        if (!iconUrl.isNullOrBlank()) {
            AsyncImage(
                model = iconUrl,
                contentDescription = "$name icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = "$name category icon",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    foreground: Color,
    background: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .border(0.75.dp, foreground.copy(alpha = 0.28f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CompatibilityBadge(
    status: CompatibilityStatus,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = statusColors(status)
    val icon = when (status) {
        CompatibilityStatus.COMPATIBLE -> Icons.Rounded.CheckCircle
        CompatibilityStatus.POSSIBLY_COMPATIBLE -> Icons.Rounded.WarningAmber
        CompatibilityStatus.INCOMPATIBLE -> Icons.Rounded.ErrorOutline
        CompatibilityStatus.UNKNOWN -> Icons.AutoMirrored.Rounded.HelpOutline
    }
    StatusPill(label = status.label, foreground = fg, background = bg, icon = icon, modifier = modifier)
}

@Composable
fun TrustBadge(
    trustLevel: RepoTrustLevel,
    modifier: Modifier = Modifier
) {
    val dark = com.example.ui.theme.LocalIsDarkTheme.current
    val fg = if (trustLevel.isWarning) {
        if (dark) StatusWarnAmberDark else StatusWarnAmberLight
    } else {
        if (dark) StatusVerifiedGreenDark else StatusVerifiedGreenLight
    }
    val bg = fg.copy(alpha = if (dark) 0.16f else 0.12f)
    val icon = if (trustLevel.isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.VerifiedUser
    StatusPill(label = trustLevel.label, foreground = fg, background = bg, icon = icon, modifier = modifier)
}

@Composable
fun KsuSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search modules, developers, repos…",
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        cornerRadius = 28.dp,
        elevated = true
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_input"),
            placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("search_clear_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                unfocusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                cursorColor = MaterialTheme.colorScheme.primary,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            )
        )
    }
}

@Composable
fun ModuleListCard(
    module: ModuleItem,
    compatibility: CompatibilityStatus,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("module_card_${module.id}"),
        shape = RoundedCornerShape(24.dp),
        cornerRadius = 24.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ModuleIconBadge(
                    iconUrl = module.iconUrl,
                    category = module.matchedCategory,
                    name = module.name,
                    size = 54.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = module.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        module.version?.let { ver ->
                            Text(
                                text = "v${ver.removePrefix("v")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(module.developer ?: "Developer unspecified")
                            append(" · ")
                            append(module.repoName)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!module.description.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = module.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("favorite_toggle_${module.id}")
                ) {
                    Icon(
                        imageVector = if (module.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (module.isFavorite) "Remove from favourites" else "Add to favourites",
                        tint = if (module.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompatibilityBadge(status = compatibility)
                if (module.hasChecksum) {
                    StatusPill(
                        label = "SHA-256",
                        foreground = MaterialTheme.colorScheme.secondary,
                        background = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        icon = Icons.Rounded.VerifiedUser
                    )
                }
                if (module.hasDuplicateSources) {
                    StatusPill(
                        label = "${module.duplicateRepoNames.size} repos",
                        foreground = MaterialTheme.colorScheme.tertiary,
                        background = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.50f),
                        icon = Icons.Rounded.CopyAll
                    )
                }
                module.sizeBytes?.let { bytes ->
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = SecurityUtils.formatBytes(bytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun FeaturedModuleTile(
    module: ModuleItem,
    compatibility: CompatibilityStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.width(248.dp),
        shape = RoundedCornerShape(26.dp),
        cornerRadius = 26.dp,
        elevated = true,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModuleIconBadge(
                    iconUrl = module.iconUrl,
                    category = module.matchedCategory,
                    name = module.name,
                    size = 46.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = module.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = module.version?.let { "v${it.removePrefix("v")}" } ?: module.repoName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = module.description ?: "No description provided by repository.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(34.dp)
            )
            Spacer(Modifier.height(10.dp))
            CompatibilityBadge(status = compatibility)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ShimmerSkeletonCard(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerLow
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(offset - 260f, 0f),
        end = Offset(offset, 180f)
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(base)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(brush))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth(0.55f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(brush))
                Box(Modifier.fillMaxWidth(0.38f).height(12.dp).clip(RoundedCornerShape(8.dp)).background(brush))
            }
        }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(8.dp)).background(brush))
        Box(Modifier.fillMaxWidth(0.75f).height(12.dp).clip(RoundedCornerShape(8.dp)).background(brush))
    }
}

@Composable
fun EmptyIllustrationCard(
    imageRes: Int,
    title: String,
    body: String,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        cornerRadius = 28.dp,
        elevated = true
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier.testTag("empty_primary_action")
                ) {
                    Text(primaryActionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onSecondaryAction) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}

@Composable
fun AddRepositoryDialog(
    isLoading: Boolean,
    error: String?,
    requireHttps: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Add Repository URL") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (requireHttps) {
                        "Paste an HTTPS GitHub raw JSON manifest URL (or a github.com blob link, which will be converted automatically)."
                    } else {
                        "HTTPS is recommended. Unencrypted HTTP repositories trigger warning indicators."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Manifest JSON URL") },
                    placeholder = { Text("https://raw.githubusercontent.com/user/repo/main/modules.json") },
                    singleLine = true,
                    enabled = !isLoading,
                    isError = error != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_repo_url_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Quick fill community repositories:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    com.example.data.DefaultRepositories.entries.forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isLoading) { urlInput = preset.url },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (error != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            "Fetching and validating manifest…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(urlInput.trim()) },
                enabled = !isLoading && urlInput.isNotBlank(),
                modifier = Modifier.testTag("add_repo_confirm_button")
            ) {
                Text("Add & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun OpenWithManagerDialog(
    deviceProfile: DeviceProfile?,
    onSelectPackage: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val ksuInstalled = deviceProfile?.kernelSuManager?.installed == true
    val nextInstalled = deviceProfile?.kernelSuNextManager?.installed == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open Module ZIP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "KSU Store never flashes modules automatically. Choose an app to inspect or install this ZIP manually:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ksuInstalled) {
                    ManagerOptionRow(
                        title = "KernelSU Manager",
                        subtitle = deviceProfile.kernelSuManager.versionName?.let { "v$it" } ?: "Detected",
                        onClick = { onSelectPackage(deviceProfile.kernelSuManager.packageName) }
                    )
                }
                if (nextInstalled) {
                    ManagerOptionRow(
                        title = "KernelSU Next Manager",
                        subtitle = deviceProfile.kernelSuNextManager.versionName?.let { "v$it" } ?: "Detected",
                        onClick = { onSelectPackage(deviceProfile.kernelSuNextManager.packageName) }
                    )
                }
                ManagerOptionRow(
                    title = "System App Chooser",
                    subtitle = "Open with any compatible ZIP handler",
                    onClick = { onSelectPackage(null) }
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun ManagerOptionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun formatTimestamp(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Never"
    val sdf = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
    return sdf.format(Date(epochMs))
}
