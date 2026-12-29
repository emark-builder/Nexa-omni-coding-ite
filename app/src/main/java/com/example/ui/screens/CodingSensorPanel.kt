package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DiagnosticIssue
import com.example.data.model.IssueSeverity
import com.example.data.model.ProgrammingLanguage
import com.example.services.CodeSensorReport
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexaAmber
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaRose

/**
 * Compact live status strip docked right above the mobile coding keyboard bar.
 * Displays detected/pinned language + confidence, health score, E/W counts, and line count.
 */
@Composable
fun CodingSensorStatusStrip(
    report: CodeSensorReport,
    autoDetectEnabled: Boolean,
    onOpenSensor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val healthColor = when {
        report.healthScore >= 85 -> NexaEmerald
        report.healthScore >= 60 -> NexaAmber
        else -> NexaRose
    }
    val langLabel = when {
        report.isAutoDetected && report.detectedCandidate != null ->
            "AUTO · ${report.detectedCandidate.language.shortCode} ${report.detectedCandidate.confidencePercent}%"
        report.effectiveLanguage != null ->
            if (autoDetectEnabled) "AUTO · ${report.effectiveLanguage.shortCode}" else report.effectiveLanguage.shortCode
        else -> "AUTO · SCANNING"
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("coding_sensor_status_strip")
            .clickable { onOpenSensor() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Sensors,
                    contentDescription = "Open Coding Sensor",
                    tint = report.effectiveLanguage?.color ?: NexaCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = langLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = report.effectiveLanguage?.color ?: MaterialTheme.colorScheme.primary
                    )
                )
            }

            SensorDot()

            Text(
                text = "HEALTH ${report.healthScore}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = healthColor
                )
            )

            SensorDot()

            Text(
                text = "E:${report.errorCount} W:${report.warningCount}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    color = when {
                        report.errorCount > 0 -> NexaRose
                        report.warningCount > 0 -> NexaAmber
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            )

            SensorDot()

            Text(
                text = "${report.totalLines}L · ${report.symbols.size} sym",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun SensorDot() {
    Box(
        modifier = Modifier
            .size(3.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.outline)
    )
}

/**
 * Full real-time offline Coding Sensor dashboard tab.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodingSensorPanel(
    report: CodeSensorReport,
    autoDetectEnabled: Boolean,
    manualLanguage: ProgrammingLanguage?,
    activeFileName: String?,
    onSelectLanguage: (ProgrammingLanguage?) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val healthColor = when {
        report.healthScore >= 85 -> NexaEmerald
        report.healthScore >= 60 -> NexaAmber
        else -> NexaRose
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("coding_sensor_panel"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Health Score Header Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(64.dp)
                            ) {
                                CircularProgressIndicator(
                                    progress = { (report.healthScore / 100f).coerceIn(0f, 1f) },
                                    color = healthColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    strokeWidth = 6.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Text(
                                    text = "${report.healthScore}%",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = healthColor
                                    )
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Live Coding Sensor",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = activeFileName ?: "Direct editor buffer (auto-saved on type)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (report.bracketBalanceOk) "Delimiters balanced" else "Unbalanced brackets / tags",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (report.bracketBalanceOk) NexaEmerald else NexaRose,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                        IconButton(
                            onClick = onRescan,
                            modifier = Modifier.testTag("sensor_rescan_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Rescan code")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SensorCountPill("Errors", report.errorCount, NexaRose)
                        SensorCountPill("Warnings", report.warningCount, NexaAmber)
                        SensorCountPill("Info", report.infoCount, NexaCyan)
                        SensorCountPill("Symbols", report.symbols.size, NexaEmerald)
                    }
                }
            }
        }

        // Language Auto-Detect Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = NexaCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Language Detection",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (autoDetectEnabled) NexaCyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = if (autoDetectEnabled) "AUTO-DETECT ON" else "PINNED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (autoDetectEnabled) NexaCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    val top = report.detectedCandidate
                    if (top != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${top.language.displayName} (${top.language.shortCode})",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = top.language.color,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "${top.confidencePercent}% confidence",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (top.confidencePercent / 100f).coerceIn(0f, 1f) },
                                color = top.language.color,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            if (top.matchedSignals.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    top.matchedSignals.forEach { signal ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = top.language.color.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = signal,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = top.language.color
                                                ),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Start typing or paste code in the editor. The sensor inspects syntax signatures in real time across all 8 languages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (report.runnerUps.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Other likely matches",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            report.runnerUps.forEach { candidate ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = candidate.language.shortCode,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            color = candidate.language.color,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.width(44.dp)
                                    )
                                    LinearProgressIndicator(
                                        progress = { (candidate.confidencePercent / 100f).coerceIn(0f, 1f) },
                                        color = candidate.language.color.copy(alpha = 0.8f),
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                    Text(
                                        text = "${candidate.confidencePercent}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        modifier = Modifier.width(36.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Override or return to auto-detect",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = autoDetectEnabled && manualLanguage == null,
                            onClick = { onSelectLanguage(null) },
                            label = { Text("Auto") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Sensors, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("sensor_lang_auto_chip")
                        )
                        ProgrammingLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = !autoDetectEnabled && manualLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.shortCode) },
                                modifier = Modifier.testTag("sensor_lang_${lang.id}_chip")
                            )
                        }
                    }
                }
            }
        }

        // Code Metrics Grid
        item {
            Text(
                text = "Code Metrics",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SensorMetricTile("Lines", "${report.totalLines}", "${report.codeLines} code · ${report.commentLines} cmt", Modifier.weight(1f))
                    SensorMetricTile("Blank", "${report.blankLines}", "whitespace lines", Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SensorMetricTile("Size", "${report.charCount}", "${report.wordCount} words", Modifier.weight(1f))
                    SensorMetricTile("Est. Tokens", "${report.estimatedTokens}", "branch cx: ${report.branchComplexity}", Modifier.weight(1f))
                }
            }
        }

        // Detected Symbols Outline
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Symbol Outline (${report.symbols.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        if (report.symbols.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Code, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Text(
                            text = "No functions, classes, tags, or selectors detected yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(report.symbols, key = { "${it.kind}_${it.line}_${it.name}" }) { sym ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = (report.effectiveLanguage?.color ?: NexaCyan).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = sym.kind.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = report.effectiveLanguage?.color ?: NexaCyan,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = sym.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "L${sym.line}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        // Live Diagnostics
        item {
            Text(
                text = "Live Diagnostics (${report.diagnostics.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (report.diagnostics.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = NexaEmerald.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, NexaEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = NexaEmerald, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (report.charCount == 0) {
                                "Buffer is empty — sensor is armed and watching for your code."
                            } else {
                                "No syntax or delimiter issues detected in the current buffer."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            items(report.diagnostics) { issue ->
                SensorDiagnosticCard(issue)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SensorCountPill(label: String, count: Int, accent: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = "$label: $count",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                color = accent,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SensorMetricTile(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SensorDiagnosticCard(issue: DiagnosticIssue) {
    val (accent, icon) = when (issue.severity) {
        IssueSeverity.ERROR -> NexaRose to Icons.Outlined.ErrorOutline
        IssueSeverity.WARNING -> NexaAmber to Icons.Outlined.WarningAmber
        IssueSeverity.INFO -> NexaCyan to Icons.Outlined.Info
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = issue.severity.label, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "L${issue.line} · ${issue.title}",
                    style = MaterialTheme.typography.titleSmall.copy(color = accent),
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = issue.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (issue.suggestion.isNotBlank()) {
                Text(
                    text = "Tip: ${issue.suggestion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
