package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.PreviewViewport
import com.example.core.StudioSettings
import com.example.data.model.StorageStats
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.NexaLogoMark
import com.example.ui.components.StorageMeterCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MotionPreference
import com.example.ui.theme.NexaMotion

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    storageStats: StorageStats,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetMotion: (MotionPreference) -> Unit,
    onSetFontSize: (Int) -> Unit,
    onSetTabSize: (Int) -> Unit,
    onSetWordWrap: (Boolean) -> Unit,
    onSetLineNumbers: (Boolean) -> Unit,
    onSetAutoIndent: (Boolean) -> Unit,
    onSetAutoSave: (Boolean) -> Unit,
    onSetViewport: (PreviewViewport) -> Unit,
    onSetPreviewJs: (Boolean) -> Unit,
    onSetConsoleAutoOpen: (Boolean) -> Unit,
    onSetExecutionUrl: (String) -> Unit,
    onSetApkServerUrl: (String) -> Unit,
    onClearAllData: () -> Unit,
    onReplayIntro: () -> Unit = {},
    onOpenReleaseSheet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var execUrlInput by remember(settings.executionApiUrl) { mutableStateOf(settings.executionApiUrl) }
    var apkUrlInput by remember(settings.apkBuildServerUrl) { mutableStateOf(settings.apkBuildServerUrl) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text("Settings", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Customize appearance, motion, editor behavior, and optional servers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Theme & Motion
            item {
                SettingsSectionCard(title = "Appearance & Motion") {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Animations & Motion", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "System honors your Android reduced-motion setting automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MotionPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = settings.motionPreference == pref,
                                onClick = { onSetMotion(pref) },
                                label = { Text(pref.label) },
                                modifier = Modifier.testTag("motion_chip_${pref.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Editor preferences
            item {
                SettingsSectionCard(title = "Code Editor") {
                    StepperSettingRow(
                        label = "Font size",
                        valueText = "${settings.editorFontSizeSp} sp",
                        onDecrease = { onSetFontSize(settings.editorFontSizeSp - 1) },
                        onIncrease = { onSetFontSize(settings.editorFontSizeSp + 1) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    StepperSettingRow(
                        label = "Tab indentation",
                        valueText = "${settings.tabSize} spaces",
                        onDecrease = { onSetTabSize(settings.tabSize - 2) },
                        onIncrease = { onSetTabSize(settings.tabSize + 2) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SwitchSettingRow("Line numbers", "Show synced line numbers gutter", settings.showLineNumbers, onSetLineNumbers)
                    SwitchSettingRow("Word wrap", "Wrap long lines instead of horizontal scrolling", settings.wordWrap, onSetWordWrap)
                    SwitchSettingRow("Auto-indent", "Match indentation on Enter for blocks", settings.autoIndent, onSetAutoIndent)
                    SwitchSettingRow("Auto-save", "Persist edits locally after brief pause", settings.autoSave, onSetAutoSave)
                }
            }

            // Preview preferences
            item {
                SettingsSectionCard(title = "Live Preview") {
                    Text("Default viewport", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreviewViewport.entries.forEach { vp ->
                            FilterChip(
                                selected = settings.defaultViewport == vp,
                                onClick = { onSetViewport(vp) },
                                label = { Text(vp.label) }
                            )
                        }
                    }
                    SwitchSettingRow("JavaScript execution", "Allow JS inside sandboxed preview WebView", settings.previewJavaScriptEnabled, onSetPreviewJs)
                    SwitchSettingRow("Console on error", "Automatically highlight runtime errors", settings.previewAutoOpenConsoleOnError, onSetConsoleAutoOpen)
                }
            }

            // Local device storage summary
            item {
                StorageMeterCard(stats = storageStats)
            }

            // Collapsible advanced servers
            item {
                CollapsibleSettingsCard(
                    title = "Advanced: Runtime & APK Build Servers",
                    subtitle = "Optional endpoints for Python/Java/C++/PHP/C# execution and remote Gradle builds",
                    initiallyExpanded = false
                ) {
                    Text(
                        text = "Python, Java, C++, PHP, and C# require an external Piston-compatible execution endpoint. Genuine APK compilation on a remote server uses your configured Gradle build URL.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = execUrlInput,
                        onValueChange = { execUrlInput = it },
                        label = { Text("Code execution API URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { onSetExecutionUrl(execUrlInput) }) {
                        Icon(Icons.Outlined.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Runtime URL")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OutlinedTextField(
                        value = apkUrlInput,
                        onValueChange = { apkUrlInput = it },
                        label = { Text("APK build server URL (optional)") },
                        placeholder = { Text("https://your-gradle-builder.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { onSetApkServerUrl(apkUrlInput) }) {
                        Icon(Icons.Outlined.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Build Server URL")
                    }
                }
            }

            // Collapsible storage privacy & destructive reset
            item {
                CollapsibleSettingsCard(
                    title = "Storage Privacy & Danger Zone",
                    subtitle = "Offline privacy details and irreversible reset controls",
                    initiallyExpanded = false
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(
                            text = "All source files stay inside app-private storage on this device and are never uploaded unless you invoke online AI review, remote execution, APK builds, or GitHub push.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showClearConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("settings_clear_data_button")
                    ) {
                        Icon(Icons.Outlined.DeleteForever, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear All Local Project Data")
                    }
                }
            }

            // App info
            item {
                SettingsSectionCard(title = "Application Info") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NexaLogoMark(size = 44.dp)
                        Column {
                            Text("Nexa Omni Coding Site", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Code Your Future.  •  Version 1.0",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Offline-first Android coding studio • Encrypted Keystore token storage",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReplayIntro,
                            modifier = Modifier.weight(1f).testTag("settings_replay_intro_button")
                        ) {
                            Icon(Icons.Outlined.PlayCircleOutline, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Replay Intro", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenReleaseSheet,
                            modifier = Modifier.weight(1f).testTag("settings_release_sheet_button")
                        ) {
                            Icon(Icons.Outlined.RocketLaunch, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("GitHub APK", maxLines = 1)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showClearConfirm) {
        DeleteConfirmDialog(
            title = "Clear all local projects?",
            message = "This permanently removes every project, file, and folder saved on this device. Export any projects you want to keep as ZIP archives first.",
            confirmLabel = "Clear All Data",
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                onClearAllData()
                showClearConfirm = false
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun CollapsibleSettingsCard(
    title: String,
    subtitle: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val reducedMotion = LocalReducedMotion.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) fadeIn(NexaMotion.microTween(true))
                else fadeIn(NexaMotion.microTween(false)) + expandVertically(NexaMotion.microSpring(false)),
                exit = if (reducedMotion) fadeOut(NexaMotion.microTween(true))
                else fadeOut(NexaMotion.microTween(false)) + shrinkVertically(NexaMotion.microSpring(false))
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    content()
                }
            }
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StepperSettingRow(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = onDecrease) {
                Icon(Icons.Outlined.Remove, contentDescription = "Decrease $label")
            }
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            IconButton(onClick = onIncrease) {
                Icon(Icons.Outlined.Add, contentDescription = "Increase $label")
            }
        }
    }
}
