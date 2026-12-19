package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DiagnosticIssue
import com.example.data.model.ExecutionResult
import com.example.data.model.IssueSeverity
import com.example.data.model.ProgrammingLanguage
import com.example.data.model.ProjectNodeEntity
import com.example.services.AiReviewMode
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexaAmber
import com.example.ui.theme.NexaCyan
import com.example.ui.theme.NexaEmerald
import com.example.ui.theme.NexaRose
import com.example.ui.viewmodel.AiReviewUiState

@Composable
fun FileExplorerDrawerContent(
    projectName: String,
    nodes: List<ProjectNodeEntity>,
    activeFileId: String?,
    onOpenFile: (ProjectNodeEntity) -> Unit,
    onNewFileIn: (parentPath: String) -> Unit,
    onNewFolderIn: (parentPath: String) -> Unit,
    onRenameMove: (ProjectNodeEntity) -> Unit,
    onCopyFile: (ProjectNodeEntity) -> Unit,
    onDeleteNode: (ProjectNodeEntity) -> Unit,
    onCloseDrawer: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(290.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("EXPLORER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = projectName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCloseDrawer) {
                Icon(Icons.Outlined.Close, contentDescription = "Close explorer")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onNewFileIn("") },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).testTag("explorer_new_file_button")
            ) {
                Icon(Icons.Outlined.NoteAdd, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("File", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { onNewFolderIn("") },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).testTag("explorer_new_folder_button")
            ) {
                Icon(Icons.Outlined.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Folder", style = MaterialTheme.typography.labelLarge)
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 6.dp))

        if (nodes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "This project is empty.\nTap File or Folder above to create empty files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(nodes, key = { it.id }) { node ->
                    val depth = node.relativePath.count { it == '/' }
                    val isSelected = node.id == activeFileId
                    var menuOpen by remember { mutableStateOf(false) }
                    val lang = if (!node.isDirectory) ProgrammingLanguage.fromFileName(node.name) else null

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable {
                                if (!node.isDirectory) {
                                    onOpenFile(node)
                                    onCloseDrawer()
                                }
                            }
                            .padding(start = (12 + depth * 14).dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (node.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description,
                            contentDescription = null,
                            tint = when {
                                node.isDirectory -> NexaAmber
                                lang != null -> lang.color
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = node.name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "File options", modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                if (node.isDirectory) {
                                    DropdownMenuItem(
                                        text = { Text("New file here") },
                                        leadingIcon = { Icon(Icons.Outlined.NoteAdd, null) },
                                        onClick = {
                                            menuOpen = false
                                            onNewFileIn(node.relativePath)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("New subfolder") },
                                        leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                                        onClick = {
                                            menuOpen = false
                                            onNewFolderIn(node.relativePath)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Rename / Move") },
                                    leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                                    onClick = {
                                        menuOpen = false
                                        onRenameMove(node)
                                    }
                                )
                                if (!node.isDirectory) {
                                    DropdownMenuItem(
                                        text = { Text("Copy file") },
                                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                        onClick = {
                                            menuOpen = false
                                            onCopyFile(node)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menuOpen = false
                                        onDeleteNode(node)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FindReplaceBar(
    onReplaceNext: (String, String, Boolean) -> Unit,
    onReplaceAll: (String, String, Boolean) -> Unit,
    onClose: () -> Unit
) {
    var findQuery by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    placeholder = { Text("Find...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    placeholder = { Text("Replace...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close find and replace")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = caseSensitive,
                    onClick = { caseSensitive = !caseSensitive },
                    label = { Text("Match case") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onReplaceNext(findQuery, replaceText, caseSensitive) }, enabled = findQuery.isNotEmpty()) {
                        Text("Replace")
                    }
                    TextButton(onClick = { onReplaceAll(findQuery, replaceText, caseSensitive) }, enabled = findQuery.isNotEmpty()) {
                        Text("All")
                    }
                }
            }
        }
    }
}

@Composable
fun RunExecutionPanel(
    activeFileName: String?,
    activeLanguage: ProgrammingLanguage?,
    isOnline: Boolean,
    isExecuting: Boolean,
    result: ExecutionResult?,
    onExecute: (stdin: String) -> Unit,
    onSwitchToPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    var stdinText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (activeFileName != null) "Run: $activeFileName" else "No active file",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = activeLanguage?.runtimeNote
                            ?: "Open a file with extension .html, .css, .js, .py, .java, .cpp, .php, or .cs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (activeLanguage == ProgrammingLanguage.HTML || activeLanguage == ProgrammingLanguage.CSS) {
                        Button(onClick = onSwitchToPreview) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Live Preview")
                        }
                    } else if (activeLanguage != null) {
                        OutlinedTextField(
                            value = stdinText,
                            onValueChange = { stdinText = it },
                            label = { Text("Standard input (optional)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onExecute(stdinText) },
                                enabled = !isExecuting
                            ) {
                                if (isExecuting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isExecuting) "Executing..." else "Execute (${activeLanguage.displayName})")
                            }
                            if (activeLanguage == ProgrammingLanguage.JAVASCRIPT) {
                                OutlinedButton(onClick = onSwitchToPreview) {
                                    Text("Preview in WebView")
                                }
                            }
                        }
                        if (!isOnline && !activeLanguage.runsInLocalBrowser) {
                            Text(
                                text = "Currently offline — reconnect to run ${activeLanguage.displayName} on the configured runtime API.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaAmber
                            )
                        }
                    }
                }
            }
        }

        if (result != null) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        1.dp,
                        if (result.success) NexaEmerald.copy(alpha = 0.5f) else NexaRose.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = result.runtimeName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (result.success) NexaEmerald else NexaRose
                            )
                            Text(
                                text = "${result.durationMs} ms • exit: ${result.exitCode ?: "—"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!result.errorMessage.isNullOrBlank()) {
                            Text(
                                text = result.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaRose
                            )
                        }
                        if (result.stdout.isNotEmpty()) {
                            Text("STDOUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = result.stdout,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                        }
                        if (result.stderr.isNotEmpty()) {
                            Text("STDERR", style = MaterialTheme.typography.labelSmall, color = NexaRose)
                            Text(
                                text = result.stderr,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily, color = NexaRose)
                            )
                        }
                        if (result.stdout.isEmpty() && result.stderr.isEmpty() && result.errorMessage.isNullOrBlank()) {
                            Text(
                                text = "(Program finished with no output)",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CodeReviewPanel(
    activeFileName: String?,
    isOnline: Boolean,
    diagnostics: List<DiagnosticIssue>,
    aiState: AiReviewUiState,
    onRunLocalChecks: () -> Unit,
    onRunAiReview: (AiReviewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Offline Static Diagnostics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Offline Local Diagnostics", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (activeFileName != null) "Static checks for $activeFileName" else "Open a file to inspect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = onRunLocalChecks) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scan")
                }
            }
        }

        if (diagnostics.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = NexaEmerald.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, NexaEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No syntax or delimiter issues detected by offline static checks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexaEmerald,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        } else {
            items(diagnostics) { issue ->
                val color = when (issue.severity) {
                    IssueSeverity.ERROR -> NexaRose
                    IssueSeverity.WARNING -> NexaAmber
                    IssueSeverity.INFO -> NexaCyan
                }
                val icon = when (issue.severity) {
                    IssueSeverity.ERROR -> Icons.Outlined.ErrorOutline
                    IssueSeverity.WARNING -> Icons.Outlined.WarningAmber
                    IssueSeverity.INFO -> Icons.Outlined.Info
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Line ${issue.line}: ${issue.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = color
                            )
                        }
                        Text(issue.explanation, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "Suggestion: ${issue.suggestion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Online AI Code Review
        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
            Text("Online AI Code Review", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isOnline) {
                    "Analyze your actual file with AI for deeper bugs, explanations, and fix suggestions."
                } else {
                    "Offline: AI code review requires an internet connection. Offline diagnostics above remain available."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiReviewMode.entries.forEach { mode ->
                    Button(
                        onClick = { onRunAiReview(mode) },
                        enabled = aiState !is AiReviewUiState.Loading && aiState !is AiReviewUiState.Streaming,
                        modifier = Modifier.testTag("ai_review_${mode.name.lowercase()}_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mode.label)
                    }
                }
            }
        }

        item {
            when (aiState) {
                is AiReviewUiState.Idle -> Unit
                is AiReviewUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Reviewing your code...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                is AiReviewUiState.Streaming -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiState.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is AiReviewUiState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, NexaEmerald.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiState.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is AiReviewUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}
