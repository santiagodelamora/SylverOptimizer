using System;
using System.Collections.Generic;
using System.Collections.ObjectModel;
using System.ComponentModel;
using System.Runtime.CompilerServices;
using System.Threading.Tasks;
using SylverOptimizer.Resources;
using SylverOptimizer.Services;

namespace SylverOptimizer.ViewModels;

/// <summary>Nivel de carga para el indicador de estado y el color de los medidores.</summary>
public enum LoadLevel
{
    Normal,
    Moderate,
    High
}

/// <summary>
/// Estado y lógica del panel principal: telemetría, acciones de RAM y temporales, auto-optimización,
/// contadores de sesión, textos del banner y registro de eventos. No depende de WPF: la ventana solo
/// muestra este estado (escucha <see cref="PropertyChanged"/>) y aplica los temas de color.
/// </summary>
public sealed class DashboardViewModel : INotifyPropertyChanged
{
    public const int HistoryMaxPoints = 60;
    public const int ActivityLogMaxEntries = 100;

    /// <summary>La lista de procesos se refresca cada tantas lecturas de telemetría.</summary>
    public const int ProcessRefreshEveryTicks = 4;

    private static readonly TimeSpan ErrorRepeatWindow = TimeSpan.FromSeconds(30);

    private readonly ISettingsStore _settings;
    private readonly ISystemMonitor _monitor;
    private readonly IRamOptimizer _optimizer;
    private readonly Func<DateTime> _utcNow;
    private readonly AutoOptimizePolicy _autoOptimizePolicy = new();
    private readonly List<double> _ramHistory = new(HistoryMaxPoints);
    private readonly List<double> _cpuHistory = new(HistoryMaxPoints);

    private int _tickCount;
    private string? _lastErrorText;
    private DateTime _lastErrorUtc = DateTime.MinValue;

    private SystemMetricsSnapshot? _snapshot;
    private IReadOnlyList<ProcessMemoryItem> _topProcesses = Array.Empty<ProcessMemoryItem>();
    private double _sessionFreedRamMb;
    private double _sessionCleanedCacheMb;
    private string _diskCacheSizeText = Strings.Cache_Calculating;
    private string _lastActionBannerText = Strings.Banner_Ready;
    private bool _isBusy;

    public DashboardViewModel(
        ISettingsStore settings,
        ISystemMonitor monitor,
        IRamOptimizer optimizer,
        Func<DateTime>? utcNow = null)
    {
        _settings = settings;
        _monitor = monitor;
        _optimizer = optimizer;
        _utcNow = utcNow ?? (() => DateTime.UtcNow);

        // Historiales en 0 para los gráficos de 60 s
        for (int i = 0; i < HistoryMaxPoints; i++)
        {
            _ramHistory.Add(0);
            _cpuHistory.Add(0);
        }
    }

    public event PropertyChangedEventHandler? PropertyChanged;

    public AppSettingsData Settings => _settings.Current;
    public bool IsRunningAsAdmin => _optimizer.IsRunningAsAdmin;
    public string CpuModelName => _monitor.CpuModelName;
    public int LogicalCores => _monitor.LogicalCores;

    public ObservableCollection<string> ActivityLog { get; } = new();
    public IReadOnlyList<double> RamHistory => _ramHistory;
    public IReadOnlyList<double> CpuHistory => _cpuHistory;

