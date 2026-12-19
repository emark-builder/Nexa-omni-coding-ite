package com.example.services

import android.util.Base64
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.model.ProjectNodeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Real GitHub REST API v3 client. All operations require an authenticated Personal Access Token
 * and active internet connectivity. Never simulates GitHub responses.
 */
class GitHubService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun baseRequest(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "NexaOmniCodingSite-Android")

    suspend fun getAuthenticatedUser(token: String): Result<GitHubUser> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseRequest("https://api.github.com/user", token).get().build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("GitHub auth failed (HTTP ${res.code}): ${extractMessage(body)}")
                val j = JSONObject(body)
                GitHubUser(
                    login = j.getString("login"),
                    name = j.optString("name", j.getString("login")).ifBlank { j.getString("login") },
                    avatarUrl = j.optString("avatar_url", ""),
                    publicRepos = j.optInt("public_repos", 0),
                    htmlUrl = j.optString("html_url", "")
                )
            }
        }
    }

    suspend fun listUserRepos(token: String): Result<List<GitHubRepo>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseRequest("https://api.github.com/user/repos?sort=updated&per_page=50", token).get().build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("Failed to list repos (HTTP ${res.code}): ${extractMessage(body)}")
                val arr = JSONArray(body)
                (0 until arr.length()).map { i ->
                    val j = arr.getJSONObject(i)
                    val owner = j.getJSONObject("owner")
                    GitHubRepo(
                        id = j.getLong("id"),
                        name = j.getString("name"),
                        fullName = j.getString("full_name"),
                        ownerLogin = owner.getString("login"),
                        description = j.optString("description", "").takeIf { it != "null" }.orEmpty(),
                        defaultBranch = j.optString("default_branch", "main"),
                        isPrivate = j.optBoolean("private", false),
                        stargazersCount = j.optInt("stargazers_count", 0),
                        htmlUrl = j.optString("html_url", ""),
                        language = j.optString("language", "").takeIf { it != "null" }.orEmpty(),
                        updatedAt = j.optString("updated_at", "").take(10)
                    )
                }
            }
        }
    }

    suspend fun createRepository(
        token: String,
        repoName: String,
        description: String,
        isPrivate: Boolean
    ): Result<GitHubRepo> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", repoName.trim())
                put("description", description.trim())
                put("private", isPrivate)
                put("auto_init", false)
            }
            val req = baseRequest("https://api.github.com/user/repos", token)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("Could not create repository (HTTP ${res.code}): ${extractMessage(body)}")
                val j = JSONObject(body)
                val owner = j.getJSONObject("owner")
                GitHubRepo(
                    id = j.getLong("id"),
                    name = j.getString("name"),
                    fullName = j.getString("full_name"),
                    ownerLogin = owner.getString("login"),
                    description = j.optString("description", "").takeIf { it != "null" }.orEmpty(),
                    defaultBranch = j.optString("default_branch", "main"),
                    isPrivate = j.optBoolean("private", false),
                    stargazersCount = j.optInt("stargazers_count", 0),
                    htmlUrl = j.optString("html_url", ""),
                    language = "",
                    updatedAt = j.optString("updated_at", "").take(10)
                )
            }
        }
    }

    /**
     * Fetches text files from a GitHub repository recursively via Git Trees API.
     */
    suspend fun pullRepoFiles(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        maxFiles: Int = 80
    ): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUrl = "https://api.github.com/repos/$owner/$repo/git/trees/$branch?recursive=1"
            val treeReq = baseRequest(treeUrl, token).get().build()
            val blobItems = client.newCall(treeReq).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("Failed to fetch repository tree (HTTP ${res.code}): ${extractMessage(body)}")
                val j = JSONObject(body)
                val arr = j.optJSONArray("tree") ?: JSONArray()
                val blobs = mutableListOf<Pair<String, String>>()
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    if (item.optString("type") == "blob" && item.optLong("size", 0L) <= 250_000L) {
                        val path = item.getString("path")
                        if (!isBinaryPath(path)) {
                            blobs.add(path to item.getString("url"))
                        }
                    }
                    if (blobs.size >= maxFiles) break
                }
                blobs
            }

            blobItems.mapNotNull { (path, blobUrl) ->
                val req = baseRequest(blobUrl, token).get().build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use null
                    val j = JSONObject(res.body?.string().orEmpty())
                    val encoding = j.optString("encoding")
                    if (encoding == "base64") {
                        val cleaned = j.optString("content", "").replace("\n", "")
                        val bytes = Base64.decode(cleaned, Base64.DEFAULT)
                        path to String(bytes, Charsets.UTF_8)
                    } else null
                }
            }
        }
    }

    /**
     * Pushes all project text files to a GitHub repository via Contents API.
     */
    suspend fun pushProjectFiles(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        commitMessage: String,
        files: List<ProjectNodeEntity>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val fileNodes = files.filter { !it.isDirectory }
            var pushed = 0
            for (node in fileNodes) {
                val contentUrl = "https://api.github.com/repos/$owner/$repo/contents/${node.relativePath}"
                // Check existing sha if file already exists on GitHub
                val existingSha = runCatching {
                    val getReq = baseRequest("$contentUrl?ref=$branch", token).get().build()
                    client.newCall(getReq).execute().use { res ->
                        if (res.isSuccessful) JSONObject(res.body?.string().orEmpty()).optString("sha").ifBlank { null }
                        else null
                    }
                }.getOrNull()

                val base64Content = Base64.encodeToString(node.content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                val payload = JSONObject().apply {
                    put("message", commitMessage.ifBlank { "Update ${node.relativePath} from Nexa Omni Coding Site" })
                    put("content", base64Content)
                    put("branch", branch)
                    if (existingSha != null) put("sha", existingSha)
                }

                val putReq = baseRequest(contentUrl, token)
                    .put(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(putReq).execute().use { res ->
                    if (!res.isSuccessful) {
                        val body = res.body?.string().orEmpty()
                        error("Push failed on '${node.relativePath}' (HTTP ${res.code}): ${extractMessage(body)}")
                    }
                    pushed++
                }
            }
            pushed
        }
    }

    private fun isBinaryPath(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext in setOf("png", "jpg", "jpeg", "gif", "webp", "ico", "pdf", "zip", "jar", "apk", "so", "dex", "ttf", "woff", "woff2", "mp3", "mp4", "keystore", "jks")
    }

    private fun extractMessage(body: String): String =
        runCatching { JSONObject(body).optString("message", body.take(200)) }.getOrDefault(body.take(200))
}
