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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.font.FontFamily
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
import com.sylveroptimizer.android.services.SystemMetricsSnapshot
import com.sylveroptimizer.android.services.SystemMonitorService
import java.util.Locale
import kotlin.math.roundToInt

/** Tiempo desde el último uso de una app: "ahora", "hace 5 min" o "hace 3 h". */
@Composable
private fun formatLastUsed(lastUsedMs: Long): String {
    val minutes = ((System.currentTimeMillis() - lastUsedMs) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1L -> stringResource(R.string.last_used_now)
        minutes < 60L -> formattedStringResource(R.string.last_used_minutes, minutes)
        else -> formattedStringResource(R.string.last_used_hours, minutes / 60L)
    }
}

/** "—" before the first reading; "N/D" / "N/A" if the system does not report battery temperature. */
@Composable
private fun formatBatteryTemperature(snapshot: SystemMetricsSnapshot?): String {
    if (snapshot == null) return "—"
    return snapshot.batteryTempCelsius?.let { String.format(Locale.US, "%.1f °C", it) }
        ?: stringResource(R.string.not_available)
}

@Composable
fun SylverOptimizerScreen(
    viewModel: SylverOptimizerViewModel,
    lifecycle: Lifecycle,
    onThemeChanged: (ColorThemeDefinition) -> Unit
) {
    val context = LocalContext.current

    // El estado y la lógica viven en el ViewModel; aquí solo se muestran
    val canCloseOtherApps = viewModel.canCloseOtherApps
    val currentSettings = viewModel.currentSettings
    val activeTheme = viewModel.activeTheme
    val snapshot = viewModel.snapshot
    var showSettingsView by remember { mutableStateOf(false) }
    var showCpuInfoDialog by remember { mutableStateOf(false) }

    // Abrir pantallas del sistema necesita un Context de UI: se hace aquí y se registra en el log

    // Gestor de almacenamiento del sistema: el único que puede liberar caché de otras apps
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
                // Algunos fabricantes no implementan ACTION_MANAGE_STORAGE: se prueba la siguiente
            }
        }
        viewModel.addLog(context.getString(R.string.log_storage_manager_failed))
    }

    // La lista se refresca en ON_RESUME: si el usuario fuerza la detención, la app sale de ella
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

    // Actualizar permisos y lista al regresar a la aplicación (ON_RESUME)
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Colores de las barras del sistema según el tema activo
    LaunchedEffect(activeTheme) {
        onThemeChanged(activeTheme)
    }

    // Bucle de telemetría en tiempo real, pausado automáticamente en segundo plano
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
        // BARRA SUPERIOR GLOBAL Y NAVEGACIÓN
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

                // Botón de permiso de Acceso a Uso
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

            // Fila de pestañas + Toggle rápido de Auto-optimización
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

                // Toggle rápido de Auto-liberar RAM (solo donde Android permite cerrar otras apps)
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
        // CONTENIDO PRINCIPAL: PANEL DE MONITOREO vs CONFIGURACIÓN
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
                    // En Android 14+ lo útil es el gestor de almacenamiento del sistema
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