    /// <summary>
    /// Última lectura de telemetría; null hasta la primera. Avisa en cada lectura, aunque los valores
    /// se repitan, porque los historiales cambian igual.
    /// </summary>
    public SystemMetricsSnapshot? Snapshot
    {
        get => _snapshot;
        private set
        {
            _snapshot = value;
            PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(nameof(Snapshot)));
        }
    }

    public IReadOnlyList<ProcessMemoryItem> TopProcesses
    {
        get => _topProcesses;
        private set => SetField(ref _topProcesses, value);
    }

    public double SessionFreedRamMb
    {
        get => _sessionFreedRamMb;
        private set => SetField(ref _sessionFreedRamMb, value);
    }

    public double SessionCleanedCacheMb
    {
        get => _sessionCleanedCacheMb;
        private set => SetField(ref _sessionCleanedCacheMb, value);
    }

    public string DiskCacheSizeText
    {
        get => _diskCacheSizeText;
        private set => SetField(ref _diskCacheSizeText, value);
    }

    public string LastActionBannerText
    {
        get => _lastActionBannerText;
        private set => SetField(ref _lastActionBannerText, value);
    }

    /// <summary>true mientras corre una acción; la ventana deshabilita los botones.</summary>
    public bool IsBusy
    {
        get => _isBusy;
        private set => SetField(ref _isBusy, value);
    }

    // =========================================================================
    // FORMATOS Y ESTADO (funciones puras)
    // =========================================================================

    /// <summary>"512.0 MB" o "1.50 GB".</summary>
    public static string FormatSize(double mb)
    {
        return mb >= 1024 ? $"{mb / 1024.0:N2} GB" : $"{mb:N1} MB";
    }

    public static string FormatCooldown(TimeSpan cooldown)
    {
        return cooldown.TotalMinutes >= 1
            ? $"{cooldown.TotalMinutes:N0} min"
            : $"{cooldown.TotalSeconds:N0} s";
    }

    /// <summary>Nivel de un medidor: alto desde 85 %, moderado desde 68 %.</summary>
    public static LoadLevel GetLoadLevel(double percent)
    {
        if (percent >= 85.0)
        {
            return LoadLevel.High;
        }

        return percent >= 68.0 ? LoadLevel.Moderate : LoadLevel.Normal;
    }

    /// <summary>Estado del sistema según la RAM (68 % / 85 %) y la CPU (70 % / 90 %).</summary>
    public static (LoadLevel Level, string Title) DescribeHealth(double ramPercent, double cpuPercent)
    {
        if (ramPercent >= 85.0 || cpuPercent >= 90.0)
        {
            return (LoadLevel.High, string.Format(Strings.Health_HighFormat, ramPercent, cpuPercent));
        }

        if (ramPercent >= 68.0 || cpuPercent >= 70.0)
        {
            return (LoadLevel.Moderate, string.Format(Strings.Health_ModerateFormat, ramPercent, cpuPercent));
        }

        return (LoadLevel.Normal, string.Format(Strings.Health_OptimalFormat, ramPercent, cpuPercent));
    }

    // =========================================================================
    // REGISTRO DE EVENTOS
    // =========================================================================

    public void AddLog(string message)
    {
        ActivityLog.Insert(0, $"[{_utcNow().ToLocalTime():HH:mm:ss}] {message}");
        while (ActivityLog.Count > ActivityLogMaxEntries)
        {
            ActivityLog.RemoveAt(ActivityLog.Count - 1);
        }
    }

    public void ClearLog()
    {
        ActivityLog.Clear();
        AddLog(Strings.Log_Cleared);
    }

    /// <summary>
    /// Muestra un error no controlado en el banner y el registro. El mismo error repetido en menos de
    /// 30 s se registra una vez, para no llenar el registro si falla en cada ciclo de telemetría.
    /// </summary>
    public void ReportUnexpectedError(string errorMessage)
    {
        string text = string.Format(Strings.Error_UnexpectedFormat, errorMessage);
        DateTime nowUtc = _utcNow();
        if (text == _lastErrorText && nowUtc - _lastErrorUtc < ErrorRepeatWindow)
        {
            return;
        }

        _lastErrorText = text;
        _lastErrorUtc = nowUtc;
        LastActionBannerText = $"⚠️ {text}";
        AddLog(string.Format(Strings.Log_ErrorFormat, text, ErrorLog.FilePath));
    }

    // =========================================================================
    // TELEMETRÍA
    // =========================================================================

    /// <summary>Registro de inicio, primera lectura de telemetría y lista de procesos.</summary>
    public async Task InitializeAsync()
    {
        AddLog(Strings.Log_Started);
        AddLog(IsRunningAsAdmin ? Strings.Log_AdminMode : Strings.Log_StandardUserMode);

        RefreshTelemetry();
        await RefreshProcessesAsync();
    }

    /// <summary>Mide los temporales sin banner ni registro (escaneo inicial en segundo plano).</summary>
    public async Task RefreshCacheSizeAsync()
    {
        var scan = await _optimizer.ScanSystemCacheAsync();
        DiskCacheSizeText = $"{scan.TotalSizeMb:N1} MB";
    }

    /// <summary>Toma una lectura de telemetría y la agrega a los historiales.</summary>
    public SystemMetricsSnapshot RefreshTelemetry()
    {
        var snap = _monitor.GetMetricsSnapshot();
        PushHistory(_ramHistory, snap.RamUsagePercent);
        PushHistory(_cpuHistory, snap.CpuUsagePercent);
        Snapshot = snap;
        return snap;
    }

    /// <summary>Un ciclo del temporizador: lectura, refresco periódico de procesos y auto-optimización.</summary>
    public async Task TickAsync()
    {
        _tickCount++;
        var snapshot = RefreshTelemetry();

        if (_tickCount % ProcessRefreshEveryTicks == 0 && !IsBusy)
        {
            await RefreshProcessesAsync();
        }

        int threshold = Settings.AutoOptimizeThresholdPercent;

        // Auto-optimización si supera el umbral; la política evita recortes en bucle (histéresis y espera creciente)
        if (Settings.AutoOptimizeEnabled &&
            !IsBusy &&
            _autoOptimizePolicy.ShouldTrim(snapshot.RamUsagePercent, threshold, _utcNow()))
        {
            DateTime trimStartUtc = _utcNow();
            AddLog(string.Format(Strings.AutoLog_HighRamFormat, snapshot.RamUsagePercent, threshold));
            var after = await ReleaseRamAsync();

            bool waitIncreased = _autoOptimizePolicy.RecordTrim(after.RamUsagePercent, threshold, trimStartUtc);
            double rearmBelow = threshold - AutoOptimizePolicy.RearmMarginPercent;
            if (after.RamUsagePercent >= rearmBelow)
            {
                AddLog(string.Format(Strings.AutoLog_StillHighFormat, after.RamUsagePercent, rearmBelow));
            }

            if (waitIncreased)
            {
                AddLog(string.Format(Strings.AutoLog_WaitIncreasedFormat, FormatCooldown(_autoOptimizePolicy.Cooldown)));
            }
        }
    }

    public async Task RefreshProcessesAsync(bool requestedByUser = false)
    {
        TopProcesses = await Task.Run(() => _monitor.GetTopRamProcesses(12));
        if (requestedByUser)
        {
            AddLog(Strings.Log_ProcessesRefreshed);
        }
    }

    private static void PushHistory(List<double> history, double value)
    {
        if (history.Count >= HistoryMaxPoints)
        {
            history.RemoveAt(0);
        }

        history.Add(Math.Clamp(value, 0.0, 100.0));
    }

    // =========================================================================
    // ACCIONES
    // =========================================================================

    /// <summary>
    /// 1-Clic: liberar RAM, purgar la Standby List (solo como Administrador y si está activada) y limpiar
    /// temporales. No hace nada si ya hay otra acción en curso.
    /// </summary>
    public async Task OneClickOptimizeAsync()
    {
        if (IsBusy)
        {
            return;
        }

        IsBusy = true;
        try
        {
            AddLog(Strings.OneClick_LogStart);

            // 1. Liberar Working Sets de RAM
            var ramResult = await _optimizer.ReleaseRamWorkingSetsAsync();
            double availableGainMb = ramResult.FreedRamMb;
            AddLog(ramResult.SummaryMessage);

            // 2. Purgar Standby List si es Administrador y está habilitado en Configuración.
            // La caché descartada se informa aparte: las páginas recortadas en el paso 1 pasan a la
            // Standby List, así que sumarla a la RAM liberada las contaría dos veces.
            double standbyCacheMb = 0;
            if (IsRunningAsAdmin && Settings.PurgeStandbyOnOneClick)
            {
                var standbyResult = await _optimizer.PurgeRamStandbyCacheAsync();
                standbyCacheMb = standbyResult.CachePurgedMb;
                availableGainMb += standbyResult.FreedRamMb;
                AddLog(standbyResult.SummaryMessage);
            }

            SessionFreedRamMb += availableGainMb;

            // 3. Limpiar Caché Temporal y (opcionalmente) DNS
            var diskResult = await _optimizer.CleanSystemCacheAsync(Settings.FlushDnsOnClean);
            SessionCleanedCacheMb += diskResult.FreedDiskMb;
            AddLog(diskResult.SummaryMessage);

            RefreshTelemetry();
            await RefreshProcessesAsync();

            var postScan = await _optimizer.ScanSystemCacheAsync();
            DiskCacheSizeText = $"{postScan.TotalSizeMb:N1} MB";

            string standbySuffix = standbyCacheMb > 0 ? string.Format(Strings.OneClick_StandbySuffixFormat, standbyCacheMb) : "";
            string dnsSuffix = diskResult.DnsFlushed ? Strings.OneClick_DnsSuffix : "";
            LastActionBannerText = string.Format(
                Strings.OneClick_DoneFormat, availableGainMb, standbySuffix, diskResult.FreedDiskMb, dnsSuffix);

            AddLog(Strings.OneClick_LogDone);
        }
        finally
        {
            IsBusy = false;
        }
    }

    /// <summary>
    /// Libera los working sets y devuelve la lectura de telemetría tomada justo después (o la última si
    /// ya había otra acción en curso).
    /// </summary>
    public async Task<SystemMetricsSnapshot> ReleaseRamAsync()
    {
        if (IsBusy)
        {
            return Snapshot ?? RefreshTelemetry();
        }

        IsBusy = true;
        try
        {
            var result = await _optimizer.ReleaseRamWorkingSetsAsync();
            SessionFreedRamMb += result.FreedRamMb;
            LastActionBannerText = $"✅ {result.SummaryMessage}";
            AddLog(result.SummaryMessage);

            var snapshotAfter = RefreshTelemetry();
            await RefreshProcessesAsync();
            return snapshotAfter;
        }
        finally
        {
            IsBusy = false;
        }
    }

    public async Task PurgeStandbyAsync()
    {
        if (IsBusy)
        {
            return;
        }

        IsBusy = true;
        try
        {
            var result = await _optimizer.PurgeRamStandbyCacheAsync();
            if (result.Success)
            {
                // Solo cuenta la memoria disponible ganada, no la caché descartada
                SessionFreedRamMb += result.FreedRamMb;
                LastActionBannerText = $"✅ {result.SummaryMessage}";
            }
            else
            {
                LastActionBannerText = $"ℹ️ {result.SummaryMessage}";
            }

            AddLog(result.SummaryMessage);
            RefreshTelemetry();
        }
        finally
        {
            IsBusy = false;
        }
    }

    public async Task ScanCacheAsync()
    {
        if (IsBusy)
        {
            return;
        }

        IsBusy = true;
        try
        {
            DiskCacheSizeText = Strings.Cache_Scanning;
            var scan = await _optimizer.ScanSystemCacheAsync();
            DiskCacheSizeText = $"{scan.TotalSizeMb:N1} MB";
            LastActionBannerText = $"🔍 {scan.DetailsMessage}";
            AddLog(scan.DetailsMessage);
        }
        finally
        {
            IsBusy = false;
        }
    }

    public async Task CleanCacheAsync()
    {
        if (IsBusy)
        {
            return;
        }

        IsBusy = true;
        try
        {
            var clean = await _optimizer.CleanSystemCacheAsync(Settings.FlushDnsOnClean);
            SessionCleanedCacheMb += clean.FreedDiskMb;
            LastActionBannerText = $"✅ {clean.SummaryMessage}";
            AddLog(clean.SummaryMessage);

            var scanAfter = await _optimizer.ScanSystemCacheAsync();
            DiskCacheSizeText = $"{scanAfter.TotalSizeMb:N1} MB";
        }
        finally
        {
            IsBusy = false;
        }
    }

    public async Task TrimProcessAsync(ProcessMemoryItem item)
    {
        if (IsBusy)
        {
            return;
        }

        IsBusy = true;
        try
        {
            var (success, freedMb, message) = await _optimizer.TrimSingleProcessAsync(item.Pid, item.Name);
            if (success && freedMb > 0)
            {
                SessionFreedRamMb += freedMb;
            }

            LastActionBannerText = success ? $"✅ {message}" : $"ℹ️ {message}";
            AddLog(message);

            RefreshTelemetry();
            await RefreshProcessesAsync();
        }
        finally
        {
            IsBusy = false;
        }
    }

    /// <summary>Pide reiniciar como Administrador; devuelve true si la app debe cerrarse.</summary>
    public bool TryRestartAsAdministrator()
    {
        if (IsRunningAsAdmin)
        {
            return false;
        }

        if (_optimizer.TryRestartAsAdministrator())
        {
            return true;
        }

        AddLog(Strings.Log_ElevationCancelled);
        return false;
    }

    // =========================================================================
    // AJUSTES
    // =========================================================================

    public void SetAutoOptimize(bool enabled)
    {
        Settings.AutoOptimizeEnabled = enabled;
        _settings.SaveSettings();
        if (enabled)
        {
            _autoOptimizePolicy.Reset();
        }

        AddLog(enabled
            ? string.Format(Strings.SettingsLog_AutoOnFormat, Settings.AutoOptimizeThresholdPercent)
            : Strings.SettingsLog_AutoOff);
    }

    public void SetAutoOptimizeThreshold(int thresholdPercent)
    {
        Settings.AutoOptimizeThresholdPercent = AppSettingsData.NormalizeAutoOptimizeThreshold(thresholdPercent);
        _settings.SaveSettings();
    }

    public void SetCleaningOptions(bool flushDns, bool purgeStandbyOnOneClick)
    {
        Settings.FlushDnsOnClean = flushDns;
        Settings.PurgeStandbyOnOneClick = purgeStandbyOnOneClick;
        _settings.SaveSettings();
    }

    public void SetTelemetryInterval(int intervalMs)
    {
        int normalized = AppSettingsData.NormalizeTelemetryInterval(intervalMs);
        Settings.TelemetryIntervalMs = normalized;
        _settings.SaveSettings();
        AddLog(string.Format(Strings.SettingsLog_IntervalFormat, normalized / 1000.0));
    }

    public void ResetDefaults()
    {
        _settings.ResetToDefaults();
        AddLog(Strings.SettingsLog_DefaultsRestored);
    }

    private void SetField<T>(ref T field, T value, [CallerMemberName] string? propertyName = null)
    {
        if (EqualityComparer<T>.Default.Equals(field, value))
        {
            return;
        }

        field = value;
        PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(propertyName));
    }
}
