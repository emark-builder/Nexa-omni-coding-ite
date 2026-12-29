package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PreviewViewport
import com.example.core.StudioContainer
import com.example.core.StudioSettings
import com.example.data.model.ProgrammingLanguage
import com.example.data.model.ProjectEntity
import com.example.data.model.StorageStats
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MotionPreference
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StudioFeedbackEvent(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

class MainViewModel(private val container: StudioContainer) : ViewModel() {

    private val _pendingDeletedIds = MutableStateFlow<Set<String>>(emptySet())
    private val pendingDeleteJobs = mutableMapOf<String, Job>()

    val projects: StateFlow<List<ProjectEntity>> = combine(
        container.repository.projects,
        _pendingDeletedIds
    ) { all, hidden ->
        if (hidden.isEmpty()) all else all.filterNot { it.id in hidden }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    private val _forceShowIntro = MutableStateFlow(false)
    val forceShowIntro: StateFlow<Boolean> = _forceShowIntro.asStateFlow()

    val settings: StateFlow<StudioSettings> = container.settingsStore.settingsFlow
        .onEach { _settingsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

    val isOnline: StateFlow<Boolean> = container.networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), container.networkMonitor.isCurrentlyOnline())

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _toastEvent = MutableSharedFlow<StudioFeedbackEvent>(extraBufferCapacity = 8)
    val toastEvent = _toastEvent.asSharedFlow()

    init {
        refreshStorageStats()
    }

    fun markIntroSeen() {
        _forceShowIntro.value = false
        viewModelScope.launch { container.settingsStore.updateHasSeenIntro(true) }
    }

    fun replayIntro() {
        _forceShowIntro.value = true
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = container.repository.computeStorageStats()
        }
    }

    fun emitMessage(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        viewModelScope.launch {
            _toastEvent.emit(StudioFeedbackEvent(message, actionLabel, onAction))
        }
    }

    fun createProject(
        name: String,
        languages: List<ProgrammingLanguage>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanName = name.trim().ifEmpty { "Untitled Project" }
            if (languages.size > ProgrammingLanguage.MAX_LANGUAGES_PER_PROJECT) {
                emitMessage("Select up to ${ProgrammingLanguage.MAX_LANGUAGES_PER_PROJECT} languages per project.")
                return@launch
            }
            val created = container.repository.createProject(cleanName, languages)
            refreshStorageStats()
            onCreated(created.id)
        }
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch {
            val clean = newName.trim()
            if (clean.isBlank()) {
                emitMessage("Project name cannot be empty.")
                return@launch
            }
            runCatching {
                container.repository.renameProject(projectId, clean)
            }.onSuccess {
                emitMessage("Project renamed to '$clean'.")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Rename failed.", "Retry") {
                    renameProject(projectId, clean)
                }
            }
        }
    }

    fun updateProjectLanguages(projectId: String, languages: List<ProgrammingLanguage>) {
        viewModelScope.launch {
            container.repository.updateProjectLanguages(projectId, languages)
            emitMessage("Updated language configuration.")
        }
    }

    fun duplicateProject(projectId: String, copyName: String) {
        viewModelScope.launch {
            val copy = container.repository.duplicateProject(projectId, copyName)
            if (copy != null) {
                refreshStorageStats()
                emitMessage("Duplicated as '${copy.name}'.")
            } else {
                emitMessage("Could not duplicate project.", "Retry") {
                    duplicateProject(projectId, copyName)
                }
            }
        }
    }

    /**
     * Optimistic delete with instant Undo window (5s) and automatic rollback on failure.
     */
    fun deleteProject(projectId: String) {
        scheduleOptimisticDelete(listOf(projectId), "Project removed.")
    }

    fun deleteProjectsBatch(projectIds: Collection<String>) {
        val ids = projectIds.distinct()
        if (ids.isEmpty()) return
        val msg = if (ids.size == 1) "Project removed." else "${ids.size} projects removed."
        scheduleOptimisticDelete(ids, msg)
    }

    private fun scheduleOptimisticDelete(ids: List<String>, message: String) {
        _pendingDeletedIds.value = _pendingDeletedIds.value + ids
        val batchKey = ids.sorted().joinToString("|")
        pendingDeleteJobs[batchKey]?.cancel()
        val job = viewModelScope.launch {
            delay(5000L)
            var failed = 0
            ids.forEach { id ->
                runCatching { container.repository.deleteProject(id) }
                    .onFailure { failed++ }
            }
            _pendingDeletedIds.value = _pendingDeletedIds.value - ids.toSet()
            pendingDeleteJobs.remove(batchKey)
            refreshStorageStats()
            if (failed > 0) {
                emitMessage("Failed to delete $failed project(s). Restored in list.")
            }
        }
        pendingDeleteJobs[batchKey] = job

        emitMessage(
            message = message,
            actionLabel = "Undo",
            onAction = {
                pendingDeleteJobs[batchKey]?.cancel()
                pendingDeleteJobs.remove(batchKey)
                _pendingDeletedIds.value = _pendingDeletedIds.value - ids.toSet()
                emitMessage("Restored.")
            }
        )
    }

    fun importZip(zipUri: Uri, projectName: String, onImported: (String) -> Unit) {
        viewModelScope.launch {
            val result = container.repository.importZipAsNewProject(zipUri, projectName)
            result.onSuccess { project ->
                refreshStorageStats()
                emitMessage("Imported '${project.name}' from ZIP.")
                onImported(project.id)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to import ZIP archive.", "Retry") {
                    importZip(zipUri, projectName, onImported)
                }
            }
        }
    }

    fun exportProjectZip(projectId: String, outputUri: Uri) {
        viewModelScope.launch {
            container.repository.exportProjectToZip(projectId, outputUri)
                .onSuccess { count ->
                    emitMessage("Exported $count files to ZIP.")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Failed to export ZIP.")
                }
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.repository.clearAllLocalProjects()
            refreshStorageStats()
            emitMessage("All local project data cleared.")
        }
    }

    // Settings & persisted workflow state updates
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { container.settingsStore.updateTheme(mode) }
    fun setMotionPreference(pref: MotionPreference) = viewModelScope.launch { container.settingsStore.updateMotionPreference(pref) }
    fun setFontSize(sizeSp: Int) = viewModelScope.launch { container.settingsStore.updateFontSize(sizeSp) }
    fun setTabSize(spaces: Int) = viewModelScope.launch { container.settingsStore.updateTabSize(spaces) }
    fun setWordWrap(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateWordWrap(enabled) }
    fun setShowLineNumbers(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateShowLineNumbers(enabled) }
    fun setAutoIndent(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateAutoIndent(enabled) }
    fun setAutoSave(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateAutoSave(enabled) }
    fun setDefaultViewport(vp: PreviewViewport) = viewModelScope.launch { container.settingsStore.updateDefaultViewport(vp) }
    fun setPreviewJs(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updatePreviewJs(enabled) }
    fun setConsoleAutoOpen(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateConsoleAutoOpen(enabled) }
    fun setProjectsSearch(query: String) = viewModelScope.launch { container.settingsStore.updateProjectsSearch(query) }
    fun setProjectsFilterLang(langId: String?) = viewModelScope.launch { container.settingsStore.updateProjectsFilterLang(langId) }
    fun setLastEditorTab(tabName: String) = viewModelScope.launch { container.settingsStore.updateLastEditorTab(tabName) }
    fun setExplorerPinnedOpen(pinned: Boolean) = viewModelScope.launch { container.settingsStore.updateExplorerPinnedOpen(pinned) }
    fun recordRecentCommand(commandId: String) = viewModelScope.launch { container.settingsStore.recordRecentCommand(commandId) }

    fun setExecutionApiUrl(url: String) = viewModelScope.launch {
        container.settingsStore.updateExecutionApiUrl(url)
        emitMessage("Execution runtime URL saved.")
    }

    fun setApkBuildServerUrl(url: String) = viewModelScope.launch {
        container.settingsStore.updateApkBuildServerUrl(url)
        emitMessage("APK build server URL saved.")
    }

    fun setDefaultPackagePrefix(prefix: String) = viewModelScope.launch {
        container.settingsStore.updateDefaultPackagePrefix(prefix)
    }
}
