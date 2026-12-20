package com.sylveroptimizer.android.ui

import android.content.Intent
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import com.sylveroptimizer.android.R
import com.sylveroptimizer.android.services.ColorThemeDefinition
import com.sylveroptimizer.android.services.RecentAppItem

@Composable
fun SylverOptimizerScreen(
    viewModel: SylverOptimizerViewModel,
    lifecycle: Lifecycle,
    onThemeChanged: (ColorThemeDefinition) -> Unit
) {
    val context = LocalContext.current

    // State and logic live in the ViewModel; this screen only renders state and opens system screens.
    val canCloseOtherApps = viewModel.canCloseOtherApps
    val currentSettings = viewModel.currentSettings
    val activeTheme = viewModel.activeTheme
    val snapshot = viewModel.snapshot
    var showSettingsView by remember { mutableStateOf(false) }
    var showCpuInfoDialog by remember { mutableStateOf(false) }

    // Opening system screens requires a UI Context, so it happens here and is logged via the ViewModel.

    // System storage manager: the only screen that can clear cache belonging to other apps.
    fun openStorageManager() {
        val intents = listOf(
            Intent(StorageManager.ACTION_MANAGE_STORAGE),
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        )
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                viewModel.addLog(context.getString(R.string.log_opening_storage_manager))
                return
            } catch (_: Exception) {
                // Some OEMs do not implement ACTION_MANAGE_STORAGE; fall back to the next intent.
            }
        }
        viewModel.addLog(context.getString(R.string.log_storage_manager_failed))
    }

    // The list refreshes on ON_RESUME: if the user force-stops the app, it leaves the list.
    fun openAppSettings(item: RecentAppItem) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", item.packageName, null)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            viewModel.addLog(context.formatString(R.string.log_opening_app_settings, item.appName))
        } catch (_: Exception) {
            viewModel.addLog(context.formatString(R.string.log_app_settings_failed, item.appName))
        }
    }

    fun openUsageAccessSettings() {
        try {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Exception) {
        }
    }

    // Refresh permissions and the recent-apps list when returning to the app (ON_RESUME).
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Keep system bar colors aligned with the active color theme.
    LaunchedEffect(activeTheme) {
        onThemeChanged(activeTheme)
    }

    // Real-time telemetry loop, automatically paused while the app is in the background.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.runTelemetry()
        }
    }

    val logoGradient = Brush.linearGradient(
        colors = listOf(activeTheme.accentPrimary, activeTheme.accentSecondary)
    )
    val bannerGradient = Brush.horizontalGradient(
        colors = listOf(activeTheme.bannerGradStart, activeTheme.bannerGradMid, activeTheme.bannerGradEnd)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(activeTheme.windowBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // ================================================================
        // GLOBAL TOP BAR AND NAVIGATION
        // ================================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(logoGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⚡",
                            fontSize = 20.sp,
                            color = activeTheme.accentPrimaryButtonFg
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "SylverOptimizer",
                            color = activeTheme.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            color = activeTheme.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Usage Access permission button.
                OutlinedButton(
                    onClick = { openUsageAccessSettings() },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (viewModel.hasUsageAccess) activeTheme.accentPrimary else activeTheme.secondaryButtonBorder
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = activeTheme.secondaryButtonBg,
                        contentColor = if (viewModel.hasUsageAccess) activeTheme.accentPrimary else activeTheme.textPrimary
                    )
                ) {
                    Text(
                        text = stringResource(
                            if (viewModel.hasUsageAccess) R.string.usage_access_active else R.string.usage_access_grant
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Navigation tabs + quick Auto-RAM toggle.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(activeTheme.cardBg)
                        .border(1.dp, activeTheme.cardBorder, RoundedCornerShape(8.dp))
                        .padding(3.dp)
                ) {
                    val dashBg = if (!showSettingsView) activeTheme.accentSecondaryBg else Color.Transparent
                    val dashFg = if (!showSettingsView) activeTheme.accentSecondaryFg else activeTheme.textPrimary
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(dashBg)
                            .clickable { showSettingsView = false }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.nav_dashboard),
                            color = dashFg,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    val setBg = if (showSettingsView) activeTheme.accentSecondaryBg else Color.Transparent
                    val setFg = if (showSettingsView) activeTheme.accentSecondaryFg else activeTheme.textPrimary
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(setBg)
                            .clickable { showSettingsView = true }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.nav_settings),
                            color = setFg,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Quick Auto-RAM toggle (only where Android allows closing other apps).
                if (canCloseOtherApps) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(activeTheme.cardBg)
                            .border(1.dp, activeTheme.cardBorder, RoundedCornerShape(8.dp))
                            .clickable { viewModel.toggleAutoOptimize() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = currentSettings.autoOptimizeEnabled,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = activeTheme.accentPrimary,
                                uncheckedColor = activeTheme.textSecondary,
                                checkmarkColor = activeTheme.accentPrimaryButtonFg
                            ),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedStringResource(R.string.auto_ram_toggle, currentSettings.autoOptimizeThresholdPercent),
                            color = activeTheme.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // ================================================================
        // MAIN CONTENT: DASHBOARD vs SETTINGS
        // ================================================================
        if (!showSettingsView) {
            DashboardContent(
                snapshot = snapshot,
                ramHistory = viewModel.ramHistory,
                cpuHistory = viewModel.cpuHistory,
                topProcesses = viewModel.recentApps,
                activityLog = viewModel.activityLog,
                sessionFreedRamText = formatSessionCounter(viewModel.sessionFreedRamMb),
                sessionCleanedCacheText = formatSessionCounter(viewModel.sessionCleanedCacheMb),
                diskCacheSizeText = viewModel.diskCacheSizeText,
                lastActionBannerText = viewModel.lastActionBannerText,
                isBusyOptimizing = viewModel.isBusy,
                canCloseOtherApps = canCloseOtherApps,
                hasUsageAccess = viewModel.hasUsageAccess,
                cpuFrequencyReadable = viewModel.cpuFrequencyReadable,
                logicalCores = viewModel.logicalCores,
                theme = activeTheme,
                bannerGradient = bannerGradient,
                onShowCpuInfo = { showCpuInfoDialog = true },
                onOneClickOptimize = {
                    // On Android 14+, the useful action is opening the system storage manager.
                    if (canCloseOtherApps) viewModel.oneClickOptimize() else openStorageManager()
                },
                onReleaseRam = viewModel::releaseRam,
                onPurgeStandby = viewModel::purgeCachedApps,
                onScanDiskCache = viewModel::scanAppCache,
                onCleanDiskCache = viewModel::cleanAppCache,
                onOpenStorageManager = { openStorageManager() },
                onTrimSingleProcess = viewModel::trimApp,
                onOpenAppSettings = { item -> openAppSettings(item) },
                onRefreshProcesses = viewModel::refreshRecentAppsFromUser,
                onClearLog = viewModel::clearLog
            )
        } else {
            SettingsContent(
                themes = viewModel.themes,
                activeTheme = activeTheme,
                currentSettings = currentSettings,
                canCloseOtherApps = canCloseOtherApps,
                bannerGradient = bannerGradient,
                onSelectTheme = viewModel::selectTheme,
                onUpdateSettings = viewModel::updateSettings,
                onResetDefaults = viewModel::resetDefaults,
                onBackToDashboard = { showSettingsView = false }
            )
        }
    }

    if (showCpuInfoDialog) {
        AlertDialog(
            onDismissRequest = { showCpuInfoDialog = false },
            containerColor = activeTheme.cardBg,
            titleContentColor = activeTheme.textPrimary,
            textContentColor = activeTheme.textSecondary,
            title = {
                Text(
                    text = stringResource(R.string.cpu_dialog_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = viewModel.cpuModelName,
                        color = activeTheme.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formattedStringResource(
                            R.string.cpu_dialog_details,
                            viewModel.logicalCores,
                            viewModel.deviceArchitecture
                        ),
                        color = activeTheme.accentSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formattedStringResource(
                            R.string.cpu_dialog_battery,
                            formatBatteryTemperature(snapshot)
                        ),
                        color = activeTheme.textSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showCpuInfoDialog = false }) {
                    Text(
                        text = stringResource(R.string.dialog_close),
                        color = activeTheme.accentPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}
