using System;
using System.Windows;
using System.Windows.Media;
using System.Windows.Threading;
using SylverOptimizer.Resources;
using SylverOptimizer.Services;
using SylverOptimizer.ViewModels;

namespace SylverOptimizer;

/// <summary>
/// Shell window hosting the global header, view navigation, telemetry timer, and theme application.
/// All dashboard logic lives in <see cref="DashboardViewModel"/>; section UI lives in dedicated views.
/// </summary>
public partial class MainWindow : Window
{
    private readonly DashboardViewModel _viewModel;
    private readonly AppSettingsService _settingsService;
    private readonly DispatcherTimer _telemetryTimer;

    private bool _isSyncingHeaderUi;
    private SolidColorBrush _currentAccentPrimaryBrush = CreateFrozenBrush(Color.FromRgb(0x00, 0xE6, 0x76));

    public MainWindow()
    {
        InitializeComponent();
        EnsureWindowFitsWorkArea();
        SourceInitialized += (_, _) => EnsureWindowFitsWorkArea();

        _settingsService = new AppSettingsService();
        _viewModel = new DashboardViewModel(_settingsService, new SystemMonitorService(), new OptimizerService());

        DashboardView.Initialize(_viewModel);
        WireSettingsViewEvents();

        _telemetryTimer = new DispatcherTimer
        {
            Interval = TimeSpan.FromMilliseconds(_settingsService.Current.TelemetryIntervalMs)
        };
        _telemetryTimer.Tick += TelemetryTimer_Tick;

        LoadAndApplySettingsToUi(saveTheme: false);
        ConfigureHeaderAndPrivilegeState();

        Loaded += MainWindow_Loaded;
    }

    private async void MainWindow_Loaded(object sender, RoutedEventArgs e)
    {
        await _viewModel.InitializeAsync();
        _telemetryTimer.Start();

        // Quick initial background cache scan
        await _viewModel.RefreshCacheSizeAsync();
    }

    private void WireSettingsViewEvents()
    {
        SettingsView.BackRequested += (_, _) => SwitchMainView(showSettings: false);
        SettingsView.ResetRequested += SettingsView_ResetRequested;
        SettingsView.ThemeSelected += SettingsView_ThemeSelected;
        SettingsView.AutoOptimizeChanged += SettingsView_AutoOptimizeChanged;
        SettingsView.AutoThresholdChanged += SettingsView_AutoThresholdChanged;
        SettingsView.CleaningOptionsChanged += SettingsView_CleaningOptionsChanged;
        SettingsView.TelemetryIntervalSelected += SettingsView_TelemetryIntervalSelected;
    }

    private void ConfigureHeaderAndPrivilegeState()
    {
        if (_viewModel.IsRunningAsAdmin)
        {
            AdminElevateButton.Content = Strings.Admin_Active;
            AdminElevateButton.IsEnabled = false;
            AdminElevateButton.Foreground = _currentAccentPrimaryBrush;
        }
        else
        {
            AdminElevateButton.Content = Strings.Admin_Elevate;
            AdminElevateButton.ToolTip = Strings.Admin_ElevateToolTip;
        }
    }

    private void EnsureWindowFitsWorkArea()
    {
        if (WindowState != WindowState.Normal)
        {
            return;
        }

        Rect workArea = SystemParameters.WorkArea;

        if (Width > workArea.Width - 16)
        {
            Width = Math.Max(MinWidth, workArea.Width - 16);
        }

        if (Height > workArea.Height - 16)
        {
            Height = Math.Max(MinHeight, workArea.Height - 16);
        }

        if (!double.IsNaN(Top))
        {
            if (Top < workArea.Top)
            {
                Top = workArea.Top + 4;
            }
            else if (Top + Height > workArea.Bottom)
            {
                Top = Math.Max(workArea.Top, workArea.Bottom - Height);
            }
        }

        if (!double.IsNaN(Left))
        {
            if (Left < workArea.Left)
            {
                Left = workArea.Left + 4;
            }
            else if (Left + Width > workArea.Right)
            {
                Left = Math.Max(workArea.Left, workArea.Right - Width);
            }
        }
    }

    /// <summary>
    /// Displays an unhandled error in the banner and activity log (called by App) without closing the app.
    /// </summary>
    public void ReportUnexpectedError(Exception exception)
    {
        _viewModel.ReportUnexpectedError(exception.Message);
    }

    // =========================================================================
    // NAVIGATION, COLOR THEMES, AND SETTINGS COORDINATION
    // =========================================================================

