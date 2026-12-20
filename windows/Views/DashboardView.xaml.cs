using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Shapes;
using SylverOptimizer.Resources;
using SylverOptimizer.Services;
using SylverOptimizer.ViewModels;

namespace SylverOptimizer.Views;

/// <summary>
/// Main dashboard view: displays live RAM/CPU telemetry, history charts, top processes,
/// and the activity log, forwarding user actions directly to <see cref="DashboardViewModel"/>.
/// </summary>
public partial class DashboardView : UserControl
{
    private static readonly SolidColorBrush BrushWarning = CreateFrozenBrush(Color.FromRgb(0xFF, 0xB3, 0x00));
    private static readonly SolidColorBrush BrushCritical = CreateFrozenBrush(Color.FromRgb(0xFF, 0x52, 0x52));

    private DashboardViewModel? _viewModel;
    private SolidColorBrush _currentAccentPrimaryBrush = CreateFrozenBrush(Color.FromRgb(0x00, 0xE6, 0x76));
    private SolidColorBrush _currentAccentSecondaryBrush = CreateFrozenBrush(Color.FromRgb(0x00, 0xB0, 0xFF));

    public DashboardView()
    {
        InitializeComponent();
    }

    /// <summary>
    /// Attaches the dashboard to its ViewModel, populates static hardware headers, and renders initial state.
    /// </summary>
    public void Initialize(DashboardViewModel viewModel)
    {
        if (_viewModel is not null)
        {
            _viewModel.PropertyChanged -= ViewModel_PropertyChanged;
        }

        _viewModel = viewModel;
        ActivityLogListBox.ItemsSource = _viewModel.ActivityLog;

        CpuModelPopupText.Text = _viewModel.CpuModelName;
        CpuDetailsPopupText.Text = string.Format(Strings.Cpu_PopupDetailsFormat, _viewModel.LogicalCores);
        CpuInfoButton.ToolTip = string.Format(Strings.Cpu_InfoButtonToolTipFormat, _viewModel.CpuModelName);
        CpuCoresShortText.Text = string.Format(Strings.Cpu_LogicalCoresFormat, _viewModel.LogicalCores);
        RamTotalHeaderLabel.Text = string.Format(Strings.Ram_TotalFormat, 0.0);

        _viewModel.PropertyChanged += ViewModel_PropertyChanged;

        // Sync initial state from the ViewModel before the first telemetry sample arrives
        TopProcessesListBox.ItemsSource = _viewModel.TopProcesses;
        SessionRamFreedText.Text = DashboardViewModel.FormatSize(_viewModel.SessionFreedRamMb);
        SessionCacheCleanedText.Text = DashboardViewModel.FormatSize(_viewModel.SessionCleanedCacheMb);
        DiskCacheSizeText.Text = _viewModel.DiskCacheSizeText;
        LastActionBannerText.Text = _viewModel.LastActionBannerText;
        SetButtonsEnabled(!_viewModel.IsBusy);
        RenderTelemetry();
    }

    /// <summary>
    /// Updates the theme accent brushes used for gauges and health status, then repaints telemetry.
    /// </summary>
    public void ApplyAccentBrushes(SolidColorBrush primary, SolidColorBrush secondary)
    {
        _currentAccentPrimaryBrush = primary;
        _currentAccentSecondaryBrush = secondary;

        // Repaint gauges and status indicator with the new theme colors without taking another sample
        RenderTelemetry();
    }

    public void UpdateCleanDiskButtonLabel(bool flushDns)
    {
        CleanDiskCacheButton.Content = flushDns
            ? Strings.Cache_CleanButtonWithDns
            : Strings.Cache_CleanButton;
    }

    // =========================================================================
    // VIEWMODEL STATE SYNC
    // =========================================================================

