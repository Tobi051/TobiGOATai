package de.du.tobigoatai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

data class ExtractedFrame(
    val file: File,
    val timeSeconds: Double
)

object VideoFrameExtractor {

    fun extractFrames(
        context: Context,
        videoUri: Uri,
        frameCount: Int = 6,
        maxSide: Int = 896
    ): List<ExtractedFrame> {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<ExtractedFrame>()

        try {
            retriever.setDataSource(context, videoUri)

            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: return emptyList()

            val outputDir = File(context.filesDir, "tobigoatai_frames").apply {
                deleteRecursively()
                mkdirs()
            }

            repeat(frameCount) { index ->
                val progress = if (frameCount <= 1) {
                    0.5
                } else {
                    index.toDouble() / (frameCount - 1)
                }

                val timeUs = (durationMs * 1000 * progress).toLong()

                val bitmap = retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    maxSide,
                    maxSide
                ) ?: retriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: return@repeat

                val scaled = scaleDown(bitmap, maxSide)
                val file = File(
                    outputDir,
                    "frame_${index}_at_${timeUs / 1_000_000.0}.jpg"
                )

                FileOutputStream(file).use { stream ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, stream)
                }

                frames += ExtractedFrame(
                    file = file,
                    timeSeconds = timeUs / 1_000_000.0
                )

                if (scaled !== bitmap) bitmap.recycle()
                scaled.recycle()
            }
        } finally {
            retriever.release()
        }

        return frames
    }

    private fun scaleDown(source: Bitmap, maxSide: Int): Bitmap {
        val largestSide = maxOf(source.width, source.height)

        if (largestSide <= maxSide) {
            return source
        }

        val scale = maxSide.toFloat() / largestSide
        val width = (source.width * scale).toInt()
        val height = (source.height * scale).toInt()

        return Bitmap.createScaledBitmap(source, width, height, true)
    }
}
