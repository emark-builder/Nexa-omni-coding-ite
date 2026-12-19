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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val container: StudioContainer) : ViewModel() {

    val projects: StateFlow<List<ProjectEntity>> = container.repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<StudioSettings> = container.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

    val isOnline: StateFlow<Boolean> = container.networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), container.networkMonitor.isCurrentlyOnline())

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    init {
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = container.repository.computeStorageStats()
        }
    }

    fun createProject(
        name: String,
        languages: List<ProgrammingLanguage>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanName = name.trim()
            if (cleanName.isBlank()) {
                _toastMessage.emit("Please enter a project name.")
                return@launch
            }
            if (languages.size > ProgrammingLanguage.MAX_LANGUAGES_PER_PROJECT) {
                _toastMessage.emit("Select up to ${ProgrammingLanguage.MAX_LANGUAGES_PER_PROJECT} languages per project.")
                return@launch
            }
            val created = container.repository.createProject(cleanName, languages)
            refreshStorageStats()
            onCreated(created.id)
        }
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch {
            if (newName.isBlank()) return@launch
            container.repository.renameProject(projectId, newName)
            _toastMessage.emit("Project renamed to '${newName.trim()}'.")
        }
    }

    fun updateProjectLanguages(projectId: String, languages: List<ProgrammingLanguage>) {
        viewModelScope.launch {
            container.repository.updateProjectLanguages(projectId, languages)
            _toastMessage.emit("Updated language configuration.")
        }
    }

    fun duplicateProject(projectId: String, copyName: String) {
        viewModelScope.launch {
            val copy = container.repository.duplicateProject(projectId, copyName)
            if (copy != null) {
                refreshStorageStats()
                _toastMessage.emit("Duplicated as '${copy.name}'.")
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            container.repository.deleteProject(projectId)
            refreshStorageStats()
            _toastMessage.emit("Local project deleted.")
        }
    }

    fun importZip(zipUri: Uri, projectName: String, onImported: (String) -> Unit) {
        viewModelScope.launch {
            val result = container.repository.importZipAsNewProject(zipUri, projectName)
            result.onSuccess { project ->
                refreshStorageStats()
                _toastMessage.emit("Imported '${project.name}' from ZIP.")
                onImported(project.id)
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Failed to import ZIP archive.")
            }
        }
    }

    fun exportProjectZip(projectId: String, outputUri: Uri) {
        viewModelScope.launch {
            container.repository.exportProjectToZip(projectId, outputUri)
                .onSuccess { count ->
                    _toastMessage.emit("Exported $count files to ZIP.")
                }
                .onFailure { err ->
                    _toastMessage.emit(err.localizedMessage ?: "Failed to export ZIP.")
                }
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.repository.clearAllLocalProjects()
            refreshStorageStats()
            _toastMessage.emit("All local project data cleared.")
        }
    }

    // Settings updates
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { container.settingsStore.updateTheme(mode) }
    fun setFontSize(sizeSp: Int) = viewModelScope.launch { container.settingsStore.updateFontSize(sizeSp) }
    fun setTabSize(spaces: Int) = viewModelScope.launch { container.settingsStore.updateTabSize(spaces) }
    fun setWordWrap(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateWordWrap(enabled) }
    fun setShowLineNumbers(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateShowLineNumbers(enabled) }
    fun setAutoIndent(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateAutoIndent(enabled) }
    fun setAutoSave(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateAutoSave(enabled) }
    fun setDefaultViewport(vp: PreviewViewport) = viewModelScope.launch { container.settingsStore.updateDefaultViewport(vp) }
    fun setPreviewJs(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updatePreviewJs(enabled) }
    fun setConsoleAutoOpen(enabled: Boolean) = viewModelScope.launch { container.settingsStore.updateConsoleAutoOpen(enabled) }
    fun setExecutionApiUrl(url: String) = viewModelScope.launch {
        container.settingsStore.updateExecutionApiUrl(url)
        _toastMessage.emit("Execution runtime URL saved.")
    }
    fun setApkBuildServerUrl(url: String) = viewModelScope.launch {
        container.settingsStore.updateApkBuildServerUrl(url)
        _toastMessage.emit("APK build server URL saved.")
    }
    fun setDefaultPackagePrefix(prefix: String) = viewModelScope.launch {
        container.settingsStore.updateDefaultPackagePrefix(prefix)
    }
}