@Composable
private fun DashboardContent(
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

    // El estado se basa solo en la RAM: una frecuencia alta no equivale a carga alta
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
        // ================================================================
        // 1. BANNER DE OPTIMIZACIÓN RÁPIDA (1-CLIC)
        // ================================================================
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
                    // En Android 14+ la acción útil es el gestor de almacenamiento del sistema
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

        // ================================================================
        // 2. TARJETA DE MEMORIA RAM FÍSICA & CACHÉ
        // ================================================================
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

        // ================================================================
        // 3. TARJETA DE CPU / SoC & CACHÉ DEL SISTEMA
        // ================================================================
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
                // Frecuencia media respecto a la máxima, no uso de CPU: sin umbrales de alerta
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

            // En Android 14+ el botón principal ya abre el gestor de almacenamiento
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

        // ================================================================
        // 4. TOP APLICACIONES CON MAYOR IMPACTO EN RAM
        // ================================================================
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

        // ================================================================
        // 5. REGISTRO DE OPTIMIZACIÓN Y EVENTOS (LOG EN VIVO)
        // ================================================================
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

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsContent(
    themes: List<ColorThemeDefinition>,
    activeTheme: ColorThemeDefinition,
    currentSettings: com.sylveroptimizer.android.services.AppSettingsData,
    canCloseOtherApps: Boolean,
    bannerGradient: Brush,
    onSelectTheme: (String) -> Unit,
    onUpdateSettings: (com.sylveroptimizer.android.services.AppSettingsData, String?) -> Unit,
    onResetDefaults: () -> Unit,
    onBackToDashboard: () -> Unit
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Banner de Configuración
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(bannerGradient)
                .border(1.dp, activeTheme.bannerBorder, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                color = activeTheme.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_description),
                color = activeTheme.textSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, activeTheme.secondaryButtonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = activeTheme.secondaryButtonBg,
                        contentColor = activeTheme.textPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.settings_reset),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = onBackToDashboard,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeTheme.accentPrimaryButtonBg,
                        contentColor = activeTheme.accentPrimaryButtonFg
                    )
                ) {
                    Text(
                        text = stringResource(R.string.settings_back),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Tarjeta de Selector de 8 Temas de Color
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(activeTheme.cardBg)
                .border(1.dp, activeTheme.cardBorder, RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.themes_title),
                        color = activeTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.themes_hint),
                        color = activeTheme.textMuted,
                        fontSize = 11.sp
                    )
                }
                Text(
                    text = formattedStringResource(R.string.themes_active, stringResource(activeTheme.nameRes)),
                    color = activeTheme.accentPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Cuadrícula de 2 columnas para los 8 temas en pantallas móviles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                themes.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { item ->
                            ThemePreviewCard(
                                themeItem = item,
                                isSelected = item.id.equals(activeTheme.id, ignoreCase = true),
                                onSelect = { onSelectTheme(item.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Automatización y Optimización de RAM (solo donde Android permite cerrar otras apps)
        if (canCloseOtherApps) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(activeTheme.cardBg)
                    .border(1.dp, activeTheme.cardBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.auto_section_title),
                    color = activeTheme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                // Auto-optimizar RAM
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(activeTheme.subCardBg)
                        .border(1.dp, activeTheme.subCardBorder, RoundedCornerShape(8.dp))
                        .clickable {
                            val next = !currentSettings.autoOptimizeEnabled
                            onUpdateSettings(
                                currentSettings.copy(autoOptimizeEnabled = next),
                                if (next) {
                                    context.formatString(
                                        R.string.settings_log_auto_on,
                                        currentSettings.autoOptimizeThresholdPercent
                                    )
                                } else {
                                    context.getString(R.string.settings_log_auto_off)
                                }
                            )
                        }
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = currentSettings.autoOptimizeEnabled,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = activeTheme.accentPrimary,
                                uncheckedColor = activeTheme.textSecondary,
                                checkmarkColor = activeTheme.accentPrimaryButtonFg
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.auto_enable),
                            color = activeTheme.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.auto_description),
                        color = activeTheme.textSecondary,
                        fontSize = 11.5.sp
                    )
                }

                // Slider de Umbral
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(activeTheme.subCardBg)
                        .border(1.dp, activeTheme.subCardBorder, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.threshold_label),
                            color = activeTheme.textPrimary,
                            fontSize = 12.5.sp
                        )
                        Text(
                            text = "${currentSettings.autoOptimizeThresholdPercent}%",
                            color = activeTheme.accentPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Slider(
                        value = currentSettings.autoOptimizeThresholdPercent.toFloat(),
                        onValueChange = { raw ->
                            val stepped = ((raw / 5f).roundToInt() * 5).coerceIn(65, 95)
                            if (stepped != currentSettings.autoOptimizeThresholdPercent) {
                                onUpdateSettings(
                                    currentSettings.copy(autoOptimizeThresholdPercent = stepped),
                                    null
                                )
                            }
                        },
                        valueRange = 65f..95f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = activeTheme.accentPrimary,
                            activeTrackColor = activeTheme.accentPrimary,
                            inactiveTrackColor = activeTheme.subCardBorder
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.threshold_aggressive), color = activeTheme.textMuted, fontSize = 10.sp)
                        Text(stringResource(R.string.threshold_recommended), color = activeTheme.textMuted, fontSize = 10.sp)
                        Text(stringResource(R.string.threshold_conservative), color = activeTheme.textMuted, fontSize = 10.sp)
                    }
                }

                // Purgar apps en espera en 1-Clic
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(activeTheme.subCardBg)
                        .border(1.dp, activeTheme.subCardBorder, RoundedCornerShape(8.dp))
                        .clickable {
                            val next = !currentSettings.purgeCachedAppsOnOneClick
                            onUpdateSettings(
                                currentSettings.copy(purgeCachedAppsOnOneClick = next),
                                null
                            )
                        }
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = currentSettings.purgeCachedAppsOnOneClick,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = activeTheme.accentPrimary,
                                uncheckedColor = activeTheme.textSecondary,
                                checkmarkColor = activeTheme.accentPrimaryButtonFg
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.purge_on_one_click),
                            color = activeTheme.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Frecuencia de Monitoreo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(activeTheme.cardBg)
                .border(1.dp, activeTheme.cardBorder, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.monitoring_title),
                color = activeTheme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            // Frecuencia de actualización
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(activeTheme.subCardBg)
                    .border(1.dp, activeTheme.subCardBorder, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.interval_label),
                    color = activeTheme.textPrimary,
                    fontSize = 12.5.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val intervals = listOf(
                        500 to "⚡ 0.5s",
                        1000 to "⏱️ 1.0s",
                        2000 to "🍃 2.0s"
                    )
                    intervals.forEach { (ms, label) ->
                        val selected = currentSettings.telemetryIntervalMs == ms
                        OutlinedButton(
                            onClick = {
                                onUpdateSettings(
                                    currentSettings.copy(telemetryIntervalMs = ms),
                                    context.formatString(R.string.settings_log_interval, ms / 1000.0)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) activeTheme.accentSecondaryBorder else activeTheme.secondaryButtonBorder
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) activeTheme.accentSecondaryBg else activeTheme.secondaryButtonBg,
                                contentColor = if (selected) activeTheme.accentSecondaryFg else activeTheme.textPrimary
                            ),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

