package com.sylveroptimizer.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sylveroptimizer.android.R
import com.sylveroptimizer.android.services.AppSettingsData
import com.sylveroptimizer.android.services.AutoOptimizePolicy
import com.sylveroptimizer.android.services.ColorThemeDefinition
import com.sylveroptimizer.android.services.RamOptimizer
import com.sylveroptimizer.android.services.RecentAppItem
import com.sylveroptimizer.android.services.SettingsStore
import com.sylveroptimizer.android.services.SystemMetricsSnapshot
import com.sylveroptimizer.android.services.SystemMonitor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext

/** Puntos de los historiales de RAM y CPU (60 lecturas). */
internal const val HISTORY_MAX_POINTS = 60

/** Cada cuánto se refresca la lista de apps desde el ciclo de telemetría. */
internal const val APP_LIST_REFRESH_INTERVAL_MS = 30_000L

/** Entradas que conserva el registro de eventos. */
internal const val ACTIVITY_LOG_MAX_ENTRIES = 100

/** "312.5 MB" o "1.25 GB". */
internal fun formatSessionCounter(mb: Double): String {
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

/**
 * State and logic of the main screen: telemetry, RAM and cache actions, auto-optimization, settings and the
 * event log. The Compose screen only shows this state and opens system screens (Settings, storage manager),
 * which need a UI Context. Texts come from [strings] (res/values/strings.xml) without keeping a Context.
 */
class SylverOptimizerViewModel(
    private val settingsStore: SettingsStore,
    private val monitor: SystemMonitor,
    private val optimizer: RamOptimizer,
    private val strings: UiStrings,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = System::currentTimeMillis
) : ViewModel() {

    /** Android 14+ no permite cerrar procesos de otras apps: esas acciones se ocultan. */
    val canCloseOtherApps: Boolean = optimizer.canCloseOtherApps

    val themes: List<ColorThemeDefinition> get() = settingsStore.themes
    val logicalCores: Int get() = monitor.logicalCores
    val deviceArchitecture: String get() = monitor.deviceArchitecture

    var cpuModelName: String by mutableStateOf("—")
        private set

    var cpuFrequencyReadable: Boolean by mutableStateOf(true)
        private set

    var currentSettings: AppSettingsData by mutableStateOf(settingsStore.current)
        private set

    var activeTheme: ColorThemeDefinition by mutableStateOf(settingsStore.getThemeById(settingsStore.current.themeId))
        private set

    // Null until the first off-main-thread reading arrives so startup never does blocking I/O or shows invented figures.
    var snapshot: SystemMetricsSnapshot? by mutableStateOf(null)
        private set

    private val _ramHistory = mutableStateListOf<Double>().apply { repeat(HISTORY_MAX_POINTS) { add(0.0) } }
    val ramHistory: List<Double> get() = _ramHistory

    private val _cpuHistory = mutableStateListOf<Double>().apply { repeat(HISTORY_MAX_POINTS) { add(0.0) } }
    val cpuHistory: List<Double> get() = _cpuHistory

    private val _activityLog = mutableStateListOf<String>()
    val activityLog: List<String> get() = _activityLog

    private val _recentApps = mutableStateListOf<RecentAppItem>()
    val recentApps: List<RecentAppItem> get() = _recentApps

    var sessionFreedRamMb: Double by mutableDoubleStateOf(0.0)
        private set

    var sessionCleanedCacheMb: Double by mutableDoubleStateOf(0.0)
        private set

    var diskCacheSizeText: String by mutableStateOf(strings.get(R.string.cache_calculating))
        private set

    var lastActionBannerText: String by mutableStateOf(
        strings.get(if (canCloseOtherApps) R.string.banner_ready else R.string.banner_ready_monitor_only)
    )
        private set

    var isBusy: Boolean by mutableStateOf(false)
        private set

    var hasUsageAccess: Boolean by mutableStateOf(monitor.hasUsageStatsPermission())
        private set

    private val autoOptimizePolicy = AutoOptimizePolicy()
    private var lastListRefreshMs = clockMs()
    private var cpuFrequencyChecked = false

    init {
        addLog(strings.get(R.string.log_started))
        addLog(strings.get(if (hasUsageAccess) R.string.log_usage_access_on else R.string.log_usage_access_off))
        if (!canCloseOtherApps) {
            addLog(strings.get(R.string.log_android14))
        }

        // Load initial telemetry, SoC metadata, recent apps, and cache size off the main thread.
        viewModelScope.launch {
            recordSnapshot(monitor.getMetricsSnapshotAsync())
        }
        viewModelScope.launch {
            cpuModelName = monitor.getCpuModelNameAsync()
        }
        viewModelScope.launch {
            refreshRecentApps()
            val initialScan = optimizer.scanAppCacheAsync()
            diskCacheSizeText = String.format(Locale.US, "%.2f MB", initialScan.totalSizeMb)
        }
    }

    private fun recordSnapshot(snap: SystemMetricsSnapshot) {
        snapshot = snap
        if (!cpuFrequencyChecked) {
            cpuFrequencyChecked = true
            cpuFrequencyReadable = snap.cpuFrequencyPercent != null
            if (!cpuFrequencyReadable) {
                addLog(strings.get(R.string.log_cpu_freq_unreadable))
            }
        } else if (snap.cpuFrequencyPercent != null && !cpuFrequencyReadable) {
            cpuFrequencyReadable = true
        }
    }

    fun addLog(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(clockMs()))
        _activityLog.add(0, "[$time] $message")
        while (_activityLog.size > ACTIVITY_LOG_MAX_ENTRIES) {
            _activityLog.removeAt(_activityLog.lastIndex)
        }
    }

    fun clearLog() {
        _activityLog.clear()
        addLog(strings.get(R.string.log_cleared))
    }

    // =========================================================================
    // TELEMETRÍA
    // =========================================================================

    /**
     * Ciclo de telemetría. La pantalla lo ejecuta con repeatOnLifecycle(STARTED), así que se pausa
     * cuando la app pasa a segundo plano. El intervalo se lee en cada vuelta.
     */
    suspend fun runTelemetry() {
        while (coroutineContext.isActive) {
            telemetryTick()
            delay(currentSettings.telemetryIntervalMs.toLong())
        }
    }

    /** Una lectura de telemetría: historiales, refresco periódico de la lista y auto-optimización. */
    internal suspend fun telemetryTick() {
        val snap = monitor.getMetricsSnapshotAsync()
        recordSnapshot(snap)

        if (_ramHistory.size >= HISTORY_MAX_POINTS) _ramHistory.removeAt(0)
        _ramHistory.add(snap.ramUsagePercent)

        snap.cpuFrequencyPercent?.let { frequency ->
            if (_cpuHistory.size >= HISTORY_MAX_POINTS) _cpuHistory.removeAt(0)
            _cpuHistory.add(frequency)
        }

        val nowMs = clockMs()
        if (nowMs - lastListRefreshMs >= APP_LIST_REFRESH_INTERVAL_MS && !isBusy) {
            lastListRefreshMs = nowMs
            refreshRecentApps()
        }

        // Auto-optimización; la política evita pedir cierres en bucle (histéresis y espera creciente)
        val threshold = currentSettings.autoOptimizeThresholdPercent
        if (canCloseOtherApps &&
            currentSettings.autoOptimizeEnabled &&
            !isBusy &&
            autoOptimizePolicy.shouldTrim(snap.ramUsagePercent, threshold, nowMs)
        ) {
            addLog(strings.get(R.string.auto_log_high_ram, snap.ramUsagePercent, threshold))
            releaseRamNow()

            // releaseRamNow deja en snapshot la lectura tomada después de la solicitud
            val ramAfter = snapshot?.ramUsagePercent ?: snap.ramUsagePercent
            val waitIncreased = autoOptimizePolicy.recordTrim(ramAfter, threshold, nowMs)
            val rearmBelow = threshold - AutoOptimizePolicy.REARM_MARGIN_PERCENT
            if (ramAfter >= rearmBelow) {
                addLog(strings.get(R.string.auto_log_still_high, ramAfter, rearmBelow))
            }
            if (waitIncreased) {
                addLog(strings.get(R.string.auto_log_wait_increased, autoOptimizePolicy.cooldownMs / 60_000L))
            }
        }
    }

    /** Al volver a la app: el permiso de Acceso a Uso pudo cambiar en Ajustes. */
    fun onResume() {
        val updatedAccess = monitor.hasUsageStatsPermission()
        if (updatedAccess != hasUsageAccess) {
            hasUsageAccess = updatedAccess
            addLog(
                strings.get(
                    if (updatedAccess) R.string.log_usage_access_granted else R.string.log_usage_access_revoked
                )
            )
        }
        viewModelScope.launch { refreshRecentApps() }
    }

    fun refreshRecentAppsFromUser() {
        viewModelScope.launch {
            refreshRecentApps()
            addLog(strings.get(R.string.log_recent_apps_refreshed))
        }
    }

    private suspend fun refreshRecentApps() {
        hasUsageAccess = monitor.hasUsageStatsPermission()
        val list = withContext(ioDispatcher) { monitor.getRecentlyUsedApps(12) }
        _recentApps.clear()
        _recentApps.addAll(list)
    }

    // =========================================================================
    // ACCIONES DE RAM Y CACHÉ
    // =========================================================================

    /** Ejecuta [block] marcando la pantalla como ocupada; no hace nada si ya hay otra acción en curso. */
    private fun launchExclusive(block: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                isBusy = false
            }
        }
    }

    fun releaseRam() {
        if (isBusy) return
        viewModelScope.launch { releaseRamNow() }
    }

    private suspend fun releaseRamNow() {
        if (isBusy) return
        isBusy = true
        try {
            val result = optimizer.releaseRamWorkingSetsAsync()
            sessionFreedRamMb += result.freedRamMb
            lastActionBannerText = "✅ ${result.summaryMessage}"
            addLog(result.summaryMessage)
            recordSnapshot(monitor.getMetricsSnapshotAsync())
            refreshRecentApps()
        } finally {
            isBusy = false
        }
    }

    /**
     * 1-Clic en Android 13 o anterior: solicitud de cierre, purga de apps en caché (si está activada) y
     * limpieza de la caché de la app. En Android 14+ la pantalla abre el gestor de almacenamiento.
     */
    fun oneClickOptimize() = launchExclusive {
        addLog(strings.get(R.string.one_click_log_start))

        val ramRes = optimizer.releaseRamWorkingSetsAsync()
        var totalRamGain = ramRes.freedRamMb
        addLog(ramRes.summaryMessage)

        if (currentSettings.purgeCachedAppsOnOneClick) {
            val standbyRes = optimizer.purgeRamStandbyCacheAsync()
            totalRamGain += standbyRes.freedRamMb
            addLog(standbyRes.summaryMessage)
        }
        sessionFreedRamMb += totalRamGain

        val diskRes = optimizer.cleanAppCacheAsync()
        sessionCleanedCacheMb += diskRes.freedDiskMb
        addLog(diskRes.summaryMessage)

        recordSnapshot(monitor.getMetricsSnapshotAsync())
        refreshRecentApps()

        val postScan = optimizer.scanAppCacheAsync()
        diskCacheSizeText = String.format(Locale.US, "%.2f MB", postScan.totalSizeMb)

        lastActionBannerText = strings.get(R.string.one_click_done, totalRamGain, diskRes.freedDiskMb)
        addLog(strings.get(R.string.one_click_log_done))
    }

    fun purgeCachedApps() = launchExclusive {
        val res = optimizer.purgeRamStandbyCacheAsync()
        sessionFreedRamMb += res.freedRamMb
        lastActionBannerText = "✅ ${res.summaryMessage}"
        addLog(res.summaryMessage)
        recordSnapshot(monitor.getMetricsSnapshotAsync())
        refreshRecentApps()
    }

    fun scanAppCache() = launchExclusive {
        diskCacheSizeText = strings.get(R.string.cache_scanning)
        val scan = optimizer.scanAppCacheAsync()
        diskCacheSizeText = String.format(Locale.US, "%.2f MB", scan.totalSizeMb)
        lastActionBannerText = "🔍 ${scan.detailsMessage}"
        addLog(scan.detailsMessage)
    }

    fun cleanAppCache() = launchExclusive {
        val clean = optimizer.cleanAppCacheAsync()
        sessionCleanedCacheMb += clean.freedDiskMb
        lastActionBannerText = "✅ ${clean.summaryMessage}"
        addLog(clean.summaryMessage)

        val scanAfter = optimizer.scanAppCacheAsync()
        diskCacheSizeText = String.format(Locale.US, "%.2f MB", scanAfter.totalSizeMb)
    }

    fun trimApp(item: RecentAppItem) = launchExclusive {
        val (ok, freedMb, msg) = optimizer.trimSingleProcess(item.packageName, item.appName)
        if (ok && freedMb > 0) {
            sessionFreedRamMb += freedMb
        }
        lastActionBannerText = if (ok) "✅ $msg" else "ℹ️ $msg"
        addLog(msg)
        recordSnapshot(monitor.getMetricsSnapshotAsync())
        refreshRecentApps()
    }

    // =========================================================================
    // AJUSTES
    // =========================================================================

    fun selectTheme(themeId: String) {
        val newTheme = settingsStore.getThemeById(themeId)
        activeTheme = newTheme
        applySettings(currentSettings.copy(themeId = newTheme.id))
    }

    fun updateSettings(updated: AppSettingsData, logMessage: String?) {
        applySettings(updated)
        if (logMessage != null) {
            addLog(logMessage)
        }
    }

    fun toggleAutoOptimize() {
        val next = !currentSettings.autoOptimizeEnabled
        applySettings(currentSettings.copy(autoOptimizeEnabled = next))
        addLog(
            if (next) {
                strings.get(R.string.settings_log_auto_on, currentSettings.autoOptimizeThresholdPercent)
            } else {
                strings.get(R.string.settings_log_auto_off)
            }
        )
    }

    fun resetDefaults() {
        val wasAutoEnabled = currentSettings.autoOptimizeEnabled
        val defaults = settingsStore.resetToDefaults()
        currentSettings = defaults
        activeTheme = settingsStore.getThemeById(defaults.themeId)
        if (defaults.autoOptimizeEnabled && !wasAutoEnabled) {
            autoOptimizePolicy.reset()
        }
        addLog(strings.get(R.string.settings_log_defaults))
    }

    private fun applySettings(updated: AppSettingsData) {
        val wasAutoEnabled = currentSettings.autoOptimizeEnabled
        settingsStore.saveSettings(updated)
        currentSettings = settingsStore.current

        // Al activar Auto-RAM se parte de cero (sin esperas acumuladas)
        if (currentSettings.autoOptimizeEnabled && !wasAutoEnabled) {
            autoOptimizePolicy.reset()
        }
    }
}
