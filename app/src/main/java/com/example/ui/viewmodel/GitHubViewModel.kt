package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.StudioContainer
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.model.ProgrammingLanguage
import com.example.data.model.ProjectEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GitHubViewModel(private val container: StudioContainer) : ViewModel() {

    val localProjects: StateFlow<List<ProjectEntity>> = container.repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _user = MutableStateFlow<GitHubUser?>(null)
    val user: StateFlow<GitHubUser?> = _user.asStateFlow()

    private val _repos = MutableStateFlow<List<GitHubRepo>>(emptyList())
    val repos: StateFlow<List<GitHubRepo>> = _repos.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        val savedToken = container.credentialStore.getGitHubToken()
        if (!savedToken.isNullOrBlank()) {
            connectWithToken(savedToken, persist = false)
        }
    }

    fun connectWithToken(token: String, persist: Boolean = true) {
        val clean = token.trim()
        if (clean.isBlank()) {
            _errorMessage.value = "Enter a valid GitHub Personal Access Token."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = null
            container.gitHubService.getAuthenticatedUser(clean)
                .onSuccess { profile ->
                    if (persist) container.credentialStore.saveGitHubToken(clean)
                    _user.value = profile
                    _statusMessage.value = "Connected as @${profile.login}."
                    loadRepositories(clean)
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "GitHub authentication failed."
                }
            _isBusy.value = false
        }
    }

    fun disconnect() {
        container.credentialStore.clearGitHubToken()
        _user.value = null
        _repos.value = emptyList()
        _statusMessage.value = "Disconnected from GitHub. Local projects remain untouched on device."
        _errorMessage.value = null
    }

    fun refreshRepos() {
        val token = container.credentialStore.getGitHubToken() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            loadRepositories(token)
            _isBusy.value = false
        }
    }

    private suspend fun loadRepositories(token: String) {
        container.gitHubService.listUserRepos(token)
            .onSuccess { _repos.value = it }
            .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not load repositories." }
    }

    fun importRepoAsLocalProject(repo: GitHubRepo, onImported: (String) -> Unit) {
        val token = container.credentialStore.getGitHubToken() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = "Downloading files from ${repo.fullName}..."
            container.gitHubService.pullRepoFiles(token, repo.ownerLogin, repo.name, repo.defaultBranch)
                .onSuccess { files ->
                    val detected = files
                        .mapNotNull { ProgrammingLanguage.fromFileName(it.first) }
                        .distinct()
                        .take(ProgrammingLanguage.MAX_LANGUAGES_PER_PROJECT)
                    val project = container.repository.createProject(repo.name, detected)
                    container.repository.linkGitHubRepo(project.id, repo.ownerLogin, repo.name, repo.defaultBranch)
                    files.forEach { (path, content) ->
                        container.repository.createFile(project.id, path, content)
                    }
                    _statusMessage.value = "Imported ${files.size} files from ${repo.fullName}."
                    onImported(project.id)
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Repository import failed."
                }
            _isBusy.value = false
        }
    }

    fun pushProjectToNewRepo(projectId: String, repoName: String, isPrivate: Boolean, commitMessage: String) {
        val token = container.credentialStore.getGitHubToken() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = "Creating GitHub repository '$repoName'..."
            container.gitHubService.createRepository(token, repoName, "Created from Nexa Omni Coding Site", isPrivate)
                .onSuccess { created ->
                    container.repository.linkGitHubRepo(projectId, created.ownerLogin, created.name, created.defaultBranch)
                    val nodes = container.repository.getNodesSnapshot(projectId)
                    container.gitHubService.pushProjectFiles(
                        token = token,
                        owner = created.ownerLogin,
                        repo = created.name,
                        branch = created.defaultBranch,
                        commitMessage = commitMessage,
                        files = nodes
                    ).onSuccess { pushed ->
                        _statusMessage.value = "Pushed $pushed files to ${created.fullName}."
                        loadRepositories(token)
                    }.onFailure { err ->
                        _errorMessage.value = err.localizedMessage ?: "Push failed."
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Repository creation failed."
                }
            _isBusy.value = false
        }
    }

    fun pushLinkedProject(project: ProjectEntity, commitMessage: String) {
        val token = container.credentialStore.getGitHubToken() ?: return
        val owner = project.githubOwner ?: return
        val repo = project.githubRepo ?: return
        val branch = project.githubBranch ?: "main"
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = "Pushing '${project.name}' to $owner/$repo..."
            val nodes = container.repository.getNodesSnapshot(project.id)
            container.gitHubService.pushProjectFiles(token, owner, repo, branch, commitMessage, nodes)
                .onSuccess { count -> _statusMessage.value = "Pushed $count files to $owner/$repo ($branch)." }
                .onFailure { err -> _errorMessage.value = err.localizedMessage ?: "Push failed." }
            _isBusy.value = false
        }
    }

    fun pullLinkedProject(project: ProjectEntity) {
        val token = container.credentialStore.getGitHubToken() ?: return
        val owner = project.githubOwner ?: return
        val repo = project.githubRepo ?: return
        val branch = project.githubBranch ?: "main"
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = "Pulling updates from $owner/$repo ($branch)..."
            container.gitHubService.pullRepoFiles(token, owner, repo, branch)
                .onSuccess { files ->
                    container.repository.replaceProjectFiles(project.id, files)
                    _statusMessage.value = "Pulled ${files.size} files into '${project.name}'."
                }
                .onFailure { err -> _errorMessage.value = err.localizedMessage ?: "Pull failed." }
            _isBusy.value = false
        }
    }

    fun clearNotices() {
        _statusMessage.value = null
        _errorMessage.value = null
    }
}
