package com.example.data.repository

import android.net.Uri
import com.example.data.local.DeviceProjectStorage
import com.example.data.local.NexaDao
import com.example.data.model.BuildRecordEntity
import com.example.data.model.ProgrammingLanguage
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectNodeEntity
import com.example.data.model.StorageStats
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ProjectRepository(
    private val dao: NexaDao,
    val storage: DeviceProjectStorage
) {
    val projects: Flow<List<ProjectEntity>> = dao.observeProjects()
    val buildRecords: Flow<List<BuildRecordEntity>> = dao.observeBuildRecords()

    fun observeProject(projectId: String): Flow<ProjectEntity?> = dao.observeProject(projectId)
    fun observeNodes(projectId: String): Flow<List<ProjectNodeEntity>> = dao.observeProjectNodes(projectId)

    suspend fun getProject(projectId: String): ProjectEntity? = dao.getProjectById(projectId)
    suspend fun getNodesSnapshot(projectId: String): List<ProjectNodeEntity> =
        dao.getProjectNodesSnapshot(projectId)

    /**
     * Creates a new project with ZERO prefilled example files or sample code.
     */
    suspend fun createProject(
        name: String,
        languages: List<ProgrammingLanguage>
    ): ProjectEntity {
        val now = System.currentTimeMillis()
        val project = ProjectEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            languagesCsv = ProgrammingLanguage.encodeList(languages),
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now
        )
        dao.insertProject(project)
        storage.projectDir(project.id)
        return project
    }

    suspend fun markOpened(projectId: String) {
        val existing = dao.getProjectById(projectId) ?: return
        dao.updateProject(existing.copy(lastOpenedAt = System.currentTimeMillis()))
    }

    suspend fun renameProject(projectId: String, newName: String) {
        val existing = dao.getProjectById(projectId) ?: return
        dao.updateProject(
            existing.copy(
                name = newName.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateProjectLanguages(projectId: String, languages: List<ProgrammingLanguage>) {
        val existing = dao.getProjectById(projectId) ?: return
        dao.updateProject(
            existing.copy(
                languagesCsv = ProgrammingLanguage.encodeList(languages),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun linkGitHubRepo(projectId: String, owner: String, repo: String, branch: String) {
        val existing = dao.getProjectById(projectId) ?: return
        dao.updateProject(
            existing.copy(
                githubOwner = owner,
                githubRepo = repo,
                githubBranch = branch,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun duplicateProject(projectId: String, copyName: String): ProjectEntity? {
        val source = dao.getProjectById(projectId) ?: return null
        val sourceNodes = dao.getProjectNodesSnapshot(projectId)
        val now = System.currentTimeMillis()
        val duplicated = ProjectEntity(
            id = UUID.randomUUID().toString(),
            name = copyName.trim(),
            languagesCsv = source.languagesCsv,
            createdAt = now,
            updatedAt = now,
            lastOpenedAt = now
        )
        dao.insertProject(duplicated)
        val copiedNodes = sourceNodes.map { node ->
            node.copy(
                id = UUID.randomUUID().toString(),
                projectId = duplicated.id,
                updatedAt = now
            )
        }
        if (copiedNodes.isNotEmpty()) {
            dao.insertNodes(copiedNodes)
            copiedNodes.forEach {
                storage.writeNode(duplicated.id, it.relativePath, it.isDirectory, it.content)
            }
        }
        return duplicated
    }

    suspend fun deleteProject(projectId: String) {
        dao.deleteProjectById(projectId)
        storage.deleteProjectDir(projectId)
    }

    suspend fun clearAllLocalProjects() {
        dao.deleteAllProjects()
        storage.clearAllProjects()
    }

    /**
     * Always creates an EMPTY file (content = "") — zero prefilled code.
     */
    suspend fun createFile(projectId: String, relativePath: String, initialContent: String = ""): Result<ProjectNodeEntity> =
        runCatching {
            val clean = storage.sanitizeRelativePath(relativePath)
            require(clean.isNotBlank()) { "File name cannot be empty." }
            require(dao.getNodeByPath(projectId, clean) == null) { "A file or folder already exists at '$clean'." }
            ensureParentFolders(projectId, clean)
            val node = ProjectNodeEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                relativePath = clean,
                name = clean.substringAfterLast('/'),
                parentPath = clean.substringBeforeLast('/', ""),
                isDirectory = false,
                content = initialContent,
                sizeBytes = initialContent.toByteArray(Charsets.UTF_8).size.toLong(),
                updatedAt = System.currentTimeMillis()
            )
            dao.insertNode(node)
            storage.writeNode(projectId, clean, false, initialContent)
            touchProject(projectId)
            node
        }

    suspend fun createFolder(projectId: String, relativePath: String): Result<ProjectNodeEntity> =
        runCatching {
            val clean = storage.sanitizeRelativePath(relativePath)
            require(clean.isNotBlank()) { "Folder name cannot be empty." }
            require(dao.getNodeByPath(projectId, clean) == null) { "A file or folder already exists at '$clean'." }
            ensureParentFolders(projectId, clean)
            val node = ProjectNodeEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                relativePath = clean,
                name = clean.substringAfterLast('/'),
                parentPath = clean.substringBeforeLast('/', ""),
                isDirectory = true,
                content = "",
                sizeBytes = 0L,
                updatedAt = System.currentTimeMillis()
            )
            dao.insertNode(node)
            storage.writeNode(projectId, clean, true, "")
            touchProject(projectId)
            node
        }

    private suspend fun ensureParentFolders(projectId: String, cleanPath: String) {
        val parts = cleanPath.split('/').dropLast(1)
        var current = ""
        for (part in parts) {
            current = if (current.isEmpty()) part else "$current/$part"
            if (dao.getNodeByPath(projectId, current) == null) {
                val folder = ProjectNodeEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    relativePath = current,
                    name = part,
                    parentPath = current.substringBeforeLast('/', ""),
                    isDirectory = true,
                    content = "",
                    sizeBytes = 0L,
                    updatedAt = System.currentTimeMillis()
                )
                dao.insertNode(folder)
                storage.writeNode(projectId, current, true, "")
            }
        }
    }

    suspend fun saveFileContent(nodeId: String, newContent: String) {
        val node = dao.getNodeById(nodeId) ?: return
        if (node.isDirectory) return
        val updated = node.copy(
            content = newContent,
            sizeBytes = newContent.toByteArray(Charsets.UTF_8).size.toLong(),
            updatedAt = System.currentTimeMillis()
        )
        dao.updateNode(updated)
        storage.writeNode(node.projectId, node.relativePath, false, newContent)
        touchProject(node.projectId)
    }

    suspend fun renameOrMoveNode(nodeId: String, newRelativePath: String): Result<Unit> =
        runCatching {
            val node = dao.getNodeById(nodeId) ?: error("Item not found.")
            val cleanNew = storage.sanitizeRelativePath(newRelativePath)
            require(cleanNew.isNotBlank()) { "Name cannot be empty." }
            if (cleanNew == node.relativePath) return@runCatching
            require(dao.getNodeByPath(node.projectId, cleanNew) == null) {
                "An item already exists at '$cleanNew'."
            }
            ensureParentFolders(node.projectId, cleanNew)
            val allNodes = dao.getProjectNodesSnapshot(node.projectId)
            val oldPrefix = "${node.relativePath}/"
            val affected = if (node.isDirectory) {
                allNodes.filter { it.relativePath == node.relativePath || it.relativePath.startsWith(oldPrefix) }
            } else {
                listOf(node)
            }
            affected.forEach { item ->
                val targetPath = if (item.relativePath == node.relativePath) {
                    cleanNew
                } else {
                    cleanNew + item.relativePath.removePrefix(node.relativePath)
                }
                val updated = item.copy(
                    relativePath = targetPath,
                    name = targetPath.substringAfterLast('/'),
                    parentPath = targetPath.substringBeforeLast('/', ""),
                    updatedAt = System.currentTimeMillis()
                )
                dao.updateNode(updated)
                storage.writeNode(item.projectId, targetPath, updated.isDirectory, updated.content)
            }
            storage.deletePath(node.projectId, node.relativePath)
            touchProject(node.projectId)
        }

    suspend fun copyFile(nodeId: String, targetRelativePath: String): Result<ProjectNodeEntity> =
        runCatching {
            val source = dao.getNodeById(nodeId) ?: error("Source file not found.")
            require(!source.isDirectory) { "Select a file to copy." }
            createFile(source.projectId, targetRelativePath, source.content).getOrThrow()
        }

    suspend fun deleteNode(nodeId: String) {
        val node = dao.getNodeById(nodeId) ?: return
        if (node.isDirectory) {
            dao.deleteSubtree(node.projectId, node.relativePath, "${node.relativePath}/%")
        } else {
            dao.deleteNodeById(node.id)
        }
        storage.deletePath(node.projectId, node.relativePath)
        touchProject(node.projectId)
    }

    suspend fun replaceProjectFiles(projectId: String, files: List<Pair<String, String>>) {
        dao.deleteAllNodesForProject(projectId)
        storage.deleteProjectDir(projectId)
        storage.projectDir(projectId)
        val now = System.currentTimeMillis()
        files.forEach { (rawPath, content) ->
            val clean = storage.sanitizeRelativePath(rawPath)
            if (clean.isBlank()) return@forEach
            ensureParentFolders(projectId, clean)
            val node = ProjectNodeEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                relativePath = clean,
                name = clean.substringAfterLast('/'),
                parentPath = clean.substringBeforeLast('/', ""),
                isDirectory = false,
                content = content,
                sizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
                updatedAt = now
            )
            dao.insertNode(node)
            storage.writeNode(projectId, clean, false, content)
        }
        touchProject(projectId)
    }

    suspend fun importZipAsNewProject(zipUri: Uri, projectName: String): Result<ProjectEntity> =
        runCatching {
            val entries = storage.readZipFromUri(zipUri).getOrThrow()
            val detectedLanguages = entries
                .filter { !it.isDirectory }
                .mapNotNull { ProgrammingLanguage.fromFileName(it.relativePath) }
                .distinct()
                .take(ProgrammingLanguage.MAX_LANGUAGES_PER_PROJECT)
            val project = createProject(
                name = projectName.ifBlank { "Imported Project" },
                languages = detectedLanguages
            )
            entries.forEach { entry ->
                if (entry.isDirectory) {
                    createFolder(project.id, entry.relativePath)
                } else {
                    createFile(project.id, entry.relativePath, entry.content)
                }
            }
            project
        }

    suspend fun exportProjectToZip(projectId: String, outputUri: Uri): Result<Int> {
        val nodes = dao.getProjectNodesSnapshot(projectId)
        return storage.exportProjectToZipUri(nodes, outputUri)
    }

    suspend fun computeStorageStats(): StorageStats {
        val projects = dao.getAllProjectsSnapshot()
        val fileCount = dao.countAllFiles()
        val totalBytes = storage.computeDirectoryBytes(storage.projectsRoot)
        val (available, total) = storage.getAvailableDeviceBytes()
        return StorageStats(
            totalProjectsBytes = totalBytes,
            projectCount = projects.size,
            fileCount = fileCount,
            availableDeviceBytes = available,
            totalDeviceBytes = total
        )
    }

    suspend fun insertBuildRecord(record: BuildRecordEntity) = dao.insertBuildRecord(record)
    suspend fun updateBuildRecord(record: BuildRecordEntity) = dao.updateBuildRecord(record)

    private suspend fun touchProject(projectId: String) {
        val project = dao.getProjectById(projectId) ?: return
        dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
    }
}