    private void NavDashboardButton_Click(object sender, RoutedEventArgs e)
    {
        SwitchMainView(showSettings: false);
    }

    private void NavSettingsButton_Click(object sender, RoutedEventArgs e)
    {
        SwitchMainView(showSettings: true);
    }

    private void SwitchMainView(bool showSettings)
    {
        DashboardView.Visibility = showSettings ? Visibility.Collapsed : Visibility.Visible;
        SettingsView.Visibility = showSettings ? Visibility.Visible : Visibility.Collapsed;

        var activeStyle = (Style)FindResource("CyanActionButton");
        var inactiveStyle = (Style)FindResource("SecondaryActionButton");

        NavDashboardButton.Style = showSettings ? inactiveStyle : activeStyle;
        NavSettingsButton.Style = showSettings ? activeStyle : inactiveStyle;
    }

    private void LoadAndApplySettingsToUi(bool saveTheme)
    {
        _isSyncingHeaderUi = true;
        try
        {
            var cfg = _settingsService.Current;

            ApplyColorTheme(cfg.ThemeId, saveChange: saveTheme);

            AutoOptimizeCheckBox.IsChecked = cfg.AutoOptimizeEnabled;
            AutoOptimizeCheckBox.Content = string.Format(
                Strings.AutoOptimize_QuickToggleFormat,
                cfg.AutoOptimizeThresholdPercent);

            SettingsView.SyncSettings(cfg);
            DashboardView.UpdateCleanDiskButtonLabel(cfg.FlushDnsOnClean);
            _telemetryTimer.Interval = TimeSpan.FromMilliseconds(cfg.TelemetryIntervalMs);
        }
        finally
        {
            _isSyncingHeaderUi = false;
        }
    }

    private void ApplyColorTheme(string themeId, bool saveChange)
    {
        var theme = _settingsService.GetThemeById(themeId);
        _settingsService.Current.ThemeId = theme.Id;

        var accentPrimaryBrush = CreateFrozenBrush(theme.AccentPrimary);
        var accentSecondaryBrush = CreateFrozenBrush(theme.AccentSecondary);
        _currentAccentPrimaryBrush = accentPrimaryBrush;

        if (Application.Current?.Resources is { } appResources)
        {
            appResources["WindowBgBrush"] = CreateFrozenBrush(theme.WindowBg);
            appResources["CardBgBrush"] = CreateFrozenBrush(theme.CardBg);
            appResources["CardBorderBrush"] = CreateFrozenBrush(theme.CardBorder);
            appResources["SubCardBgBrush"] = CreateFrozenBrush(theme.SubCardBg);
            appResources["SubCardBorderBrush"] = CreateFrozenBrush(theme.SubCardBorder);
            appResources["LogBgBrush"] = CreateFrozenBrush(theme.LogBg);
            appResources["TextPrimaryBrush"] = CreateFrozenBrush(theme.TextPrimary);
            appResources["TextSecondaryBrush"] = CreateFrozenBrush(theme.TextSecondary);
            appResources["TextMutedBrush"] = CreateFrozenBrush(theme.TextMuted);

            appResources["AccentGreenBrush"] = accentPrimaryBrush;
            appResources["AccentPrimaryButtonBgBrush"] = CreateFrozenBrush(theme.AccentPrimaryButtonBg);
            appResources["AccentPrimaryButtonFgBrush"] = CreateFrozenBrush(theme.AccentPrimaryButtonFg);

            appResources["AccentCyanBrush"] = accentSecondaryBrush;
            appResources["AccentSecondaryBgBrush"] = CreateFrozenBrush(theme.AccentSecondaryBg);
            appResources["AccentSecondaryBorderBrush"] = CreateFrozenBrush(theme.AccentSecondaryBorder);
            appResources["AccentSecondaryFgBrush"] = CreateFrozenBrush(theme.AccentSecondaryFg);

            appResources["AccentPurpleBrush"] = CreateFrozenBrush(theme.AccentTertiary);

            appResources["SecondaryButtonBgBrush"] = CreateFrozenBrush(theme.SecondaryButtonBg);
            appResources["SecondaryButtonHoverBgBrush"] = CreateFrozenBrush(theme.SecondaryButtonHoverBg);
            appResources["SecondaryButtonBorderBrush"] = CreateFrozenBrush(theme.SecondaryButtonBorder);

            appResources["BannerBorderBrush"] = CreateFrozenBrush(theme.BannerBorder);
            appResources["RamChartAreaBrush"] = CreateFrozenBrush(
                Color.FromArgb(0x2E, theme.AccentPrimary.R, theme.AccentPrimary.G, theme.AccentPrimary.B));
            appResources["CpuChartAreaBrush"] = CreateFrozenBrush(
                Color.FromArgb(0x2E, theme.AccentSecondary.R, theme.AccentSecondary.G, theme.AccentSecondary.B));

            var logoGrad = new LinearGradientBrush
            {
                StartPoint = new Point(0, 0),
                EndPoint = new Point(1, 1)
            };
            logoGrad.GradientStops.Add(new GradientStop(theme.AccentPrimary, 0.0));
            logoGrad.GradientStops.Add(new GradientStop(theme.AccentSecondary, 1.0));
            logoGrad.Freeze();
            appResources["LogoGradientBrush"] = logoGrad;

            var bannerGrad = new LinearGradientBrush
            {
                StartPoint = new Point(0, 0),
                EndPoint = new Point(1, 0)
            };
            bannerGrad.GradientStops.Add(new GradientStop(theme.BannerGradStart, 0.0));
            bannerGrad.GradientStops.Add(new GradientStop(theme.BannerGradMid, 0.55));
            bannerGrad.GradientStops.Add(new GradientStop(theme.BannerGradEnd, 1.0));
            bannerGrad.Freeze();
            appResources["BannerGradientBrush"] = bannerGrad;
        }

        if (_viewModel.IsRunningAsAdmin)
        {
            AdminElevateButton.Foreground = _currentAccentPrimaryBrush;
        }

        DashboardView.ApplyAccentBrushes(accentPrimaryBrush, accentSecondaryBrush);
        SettingsView.UpdateSelectedTheme(theme, _settingsService.Themes);

        if (saveChange)
        {
            _settingsService.SaveSettings();
        }
    }