    private void ViewModel_PropertyChanged(object? sender, PropertyChangedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        switch (e.PropertyName)
        {
            case nameof(DashboardViewModel.Snapshot):
                RenderTelemetry();
                break;
            case nameof(DashboardViewModel.TopProcesses):
                TopProcessesListBox.ItemsSource = _viewModel.TopProcesses;
                break;
            case nameof(DashboardViewModel.SessionFreedRamMb):
                SessionRamFreedText.Text = DashboardViewModel.FormatSize(_viewModel.SessionFreedRamMb);
                break;
            case nameof(DashboardViewModel.SessionCleanedCacheMb):
                SessionCacheCleanedText.Text = DashboardViewModel.FormatSize(_viewModel.SessionCleanedCacheMb);
                break;
            case nameof(DashboardViewModel.DiskCacheSizeText):
                DiskCacheSizeText.Text = _viewModel.DiskCacheSizeText;
                break;
            case nameof(DashboardViewModel.LastActionBannerText):
                LastActionBannerText.Text = _viewModel.LastActionBannerText;
                break;
            case nameof(DashboardViewModel.IsBusy):
                SetButtonsEnabled(!_viewModel.IsBusy);
                break;
        }
    }

    private void SetButtonsEnabled(bool enabled)
    {
        OneClickOptimizeButton.IsEnabled = enabled;
        ReleaseRamButton.IsEnabled = enabled;
        PurgeStandbyButton.IsEnabled = enabled;
        ScanDiskCacheButton.IsEnabled = enabled;
        CleanDiskCacheButton.IsEnabled = enabled;
        RefreshProcessesButton.IsEnabled = enabled;

        // Includes the per-row release buttons inside the process list
        TopProcessesListBox.IsEnabled = enabled;
    }

    // =========================================================================
    // TELEMETRY, GAUGES, AND REAL-TIME CHARTS
    // =========================================================================

    /// <summary>Renders the latest telemetry sample from the ViewModel (no-op before the first sample).</summary>
    private void RenderTelemetry()
    {
        if (_viewModel?.Snapshot is not { } snap)
        {
            return;
        }

        // Update RAM labels
        RamTotalHeaderLabel.Text = string.Format(Strings.Ram_TotalFormat, snap.TotalRamGb);
        RamPercentText.Text = $"{snap.RamUsagePercent:N0}%";
        RamUsedShortText.Text = $"{snap.UsedRamGb:N1} / {snap.TotalRamGb:N1} GB";
        RamUsedDetailText.Text = $"{snap.UsedRamGb:N2} GB";
        RamAvailableDetailText.Text = $"{snap.AvailableRamGb:N2} GB";
        RamCacheDetailText.Text = $"{snap.SystemCacheGb:N2} GB";
        RamCommitDetailText.Text = $"{snap.CommitTotalGb:N1} / {snap.CommitLimitGb:N1} GB";

        // Update CPU labels
        CpuPercentText.Text = $"{snap.CpuUsagePercent:N0}%";
        CpuProcessesText.Text = snap.ProcessCount.ToString("N0");
        CpuThreadsText.Text = snap.ThreadCount.ToString("N0");
        CpuHandlesText.Text = snap.HandleCount.ToString("N0");

        // Update circular gauge strokes and arcs for the active theme
        RamGaugeArc.Stroke = GetLoadBrush(DashboardViewModel.GetLoadLevel(snap.RamUsagePercent), _currentAccentPrimaryBrush);
        CpuGaugeArc.Stroke = GetLoadBrush(DashboardViewModel.GetLoadLevel(snap.CpuUsagePercent), _currentAccentSecondaryBrush);

        UpdateCircularArc(RamGaugeArc, snap.RamUsagePercent, 126, 126, 58);
        UpdateCircularArc(CpuGaugeArc, snap.CpuUsagePercent, 126, 126, 58);

        // Update global system health indicator
        var (healthLevel, healthTitle) = DashboardViewModel.DescribeHealth(snap.RamUsagePercent, snap.CpuUsagePercent);
        HealthStatusDot.Fill = GetLoadBrush(healthLevel, _currentAccentPrimaryBrush);
        HealthStatusTitle.Text = healthTitle;

        // Render 60-second history charts
        RenderChart(RamChartCanvas, RamLinePolyline, RamAreaPolygon, _viewModel.RamHistory);
        RenderChart(CpuChartCanvas, CpuLinePolyline, CpuAreaPolygon, _viewModel.CpuHistory);
    }

    private static SolidColorBrush GetLoadBrush(LoadLevel level, SolidColorBrush normalBrush)
    {
        return level switch
        {
            LoadLevel.High => BrushCritical,
            LoadLevel.Moderate => BrushWarning,
            _ => normalBrush
        };
    }

