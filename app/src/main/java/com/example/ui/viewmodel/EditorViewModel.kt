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

    private val histories = mutableMapOf<String, FileHistory>()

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

    private var autoSaveJob: Job? = null
    private var logCounter = 0L

    init {
        viewModelScope.launch {
            container.repository.markOpened(projectId)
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
        runLocalDiagnostics()
    }

    fun closeTab(nodeId: String) {
        saveFileImmediately(nodeId)
        val updatedTabs = _openTabIds.value.filterNot { it == nodeId }
        _openTabIds.value = updatedTabs
        if (_activeFileId.value == nodeId) {
            _activeFileId.value = updatedTabs.lastOrNull()
        }
    }

    fun getActiveBuffer(): String {
        val id = _activeFileId.value ?: return ""
        return _buffers.value[id] ?: nodes.value.firstOrNull { it.id == id }?.content.orEmpty()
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
        val id = _activeFileId.value ?: return
        val history = histories[id] ?: return
        if (history.undoStack.isEmpty()) return
        val current = _buffers.value[id].orEmpty()
        val prev = history.undoStack.removeLast()
        history.redoStack.addLast(current)
        _buffers.value = _buffers.value + (id to prev)
        _saveStatus.value = SaveStatus.UNSAVED
        saveFileImmediately(id)
    }

    fun redo() {
        val id = _activeFileId.value ?: return
        val history = histories[id] ?: return
        if (history.redoStack.isEmpty()) return
        val current = _buffers.value[id].orEmpty()
        val next = history.redoStack.removeLast()
        history.undoStack.addLast(current)
        _buffers.value = _buffers.value + (id to next)
        _saveStatus.value = SaveStatus.UNSAVED
        saveFileImmediately(id)
    }

    fun formatActiveFile(tabSize: Int) {
        val id = _activeFileId.value ?: return
        val node = nodes.value.firstOrNull { it.id == id } ?: return
        val lang = ProgrammingLanguage.fromFileName(node.name)
        val formatted = CodeFormatter.format(getActiveBuffer(), lang, tabSize)
        onBufferChanged(id, formatted, autoSaveEnabled = true)
        saveFileImmediately(id)
        viewModelScope.launch { _messages.emit("Formatted ${node.name}.") }
    }

    fun replaceNext(query: String, replacement: String, caseSensitive: Boolean): Boolean {
        if (query.isEmpty()) return false
        val id = _activeFileId.value ?: return false
        val current = getActiveBuffer()
        val idx = current.indexOf(query, ignoreCase = !caseSensitive)
        if (idx < 0) return false
        val updated = current.replaceRange(idx, idx + query.length, replacement)
        onBufferChanged(id, updated, autoSaveEnabled = true)
        return true
    }

    fun replaceAll(query: String, replacement: String, caseSensitive: Boolean): Int {
        if (query.isEmpty()) return 0
        val id = _activeFileId.value ?: return 0
        val current = getActiveBuffer()
        val regex = Regex(Regex.escape(query), if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE))
        val count = regex.findAll(current).count()
        if (count == 0) return 0
        val updated = regex.replace(current, Regex.escapeReplacement(replacement))
        onBufferChanged(id, updated, autoSaveEnabled = true)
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
                .onSuccess { _messages.emit("Renamed/moved to '$newRelativePath'.") }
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
        val id = _activeFileId.value ?: return
        val content = getActiveBuffer()
        viewModelScope.launch {
            container.storage.exportSingleFileToUri(content, outputUri)
                .onSuccess { _messages.emit("File exported.") }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Export failed.") }
        }
    }

    fun exportProjectZip(outputUri: Uri) {
        viewModelScope.launch {
            // Ensure unsaved edits are flushed first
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

    // Offline local static diagnostics
    fun runLocalDiagnostics() {
        val id = _activeFileId.value ?: return
        val node = nodes.value.firstOrNull { it.id == id } ?: return
        val lang = ProgrammingLanguage.fromFileName(node.name)
        _diagnostics.value = LocalCodeAnalyzer.analyze(getActiveBuffer(), lang, node.name)
    }

    // Online AI code review (Firebase AI Logic)
    fun runAiReview(mode: AiReviewMode, isOnline: Boolean) {
        val id = _activeFileId.value
        val node = nodes.value.firstOrNull { it.id == id }
        if (node == null) {
            _aiState.value = AiReviewUiState.Error("Open a file first to run AI code review.")
            return
        }
        val code = getActiveBuffer()
        if (code.isBlank()) {
            _aiState.value = AiReviewUiState.Error("This file is empty. Write some code before running AI review.")
            return
        }
        if (!isOnline) {
            _aiState.value = AiReviewUiState.Error("You are currently offline. AI code review requires an internet connection. Offline static diagnostics remain available.")
            return
        }
        val lang = ProgrammingLanguage.fromFileName(node.name)
        viewModelScope.launch {
            _aiState.value = AiReviewUiState.Loading
            val result = container.aiReviewService.streamReview(
                fileName = node.name,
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
        val id = _activeFileId.value ?: return
        val node = nodes.value.firstOrNull { it.id == id } ?: return
        val lang = ProgrammingLanguage.fromFileName(node.name)
        if (lang == null) {
            _executionResult.value = ExecutionResult(
                success = false,
                runtimeName = "Unknown",
                stdout = "",
                stderr = "",
                exitCode = null,
                durationMs = 0L,
                errorMessage = "Unrecognized file extension for '${node.name}'. Supported: html, css, js, py, java, cpp, php, cs."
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

        val code = getActiveBuffer()
        viewModelScope.launch {
            _isExecuting.value = true
            val settings = container.settingsStore.settingsFlow.first()
            val result = container.executionService.executeRemote(
                endpointUrl = settings.executionApiUrl,
                language = lang,
                fileName = node.name,
                sourceCode = code,
                stdin = stdin
            )
            _executionResult.value = result
            _isExecuting.value = false
        }
    }

    fun getPreviewNodesWithLiveBuffers(): List<ProjectNodeEntity> =
        nodes.value.map { node ->
            val live = _buffers.value[node.id]
            if (live != null) node.copy(content = live) else node
        }
}
