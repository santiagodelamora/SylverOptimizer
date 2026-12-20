package com.sylveroptimizer.android.ui

import androidx.compose.ui.graphics.Color
import com.sylveroptimizer.android.services.AppSettingsData
import com.sylveroptimizer.android.services.ColorThemeDefinition
import com.sylveroptimizer.android.services.DiskCacheCleanResult
import com.sylveroptimizer.android.services.DiskCacheScanResult
import com.sylveroptimizer.android.services.RamOptimizationResult
import com.sylveroptimizer.android.services.RamOptimizer
import com.sylveroptimizer.android.services.RecentAppItem
import com.sylveroptimizer.android.services.SettingsStore
import com.sylveroptimizer.android.services.SystemMetricsSnapshot
import com.sylveroptimizer.android.services.SystemMonitor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SylverOptimizerViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        settings: FakeSettingsStore = FakeSettingsStore(),
        monitor: FakeMonitor = FakeMonitor(),
        optimizer: FakeOptimizer = FakeOptimizer(),
        clock: () -> Long = { 1_767_225_600_000L }
    ) = SylverOptimizerViewModel(
        settings,
        monitor,
        optimizer,
        strings = SpanishUiStrings,
        ioDispatcher = dispatcher,
        clockMs = clock
    )

    @Test
    fun startupLogsTheAndroid14NoteWhenClosingIsNotAllowed() {
        val vm = createViewModel(optimizer = FakeOptimizer(canCloseOtherApps = false))

        assertTrue(vm.activityLog.any { "Android 14 o superior" in it })
        assertFalse(vm.canCloseOtherApps)
    }

    @Test
    fun releaseRamAddsTheMeasuredGainToTheSessionCounter() {
        val optimizer = FakeOptimizer(releaseGainMb = 12.5)
        val vm = createViewModel(optimizer = optimizer)

        vm.releaseRam()

        assertEquals(12.5, vm.sessionFreedRamMb, 0.0)
        assertTrue(vm.lastActionBannerText.startsWith("✅"))
        assertFalse(vm.isBusy)
        assertEquals(1, optimizer.releaseCalls)
    }

    @Test
    fun oneClickSumsReleaseAndPurgeWhenPurgeIsEnabled() {
        val optimizer = FakeOptimizer(releaseGainMb = 10.0, purgeGainMb = 5.0, cleanedMb = 2.0)
        val vm = createViewModel(optimizer = optimizer)

        vm.oneClickOptimize()

        assertEquals(15.0, vm.sessionFreedRamMb, 0.0)
        assertEquals(2.0, vm.sessionCleanedCacheMb, 0.0)
        assertEquals(1, optimizer.purgeCalls)
        assertTrue("+15.0 MB" in vm.lastActionBannerText)
    }

    @Test
    fun oneClickSkipsPurgeWhenItIsDisabled() {
        val optimizer = FakeOptimizer(releaseGainMb = 10.0, purgeGainMb = 5.0)
        val settings = FakeSettingsStore(AppSettingsData(purgeCachedAppsOnOneClick = false))
        val vm = createViewModel(settings = settings, optimizer = optimizer)

        vm.oneClickOptimize()

        assertEquals(10.0, vm.sessionFreedRamMb, 0.0)
        assertEquals(0, optimizer.purgeCalls)
    }

    @Test
    fun autoOptimizeRequestsCloseOnceWhileRamStaysHigh() = runTest(dispatcher) {
        val optimizer = FakeOptimizer()
        val monitor = FakeMonitor(ramPercent = 90.0)
        val settings = FakeSettingsStore(AppSettingsData(autoOptimizeEnabled = true, autoOptimizeThresholdPercent = 85))
        var now = 1_767_225_600_000L
        val vm = createViewModel(settings = settings, monitor = monitor, optimizer = optimizer, clock = { now })

        vm.telemetryTick()
        now += 3_600_000L
        vm.telemetryTick()

        // La RAM sigue en 90 % tras la solicitud: la histéresis impide repetirla aunque pase la espera
        assertEquals(1, optimizer.releaseCalls)
        assertTrue(vm.activityLog.any { "La RAM sigue en 90.0%" in it })
    }

    @Test
    fun autoOptimizeDoesNothingWhenAndroidDoesNotAllowClosingApps() = runTest(dispatcher) {
        val optimizer = FakeOptimizer(canCloseOtherApps = false)
        val settings = FakeSettingsStore(AppSettingsData(autoOptimizeEnabled = true))
        val vm = createViewModel(settings = settings, monitor = FakeMonitor(ramPercent = 95.0), optimizer = optimizer)

        vm.telemetryTick()

        assertEquals(0, optimizer.releaseCalls)
    }

    @Test
    fun telemetryTickAppendsToTheHistories() = runTest(dispatcher) {
        val vm = createViewModel(monitor = FakeMonitor(ramPercent = 42.0, cpuFrequencyPercent = 55.0))

        vm.telemetryTick()

        assertEquals(HISTORY_MAX_POINTS, vm.ramHistory.size)
        assertEquals(42.0, vm.ramHistory.last(), 0.0)
        assertEquals(55.0, vm.cpuHistory.last(), 0.0)
    }

    @Test
    fun logKeepsTheNewestEntriesUpToTheLimit() {
        val vm = createViewModel()

        repeat(150) { vm.addLog("evento $it") }

        assertEquals(ACTIVITY_LOG_MAX_ENTRIES, vm.activityLog.size)
        assertTrue(vm.activityLog.first().endsWith("evento 149"))
    }

    @Test
    fun selectThemePersistsAndUpdatesTheActiveTheme() {
        val settings = FakeSettingsStore()
        val vm = createViewModel(settings = settings)

        vm.selectTheme("DarkGray")

        assertEquals("DarkGray", vm.activeTheme.id)
        assertEquals("DarkGray", settings.current.themeId)
    }

    @Test
    fun toggleAutoOptimizePersistsTheSetting() {
        val settings = FakeSettingsStore()
        val vm = createViewModel(settings = settings)

        vm.toggleAutoOptimize()

        assertTrue(vm.currentSettings.autoOptimizeEnabled)
        assertTrue(settings.current.autoOptimizeEnabled)
    }

    @Test
    fun onResumeLogsWhenUsageAccessIsGranted() {
        val monitor = FakeMonitor(usageAccess = false)
        val vm = createViewModel(monitor = monitor)

        monitor.usageAccess = true
        vm.onResume()

        assertTrue(vm.hasUsageAccess)
        assertTrue(vm.activityLog.first().contains("Acceso a Uso concedido"))
    }

    @Test
    fun trimAppMarksBusyAndBlocksConcurrentActions() {
        val trimGate = CompletableDeferred<Triple<Boolean, Double, String>>()
        val optimizer = FakeOptimizer(trimGate = trimGate)
        val vm = createViewModel(optimizer = optimizer)
        val item = RecentAppItem("com.example.app", "Example", 0L)

        vm.trimApp(item)
        assertTrue(vm.isBusy)

        // Rapid taps and other actions must not overlap the measurement window while trimming
        vm.trimApp(item)
        vm.releaseRam()
        vm.oneClickOptimize()

        trimGate.complete(Triple(true, 8.5, "trim ok"))

        assertFalse(vm.isBusy)
        assertEquals(1, optimizer.trimCalls)
        assertEquals(0, optimizer.releaseCalls)
        assertEquals(8.5, vm.sessionFreedRamMb, 0.0)
        assertEquals("✅ trim ok", vm.lastActionBannerText)
    }

    @Test
    fun trimAppIsIgnoredWhileAnotherActionIsRunning() {
        val releaseGate = CompletableDeferred<RamOptimizationResult>()
        val optimizer = FakeOptimizer(releaseGate = releaseGate)
        val vm = createViewModel(optimizer = optimizer)
        val item = RecentAppItem("com.example.app", "Example", 0L)

        vm.releaseRam()
        assertTrue(vm.isBusy)

        vm.trimApp(item)

        releaseGate.complete(RamOptimizationResult(true, 3, 5.0, "release"))

        assertFalse(vm.isBusy)
        assertEquals(1, optimizer.releaseCalls)
        assertEquals(0, optimizer.trimCalls)
    }

    @Test
    fun startupLoadsInitialSnapshotAndCpuModelAsynchronously() {
        val snapshotGate = CompletableDeferred<SystemMetricsSnapshot>()
        val cpuModelGate = CompletableDeferred<String>()
        val monitor = FakeMonitor(
            ramPercent = 63.0,
            cpuFrequencyPercent = 48.0,
            snapshotGate = snapshotGate,
            cpuModelGate = cpuModelGate
        )

        val vm = createViewModel(monitor = monitor)

        assertNull(vm.snapshot)
        assertEquals("—", vm.cpuModelName)
        assertTrue(vm.cpuFrequencyReadable)

        snapshotGate.complete(monitor.buildSnapshot())
        cpuModelGate.complete("Snapdragon Test")

        assertEquals(63.0, vm.snapshot!!.ramUsagePercent, 0.0)
        assertEquals(48.0, vm.snapshot!!.cpuFrequencyPercent!!, 0.0)
        assertEquals("Snapdragon Test", vm.cpuModelName)
        assertTrue(vm.cpuFrequencyReadable)
    }

    @Test
    fun startupLogsOnceWhenCpuFrequencyIsUnreadable() = runTest(dispatcher) {
        val monitor = FakeMonitor(cpuFrequencyPercent = null)
        val vm = createViewModel(monitor = monitor)

        assertFalse(vm.cpuFrequencyReadable)
        assertEquals(1, vm.activityLog.count { "cpufreq en sysfs" in it })

        vm.telemetryTick()

        assertFalse(vm.cpuFrequencyReadable)
        assertEquals(1, vm.activityLog.count { "cpufreq en sysfs" in it })
    }

    @Test
    fun formatSessionCounterSwitchesToGigabytes() {
        assertEquals("512.0 MB", formatSessionCounter(512.0))
        assertEquals("1.50 GB", formatSessionCounter(1536.0))
    }
}

