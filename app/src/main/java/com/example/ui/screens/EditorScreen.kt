package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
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
import com.example.services.CodeSensorReport
import com.example.services.SyntaxHighlightVisualTransformation
import com.example.ui.components.CommandAction
import com.example.ui.components.CommandPaletteTrigger
import com.example.ui.components.CreateNodeDialog
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.DiffPreviewDialog
import com.example.ui.components.LivePreviewPane
import com.example.ui.components.OnlineStatusPill
import com.example.ui.components.TextPromptDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LocalSyntaxColors
import com.example.ui.theme.NexaMotion
import com.example.ui.viewmodel.EditorViewModel
import kotlinx.coroutines.launch

enum class EditorTab(val label: String) {
    CODE("Code"),
    SENSOR("Sensor"),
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
    onShowMessage: (message: String, actionLabel: String?, onAction: (() -> Unit)?) -> Unit,
    onTabChanged: (String) -> Unit,
    onToggleExplorerPinned: (Boolean) -> Unit,
    onOpenCommandPalette: (extraCommands: List<CommandAction>) -> Unit
) {
    val project by viewModel.project.collectAsStateWithLifecycle()
    val nodes by viewModel.nodes.collectAsStateWithLifecycle()
    val openTabIds by viewModel.openTabIds.collectAsStateWithLifecycle()
    val activeFileId by viewModel.activeFileId.collectAsStateWithLifecycle()
    val buffers by viewModel.buffers.collectAsStateWithLifecycle()
    val scratchBuffer by viewModel.scratchBuffer.collectAsStateWithLifecycle()
    val autoDetectEnabled by viewModel.autoDetectEnabled.collectAsStateWithLifecycle()
    val manualLanguage by viewModel.manualLanguage.collectAsStateWithLifecycle()
    val sensorReport by viewModel.sensorReport.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val lastActivity by viewModel.lastActivity.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val executionResult by viewModel.executionResult.collectAsStateWithLifecycle()
    val isExecuting by viewModel.isExecuting.collectAsStateWithLifecycle()
    val consoleLogs by viewModel.consoleLogs.collectAsStateWithLifecycle()
    val previewTrigger by viewModel.previewTrigger.collectAsStateWithLifecycle()

    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val reducedMotion = LocalReducedMotion.current

    // Hoisted UI state preserved across tab switches and compact/split-pane resizes
    val editorVScroll = rememberScrollState()
    val editorHScroll = rememberScrollState()
    val openTabsHScroll = rememberScrollState()
    val langBarHScroll = rememberScrollState()
    val accessoryHScroll = rememberScrollState()
    val sensorListState = rememberLazyListState()
    val tfvMap = remember { mutableStateMapOf<String, TextFieldValue>() }

    val initialTab = remember(settings.lastEditorTabName) {
        runCatching { EditorTab.valueOf(settings.lastEditorTabName) }.getOrDefault(EditorTab.CODE)
    }
    var activeTab by remember { mutableStateOf(initialTab) }
    var sidePaneTab by remember {
        mutableStateOf(if (initialTab == EditorTab.CODE) EditorTab.SENSOR else initialTab)
    }
    var isPreviewFullscreen by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var allLanguagesMenuOpen by remember { mutableStateOf(false) }
    var formatDiffPair by remember { mutableStateOf<Pair<String, String>?>(null) }

    // File management dialogs
    var createNodeRequest by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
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
        viewModel.messages.collect { msg ->
            val offerUndo = msg.contains("Undo", ignoreCase = true)
            onShowMessage(
                msg,
                if (offerUndo) "Undo" else null,
                if (offerUndo) ({ viewModel.undo() }) else null
            )
        }
    }

    val selectTab: (EditorTab, Boolean) -> Unit = { tab, isWide ->
        if (isWide && tab != EditorTab.CODE) {
            sidePaneTab = tab
        } else {
            activeTab = tab
        }
        onTabChanged(tab.name)
        if (tab == EditorTab.PREVIEW) viewModel.triggerPreviewRefresh()
        if (tab == EditorTab.SENSOR || tab == EditorTab.REVIEW) viewModel.runLocalDiagnostics()
    }

    val openFormatDiff: () -> Unit = {
        formatDiffPair = viewModel.computeFormattedPreview(settings.tabSize)
    }

    val activeNode = nodes.firstOrNull { it.id == activeFileId }
    val activeLang = sensorReport.effectiveLanguage
        ?: activeNode?.let { ProgrammingLanguage.fromFileName(it.name) }
    val activeBuffer = activeFileId?.let { buffers[it] ?: activeNode?.content.orEmpty() } ?: scratchBuffer
    val handlePasteFromClipboard: () -> Unit = {
        val clip = clipboardManager.getText()?.text.orEmpty()
        if (clip.isBlank()) {
            onShowMessage("Clipboard is empty. Copy code first or start typing.", null, null)
        } else {
            viewModel.pasteText(clip, settings.autoSave)
        }
    }

    val buildEditorCommands: (Boolean) -> List<CommandAction> = { isWide ->
        buildList {
            add(CommandAction("ed_save", "Save All Locally", "Flush editor buffers to device storage", "Editor", Icons.Outlined.Save, "Ctrl+S") { viewModel.saveAllOpenFiles() })
            add(CommandAction("ed_format", "Format Code (Preview Diff)", "Inspect indentation diff before applying", "Editor", Icons.Outlined.AutoFixHigh, "Ctrl+⇧+F") { openFormatDiff() })
            add(CommandAction("ed_find", "Find & Replace", "Toggle search bar in active file", "Editor", Icons.Outlined.Search, "Ctrl+F") { showFindReplace = !showFindReplace })
            add(CommandAction("ed_paste", "Paste Code", "Paste from clipboard with auto-detect", "Editor", Icons.Outlined.ContentPaste) { handlePasteFromClipboard() })
            add(CommandAction("ed_undo", "Undo", "Revert last edit", "Editor", Icons.AutoMirrored.Outlined.Undo, "Ctrl+Z") { viewModel.undo() })
            add(CommandAction("ed_redo", "Redo", "Reapply undone edit", "Editor", Icons.AutoMirrored.Outlined.Redo, "Ctrl+⇧+Z") { viewModel.redo() })
            add(CommandAction("ed_new_file", "New Empty File", "Create a blank file in project", "Files", Icons.AutoMirrored.Outlined.NoteAdd) { createNodeRequest = false to "" })
            add(CommandAction("ed_tab_sensor", "Open Coding Sensor", "Live language confidence & diagnostics", "View", Icons.Outlined.Sensors) { selectTab(EditorTab.SENSOR, isWide) })
            add(CommandAction("ed_tab_preview", "Open Live Preview", "Run HTML/CSS/JS in sandboxed WebView", "View", Icons.Outlined.PlayArrow) { selectTab(EditorTab.PREVIEW, isWide) })
            add(CommandAction("ed_tab_run", "Open Run Terminal", "Execute Python/Java/C++/PHP/C#", "View", Icons.Outlined.Terminal) { selectTab(EditorTab.RUN, isWide) })
            add(CommandAction("ed_tab_review", "Open Code Review", "Static checks & AI code review", "View", Icons.Outlined.AutoAwesome) { selectTab(EditorTab.REVIEW, isWide) })
            if (isWide) {
                add(CommandAction("ed_toggle_sidebar", "Toggle File Explorer", "Pin or collapse explorer sidebar", "View", Icons.Outlined.FolderOpen, "Ctrl+B") { onToggleExplorerPinned(!settings.explorerPinnedOpen) })
            }
            nodes.filter { !it.isDirectory }.take(20).forEach { file ->
                add(
                    CommandAction(
                        id = "file_${file.id}",
                        title = file.name,
                        subtitle = file.relativePath,
                        category = "File",
                        icon = Icons.Outlined.Code,
                        keywords = file.relativePath
                    ) {
                        viewModel.openFile(file)
                        if (!isWide) activeTab = EditorTab.CODE
                    }
                )
            }
        }
    }

    BackHandler {
        when {
            isPreviewFullscreen -> isPreviewFullscreen = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            activeTab != EditorTab.CODE -> activeTab = EditorTab.CODE
            else -> onNavigateBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                val mod = event.isCtrlPressed || event.isMetaPressed
                if (event.type == KeyEventType.KeyDown && mod) {
                    val isWide = true
                    when {
                        event.key == Key.K -> {
                            onOpenCommandPalette(buildEditorCommands(isWide))
                            true
                        }
                        event.key == Key.S -> {
                            viewModel.saveAllOpenFiles()
                            true
                        }
                        event.key == Key.F && event.isShiftPressed -> {
                            openFormatDiff()
                            true
                        }
                        event.key == Key.F -> {
                            showFindReplace = !showFindReplace
                            true
                        }
                        event.key == Key.Z && event.isShiftPressed -> {
                            viewModel.redo()
                            true
                        }
                        event.key == Key.Z -> {
                            viewModel.undo()
                            true
                        }
                        event.key == Key.B -> {
                            onToggleExplorerPinned(!settings.explorerPinnedOpen)
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        val isSplitLayout = maxWidth >= 840.dp

        val explorerContent: @Composable () -> Unit = {
            FileExplorerDrawerContent(
                projectName = project?.name ?: "Project",
                nodes = nodes,
                activeFileId = activeFileId,
                onOpenFile = { node ->
                    viewModel.openFile(node)
                    if (!isSplitLayout) activeTab = EditorTab.CODE
                },
                onNewFileIn = { parent -> createNodeRequest = false to parent },
                onNewFolderIn = { parent -> createNodeRequest = true to parent },
                onRenameMove = { renameTarget = it },
                onCopyFile = { copyTarget = it },
                onDeleteNode = { deleteTarget = it },
                onCloseDrawer = {
                    if (isSplitLayout) onToggleExplorerPinned(false)
                    else scope.launch { drawerState.close() }
                }
            )
        }

        val codeWorkspacePane: @Composable (Modifier) -> Unit = { paneModifier ->
            Column(modifier = paneModifier) {
                // Open File Tabs Bar
                if (openTabIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .horizontalScroll(openTabsHScroll)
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

                // Language Quick-Switch & Auto-Detect Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .horizontalScroll(langBarHScroll)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val detected = sensorReport.detectedCandidate
                    val autoLabel = when {
                        autoDetectEnabled && detected != null ->
                            "Auto · ${detected.language.shortCode} ${detected.confidencePercent}%"
                        autoDetectEnabled -> "Auto-Detect"
                        else -> "Auto"
                    }
                    FilterChip(
                        selected = autoDetectEnabled && manualLanguage == null,
                        onClick = { viewModel.switchLanguage(null) },
                        label = { Text(autoLabel, maxLines = 1) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Sensors, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("editor_lang_auto_chip")
                    )

                    val quickLangs = project?.languages?.takeIf { it.isNotEmpty() }
                        ?: listOf(
                            ProgrammingLanguage.HTML,
                            ProgrammingLanguage.JAVASCRIPT,
                            ProgrammingLanguage.PYTHON
                        )
                    quickLangs.forEach { lang ->
                        FilterChip(
                            selected = !autoDetectEnabled && manualLanguage == lang,
                            onClick = { viewModel.switchLanguage(lang) },
                            label = { Text(lang.shortCode, maxLines = 1) },
                            modifier = Modifier.testTag("editor_lang_${lang.id}_chip")
                        )
                    }

                    Box {
                        FilterChip(
                            selected = !autoDetectEnabled && manualLanguage != null && manualLanguage !in quickLangs,
                            onClick = { allLanguagesMenuOpen = true },
                            label = {
                                val extra = if (!autoDetectEnabled && manualLanguage != null && manualLanguage !in quickLangs) {
                                    manualLanguage?.shortCode ?: "All"
                                } else {
                                    "All 8"
                                }
                                Text(extra, maxLines = 1)
                            },
                            modifier = Modifier.testTag("editor_lang_all_chip")
                        )
                        DropdownMenu(
                            expanded = allLanguagesMenuOpen,
                            onDismissRequest = { allLanguagesMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Auto-detect from code") },
                                leadingIcon = { Icon(Icons.Outlined.Sensors, null) },
                                onClick = {
                                    allLanguagesMenuOpen = false
                                    viewModel.switchLanguage(null)
                                }
                            )
                            HorizontalDivider()
                            ProgrammingLanguage.entries.forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text("${lang.displayName} (.${lang.defaultExtension})") },
                                    onClick = {
                                        allLanguagesMenuOpen = false
                                        viewModel.switchLanguage(lang)
                                    }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (showFindReplace) {
                    FindReplaceBar(
                        onReplaceNext = { q, r, cs ->
                            val ok = viewModel.replaceNext(q, r, cs)
                            onShowMessage(if (ok) "Replaced next occurrence." else "No match found.", null, null)
                        },
                        onReplaceAll = { q, r, cs ->
                            val count = viewModel.replaceAll(q, r, cs)
                            onShowMessage(if (count > 0) "Replaced $count occurrences." else "No matches found.", null, null)
                        },
                        onClose = { showFindReplace = false }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val activeKey = activeNode?.id ?: "scratch"
                    SyntaxCodeEditorArea(
                        fileId = activeKey,
                        content = activeBuffer,
                        savedTfv = tfvMap[activeKey],
                        onTfvChanged = { nextTfv -> tfvMap[activeKey] = nextTfv },
                        vScroll = editorVScroll,
                        hScroll = editorHScroll,
                        accessoryHScroll = accessoryHScroll,
                        language = activeLang,
                        settings = settings,
                        sensorReport = sensorReport,
                        autoDetectEnabled = autoDetectEnabled,
                        onTextChanged = { updated ->
                            viewModel.onEditorTextChanged(updated, settings.autoSave)
                        },
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onFormat = openFormatDiff,
                        onPaste = handlePasteFromClipboard,
                        onOpenSensor = { selectTab(EditorTab.SENSOR, isSplitLayout) },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (activeBuffer.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Type or paste — auto-detect on",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_quick_paste_button")
                                        .clickable { handlePasteFromClipboard() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "Paste code from clipboard",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Paste",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val supportingPaneContent: @Composable (EditorTab, Modifier) -> Unit = { targetTab, mod ->
            when (targetTab) {
                EditorTab.SENSOR -> CodingSensorPanel(
                    report = sensorReport,
                    autoDetectEnabled = autoDetectEnabled,
                    manualLanguage = manualLanguage,
                    activeFileName = activeNode?.name,
                    onSelectLanguage = viewModel::switchLanguage,
                    onRescan = viewModel::rescanSensor,
                    listState = sensorListState,
                    modifier = mod
                )
                EditorTab.PREVIEW -> LivePreviewPane(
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
                    modifier = mod
                )
                EditorTab.RUN -> RunExecutionPanel(
                    activeFileName = activeNode?.name,
                    activeLanguage = activeLang,
                    isOnline = isOnline,
                    isExecuting = isExecuting,
                    result = executionResult,
                    onExecute = { stdin -> viewModel.executeActiveFile(stdin, isOnline) },
                    onSwitchToPreview = {
                        viewModel.triggerPreviewRefresh()
                        selectTab(EditorTab.PREVIEW, isSplitLayout)
                    },
                    modifier = mod
                )
                EditorTab.REVIEW -> CodeReviewPanel(
                    activeFileName = activeNode?.name,
                    isOnline = isOnline,
                    diagnostics = diagnostics,
                    aiState = aiState,
                    onRunLocalChecks = viewModel::runLocalDiagnostics,
                    onRunAiReview = { mode -> viewModel.runAiReview(mode, isOnline) },
                    modifier = mod
                )
                EditorTab.CODE -> codeWorkspacePane(mod)
            }
        }

        val scaffoldBody: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                if (!isPreviewFullscreen) {
                    // Calm IDE Top Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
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
                                onClick = {
                                    if (isSplitLayout) onToggleExplorerPinned(!settings.explorerPinnedOpen)
                                    else scope.launch { drawerState.open() }
                                },
                                modifier = Modifier.testTag("editor_explorer_button")
                            ) {
                                Icon(Icons.Outlined.FolderOpen, contentDescription = "Toggle file explorer")
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                                Text(
                                    text = project?.name ?: "Editor",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${saveStatus.label}  •  $lastActivity",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            CommandPaletteTrigger(
                                onClick = { onOpenCommandPalette(buildEditorCommands(isSplitLayout)) },
                                compact = !isSplitLayout
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            OnlineStatusPill(isOnline = isOnline)
                            Box {
                                IconButton(onClick = { moreMenuOpen = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = "Editor actions")
                                }
                                DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("New empty file") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.NoteAdd, null) },
                                        onClick = {
                                            moreMenuOpen = false
                                            createNodeRequest = false to ""
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Format code (preview diff)") },
                                        leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, null) },
                                        onClick = {
                                            moreMenuOpen = false
                                            openFormatDiff()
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
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                if (isSplitLayout && !isPreviewFullscreen) {
                    // Tablet / Desktop Multi-Pane IDE Workspace
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (settings.explorerPinnedOpen) {
                            Box(modifier = Modifier.width(248.dp).fillMaxHeight()) {
                                explorerContent()
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        codeWorkspacePane(Modifier.weight(1.15f).fillMaxHeight())
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            val sideTabs = listOf(EditorTab.SENSOR, EditorTab.PREVIEW, EditorTab.RUN, EditorTab.REVIEW)
                            PrimaryTabRow(selectedTabIndex = sideTabs.indexOf(sidePaneTab).coerceAtLeast(0)) {
                                sideTabs.forEach { tab ->
                                    Tab(
                                        selected = sidePaneTab == tab,
                                        onClick = { selectTab(tab, true) },
                                        text = { Text(tab.label, maxLines = 1, softWrap = false, fontSize = 11.sp) },
                                        icon = {
                                            Icon(
                                                imageVector = editorTabIcon(tab),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("editor_side_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                            AnimatedContent(
                                targetState = sidePaneTab,
                                transitionSpec = {
                                    if (reducedMotion ||
                                        initialState == EditorTab.PREVIEW ||
                                        targetState == EditorTab.PREVIEW
                                    ) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                        NexaMotion.tabTransition<EditorTab>(false)(this)
                                    }
                                },
                                label = "editor_side_tab_transition",
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) { tab ->
                                supportingPaneContent(tab, Modifier.fillMaxSize())
                            }
                        }
                    }
                } else if (isSplitLayout && isPreviewFullscreen) {
                    supportingPaneContent(EditorTab.PREVIEW, Modifier.weight(1f).fillMaxWidth())
                } else {
                    // Compact / Phone Thumb-Friendly Tabbed Workspace
                    if (!isPreviewFullscreen) {
                        PrimaryTabRow(selectedTabIndex = activeTab.ordinal) {
                            EditorTab.entries.forEach { tab ->
                                Tab(
                                    selected = activeTab == tab,
                                    onClick = { selectTab(tab, false) },
                                    text = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 11.sp
                                        )
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = editorTabIcon(tab),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("editor_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            if (reducedMotion ||
                                initialState == EditorTab.PREVIEW ||
                                targetState == EditorTab.PREVIEW
                            ) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                NexaMotion.tabTransition<EditorTab>(false)(this)
                            }
                        },
                        label = "editor_compact_tab_transition",
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { tab ->
                        supportingPaneContent(tab, Modifier.fillMaxSize())
                    }
                }
            }
        }

        if (isSplitLayout) {
            scaffoldBody()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = { ModalDrawerSheet { explorerContent() } }
            ) {
                scaffoldBody()
            }
        }
    }

    // Format Code Preview / Diff Dialog (Input -> Preview/Diff -> Execute -> Undo)
    formatDiffPair?.let { (before, after) ->
        DiffPreviewDialog(
            title = "Preview Code Formatting",
            before = before,
            after = after,
            confirmLabel = "Apply Format",
            onDismiss = { formatDiffPair = null },
            onApply = {
                formatDiffPair = null
                viewModel.applyFormattedCode(after)
            }
        )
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

private fun editorTabIcon(tab: EditorTab) = when (tab) {
    EditorTab.CODE -> Icons.Outlined.Code
    EditorTab.SENSOR -> Icons.Outlined.Sensors
    EditorTab.PREVIEW -> Icons.Outlined.PlayArrow
    EditorTab.RUN -> Icons.Outlined.Terminal
    EditorTab.REVIEW -> Icons.Outlined.AutoAwesome
}

@Composable
private fun SyntaxCodeEditorArea(
    fileId: String,
    content: String,
    savedTfv: TextFieldValue?,
    onTfvChanged: (TextFieldValue) -> Unit,
    vScroll: ScrollState,
    hScroll: ScrollState,
    accessoryHScroll: ScrollState,
    language: ProgrammingLanguage?,
    settings: StudioSettings,
    sensorReport: CodeSensorReport,
    autoDetectEnabled: Boolean,
    onTextChanged: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    onPaste: () -> Unit,
    onOpenSensor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val syntaxColors = LocalSyntaxColors.current
    val tfv = remember(savedTfv, fileId, content) {
        if (savedTfv != null && savedTfv.text == content) {
            savedTfv
        } else if (savedTfv != null) {
            val safeStart = savedTfv.selection.start.coerceIn(0, content.length)
            val safeEnd = savedTfv.selection.end.coerceIn(0, content.length)
            TextFieldValue(text = content, selection = TextRange(safeStart, safeEnd))
        } else {
            TextFieldValue(text = content, selection = TextRange(content.length))
        }
    }

    LaunchedEffect(fileId, content) {
        if (savedTfv == null || savedTfv.text != content) {
            val safeStart = (savedTfv?.selection?.start ?: content.length).coerceIn(0, content.length)
            val safeEnd = (savedTfv?.selection?.end ?: content.length).coerceIn(0, content.length)
            onTfvChanged(TextFieldValue(text = content, selection = TextRange(safeStart, safeEnd)))
        }
    }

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
        onTfvChanged(TextFieldValue(newText, TextRange(newCursor)))
        onTextChanged(newText)
    }

    Column(modifier = modifier.fillMaxSize().background(syntaxColors.editorBg)) {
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
                        onTfvChanged(TextFieldValue(withIndent, TextRange(pos + indent.length)))
                        onTextChanged(withIndent)
                    } else {
                        onTfvChanged(next)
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

        // Docked Live Coding Sensor Status Strip
        CodingSensorStatusStrip(
            report = sensorReport,
            autoDetectEnabled = autoDetectEnabled,
            onOpenSensor = onOpenSensor
        )

        // Mobile Coding Keyboard Accessory Bar
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(accessoryHScroll)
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
                IconButton(onClick = onPaste, modifier = Modifier.testTag("keyboard_paste_button")) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste code", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onFormat) {
                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = "Preview code format diff", modifier = Modifier.size(18.dp))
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
