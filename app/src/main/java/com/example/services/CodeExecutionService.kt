package com.example.services

import com.example.data.model.ExecutionResult
import com.example.data.model.ProgrammingLanguage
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
 * Genuine HTTP code execution client compatible with Piston /v2/execute API.
 * Never simulates execution — returns authentic stdout/stderr/exit codes or clear errors.
 */
class CodeExecutionService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun executeRemote(
        endpointUrl: String,
        language: ProgrammingLanguage,
        fileName: String,
        sourceCode: String,
        stdin: String = ""
    ): ExecutionResult = withContext(Dispatchers.IO) {
        val runtimeName = language.runtimeApiName
            ?: return@withContext ExecutionResult(
                success = false,
                runtimeName = language.displayName,
                stdout = "",
                stderr = "",
                exitCode = null,
                durationMs = 0L,
                errorMessage = "${language.displayName} runs directly inside the local WebView preview instead of a remote execution API."
            )

        if (endpointUrl.isBlank()) {
            return@withContext ExecutionResult(
                success = false,
                runtimeName = language.displayName,
                stdout = "",
                stderr = "",
                exitCode = null,
                durationMs = 0L,
                errorMessage = "No execution runtime endpoint configured. Set a Piston-compatible URL in Settings."
            )
        }

        val start = System.currentTimeMillis()
        try {
            val fileObj = JSONObject().apply {
                put("name", fileName.ifBlank { "main.${language.defaultExtension}" })
                put("content", sourceCode)
            }
            val payload = JSONObject().apply {
                put("language", runtimeName)
                put("version", "*")
                put("files", JSONArray().put(fileObj))
                if (stdin.isNotEmpty()) put("stdin", stdin)
            }

            val request = Request.Builder()
                .url(endpointUrl)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val elapsed = System.currentTimeMillis() - start
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = body.take(400).ifBlank { response.message }
                    return@withContext ExecutionResult(
                        success = false,
                        runtimeName = "${language.displayName} (HTTP ${response.code})",
                        stdout = "",
                        stderr = "",
                        exitCode = response.code,
                        durationMs = elapsed,
                        errorMessage = "Execution server returned HTTP ${response.code}: $detail. You can configure a self-hosted Piston/Judge0-compatible endpoint in Settings."
                    )
                }

                val json = JSONObject(body)
                val compileObj = json.optJSONObject("compile")
                val runObj = json.optJSONObject("run")
                val compileErr = compileObj?.optString("stderr", "").orEmpty()
                val compileOut = compileObj?.optString("stdout", "").orEmpty()
                val stdout = (if (compileOut.isNotEmpty()) "$compileOut\n" else "") + runObj?.optString("stdout", "").orEmpty()
                val stderr = listOf(compileErr, runObj?.optString("stderr", "").orEmpty())
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                val exitCode = runObj?.optInt("code", 0) ?: compileObj?.optInt("code", 1) ?: 0
                val langVersion = "${json.optString("language", runtimeName)} ${json.optString("version", "")}".trim()

                ExecutionResult(
                    success = exitCode == 0 && stderr.isBlank(),
                    runtimeName = langVersion,
                    stdout = stdout,
                    stderr = stderr,
                    exitCode = exitCode,
                    durationMs = elapsed,
                    errorMessage = if (exitCode != 0) "Process exited with code $exitCode." else null
                )
            }
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            ExecutionResult(
                success = false,
                runtimeName = language.displayName,
                stdout = "",
                stderr = "",
                exitCode = null,
                durationMs = elapsed,
                errorMessage = "Could not reach execution runtime: ${e.localizedMessage ?: "Network error"}. Verify your internet connection or configure an alternative runtime endpoint in Settings."
            )
        }
    }
}