private fun testTheme(id: String) = ColorThemeDefinition(
    id, 0, 0, 0,
    Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black,
    Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black,
    Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black,
    Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black
)

private class FakeSettingsStore(initial: AppSettingsData = AppSettingsData()) : SettingsStore {
    override val themes = listOf(testTheme("EmeraldCyber"), testTheme("DarkGray"))
    override var current: AppSettingsData = initial

    override fun getThemeById(id: String?) = themes.firstOrNull { it.id == id } ?: themes.first()

    override fun saveSettings(updated: AppSettingsData) {
        current = updated
    }

    override fun resetToDefaults(): AppSettingsData {
        current = AppSettingsData()
        return current
    }
}

private class FakeMonitor(
    var ramPercent: Double = 50.0,
    var cpuFrequencyPercent: Double? = 40.0,
    var usageAccess: Boolean = true,
    private val cpuModel: String = "Test SoC",
    private val snapshotGate: CompletableDeferred<SystemMetricsSnapshot>? = null,
    private val cpuModelGate: CompletableDeferred<String>? = null
) : SystemMonitor {
    override val logicalCores = 8
    override val deviceArchitecture = "arm64-v8a"

    fun buildSnapshot() = SystemMetricsSnapshot(
        cpuFrequencyPercent = cpuFrequencyPercent,
        ramUsagePercent = ramPercent,
        totalRamGb = 8.0,
        usedRamGb = 8.0 * ramPercent / 100.0,
        availableRamGb = 8.0 * (1 - ramPercent / 100.0),
        systemCacheGb = 1.0,
        swapUsedGb = 0.5,
        swapTotalGb = 2.0,
        availableRamBytes = 0L,
        systemCacheBytes = 0L,
        batteryTempCelsius = 30.0
    )

    override suspend fun getCpuModelNameAsync() = cpuModelGate?.await() ?: cpuModel
    override suspend fun getMetricsSnapshotAsync() = snapshotGate?.await() ?: buildSnapshot()
    override fun hasUsageStatsPermission() = usageAccess
    override fun getRecentlyUsedApps(limit: Int) = listOf(RecentAppItem("com.example.app", "Example", 0L))
}

