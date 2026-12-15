package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.example.model.OriginalityReport
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "OriginalityScanner"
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
    "deadline exceeded",
)

class OriginalityScannerService {

    private val originalitySchema = Schema.obj(
        properties = mapOf(
            "score" to Schema.integer(description = "Puntuación de originalidad del 0 al 100"),
            "riskLevel" to Schema.enumeration(
                values = listOf("BAJO", "MODERADO", "ALTO"),
                description = "Nivel de riesgo de derechos de autor"
            ),
            "verdict" to Schema.string(description = "Dictamen resumido en español (máximo 180 caracteres)"),
            "findings" to Schema.array(
                items = Schema.string(),
                description = "Lista de 2 a 4 hallazgos concretos sobre originalidad visual, título y audio"
            ),
            "recommendations" to Schema.array(
                items = Schema.string(),
                description = "Lista de 2 a 3 recomendaciones prácticas para blindar la autoría"
            ),
            "approvedForPublish" to Schema.boolean(description = "true si la obra es apta para sello mitube")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = originalitySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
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
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeBeforePublish(
        context: Context,
        videoUriString: String,
        title: String,
        description: String,
        category: String,
        audioSourceNote: String,
        watermarkText: String,
        licenseLabel: String
    ): OriginalityReport {
        val frames = extractSampleFrames(context, videoUriString)

        val promptText = """
            Eres el Escáner Previo de Originalidad y Derechos de Autor de mitube.
            Analiza los fotogramas adjuntos (si los hay) y los metadatos de la obra antes de emitir su sello criptográfico SHA-256:
            - Título: "$title"
            - Descripción: "$description"
            - Categoría: "$category"
            - Declaración de audio/música: "$audioSourceNote"
            - Marca de agua configurada: "$watermarkText"
            - Licencia seleccionada: "$licenseLabel"

            Evalúa:
            1. Si aparecen logotipos de terceros, marcas de agua ajenas (TikTok, CapCut, YouTube, Reels, etc.), interfaces de otras plataformas o material de TV/cine protegido en los fotogramas.
            2. Si la declaración de audio sugiere música comercial con copyright o sonido original/libre.
            3. Coherencia entre título, descripción y licencia para proteger la autoría del creador.

            Responde en español con JSON estricto cumpliendo el esquema.
        """.trimIndent()

        val multimodalContent = content {
            text(promptText)
            frames.forEach { bitmap ->
                image(bitmap)
            }
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("El escáner de IA devolvió una respuesta vacía.")
        }

        val json = JSONObject(jsonString)
        val score = json.optInt("score", 80).coerceIn(0, 100)
        val riskLevel = json.optString("riskLevel", "BAJO")
        val verdict = json.optString("verdict", "Análisis de originalidad completado.")
        val findingsArr = json.optJSONArray("findings")
        val findings = if (findingsArr != null) {
            (0 until findingsArr.length()).map { findingsArr.getString(it) }
        } else emptyList()
        val recArr = json.optJSONArray("recommendations")
        val recommendations = if (recArr != null) {
            (0 until recArr.length()).map { recArr.getString(it) }
        } else emptyList()
        val approved = json.optBoolean("approvedForPublish", score >= 60)

        return OriginalityReport(
            score = score,
            riskLevel = riskLevel,
            verdict = verdict,
            findings = findings,
            recommendations = recommendations,
            approvedForPublish = approved
        )
    }

    private suspend fun extractSampleFrames(context: Context, uriString: String): List<Bitmap> =
        withContext(Dispatchers.IO) {
            if (uriString.isBlank()) return@withContext emptyList()
            val retriever = MediaMetadataRetriever()
            val frames = mutableListOf<Bitmap>()
            try {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "file" && uri.path != null) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(context, uri)
                }
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 3000L
                val samplePointsUs = listOf(
                    (durationMs * 0.15 * 1000).toLong(),
                    (durationMs * 0.50 * 1000).toLong(),
                    (durationMs * 0.85 * 1000).toLong()
                )
                for (timeUs in samplePointsUs) {
                    val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val maxDim = 512
                        val scale = minOf(
                            maxDim.toFloat() / frame.width.coerceAtLeast(1),
                            maxDim.toFloat() / frame.height.coerceAtLeast(1),
                            1f
                        )
                        val scaled = if (scale < 1f) {
                            Bitmap.createScaledBitmap(
                                frame,
                                (frame.width * scale).toInt().coerceAtLeast(1),
                                (frame.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else frame
                        frames.add(scaled)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to extract video frames for multimodal scan: ${e.message}")
            } finally {
                runCatching { retriever.release() }
            }
            frames
        }
}
