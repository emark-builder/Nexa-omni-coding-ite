package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.BuildRecordEntity
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectNodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NexaDao {
    // Projects
    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun observeProject(projectId: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProjectById(projectId: String): ProjectEntity?

    @Query("SELECT * FROM projects")
    suspend fun getAllProjectsSnapshot(): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Query("DELETE FROM projects")
    suspend fun deleteAllProjects()

    // Files & Folders
    @Query("SELECT * FROM project_nodes WHERE projectId = :projectId ORDER BY isDirectory DESC, relativePath ASC")
    fun observeProjectNodes(projectId: String): Flow<List<ProjectNodeEntity>>

    @Query("SELECT * FROM project_nodes WHERE projectId = :projectId ORDER BY isDirectory DESC, relativePath ASC")
    suspend fun getProjectNodesSnapshot(projectId: String): List<ProjectNodeEntity>

    @Query("SELECT * FROM project_nodes WHERE id = :nodeId")
    suspend fun getNodeById(nodeId: String): ProjectNodeEntity?

    @Query("SELECT * FROM project_nodes WHERE projectId = :projectId AND relativePath = :path LIMIT 1")
    suspend fun getNodeByPath(projectId: String, path: String): ProjectNodeEntity?

    @Query("SELECT COUNT(*) FROM project_nodes WHERE isDirectory = 0")
    suspend fun countAllFiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNode(node: ProjectNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNodes(nodes: List<ProjectNodeEntity>)

    @Update
    suspend fun updateNode(node: ProjectNodeEntity)

    @Query("DELETE FROM project_nodes WHERE id = :nodeId")
    suspend fun deleteNodeById(nodeId: String)

    @Query("DELETE FROM project_nodes WHERE projectId = :projectId AND (relativePath = :path OR relativePath LIKE :prefix)")
    suspend fun deleteSubtree(projectId: String, path: String, prefix: String)

    @Query("DELETE FROM project_nodes WHERE projectId = :projectId")
    suspend fun deleteAllNodesForProject(projectId: String)

    // APK Build Records
    @Query("SELECT * FROM apk_build_records ORDER BY createdAt DESC LIMIT 20")
    fun observeBuildRecords(): Flow<List<BuildRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildRecord(record: BuildRecordEntity)

    @Update
    suspend fun updateBuildRecord(record: BuildRecordEntity)
}
