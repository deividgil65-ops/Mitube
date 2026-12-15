package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.ColorFilterPreset
import com.example.model.WatermarkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class VideoProbeMetadata(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val thumbnail: Bitmap?
)

object VideoStudioProcessor {

    suspend fun probeVideo(context: Context, uriString: String): VideoProbeMetadata =
        withContext(Dispatchers.IO) {
            if (uriString.isBlank()) return@withContext VideoProbeMetadata(0L, 0, 0, null)
            val retriever = MediaMetadataRetriever()
            try {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "file" && uri.path != null) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(context, uri)
                }
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 1920
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1080
                val thumb = retriever.getFrameAtTime(
                    (duration * 250L).coerceAtLeast(0L),
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                VideoProbeMetadata(duration, width, height, thumb)
            } catch (_: Exception) {
                VideoProbeMetadata(0L, 0, 0, null)
            } finally {
                runCatching { retriever.release() }
            }
        }

    @OptIn(UnstableApi::class)
    fun buildVideoEffects(
        colorFilter: ColorFilterPreset,
        watermarkText: String,
        watermarkMode: WatermarkMode,
        watermarkOpacity: Float
    ): List<Effect> {
        val effects = mutableListOf<Effect>()

        when (colorFilter) {
            ColorFilterPreset.NATURAL -> Unit
            ColorFilterPreset.CYAN_NOIR -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(0.84f)
                        .setGreenScale(1.06f)
                        .setBlueScale(1.22f)
                        .build()
                )
                effects.add(Contrast(0.18f))
            }
            ColorFilterPreset.AMBER_GOLD -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.20f)
                        .setGreenScale(1.04f)
                        .setBlueScale(0.78f)
                        .build()
                )
                effects.add(Contrast(0.10f))
            }
            ColorFilterPreset.HIGH_CONTRAST -> {
                effects.add(Contrast(0.35f))
            }
        }

        val watermarkBitmap = renderWatermarkBitmap(watermarkText, watermarkOpacity)
        val (anchorX, anchorY) = when (watermarkMode) {
            WatermarkMode.CORNER_BR -> 0.85f to -0.82f
            WatermarkMode.CENTER_GHOST -> 0.0f to 0.0f
            WatermarkMode.ORBITAL -> 0.65f to 0.78f
        }
        val overlaySettings = StaticOverlaySettings.Builder()
            .setOverlayFrameAnchor(anchorX, anchorY)
            .setBackgroundFrameAnchor(anchorX, anchorY)
            .setAlphaScale(watermarkOpacity.coerceIn(0.15f, 1.0f))
            .build()

        val bitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(watermarkBitmap, overlaySettings)
        effects.add(OverlayEffect(listOf(bitmapOverlay)))

        return effects
    }

    private fun renderWatermarkBitmap(text: String, opacity: Float): Bitmap {
        val label = "mitube · ${text.ifBlank { "@creador" }}"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val textWidth = textPaint.measureText(label)
        val width = (textWidth + 64f).toInt().coerceAtLeast(220)
        val height = 74

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                Color.argb((175 * opacity).toInt().coerceIn(50, 210), 8, 12, 22),
                Color.argb((175 * opacity).toInt().coerceIn(50, 210), 0, 58, 72),
                Shader.TileMode.CLAMP
            )
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.argb(210, 0, 229, 255)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 179, 0)
        }

        val rect = RectF(2f, 2f, width - 2f, height - 2f)
        canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
        canvas.drawRoundRect(rect, 18f, 18f, borderPaint)
        canvas.drawCircle(24f, height / 2f, 7f, dotPaint)
        canvas.drawText(label, 42f, height / 2f + 11f, textPaint)

        return bitmap
    }

    @OptIn(UnstableApi::class)
    suspend fun exportEditedVideo(
        context: Context,
        sourceUriString: String,
        trimStartMs: Long,
        trimEndMs: Long,
        colorFilter: ColorFilterPreset,
        audioMuted: Boolean,
        watermarkText: String,
        watermarkMode: WatermarkMode,
        watermarkOpacity: Float,
        onProgress: (Int) -> Unit
    ): String {
        val outputDir = File(context.filesDir, "mitube_exports").apply { mkdirs() }
        val outputFile = File(outputDir, "mitube_sealed_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(sourceUriString))
        if (trimEndMs > trimStartMs && trimEndMs > 0L) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(trimEndMs)
                    .build()
            )
        }

        val videoEffects = buildVideoEffects(
            colorFilter = colorFilter,
            watermarkText = watermarkText,
            watermarkMode = watermarkMode,
            watermarkOpacity = watermarkOpacity
        )

        val editedMediaItem = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(audioMuted)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val handler = Handler(Looper.getMainLooper())
                val progressHolder = ProgressHolder()
                var pollRunnable: Runnable? = null

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        pollRunnable?.let { handler.removeCallbacks(it) }
                        onProgress(100)
                        if (continuation.isActive) {
                            continuation.resume(Uri.fromFile(outputFile).toString())
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exception: ExportException
                    ) {
                        pollRunnable?.let { handler.removeCallbacks(it) }
                        if (continuation.isActive) {
                            continuation.resumeWithException(exception)
                        }
                    }
                }

                val transformer = Transformer.Builder(context)
                    .addListener(listener)
                    .build()

                pollRunnable = object : Runnable {
                    override fun run() {
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress(progressHolder.progress.coerceIn(0, 99))
                        }
                        if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                            handler.postDelayed(this, 250L)
                        }
                    }
                }

                transformer.start(editedMediaItem, outputFile.absolutePath)
                handler.post(pollRunnable)

                continuation.invokeOnCancellation {
                    pollRunnable.let { handler.removeCallbacks(it) }
                    transformer.cancel()
                }
            }
        }
    }

    suspend fun computeSha256Seal(
        context: Context,
        uriString: String,
        creatorUid: String,
        title: String,
        licenseName: String
    ): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        var readBytes = false
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).inputStream().use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var read = input.read(buffer)
                    while (read != -1) {
                        digest.update(buffer, 0, read)
                        read = input.read(buffer)
                        readBytes = true
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var read = input.read(buffer)
                    while (read != -1) {
                        digest.update(buffer, 0, read)
                        read = input.read(buffer)
                        readBytes = true
                    }
                }
            }
        } catch (_: Exception) {
            // Fall back to deterministic metadata + timestamp salt below if URI stream is unavailable
        }
        val salt = if (readBytes) {
            "$creatorUid|$title|$licenseName|mitube"
        } else {
            "$uriString|$creatorUid|$title|$licenseName|${System.currentTimeMillis()}"
        }
        digest.update(salt.toByteArray(Charsets.UTF_8))
        digest.digest().joinToString("") { "%02x".format(it) }
    }
}
