package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.StudioSettings
import com.example.data.model.ProgrammingLanguage
import com.example.data.model.ProjectNodeEntity
import com.example.services.CodeFormatter
import com.example.services.SyntaxHighlightVisualTransformation
import com.example.ui.components.CreateNodeDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.LivePreviewPane
import com.example.ui.components.OnlineStatusPill
import com.example.ui.components.TextPromptDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalSyntaxColors
import com.example.ui.viewmodel.EditorViewModel
import kotlinx.coroutines.launch

private enum class EditorTab(val label: String) {
    CODE("Code"),
    PREVIEW("Preview"),
    RUN("Run"),
    REVIEW("Review")
}

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    settings: StudioSettings,
    isOnline: Boolean,
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val project by viewModel.project.collectAsStateWithLifecycle()
    val nodes by viewModel.nodes.collectAsStateWithLifecycle()
    val openTabIds by viewModel.openTabIds.collectAsStateWithLifecycle()
    val activeFileId by viewModel.activeFileId.collectAsStateWithLifecycle()
    val buffers by viewModel.buffers.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val executionResult by viewModel.executionResult.collectAsStateWithLifecycle()
    val isExecuting by viewModel.isExecuting.collectAsStateWithLifecycle()
    val consoleLogs by viewModel.consoleLogs.collectAsStateWithLifecycle()
    val previewTrigger by viewModel.previewTrigger.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var activeTab by remember { mutableStateOf(EditorTab.CODE) }
    var isPreviewFullscreen by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }

    // File management dialogs
    var createNodeRequest by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // isDir to parentPath
    var renameTarget by remember { mutableStateOf<ProjectNodeEntity?>(null) }
    var copyTarget by remember { mutableStateOf<ProjectNodeEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectNodeEntity?>(null) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) viewModel.exportProjectZip(uri) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) viewModel.exportActiveFileToUri(uri) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { onShowMessage(it) }
    }

    BackHandler {
        when {
            isPreviewFullscreen -> isPreviewFullscreen = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            activeTab != EditorTab.CODE -> activeTab = EditorTab.CODE
            else -> onNavigateBack()
        }
    }

    val activeNode = nodes.firstOrNull { it.id == activeFileId }
    val activeLang = activeNode?.let { ProgrammingLanguage.fromFileName(it.name) }
    val activeBuffer = activeFileId?.let { buffers[it] } ?: activeNode?.content.orEmpty()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                FileExplorerDrawerContent(
                    projectName = project?.name ?: "Project",
                    nodes = nodes,
                    activeFileId = activeFileId,
                    onOpenFile = { node ->
                        viewModel.openFile(node)
                        activeTab = EditorTab.CODE
                    },
                    onNewFileIn = { parent -> createNodeRequest = false to parent },
                    onNewFolderIn = { parent -> createNodeRequest = true to parent },
                    onRenameMove = { renameTarget = it },
                    onCopyFile = { copyTarget = it },
                    onDeleteNode = { deleteTarget = it },
                    onCloseDrawer = { scope.launch { drawerState.close() } }
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (!isPreviewFullscreen) {
            // IDE Top Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to projects")
                    }
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("editor_explorer_button")
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = "Open file explorer")
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = project?.name ?: "Editor",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = saveStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OnlineStatusPill(isOnline = isOnline)
                    Box {
                        IconButton(onClick = { moreMenuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Editor actions")
                        }
                        DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("New empty file") },
                                leadingIcon = { Icon(Icons.Outlined.NoteAdd, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    createNodeRequest = false to ""
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Undo") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Undo, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    viewModel.undo()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Redo") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Redo, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    viewModel.redo()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Find & replace") },
                                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    showFindReplace = !showFindReplace
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Format code") },
                                leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    viewModel.formatActiveFile(settings.tabSize)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Save all locally") },
                                leadingIcon = { Icon(Icons.Outlined.Save, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    viewModel.saveAllOpenFiles()
                                }
                            )
                            if (activeNode != null) {
                                DropdownMenuItem(
                                    text = { Text("Download active file") },
                                    leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                                    onClick = {
                                        moreMenuOpen = false
                                        exportFileLauncher.launch(activeNode.name)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Export project ZIP") },
                                leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                                onClick = {
                                    moreMenuOpen = false
                                    val safe = (project?.name ?: "project").replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                    exportZipLauncher.launch("$safe.zip")
                                }
                            )
                        }
                    }
                }
            }

            // IDE Mode Tabs
            TabRow(selectedTabIndex = activeTab.ordinal) {
                EditorTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = {
                            activeTab = tab
                            if (tab == EditorTab.PREVIEW) viewModel.triggerPreviewRefresh()
                            if (tab == EditorTab.REVIEW) viewModel.runLocalDiagnostics()
                        },
                        text = { Text(tab.label, maxLines = 1) },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    EditorTab.CODE -> Icons.Outlined.Code
                                    EditorTab.PREVIEW -> Icons.Outlined.PlayArrow
                                    EditorTab.RUN -> Icons.Outlined.Terminal
                                    EditorTab.REVIEW -> Icons.Outlined.AutoAwesome
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
            }

            when (activeTab) {
                EditorTab.CODE -> {
                    // Open File Tabs Bar
                    if (openTabIds.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            openTabIds.forEach { tabId ->
                                val node = nodes.firstOrNull { it.id == tabId } ?: return@forEach
                                val selected = tabId == activeFileId
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.clickable { viewModel.openFile(node) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = node.name,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        IconButton(onClick = { viewModel.closeTab(tabId) }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Close tab", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    if (showFindReplace) {
                        FindReplaceBar(
                            onReplaceNext = { q, r, cs ->
                                val ok = viewModel.replaceNext(q, r, cs)
                                onShowMessage(if (ok) "Replaced next occurrence." else "No match found.")
                            },
                            onReplaceAll = { q, r, cs ->
                                val count = viewModel.replaceAll(q, r, cs)
                                onShowMessage(if (count > 0) "Replaced $count occurrences." else "No matches found.")
                            },
                            onClose = { showFindReplace = false }
                        )
                    }

                    if (activeNode == null) {
                        // Clean Empty Editor Canvas
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = if (nodes.isEmpty()) "No files in this project yet" else "Select a file to edit",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Every file you create starts completely empty with no automatic starter code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { createNodeRequest = false to "" },
                                        modifier = Modifier.testTag("editor_create_empty_file_button")
                                    ) {
                                        Icon(Icons.Outlined.NoteAdd, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("New Empty File")
                                    }
                                    if (nodes.isNotEmpty()) {
                                        Button(onClick = { scope.launch { drawerState.open() } }) {
                                            Text("Open Explorer")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Real Syntax-Highlighted Line-Numbered Editor
                        SyntaxCodeEditorArea(
                            fileId = activeNode.id,
                            content = activeBuffer,
                            language = activeLang,
                            settings = settings,
                            onTextChanged = { updated ->
                                viewModel.onBufferChanged(activeNode.id, updated, settings.autoSave)
                            },
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onFormat = { viewModel.formatActiveFile(settings.tabSize) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                EditorTab.PREVIEW -> {
                    LivePreviewPane(
                        nodes = viewModel.getPreviewNodesWithLiveBuffers(),
                        activeFileName = activeNode?.name,
                        trigger = previewTrigger,
                        jsEnabled = settings.previewJavaScriptEnabled,
                        initialViewport = settings.defaultViewport,
                        isFullscreen = isPreviewFullscreen,
                        consoleLogs = consoleLogs,
                        onToggleFullscreen = { isPreviewFullscreen = !isPreviewFullscreen },
                        onRun = viewModel::triggerPreviewRefresh,
                        onConsoleMessage = viewModel::addConsoleEntry,
                        onClearConsole = viewModel::clearConsole,
                        modifier = Modifier.weight(1f)
                    )
                }

                EditorTab.RUN -> {
                    RunExecutionPanel(
                        activeFileName = activeNode?.name,
                        activeLanguage = activeLang,
                        isOnline = isOnline,
                        isExecuting = isExecuting,
                        result = executionResult,
                        onExecute = { stdin -> viewModel.executeActiveFile(stdin, isOnline) },
                        onSwitchToPreview = {
                            viewModel.triggerPreviewRefresh()
                            activeTab = EditorTab.PREVIEW
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                EditorTab.REVIEW -> {
                    CodeReviewPanel(
                        activeFileName = activeNode?.name,
                        isOnline = isOnline,
                        diagnostics = diagnostics,
                        aiState = aiState,
                        onRunLocalChecks = viewModel::runLocalDiagnostics,
                        onRunAiReview = { mode -> viewModel.runAiReview(mode, isOnline) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // Explorer Dialogs
    createNodeRequest?.let { (isDir, parent) ->
        CreateNodeDialog(
            isDirectory = isDir,
            parentPrefix = parent,
            onDismiss = { createNodeRequest = null },
            onCreate = { path ->
                if (isDir) viewModel.createFolder(path) else viewModel.createFile(path)
                createNodeRequest = null
            }
        )
    }

    renameTarget?.let { node ->
        TextPromptDialog(
            title = if (node.isDirectory) "Rename / Move Folder" else "Rename / Move File",
            label = "Relative path",
            initialValue = node.relativePath,
            supportingText = "Change folder prefix (e.g. src/${node.name}) to move the item.",
            onDismiss = { renameTarget = null },
            onConfirm = { newPath ->
                viewModel.renameOrMoveNode(node.id, newPath)
                renameTarget = null
            }
        )
    }

    copyTarget?.let { node ->
        TextPromptDialog(
            title = "Copy File",
            label = "Destination path",
            initialValue = "copy_${node.name}",
            confirmLabel = "Copy",
            onDismiss = { copyTarget = null },
            onConfirm = { target ->
                viewModel.copyFile(node.id, target)
                copyTarget = null
            }
        )
    }

    deleteTarget?.let { node ->
        DeleteConfirmDialog(
            title = "Delete '${node.name}'?",
            message = if (node.isDirectory) {
                "All files and subfolders inside '${node.relativePath}' will be permanently deleted from device storage."
            } else {
                "'${node.relativePath}' will be permanently deleted from device storage."
            },
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.deleteNode(node.id)
                deleteTarget = null
            }
        )
    }
}

@Composable
private fun SyntaxCodeEditorArea(
    fileId: String,
    content: String,
    language: ProgrammingLanguage?,
    settings: StudioSettings,
    onTextChanged: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val syntaxColors = LocalSyntaxColors.current
    var tfv by remember(fileId) {
        mutableStateOf(TextFieldValue(text = content, selection = TextRange(content.length)))
    }

    // Keep synced when undo / redo / format updates buffer externally
    LaunchedEffect(content) {
        if (content != tfv.text) {
            val safeCursor = tfv.selection.end.coerceIn(0, content.length)
            tfv = TextFieldValue(text = content, selection = TextRange(safeCursor))
        }
    }

    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val lineCount = remember(tfv.text) { tfv.text.count { it == '\n' } + 1 }
    val fontSize = settings.editorFontSizeSp.sp
    val lineHeight = (settings.editorFontSizeSp * 1.48f).sp
    val transformation = remember(language, syntaxColors) {
        SyntaxHighlightVisualTransformation(language, syntaxColors)
    }

    fun insertSnippet(snippet: String) {
        val start = tfv.selection.start.coerceIn(0, tfv.text.length)
        val end = tfv.selection.end.coerceIn(0, tfv.text.length)
        val minPos = minOf(start, end)
        val maxPos = maxOf(start, end)
        val newText = tfv.text.replaceRange(minPos, maxPos, snippet)
        val newCursor = minPos + snippet.length
        tfv = TextFieldValue(newText, TextRange(newCursor))
        onTextChanged(newText)
    }

    Column(modifier = modifier.fillMaxSize().background(syntaxColors.editorBg)) {
        // Scrollable Gutter + Editor Canvas
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(vScroll)
        ) {
            if (settings.showLineNumbers) {
                Column(
                    modifier = Modifier
                        .width(44.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(top = 12.dp, bottom = 12.dp, end = 8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    val gutterText = remember(lineCount) { (1..lineCount).joinToString("\n") }
                    Text(
                        text = gutterText,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = syntaxColors.gutter,
                            textAlign = TextAlign.End
                        )
                    )
                }
            }

            val editorFieldModifier = if (settings.wordWrap) {
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 10.dp, vertical = 12.dp)
                    .testTag("code_editor_input")
            } else {
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(hScroll)
                    .padding(horizontal = 10.dp, vertical = 12.dp)
                    .testTag("code_editor_input")
            }

            BasicTextField(
                value = tfv,
                onValueChange = { next ->
                    val insertedNewline = settings.autoIndent &&
                        next.text.length == tfv.text.length + 1 &&
                        next.selection.start > 0 &&
                        next.text[next.selection.start - 1] == '\n'

                    if (insertedNewline) {
                        val pos = next.selection.start
                        val before = next.text.substring(0, pos - 1)
                        val indent = CodeFormatter.computeNextLineIndent(before, language, settings.tabSize)
                        val withIndent = next.text.substring(0, pos) + indent + next.text.substring(pos)
                        tfv = TextFieldValue(withIndent, TextRange(pos + indent.length))
                        onTextChanged(withIndent)
                    } else {
                        tfv = next
                        onTextChanged(next.text)
                    }
                },
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = syntaxColors.plain
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                visualTransformation = transformation,
                modifier = editorFieldModifier
            )
        }

        // Mobile Coding Keyboard Accessory Bar
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val keys = listOf(
                    "Tab" to " ".repeat(settings.tabSize),
                    "{" to "{", "}" to "}", "(" to "(", ")" to ")",
                    "[" to "[", "]" to "]", "<" to "<", ">" to ">",
                    "=" to "=", ";" to ";", ":" to ":", "\"" to "\"",
                    "'" to "'", "/" to "/", "$" to "$", "_" to "_"
                )
                IconButton(onClick = onUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onFormat) {
                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = "Format code", modifier = Modifier.size(18.dp))
                }
                keys.forEach { (label, value) ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .padding(horizontal = 2.dp, vertical = 4.dp)
                            .clickable { insertSnippet(value) }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
