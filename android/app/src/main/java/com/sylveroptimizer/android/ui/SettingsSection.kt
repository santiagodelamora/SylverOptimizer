package com.sylveroptimizer.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sylveroptimizer.android.R
import com.sylveroptimizer.android.services.AppSettingsData
import com.sylveroptimizer.android.services.ColorThemeDefinition
import kotlin.math.roundToInt

@Composable
internal fun SettingsContent(
    themes: List<ColorThemeDefinition>,
    activeTheme: ColorThemeDefinition,
    currentSettings: AppSettingsData,
    canCloseOtherApps: Boolean,
    bannerGradient: Brush,
    onSelectTheme: (String) -> Unit,
    onUpdateSettings: (AppSettingsData, String?) -> Unit,
    onResetDefaults: () -> Unit,
    onBackToDashboard: () -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsBannerCard(
            activeTheme = activeTheme,
            bannerGradient = bannerGradient,
            onResetDefaults = onResetDefaults,
            onBackToDashboard = onBackToDashboard
        )

        ThemeSelectorCard(
            themes = themes,
            activeTheme = activeTheme,
            onSelectTheme = onSelectTheme
        )

        // Automation and RAM optimization (only where Android allows closing other apps).
        if (canCloseOtherApps) {
            AutoOptimizationCard(
                activeTheme = activeTheme,
                currentSettings = currentSettings,
                onUpdateSettings = onUpdateSettings
            )
        }

        MonitoringIntervalCard(
            activeTheme = activeTheme,
            currentSettings = currentSettings,
            onUpdateSettings = onUpdateSettings
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsBannerCard(
    activeTheme: ColorThemeDefinition,
    bannerGradient: Brush,
    onResetDefaults: () -> Unit,
    onBackToDashboard: () -> Unit
) {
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
}

@Composable
private fun ThemeSelectorCard(
    themes: List<ColorThemeDefinition>,
    activeTheme: ColorThemeDefinition,
    onSelectTheme: (String) -> Unit
) {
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

        // Two-column grid for the 8 color themes on mobile screens.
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
}

@Composable
private fun AutoOptimizationCard(
    activeTheme: ColorThemeDefinition,
    currentSettings: AppSettingsData,
    onUpdateSettings: (AppSettingsData, String?) -> Unit
) {
    val context = LocalContext.current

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

        // Auto-optimize RAM toggle.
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

        // Threshold slider.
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

        // Purge cached apps during 1-Click optimization.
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

@Composable
private fun MonitoringIntervalCard(
    activeTheme: ColorThemeDefinition,
    currentSettings: AppSettingsData,
    onUpdateSettings: (AppSettingsData, String?) -> Unit
) {
    val context = LocalContext.current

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
}
