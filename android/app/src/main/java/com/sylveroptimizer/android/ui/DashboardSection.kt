package com.sylveroptimizer.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sylveroptimizer.android.R
import com.sylveroptimizer.android.services.ColorThemeDefinition
import com.sylveroptimizer.android.services.RecentAppItem
import com.sylveroptimizer.android.services.SystemMetricsSnapshot
import com.sylveroptimizer.android.services.SystemMonitorService
import java.util.Locale

/** Time since an app was last used: "now", "5 min ago", or "3 h ago" (localized). */
@Composable
private fun formatLastUsed(lastUsedMs: Long): String {
    val minutes = ((System.currentTimeMillis() - lastUsedMs) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1L -> stringResource(R.string.last_used_now)
        minutes < 60L -> formattedStringResource(R.string.last_used_minutes, minutes)
        else -> formattedStringResource(R.string.last_used_hours, minutes / 60L)
    }
}

@Composable
internal fun DashboardContent(
    snapshot: SystemMetricsSnapshot?,
    ramHistory: List<Double>,
    cpuHistory: List<Double>,
    topProcesses: List<RecentAppItem>,
    activityLog: List<String>,
    sessionFreedRamText: String,
    sessionCleanedCacheText: String,
    diskCacheSizeText: String,
    lastActionBannerText: String,
    isBusyOptimizing: Boolean,
    canCloseOtherApps: Boolean,
    hasUsageAccess: Boolean,
    cpuFrequencyReadable: Boolean,
    logicalCores: Int,
    theme: ColorThemeDefinition,
    bannerGradient: Brush,
    onShowCpuInfo: () -> Unit,
    onOneClickOptimize: () -> Unit,
    onReleaseRam: () -> Unit,
    onPurgeStandby: () -> Unit,
    onScanDiskCache: () -> Unit,
    onCleanDiskCache: () -> Unit,
    onOpenStorageManager: () -> Unit,
    onTrimSingleProcess: (RecentAppItem) -> Unit,
    onOpenAppSettings: (RecentAppItem) -> Unit,
    onRefreshProcesses: () -> Unit,
    onClearLog: () -> Unit
) {
    val scrollState = rememberScrollState()

    // "—" before the first reading or on a transient failure on a readable device; "N/D" / "N/A" if cpufreq is blocked.
    val cpuFrequencyText = when {
        snapshot == null -> "—"
        snapshot.cpuFrequencyPercent != null -> String.format(Locale.US, "%.0f%%", snapshot.cpuFrequencyPercent)
        cpuFrequencyReadable -> "—"
        else -> stringResource(R.string.not_available)
    }

    // Health status is based on RAM only: a high frequency does not equal high CPU load.
    val (healthDotColor, healthTitle) = when {
        snapshot == null ->
            theme.textMuted to stringResource(R.string.health_analyzing)
        snapshot.ramUsagePercent >= 85.0 ->
            ColorCriticalRed to formattedStringResource(R.string.health_high, snapshot.ramUsagePercent, cpuFrequencyText)
        snapshot.ramUsagePercent >= 68.0 ->
            ColorWarningAmber to formattedStringResource(R.string.health_moderate, snapshot.ramUsagePercent, cpuFrequencyText)
        else ->
            theme.accentPrimary to formattedStringResource(R.string.health_optimal, snapshot.ramUsagePercent, cpuFrequencyText)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        QuickOptimizationBannerCard(
            healthDotColor = healthDotColor,
            healthTitle = healthTitle,
            lastActionBannerText = lastActionBannerText,
            sessionFreedRamText = sessionFreedRamText,
            sessionCleanedCacheText = sessionCleanedCacheText,
            isBusyOptimizing = isBusyOptimizing,
            canCloseOtherApps = canCloseOtherApps,
            theme = theme,
            bannerGradient = bannerGradient,
            onOneClickOptimize = onOneClickOptimize
        )

        RamMetricsCard(
            snapshot = snapshot,
            ramHistory = ramHistory,
            isBusyOptimizing = isBusyOptimizing,
            canCloseOtherApps = canCloseOtherApps,
            theme = theme,
            onReleaseRam = onReleaseRam,
            onPurgeStandby = onPurgeStandby
        )

        CpuAndCacheCard(
            snapshot = snapshot,
            cpuHistory = cpuHistory,
            cpuFrequencyText = cpuFrequencyText,
            cpuFrequencyReadable = cpuFrequencyReadable,
            logicalCores = logicalCores,
            diskCacheSizeText = diskCacheSizeText,
            isBusyOptimizing = isBusyOptimizing,
            canCloseOtherApps = canCloseOtherApps,
            theme = theme,
            onShowCpuInfo = onShowCpuInfo,
            onScanDiskCache = onScanDiskCache,
            onCleanDiskCache = onCleanDiskCache,
            onOpenStorageManager = onOpenStorageManager
        )

        RecentAppsCard(
            topProcesses = topProcesses,
            isBusyOptimizing = isBusyOptimizing,
            canCloseOtherApps = canCloseOtherApps,
            hasUsageAccess = hasUsageAccess,
            theme = theme,
            onTrimSingleProcess = onTrimSingleProcess,
            onOpenAppSettings = onOpenAppSettings,
            onRefreshProcesses = onRefreshProcesses
        )

        ActivityLogCard(
            activityLog = activityLog,
            theme = theme,
            onClearLog = onClearLog
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

/** 1. Quick 1-click optimization banner and session counters. */
@Composable
private fun QuickOptimizationBannerCard(
    healthDotColor: Color,
    healthTitle: String,
    lastActionBannerText: String,
    sessionFreedRamText: String,
    sessionCleanedCacheText: String,
    isBusyOptimizing: Boolean,
    canCloseOtherApps: Boolean,
    theme: ColorThemeDefinition,
    bannerGradient: Brush,
    onOneClickOptimize: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bannerGradient)
            .border(1.dp, theme.bannerBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(healthDotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = healthTitle,
                color = theme.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = lastActionBannerText,
            color = theme.textSecondary,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.subCardBg)
                    .border(1.dp, theme.subCardBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.session_ram_freed),
                    color = theme.textSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = sessionFreedRamText,
                    color = theme.accentPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.subCardBg)
                    .border(1.dp, theme.subCardBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.session_cache_cleaned),
                    color = theme.textSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = sessionCleanedCacheText,
                    color = theme.accentSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = onOneClickOptimize,
            enabled = !isBusyOptimizing,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = theme.accentPrimaryButtonBg,
                contentColor = theme.accentPrimaryButtonFg
            ),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            Text(
                // On Android 14+, the useful action is opening the system storage manager.
                text = stringResource(
                    when {
                        !canCloseOtherApps -> R.string.one_click_free_space
                        isBusyOptimizing -> R.string.one_click_busy
                        else -> R.string.one_click_button
                    }
                ),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** 2. Physical RAM, kernel cache, swap telemetry, and memory actions card. */
@Composable
private fun RamMetricsCard(
    snapshot: SystemMetricsSnapshot?,
    ramHistory: List<Double>,
    isBusyOptimizing: Boolean,
    canCloseOtherApps: Boolean,
    theme: ColorThemeDefinition,
    onReleaseRam: () -> Unit,
    onPurgeStandby: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.cardBg)
            .border(1.dp, theme.cardBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ram_card_title),
                color = theme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = snapshot?.let { formattedStringResource(R.string.ram_total, it.totalRamGb) } ?: "—",
                color = theme.accentPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularMetricGauge(
                percent = snapshot?.ramUsagePercent ?: 0.0,
                primaryText = snapshot?.let { String.format(Locale.US, "%.0f%%", it.ramUsagePercent) } ?: "—",
                secondaryText = snapshot?.let {
                    String.format(
                        Locale.US,
                        "%.1f / %.1f GB",
                        it.usedRamGb,
                        it.totalRamGb
                    )
                } ?: "—",
                arcColor = snapshot?.let { resolveLoadColor(it.ramUsagePercent, theme = theme) } ?: theme.accentPrimary,
                trackColor = theme.subCardBorder,
                textPrimary = theme.textPrimary,
                textSecondary = theme.textSecondary
            )

            Spacer(modifier = Modifier.width(12.dp))

            RealTimeAreaChart(
                title = stringResource(R.string.ram_history),
                values = ramHistory,
                lineColor = theme.accentPrimary,
                areaColor = theme.accentPrimary.copy(alpha = 0.18f),
                subCardBg = theme.subCardBg,
                subCardBorder = theme.subCardBorder,
                textMuted = theme.textMuted,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricDetailTile(
                label = stringResource(R.string.ram_in_use),
                value = snapshot?.let { String.format(Locale.US, "%.2f GB", it.usedRamGb) } ?: "—",
                valueColor = theme.textPrimary,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            MetricDetailTile(
                label = stringResource(R.string.ram_available),
                value = snapshot?.let { String.format(Locale.US, "%.2f GB", it.availableRamGb) } ?: "—",
                valueColor = theme.accentPrimary,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            MetricDetailTile(
                label = stringResource(R.string.ram_kernel_cache),
                value = snapshot?.let { String.format(Locale.US, "%.2f GB", it.systemCacheGb) } ?: "—",
                valueColor = theme.accentSecondary,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            MetricDetailTile(
                label = stringResource(R.string.ram_swap),
                value = snapshot?.let {
                    String.format(
                        Locale.US,
                        "%.1f / %.1f GB",
                        it.swapUsedGb,
                        it.swapTotalGb
                    )
                } ?: "—",
                valueColor = theme.accentTertiary,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (canCloseOtherApps) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReleaseRam,
                    enabled = !isBusyOptimizing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, theme.accentSecondaryBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = theme.accentSecondaryBg,
                        contentColor = theme.accentSecondaryFg
                    )
                ) {
                    Text(
                        text = stringResource(R.string.release_ram_button),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onPurgeStandby,
                    enabled = !isBusyOptimizing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, theme.secondaryButtonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = theme.secondaryButtonBg,
                        contentColor = theme.textPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.purge_ram_cache_button),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.close_apps_warning),
                color = theme.textMuted,
                fontSize = 10.5.sp
            )
        } else {
            Text(
                text = stringResource(R.string.android14_ram_note),
                color = theme.textMuted,
                fontSize = 11.sp
            )
        }
    }
}

/** 3. CPU/SoC frequency telemetry and app cache management card. */
@Composable
private fun CpuAndCacheCard(
    snapshot: SystemMetricsSnapshot?,
    cpuHistory: List<Double>,
    cpuFrequencyText: String,
    cpuFrequencyReadable: Boolean,
    logicalCores: Int,
    diskCacheSizeText: String,
    isBusyOptimizing: Boolean,
    canCloseOtherApps: Boolean,
    theme: ColorThemeDefinition,
    onShowCpuInfo: () -> Unit,
    onScanDiskCache: () -> Unit,
    onCleanDiskCache: () -> Unit,
    onOpenStorageManager: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.cardBg)
            .border(1.dp, theme.cardBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.cpu_card_title),
                color = theme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(width = 26.dp, height = 22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.accentSecondaryBg)
                    .border(1.dp, theme.accentSecondaryBorder, RoundedCornerShape(6.dp))
                    .clickable { onShowCpuInfo() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ⓘ",
                    color = theme.accentSecondaryFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Average frequency relative to maximum, not CPU usage: no alert thresholds.
            CircularMetricGauge(
                percent = snapshot?.cpuFrequencyPercent ?: 0.0,
                primaryText = cpuFrequencyText,
                secondaryText = stringResource(R.string.cpu_gauge_subtitle),
                arcColor = theme.accentSecondary,
                trackColor = theme.subCardBorder,
                textPrimary = theme.textPrimary,
                textSecondary = theme.textSecondary
            )

            Spacer(modifier = Modifier.width(12.dp))

            RealTimeAreaChart(
                title = stringResource(R.string.cpu_history),
                values = cpuHistory,
                lineColor = theme.accentSecondary,
                areaColor = theme.accentSecondary.copy(alpha = 0.18f),
                subCardBg = theme.subCardBg,
                subCardBorder = theme.subCardBorder,
                textMuted = theme.textMuted,
                modifier = Modifier.weight(1f),
                unavailableText = if (cpuFrequencyReadable) null else stringResource(R.string.cpu_unavailable)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricDetailTile(
                label = stringResource(R.string.cpu_cores),
                value = logicalCores.toString(),
                valueColor = theme.accentSecondary,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            MetricDetailTile(
                label = stringResource(R.string.battery_temp_label),
                value = formatBatteryTemperature(snapshot),
                valueColor = theme.textPrimary,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            MetricDetailTile(
                label = stringResource(R.string.app_cache_label),
                value = diskCacheSizeText,
                valueColor = ColorWarningAmber,
                theme = theme,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onScanDiskCache,
                enabled = !isBusyOptimizing,
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.dp, theme.secondaryButtonBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = theme.secondaryButtonBg,
                    contentColor = theme.textPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.scan_button),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(
                onClick = onCleanDiskCache,
                enabled = !isBusyOptimizing,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.dp, theme.accentSecondaryBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = theme.accentSecondaryBg,
                    contentColor = theme.accentSecondaryFg
                )
            ) {
                Text(
                    text = stringResource(R.string.clean_app_cache_button),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.cache_note),
            color = theme.textMuted,
            fontSize = 10.5.sp
        )

        // On Android 14+, the primary button already opens the system storage manager.
        if (canCloseOtherApps) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onOpenStorageManager,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.dp, theme.secondaryButtonBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = theme.secondaryButtonBg,
                    contentColor = theme.textPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.open_storage_button),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** 4. Recently used apps card (ordered by last usage timestamp). */
@Composable
private fun RecentAppsCard(
    topProcesses: List<RecentAppItem>,
    isBusyOptimizing: Boolean,
    canCloseOtherApps: Boolean,
    hasUsageAccess: Boolean,
    theme: ColorThemeDefinition,
    onTrimSingleProcess: (RecentAppItem) -> Unit,
    onOpenAppSettings: (RecentAppItem) -> Unit,
    onRefreshProcesses: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.cardBg)
            .border(1.dp, theme.cardBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formattedStringResource(R.string.recent_apps_title, SystemMonitorService.RECENT_WINDOW_HOURS),
                    color = theme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(
                        if (canCloseOtherApps) R.string.recent_apps_hint_release else R.string.recent_apps_hint_settings
                    ),
                    color = theme.textMuted,
                    fontSize = 10.5.sp
                )
            }

            OutlinedButton(
                onClick = onRefreshProcesses,
                enabled = !isBusyOptimizing,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, theme.secondaryButtonBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = theme.secondaryButtonBg,
                    contentColor = theme.textPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.refresh_button),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (topProcesses.isEmpty()) {
            Text(
                text = if (hasUsageAccess) {
                    formattedStringResource(R.string.recent_apps_empty, SystemMonitorService.RECENT_WINDOW_HOURS)
                } else {
                    stringResource(R.string.recent_apps_no_access)
                },
                color = theme.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                topProcesses.forEach { proc ->
                    key(proc.packageName) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.subCardBg)
                                .border(1.dp, theme.subCardBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = proc.appName,
                                    color = theme.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = proc.packageName,
                                    color = theme.textMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = formatLastUsed(proc.lastUsedMs),
                                color = theme.accentPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            OutlinedButton(
                                onClick = {
                                    if (canCloseOtherApps) {
                                        onTrimSingleProcess(proc)
                                    } else {
                                        onOpenAppSettings(proc)
                                    }
                                },
                                enabled = !isBusyOptimizing,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .widthIn(min = 88.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, theme.secondaryButtonBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = theme.secondaryButtonBg,
                                    contentColor = theme.textPrimary
                                )
                            ) {
                                Text(
                                    text = stringResource(
                                        if (canCloseOtherApps) R.string.app_release_button else R.string.app_settings_button
                                    ),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 5. Live optimization and event log card. */
@Composable
private fun ActivityLogCard(
    activityLog: List<String>,
    theme: ColorThemeDefinition,
    onClearLog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.cardBg)
            .border(1.dp, theme.cardBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.log_title),
                color = theme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = onClearLog,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.dp, theme.secondaryButtonBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = theme.secondaryButtonBg,
                    contentColor = theme.textPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.clear_log_button),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(theme.logBg)
                .border(1.dp, theme.subCardBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            activityLog.take(16).forEach { entry ->
                Text(
                    text = entry,
                    color = theme.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
