using System;
using System.Collections.Generic;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using SylverOptimizer.Resources;
using SylverOptimizer.Services;

namespace SylverOptimizer.Views;

/// <summary>
/// Settings and color theme selection view. Emits decoupled events to <see cref="MainWindow"/>
/// and accepts UI state updates without directly owning settings persistence or timers.
/// </summary>
public partial class SettingsView : UserControl
{
    private bool _isSyncingUi;

    public SettingsView()
    {
        InitializeComponent();
    }

    public event EventHandler? BackRequested;
    public event EventHandler? ResetRequested;
    public event EventHandler<string>? ThemeSelected;
    public event EventHandler<bool>? AutoOptimizeChanged;
    public event EventHandler<int>? AutoThresholdChanged;
    public event EventHandler<(bool FlushDns, bool PurgeStandbyOnOneClick)>? CleaningOptionsChanged;
    public event EventHandler<int>? TelemetryIntervalSelected;

    /// <summary>
    /// Synchronizes all settings controls from persisted data without raising user-change events.
    /// </summary>
    public void SyncSettings(AppSettingsData cfg)
    {
        _isSyncingUi = true;
        try
        {
            SettingsAutoOptimizeCheckBox.IsChecked = cfg.AutoOptimizeEnabled;

            AutoThresholdSlider.Value = cfg.AutoOptimizeThresholdPercent;
            // Explicitly update the percentage label because the default slider value (85) does not re-fire ValueChanged
            AutoThresholdValueText.Text = $"{cfg.AutoOptimizeThresholdPercent}%";

            FlushDnsOnCleanCheckBox.IsChecked = cfg.FlushDnsOnClean;
            PurgeStandbyOnOneClickCheckBox.IsChecked = cfg.PurgeStandbyOnOneClick;

            UpdateTelemetryIntervalButtons(cfg.TelemetryIntervalMs);
        }
        finally
        {
            _isSyncingUi = false;
        }
    }

    /// <summary>
    /// Updates the auto-optimization checkbox when toggled from the global header, without echoing back an event.
    /// </summary>
    public void SetAutoOptimizeChecked(bool enabled)
    {
        _isSyncingUi = true;
        try
        {
            SettingsAutoOptimizeCheckBox.IsChecked = enabled;
        }
        finally
        {
            _isSyncingUi = false;
        }
    }

    public void UpdateSelectedTheme(ColorThemeDefinition activeTheme, IReadOnlyList<ColorThemeDefinition> allThemes)
    {
        SelectedThemeSummaryText.Text = string.Format(Strings.Themes_ActiveFormat, activeTheme.Name);

        var cards = new List<ThemeCardItem>(allThemes.Count);
        foreach (var theme in allThemes)
        {
            bool isSelected = string.Equals(theme.Id, activeTheme.Id, StringComparison.OrdinalIgnoreCase);
            cards.Add(new ThemeCardItem(theme, isSelected));
        }

        ThemesItemsControl.ItemsSource = cards;
    }

    public void UpdateTelemetryIntervalButtons(int intervalMs)
    {
        var activeStyle = (Style)FindResource("CyanActionButton");
        var inactiveStyle = (Style)FindResource("SecondaryActionButton");

        IntervalFastButton.Style = intervalMs == 500 ? activeStyle : inactiveStyle;
        IntervalNormalButton.Style = intervalMs == 1000 ? activeStyle : inactiveStyle;
        IntervalEcoButton.Style = intervalMs == 2000 ? activeStyle : inactiveStyle;
    }

    // =========================================================================
    // UI EVENT HANDLERS
    // =========================================================================

    private void BackButton_Click(object sender, RoutedEventArgs e)
    {
        BackRequested?.Invoke(this, EventArgs.Empty);
    }

    private void ResetSettingsButton_Click(object sender, RoutedEventArgs e)
    {
        ResetRequested?.Invoke(this, EventArgs.Empty);
    }

    private void ThemeCard_MouseLeftButtonUp(object sender, MouseButtonEventArgs e)
    {
        if (sender is FrameworkElement { Tag: string themeId })
        {
            ThemeSelected?.Invoke(this, themeId);
        }
    }

    private void SelectThemeButton_Click(object sender, RoutedEventArgs e)
    {
        if (sender is FrameworkElement { Tag: string themeId })
        {
            ThemeSelected?.Invoke(this, themeId);
            e.Handled = true;
        }
    }

    private void SettingsAutoOptimizeCheckBox_Changed(object sender, RoutedEventArgs e)
    {
        if (_isSyncingUi)
        {
            return;
        }

        AutoOptimizeChanged?.Invoke(this, SettingsAutoOptimizeCheckBox.IsChecked == true);
    }

    private void AutoThresholdSlider_ValueChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        int threshold = (int)Math.Round(e.NewValue);
        if (AutoThresholdValueText is not null)
        {
            AutoThresholdValueText.Text = $"{threshold}%";
        }

        // ValueChanged also fires during InitializeComponent before the host attaches handlers
        if (_isSyncingUi || !IsInitialized)
        {
            return;
        }

        AutoThresholdChanged?.Invoke(this, threshold);
    }

    private void CleaningOptionsCheckBox_Changed(object sender, RoutedEventArgs e)
    {
        if (_isSyncingUi)
        {
            return;
        }

        bool flushDns = FlushDnsOnCleanCheckBox.IsChecked == true;
        bool purgeStandby = PurgeStandbyOnOneClickCheckBox.IsChecked == true;
        CleaningOptionsChanged?.Invoke(this, (flushDns, purgeStandby));
    }

    private void TelemetryIntervalButton_Click(object sender, RoutedEventArgs e)
    {
        if (sender is Button { Tag: string tagStr } && int.TryParse(tagStr, out int intervalMs))
        {
            TelemetryIntervalSelected?.Invoke(this, intervalMs);
        }
    }
}