    private void AutoOptimizeCheckBox_Changed(object sender, RoutedEventArgs e)
    {
        if (_isSyncingHeaderUi)
        {
            return;
        }

        bool enabled = AutoOptimizeCheckBox.IsChecked == true;
        SettingsView.SetAutoOptimizeChecked(enabled);
        _viewModel.SetAutoOptimize(enabled);
    }

    private void SettingsView_ThemeSelected(object? sender, string themeId)
    {
        ApplyColorTheme(themeId, saveChange: true);
    }

    private void SettingsView_AutoOptimizeChanged(object? sender, bool enabled)
    {
        _isSyncingHeaderUi = true;
        try
        {
            AutoOptimizeCheckBox.IsChecked = enabled;
        }
        finally
        {
            _isSyncingHeaderUi = false;
        }

        _viewModel.SetAutoOptimize(enabled);
    }

    private void SettingsView_AutoThresholdChanged(object? sender, int threshold)
    {
        _viewModel.SetAutoOptimizeThreshold(threshold);
        AutoOptimizeCheckBox.Content = string.Format(
            Strings.AutoOptimize_QuickToggleFormat,
            _viewModel.Settings.AutoOptimizeThresholdPercent);
    }

    private void SettingsView_CleaningOptionsChanged(object? sender, (bool FlushDns, bool PurgeStandbyOnOneClick) options)
    {
        _viewModel.SetCleaningOptions(options.FlushDns, options.PurgeStandbyOnOneClick);
        DashboardView.UpdateCleanDiskButtonLabel(options.FlushDns);
    }

    private void SettingsView_TelemetryIntervalSelected(object? sender, int intervalMs)
    {
        _viewModel.SetTelemetryInterval(intervalMs);
        int appliedIntervalMs = _viewModel.Settings.TelemetryIntervalMs;
        _telemetryTimer.Interval = TimeSpan.FromMilliseconds(appliedIntervalMs);
        SettingsView.UpdateTelemetryIntervalButtons(appliedIntervalMs);
    }

    private void SettingsView_ResetRequested(object? sender, EventArgs e)
    {
        _viewModel.ResetDefaults();
        LoadAndApplySettingsToUi(saveTheme: true);
    }

    private async void TelemetryTimer_Tick(object? sender, EventArgs e)
    {
        await _viewModel.TickAsync();
    }

    private void AdminElevateButton_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel.TryRestartAsAdministrator())
        {
            Application.Current.Shutdown();
        }
    }

    private static SolidColorBrush CreateFrozenBrush(Color color)
    {
        var brush = new SolidColorBrush(color);
        brush.Freeze();
        return brush;
    }
}
