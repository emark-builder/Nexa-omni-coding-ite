package com.example.services

import android.util.Log
import com.example.data.model.ProgrammingLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiCodeReviewService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

enum class AiReviewMode(val label: String, val instruction: String) {
    REVIEW(
        "Review & Bugs",
        "Review the code thoroughly for syntax bugs, logic defects, security issues, performance bottlenecks, and concrete fixes. Use clear numbered headings and concise line references."
    ),
    EXPLAIN(
        "Explain Code",
        "Explain clearly how this code works step by step in beginner-friendly yet technically accurate language, highlighting key structures and data flow."
    ),
    IMPROVE(
        "Suggest Fixes",
        "Provide concrete, production-quality improvements and refactored snippets addressing readability, error handling, maintainability, and performance."
    )
}

/**
 * Online AI code review backed by Firebase AI Logic (no API key required).
 * Uses gemini-4-hydrogen (LOW) with automatic failover to gemini-3.5-flash-lite (MINIMAL)
 * on transient timeouts / 429 / 503 / 504 errors.
 */
class AiCodeReviewService {

    private val systemPrompt = content {
        text(
            "You are a senior software engineer performing code reviews inside Nexa Omni Coding Site. " +
                "Only analyze the user's actual code provided in the prompt. Never fabricate execution results. " +
                "Be concise, structured, accurate, and actionable."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun streamReview(
        fileName: String,
        language: ProgrammingLanguage?,
        sourceCode: String,
        mode: AiReviewMode,
        onChunk: (accumulatedText: String) -> Unit
    ): Result<String> {
        val langName = language?.displayName ?: "Plain Text"
        val prompt = """
            Task: ${mode.instruction}
            File: $fileName
            Language: $langName

            Source Code:
            ```
            $sourceCode
            ```
        """.trimIndent()

        return try {
            val fullText = runWithFallback { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("AI model returned an empty response."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI code review timed out", e)
            Result.failure(IllegalStateException("AI review timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI code review failed", e)
            Result.failure(e)
        }
    }
}
