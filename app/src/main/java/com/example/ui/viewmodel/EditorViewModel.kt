package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.StudioContainer
import com.example.data.model.ConsoleEntry
import com.example.data.model.DiagnosticIssue
import com.example.data.model.ExecutionResult
import com.example.data.model.ProgrammingLanguage
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectNodeEntity
import com.example.services.AiReviewMode
import com.example.services.CodeFormatter
import com.example.services.CodeSensorReport
import com.example.services.CodingSensorEngine
import com.example.services.LocalCodeAnalyzer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiReviewUiState {
    data object Idle : AiReviewUiState
    data object Loading : AiReviewUiState
    data class Streaming(val text: String) : AiReviewUiState
    data class Success(val text: String) : AiReviewUiState
    data class Error(val message: String) : AiReviewUiState
}

enum class SaveStatus(val label: String) {
    SAVED("Saved locally"),
    UNSAVED("Unsaved changes"),
    SAVING("Saving...")
}

data class FileHistory(
    val undoStack: ArrayDeque<String> = ArrayDeque(),
    val redoStack: ArrayDeque<String> = ArrayDeque()
)

class EditorViewModel(
    private val container: StudioContainer,
    val projectId: String
) : ViewModel() {

    val project: StateFlow<ProjectEntity?> = container.repository.observeProject(projectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val nodes: StateFlow<List<ProjectNodeEntity>> = container.repository.observeNodes(projectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _openTabIds = MutableStateFlow<List<String>>(emptyList())
    val openTabIds: StateFlow<List<String>> = _openTabIds.asStateFlow()

    private val _activeFileId = MutableStateFlow<String?>(null)
    val activeFileId: StateFlow<String?> = _activeFileId.asStateFlow()

    // In-memory editor buffers keyed by nodeId for instant typing & undo/redo
    private val _buffers = MutableStateFlow<Map<String, String>>(emptyMap())
    val buffers: StateFlow<Map<String, String>> = _buffers.asStateFlow()

    // Direct-to-coding scratch buffer used whenever no file is selected/created yet
    private val _scratchBuffer = MutableStateFlow("")
    val scratchBuffer: StateFlow<String> = _scratchBuffer.asStateFlow()

    // Auto-detect & manual language override for direct-to-coding & Coding Sensor
    private val _autoDetectEnabled = MutableStateFlow(true)
    val autoDetectEnabled: StateFlow<Boolean> = _autoDetectEnabled.asStateFlow()

    private val _manualLanguage = MutableStateFlow<ProgrammingLanguage?>(null)
    val manualLanguage: StateFlow<ProgrammingLanguage?> = _manualLanguage.asStateFlow()

    private val _sensorReport = MutableStateFlow(CodeSensorReport.EMPTY)
    val sensorReport: StateFlow<CodeSensorReport> = _sensorReport.asStateFlow()

    private val histories = mutableMapOf<String, FileHistory>()
    private val scratchHistory = FileHistory()

    private val _saveStatus = MutableStateFlow(SaveStatus.SAVED)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<DiagnosticIssue>>(emptyList())
    val diagnostics: StateFlow<List<DiagnosticIssue>> = _diagnostics.asStateFlow()

    private val _aiState = MutableStateFlow<AiReviewUiState>(AiReviewUiState.Idle)
    val aiState: StateFlow<AiReviewUiState> = _aiState.asStateFlow()

    private val _executionResult = MutableStateFlow<ExecutionResult?>(null)
    val executionResult: StateFlow<ExecutionResult?> = _executionResult.asStateFlow()

    private val _isExecuting = MutableStateFlow(false)
    val isExecuting: StateFlow<Boolean> = _isExecuting.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<ConsoleEntry>>(emptyList())
    val consoleLogs: StateFlow<List<ConsoleEntry>> = _consoleLogs.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    private val _previewTrigger = MutableStateFlow(0)
    val previewTrigger: StateFlow<Int> = _previewTrigger.asStateFlow()

    private val _lastActivity = MutableStateFlow("Ready")
    val lastActivity: StateFlow<String> = _lastActivity.asStateFlow()

    private var autoSaveJob: Job? = null
    private var sensorJob: Job? = null
    private var materializeJob: Job? = null
    private var isMaterializing = false
    private var logCounter = 0L

    init {
        viewModelScope.launch {
            container.repository.markOpened(projectId)
            val initialProject = container.repository.observeProject(projectId).first()
            val initialNodes = container.repository.observeNodes(projectId).first()
            val firstFile = initialNodes.firstOrNull { !it.isDirectory }
            if (firstFile != null) {
                openFile(firstFile)
            } else if (initialProject != null && initialProject.languages.size == 1) {
                // Keep auto-detect active if 0 or multiple languages are tagged;
                // if user explicitly picked a single language, still allow auto-detect toggle.
                _autoDetectEnabled.value = true
                _manualLanguage.value = null
            }
            updateSensor(getActiveBuffer(), forceImmediate = true)
        }
    }

    fun openFile(node: ProjectNodeEntity) {
        if (node.isDirectory) return
        val currentTabs = _openTabIds.value
        if (node.id !in currentTabs) {
            _openTabIds.value = currentTabs + node.id
        }
        val currentBuffers = _buffers.value
        if (node.id !in currentBuffers) {
            _buffers.value = currentBuffers + (node.id to node.content)
        }
        _activeFileId.value = node.id
        _manualLanguage.value = null
        val fileLang = ProgrammingLanguage.fromFileName(node.name)
        _autoDetectEnabled.value = fileLang == null
        val text = _buffers.value[node.id] ?: node.content
        updateSensor(text, forceImmediate = true)
        runLocalDiagnostics()
    }

    fun closeTab(nodeId: String) {
        saveFileImmediately(nodeId)
        val updatedTabs = _openTabIds.value.filterNot { it == nodeId }
        _openTabIds.value = updatedTabs
        if (_activeFileId.value == nodeId) {
            _activeFileId.value = updatedTabs.lastOrNull()
            if (_activeFileId.value == null) {
                _autoDetectEnabled.value = true
                _manualLanguage.value = null
            }
            updateSensor(getActiveBuffer(), forceImmediate = true)
        }
    }

    fun getActiveBuffer(): String {
        val id = _activeFileId.value ?: return _scratchBuffer.value
        return _buffers.value[id] ?: nodes.value.firstOrNull { it.id == id }?.content.orEmpty()
    }

    fun switchLanguage(language: ProgrammingLanguage?) {
        if (language == null) {
            _autoDetectEnabled.value = true
            _manualLanguage.value = null
        } else {
            _autoDetectEnabled.value = false
            _manualLanguage.value = language
        }
        updateSensor(getActiveBuffer(), forceImmediate = true)
    }

    fun rescanSensor() {
        updateSensor(getActiveBuffer(), forceImmediate = true)
    }

    private fun updateSensor(source: String, forceImmediate: Boolean = false) {
        sensorJob?.cancel()
        val fileName = nodes.value.firstOrNull { it.id == _activeFileId.value }?.name.orEmpty()
        val manual = _manualLanguage.value
        val autoEnabled = _autoDetectEnabled.value

        if (forceImmediate) {
            val report = CodingSensorEngine.analyze(
                source = source,
                manualLanguage = manual,
                fileName = fileName,
                autoDetectEnabled = autoEnabled
            )
            _sensorReport.value = report
            _diagnostics.value = report.diagnostics
            return
        }

        sensorJob = viewModelScope.launch {
            delay(120L)
            val report = CodingSensorEngine.analyze(
                source = source,
                manualLanguage = _manualLanguage.value,
                fileName = nodes.value.firstOrNull { it.id == _activeFileId.value }?.name.orEmpty(),
                autoDetectEnabled = _autoDetectEnabled.value
            )
            _sensorReport.value = report
            _diagnostics.value = report.diagnostics
        }
    }

    fun onEditorTextChanged(newText: String, autoSaveEnabled: Boolean) {
        val activeId = _activeFileId.value
        if (activeId != null) {
            onBufferChanged(activeId, newText, autoSaveEnabled)
            return
        }

        val oldText = _scratchBuffer.value
        if (oldText == newText) return

        if (scratchHistory.undoStack.size >= 80) scratchHistory.undoStack.removeFirst()
        scratchHistory.undoStack.addLast(oldText)
        scratchHistory.redoStack.clear()

        _scratchBuffer.value = newText
        _saveStatus.value = if (newText.isBlank()) SaveStatus.SAVED else SaveStatus.UNSAVED

        // Run sensor immediately on large deltas (like paste) or debounced while typing
        val looksLikePaste = (newText.length - oldText.length) > 10
        updateSensor(newText, forceImmediate = looksLikePaste)

        materializeJob?.cancel()
        if (autoSaveEnabled && newText.isNotBlank()) {
            materializeJob = viewModelScope.launch {
                delay(850L)
                materializeScratchFile(silent = true)
            }
        }
    }

    fun pasteText(pasted: String, autoSaveEnabled: Boolean) {
        if (pasted.isEmpty()) return
        val current = getActiveBuffer()
        val combined = if (current.isEmpty()) pasted else "$current\n$pasted"
        onEditorTextChanged(combined, autoSaveEnabled)
        updateSensor(combined, forceImmediate = true)
        val report = _sensorReport.value
        val detected = report.detectedCandidate
        viewModelScope.launch {
            if (_autoDetectEnabled.value && detected != null) {
                _messages.emit("Pasted — detected ${detected.language.displayName} (${detected.confidencePercent}%)")
            } else {
                _messages.emit("Pasted into editor.")
            }
        }
    }

    private suspend fun materializeScratchFile(silent: Boolean): ProjectNodeEntity? {
        if (isMaterializing) return null
        val content = _scratchBuffer.value
        if (content.isBlank()) return null

        isMaterializing = true
        return try {
            _saveStatus.value = SaveStatus.SAVING
            val report = CodingSensorEngine.analyze(
                source = content,
                manualLanguage = _manualLanguage.value,
                fileName = "",
                autoDetectEnabled = _autoDetectEnabled.value
            )
            _sensorReport.value = report
            _diagnostics.value = report.diagnostics

            val effectiveLang = report.effectiveLanguage
            val baseFileName = CodingSensorEngine.defaultFileNameFor(effectiveLang)
            val existingPaths = nodes.value.map { it.relativePath.lowercase() }.toSet()
            val uniquePath = generateUniqueFileName(baseFileName, existingPaths)

            var createdNode: ProjectNodeEntity? = null
            container.repository.createFile(projectId, uniquePath, initialContent = content)
                .onSuccess { node ->
                    createdNode = node
                    _buffers.value = _buffers.value + (node.id to content)
                    histories[node.id] = FileHistory(
                        undoStack = ArrayDeque(scratchHistory.undoStack),
                        redoStack = ArrayDeque(scratchHistory.redoStack)
                    )
                    scratchHistory.undoStack.clear()
                    scratchHistory.redoStack.clear()

                    _openTabIds.value = (_openTabIds.value + node.id).distinct()
                    _activeFileId.value = node.id
                    _scratchBuffer.value = ""
                    _saveStatus.value = SaveStatus.SAVED
                    if (!silent) {
                        val langLabel = effectiveLang?.displayName ?: "text"
                        _messages.emit("Saved as ${node.name} ($langLabel)")
                    }
                }
                .onFailure { err ->
                    _saveStatus.value = SaveStatus.UNSAVED
                    if (!silent) {
                        _messages.emit(err.localizedMessage ?: "Failed to save file locally.")
                    }
                }
            createdNode
        } finally {
            isMaterializing = false
        }
    }

    private fun generateUniqueFileName(baseName: String, existingLower: Set<String>): String {
        if (baseName.lowercase() !in existingLower) return baseName
        val dot = baseName.lastIndexOf('.')
        val stem = if (dot > 0) baseName.substring(0, dot) else baseName
        val ext = if (dot > 0) baseName.substring(dot) else ""
        var counter = 2
        while ("$stem$counter$ext".lowercase() in existingLower) {
            counter++
        }
        return "$stem$counter$ext"
    }

    fun onBufferChanged(nodeId: String, newText: String, autoSaveEnabled: Boolean) {
        val oldText = _buffers.value[nodeId].orEmpty()
        if (oldText == newText) return

        val history = histories.getOrPut(nodeId) { FileHistory() }
        if (history.undoStack.size >= 80) history.undoStack.removeFirst()
        history.undoStack.addLast(oldText)
        history.redoStack.clear()

        _buffers.value = _buffers.value + (nodeId to newText)
        _saveStatus.value = SaveStatus.UNSAVED

        val looksLikePaste = (newText.length - oldText.length) > 10
        updateSensor(newText, forceImmediate = looksLikePaste)

        autoSaveJob?.cancel()
        if (autoSaveEnabled) {
            autoSaveJob = viewModelScope.launch {
                delay(650L)
                _saveStatus.value = SaveStatus.SAVING
                container.repository.saveFileContent(nodeId, newText)
                _saveStatus.value = SaveStatus.SAVED
            }
        }
    }

    fun saveAllOpenFiles() {
        viewModelScope.launch {
            materializeJob?.cancel()
            if (_activeFileId.value == null && _scratchBuffer.value.isNotBlank()) {
                materializeScratchFile(silent = false)
                return@launch
            }
            _saveStatus.value = SaveStatus.SAVING
            _buffers.value.forEach { (id, text) ->
                container.repository.saveFileContent(id, text)
            }
            _saveStatus.value = SaveStatus.SAVED
            _messages.emit("All files saved locally on device.")
        }
    }

    private fun saveFileImmediately(nodeId: String) {
        val content = _buffers.value[nodeId] ?: return
        viewModelScope.launch {
            container.repository.saveFileContent(nodeId, content)
            _saveStatus.value = SaveStatus.SAVED
        }
    }

    fun undo() {
        val id = _activeFileId.value
        if (id == null) {
            if (scratchHistory.undoStack.isEmpty()) return
            val current = _scratchBuffer.value
            val prev = scratchHistory.undoStack.removeLast()
            scratchHistory.redoStack.addLast(current)
            _scratchBuffer.value = prev
            updateSensor(prev, forceImmediate = true)
            return
        }
        val history = histories[id] ?: return
        if (history.undoStack.isEmpty()) return
        val current = _buffers.value[id].orEmpty()
        val prev = history.undoStack.removeLast()
        history.redoStack.addLast(current)
        _buffers.value = _buffers.value + (id to prev)
        _saveStatus.value = SaveStatus.UNSAVED
        updateSensor(prev, forceImmediate = true)
        saveFileImmediately(id)
    }

    fun redo() {
        val id = _activeFileId.value
        if (id == null) {
            if (scratchHistory.redoStack.isEmpty()) return
            val current = _scratchBuffer.value
            val next = scratchHistory.redoStack.removeLast()
            scratchHistory.undoStack.addLast(current)
            _scratchBuffer.value = next
            updateSensor(next, forceImmediate = true)
            return
        }
        val history = histories[id] ?: return
        if (history.redoStack.isEmpty()) return
        val current = _buffers.value[id].orEmpty()
        val next = history.redoStack.removeLast()
        history.undoStack.addLast(current)
        _buffers.value = _buffers.value + (id to next)
        _saveStatus.value = SaveStatus.UNSAVED
        updateSensor(next, forceImmediate = true)
        saveFileImmediately(id)
    }

    fun computeFormattedPreview(tabSize: Int): Pair<String, String> {
        val id = _activeFileId.value
        val before = getActiveBuffer()
        val lang = _sensorReport.value.effectiveLanguage
            ?: nodes.value.firstOrNull { it.id == id }?.let { ProgrammingLanguage.fromFileName(it.name) }
        val after = CodeFormatter.format(before, lang, tabSize)
        return before to after
    }

    fun applyFormattedCode(formatted: String) {
        val id = _activeFileId.value
        if (id == null) {
            onEditorTextChanged(formatted, autoSaveEnabled = true)
            _lastActivity.value = "Formatted buffer"
            viewModelScope.launch { _messages.emit("Formatted code — tap Undo to revert.") }
        } else {
            val nodeName = nodes.value.firstOrNull { it.id == id }?.name ?: "file"
            onBufferChanged(id, formatted, autoSaveEnabled = true)
            saveFileImmediately(id)
            _lastActivity.value = "Formatted $nodeName"
            viewModelScope.launch { _messages.emit("Formatted $nodeName — tap Undo to revert.") }
        }
    }

    fun formatActiveFile(tabSize: Int) {
        val (_, formatted) = computeFormattedPreview(tabSize)
        applyFormattedCode(formatted)
    }

    fun replaceNext(query: String, replacement: String, caseSensitive: Boolean): Boolean {
        if (query.isEmpty()) return false
        val current = getActiveBuffer()
        val idx = current.indexOf(query, ignoreCase = !caseSensitive)
        if (idx < 0) return false
        val updated = current.replaceRange(idx, idx + query.length, replacement)
        onEditorTextChanged(updated, autoSaveEnabled = true)
        return true
    }

    fun replaceAll(query: String, replacement: String, caseSensitive: Boolean): Int {
        if (query.isEmpty()) return 0
        val current = getActiveBuffer()
        val regex = Regex(Regex.escape(query), if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE))
        val count = regex.findAll(current).count()
        if (count == 0) return 0
        val updated = regex.replace(current, Regex.escapeReplacement(replacement))
        onEditorTextChanged(updated, autoSaveEnabled = true)
        return count
    }

    // File Explorer operations — always create EMPTY files
    fun createFile(relativePath: String) {
        viewModelScope.launch {
            container.repository.createFile(projectId, relativePath, initialContent = "")
                .onSuccess { node ->
                    openFile(node)
                    _messages.emit("Created empty file '${node.name}'.")
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Failed to create file.")
                }
        }
    }

    fun createFolder(relativePath: String) {
        viewModelScope.launch {
            container.repository.createFolder(projectId, relativePath)
                .onSuccess { folder ->
                    _messages.emit("Created folder '${folder.name}'.")
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Failed to create folder.")
                }
        }
    }

    fun renameOrMoveNode(nodeId: String, newRelativePath: String) {
        viewModelScope.launch {
            container.repository.renameOrMoveNode(nodeId, newRelativePath)
                .onSuccess {
                    _messages.emit("Renamed/moved to '$newRelativePath'.")
                    updateSensor(getActiveBuffer(), forceImmediate = true)
                }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Rename failed.") }
        }
    }

    fun copyFile(nodeId: String, targetPath: String) {
        viewModelScope.launch {
            container.repository.copyFile(nodeId, targetPath)
                .onSuccess { copied ->
                    openFile(copied)
                    _messages.emit("Copied to '${copied.relativePath}'.")
                }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Copy failed.") }
        }
    }

    fun deleteNode(nodeId: String) {
        viewModelScope.launch {
            closeTab(nodeId)
            container.repository.deleteNode(nodeId)
            _buffers.value = _buffers.value - nodeId
            histories.remove(nodeId)
            _messages.emit("Deleted item from device storage.")
        }
    }

    fun exportActiveFileToUri(outputUri: Uri) {
        val content = getActiveBuffer()
        viewModelScope.launch {
            container.storage.exportSingleFileToUri(content, outputUri)
                .onSuccess { _messages.emit("File exported.") }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Export failed.") }
        }
    }

    fun exportProjectZip(outputUri: Uri) {
        viewModelScope.launch {
            materializeJob?.cancel()
            if (_activeFileId.value == null && _scratchBuffer.value.isNotBlank()) {
                materializeScratchFile(silent = true)
            }
            _buffers.value.forEach { (id, text) ->
                container.repository.saveFileContent(id, text)
            }
            container.repository.exportProjectToZip(projectId, outputUri)
                .onSuccess { count -> _messages.emit("Exported $count files to ZIP.") }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "ZIP export failed.") }
        }
    }

    fun triggerPreviewRefresh() {
        viewModelScope.launch {
            materializeJob?.cancel()
            if (_activeFileId.value == null && _scratchBuffer.value.isNotBlank()) {
                materializeScratchFile(silent = true)
            }
            _buffers.value.forEach { (id, text) ->
                container.repository.saveFileContent(id, text)
            }
            _saveStatus.value = SaveStatus.SAVED
            _consoleLogs.value = emptyList()
            _previewTrigger.value++
        }
    }

    fun addConsoleEntry(level: String, message: String, source: String, lineNumber: Int) {
        val entry = ConsoleEntry(
            id = ++logCounter,
            level = level,
            message = message,
            source = source,
            lineNumber = lineNumber
        )
        _consoleLogs.value = (_consoleLogs.value + entry).takeLast(120)
    }

    fun clearConsole() {
        _consoleLogs.value = emptyList()
    }

    // Offline local static diagnostics (synchronized with Coding Sensor)
    fun runLocalDiagnostics() {
        updateSensor(getActiveBuffer(), forceImmediate = true)
    }

    // Online AI code review (Firebase AI Logic)
    fun runAiReview(mode: AiReviewMode, isOnline: Boolean) {
        val code = getActiveBuffer()
        if (code.isBlank()) {
            _aiState.value = AiReviewUiState.Error("Write or paste some code first before running AI review.")
            return
        }
        if (!isOnline) {
            _aiState.value = AiReviewUiState.Error("You are currently offline. AI code review requires an internet connection. The live Coding Sensor remains available offline.")
            return
        }
        val activeNode = nodes.value.firstOrNull { it.id == _activeFileId.value }
        val lang = _sensorReport.value.effectiveLanguage
            ?: activeNode?.let { ProgrammingLanguage.fromFileName(it.name) }
        val fileName = activeNode?.name ?: CodingSensorEngine.defaultFileNameFor(lang)
        viewModelScope.launch {
            _aiState.value = AiReviewUiState.Loading
            val result = container.aiReviewService.streamReview(
                fileName = fileName,
                language = lang,
                sourceCode = code,
                mode = mode,
                onChunk = { partial ->
                    _aiState.value = AiReviewUiState.Streaming(partial)
                }
            )
            result.onSuccess { full ->
                _aiState.value = AiReviewUiState.Success(full)
            }.onFailure { err ->
                _aiState.value = AiReviewUiState.Error(
                    err.localizedMessage ?: "AI review failed. Check internet connection and try again."
                )
            }
        }
    }

    // Remote code execution for Python/Java/C++/PHP/C# (and optional JS)
    fun executeActiveFile(stdin: String, isOnline: Boolean) {
        val code = getActiveBuffer()
        if (code.isBlank()) {
            _executionResult.value = ExecutionResult(
                success = false,
                runtimeName = "Empty Buffer",
                stdout = "",
                stderr = "",
                exitCode = null,
                durationMs = 0L,
                errorMessage = "Type or paste some code in the editor first to run it."
            )
            return
        }
        val activeNode = nodes.value.firstOrNull { it.id == _activeFileId.value }
        val lang = _sensorReport.value.effectiveLanguage
            ?: activeNode?.let { ProgrammingLanguage.fromFileName(it.name) }
        val fileName = activeNode?.name ?: CodingSensorEngine.defaultFileNameFor(lang)

        if (lang == null) {
            _executionResult.value = ExecutionResult(
                success = false,
                runtimeName = "Unknown",
                stdout = "",
                stderr = "",
                exitCode = null,
                durationMs = 0L,
                errorMessage = "Could not detect the language yet. Pick one from the language bar above (html, css, js, py, java, cpp, php, cs)."
            )
            return
        }
        if (lang == ProgrammingLanguage.HTML || lang == ProgrammingLanguage.CSS) {
            triggerPreviewRefresh()
            viewModelScope.launch { _messages.emit("Running ${lang.displayName} in live WebView preview.") }
            return
        }
        if (!isOnline) {
            _executionResult.value = ExecutionResult(
                success = false,
                runtimeName = lang.displayName,
                stdout = "",
                stderr = "",
                exitCode = null,
                durationMs = 0L,
                errorMessage = if (lang == ProgrammingLanguage.JAVASCRIPT) {
                    "Offline: run JavaScript via an HTML page in Live Preview, or reconnect for remote runtime execution."
                } else {
                    "Offline: ${lang.displayName} requires an online execution runtime. Connect to the internet to run."
                }
            )
            return
        }

        viewModelScope.launch {
            materializeJob?.cancel()
            if (_activeFileId.value == null && _scratchBuffer.value.isNotBlank()) {
                materializeScratchFile(silent = true)
            }
            _isExecuting.value = true
            val settings = container.settingsStore.settingsFlow.first()
            val result = container.executionService.executeRemote(
                endpointUrl = settings.executionApiUrl,
                language = lang,
                fileName = fileName,
                sourceCode = code,
                stdin = stdin
            )
            _executionResult.value = result
            _isExecuting.value = false
        }
    }

    fun getPreviewNodesWithLiveBuffers(): List<ProjectNodeEntity> {
        val liveList = nodes.value.map { node ->
            val live = _buffers.value[node.id]
            if (live != null) node.copy(content = live) else node
        }
        val scratch = _scratchBuffer.value
        return if (_activeFileId.value == null && scratch.isNotBlank()) {
            val lang = _sensorReport.value.effectiveLanguage
            val syntheticName = CodingSensorEngine.defaultFileNameFor(
                if (lang == ProgrammingLanguage.HTML || lang == ProgrammingLanguage.CSS || lang == ProgrammingLanguage.JAVASCRIPT) lang else ProgrammingLanguage.HTML
            )
            liveList + ProjectNodeEntity(
                id = "scratch_preview",
                projectId = projectId,
                relativePath = syntheticName,
                name = syntheticName,
                parentPath = "",
                isDirectory = false,
                content = scratch,
                sizeBytes = scratch.toByteArray().size.toLong()
            )
        } else {
            liveList
        }
    }
}