    private static void UpdateCircularArc(Path pathElement, double percentage, double width, double height, double radius)
    {
        double clamped = Math.Clamp(percentage, 0.5, 99.9);
        double angle = (clamped / 100.0) * 360.0;

        double centerX = width / 2.0;
        double centerY = height / 2.0;

        double startAngleRad = -Math.PI / 2.0;
        double endAngleRad = startAngleRad + (angle * Math.PI / 180.0);

        Point startPoint = new(
            centerX + radius * Math.Cos(startAngleRad),
            centerY + radius * Math.Sin(startAngleRad));

        Point endPoint = new(
            centerX + radius * Math.Cos(endAngleRad),
            centerY + radius * Math.Sin(endAngleRad));

        bool isLargeArc = angle > 180.0;

        var arcSegment = new ArcSegment(
            endPoint,
            new Size(radius, radius),
            0,
            isLargeArc,
            SweepDirection.Clockwise,
            true);

        var figure = new PathFigure(startPoint, new[] { arcSegment }, false);
        var geometry = new PathGeometry(new[] { figure });
        pathElement.Data = geometry;
    }

    private static void RenderChart(Canvas canvas, Polyline line, Polygon area, IReadOnlyList<double> values)
    {
        double w = canvas.ActualWidth;
        double h = canvas.ActualHeight;
        if (w <= 10 || h <= 10 || values.Count < 2)
        {
            return;
        }

        var linePoints = new PointCollection(values.Count);
        var areaPoints = new PointCollection(values.Count + 2)
        {
            new Point(0, h)
        };

        double stepX = w / (DashboardViewModel.HistoryMaxPoints - 1);

        for (int i = 0; i < values.Count; i++)
        {
            double x = i * stepX;
            double normalized = Math.Clamp(values[i] / 100.0, 0.0, 1.0);
            double y = h - (normalized * (h - 6)) - 3;

            var pt = new Point(x, y);
            linePoints.Add(pt);
            areaPoints.Add(pt);
        }

        areaPoints.Add(new Point(w, h));

        line.Points = linePoints;
        area.Points = areaPoints;
    }

    private void RamChartCanvas_SizeChanged(object sender, SizeChangedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        RenderChart(RamChartCanvas, RamLinePolyline, RamAreaPolygon, _viewModel.RamHistory);
    }

    private void CpuChartCanvas_SizeChanged(object sender, SizeChangedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        RenderChart(CpuChartCanvas, CpuLinePolyline, CpuAreaPolygon, _viewModel.CpuHistory);
    }

    // =========================================================================
    // USER ACTIONS AND POPUPS
    // =========================================================================

    private void CpuInfoButton_Click(object sender, RoutedEventArgs e)
    {
        CpuInfoPopup.IsOpen = true;
    }

    private void CloseCpuInfoPopup_MouseLeftButtonUp(object sender, MouseButtonEventArgs e)
    {
        CpuInfoPopup.IsOpen = false;
    }

    private async void OneClickOptimizeButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        OneClickOptimizeButton.Content = Strings.OneClick_Busy;
        try
        {
            await _viewModel.OneClickOptimizeAsync();
        }
        finally
        {
            OneClickOptimizeButton.Content = Strings.OneClick_Button;
        }
    }

    private async void ReleaseRamButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        await _viewModel.ReleaseRamAsync();
    }

    private async void PurgeStandbyButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        await _viewModel.PurgeStandbyAsync();
    }

    private async void ScanDiskCacheButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        await _viewModel.ScanCacheAsync();
    }

    private async void CleanDiskCacheButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        await _viewModel.CleanCacheAsync();
    }

    private async void TrimSingleProcessButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        if (sender is Button { Tag: ProcessMemoryItem item })
        {
            await _viewModel.TrimProcessAsync(item);
        }
    }

    private async void RefreshProcessesButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel is null)
        {
            return;
        }

        await _viewModel.RefreshProcessesAsync(requestedByUser: true);
    }

    private void ClearLogButton_Click(object sender, RoutedEventArgs e)
    {
        _viewModel?.ClearLog();
    }

    private static SolidColorBrush CreateFrozenBrush(Color color)
    {
        var brush = new SolidColorBrush(color);
        brush.Freeze();
        return brush;
    }
}
