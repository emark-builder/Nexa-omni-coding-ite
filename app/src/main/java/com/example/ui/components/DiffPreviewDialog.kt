package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaRose

enum class DiffLineKind { SAME, ADDED, REMOVED }

data class DiffLine(
    val kind: DiffLineKind,
    val lineNumber: Int,
    val text: String
)

/**
 * Computes a clean line-by-line diff preview for the Input -> Preview/Diff -> Execute -> Undo loop.
 */
fun computeSimpleDiff(before: String, after: String): List<DiffLine> {
    val oldLines = before.replace("\r\n", "\n").lines()
    val newLines = after.replace("\r\n", "\n").lines()
    val maxLen = maxOf(oldLines.size, newLines.size)
    val result = mutableListOf<DiffLine>()

    for (i in 0 until maxLen) {
        val old = oldLines.getOrNull(i)
        val next = newLines.getOrNull(i)
        when {
            old == next && old != null -> result.add(DiffLine(DiffLineKind.SAME, i + 1, old))
            old != null && next != null -> {
                result.add(DiffLine(DiffLineKind.REMOVED, i + 1, old))
                result.add(DiffLine(DiffLineKind.ADDED, i + 1, next))
            }
            old != null -> result.add(DiffLine(DiffLineKind.REMOVED, i + 1, old))
            next != null -> result.add(DiffLine(DiffLineKind.ADDED, i + 1, next))
        }
    }
    return result
}

@Composable
fun DiffPreviewDialog(
    title: String,
    before: String,
    after: String,
    confirmLabel: String = "Apply Changes",
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val diff = remember(before, after) { computeSimpleDiff(before, after) }
    val addedCount = remember(diff) { diff.count { it.kind == DiffLineKind.ADDED } }
    val removedCount = remember(diff) { diff.count { it.kind == DiffLineKind.REMOVED } }
    val hasChanges = addedCount > 0 || removedCount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hasChanges) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NexaEmerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "+$addedCount lines",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = NexaEmerald,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NexaRose.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "-$removedCount lines",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = NexaRose,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Already formatted — no changes needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        text = {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 340.dp)
            ) {
                if (!hasChanges) {
                    Text(
                        text = "Your indentation and spacing already match the configured studio style.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 6.dp)
                    ) {
                        items(diff.take(180)) { line ->
                            val bg = when (line.kind) {
                                DiffLineKind.ADDED -> NexaEmerald.copy(alpha = 0.14f)
                                DiffLineKind.REMOVED -> NexaRose.copy(alpha = 0.14f)
                                DiffLineKind.SAME -> Color.Transparent
                            }
                            val prefix = when (line.kind) {
                                DiffLineKind.ADDED -> "+"
                                DiffLineKind.REMOVED -> "-"
                                DiffLineKind.SAME -> " "
                            }
                            val prefixColor = when (line.kind) {
                                DiffLineKind.ADDED -> NexaEmerald
                                DiffLineKind.REMOVED -> NexaRose
                                DiffLineKind.SAME -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg)
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${line.lineNumber}".padStart(3),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = prefix,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = prefixColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = line.text.ifEmpty { " " },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = onApply,
                enabled = hasChanges,
                modifier = Modifier.testTag("diff_apply_button")
            ) {
                Text(confirmLabel)
            }
        }
    )
}