private class FakeOptimizer(
    override val canCloseOtherApps: Boolean = true,
    private val releaseGainMb: Double = 0.0,
    private val purgeGainMb: Double = 0.0,
    private val cleanedMb: Double = 0.0,
    private val releaseGate: CompletableDeferred<RamOptimizationResult>? = null,
    private val trimGate: CompletableDeferred<Triple<Boolean, Double, String>>? = null
) : RamOptimizer {
    var releaseCalls = 0
    var purgeCalls = 0
    var trimCalls = 0

    override suspend fun releaseRamWorkingSetsAsync(): RamOptimizationResult {
        releaseCalls++
        return releaseGate?.await() ?: RamOptimizationResult(true, 3, releaseGainMb, "release")
    }

    override suspend fun purgeRamStandbyCacheAsync(): RamOptimizationResult {
        purgeCalls++
        return RamOptimizationResult(true, 2, purgeGainMb, "purge")
    }

    override suspend fun trimSingleProcess(packageName: String, appName: String): Triple<Boolean, Double, String> {
        trimCalls++
        return trimGate?.await() ?: Triple(true, 1.0, "trim")
    }

    override suspend fun scanAppCacheAsync() = DiskCacheScanResult(0, 0.0, "scan")
    override suspend fun cleanAppCacheAsync() = DiskCacheCleanResult(1, 0, cleanedMb, "clean")
}
