package de.du.tobigoatai

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

object VideoTrimmer {

    fun trim(
        context: Context,
        inputUri: Uri,
        startMs: Long,
        endMs: Long,
        onSuccess: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        val outputDir = context.getExternalFilesDir(null) ?: context.filesDir
        val outputFile = File(
            outputDir,
            "TobiGOATai_video_" + System.currentTimeMillis() + ".mp4"
        )

        val mediaItem = MediaItem.Builder()
            .setUri(inputUri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()

        val editedMediaItem = EditedMediaItem.Builder(mediaItem).build()

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(
                    composition: Composition,
                    exportResult: ExportResult
                ) {
                    onSuccess(outputFile)
                }

                override fun onError(
                    composition: Composition,
                    exportException: ExportException
                ) {
                    onError(
                        exportException.message
                            ?: "Video konnte nicht exportiert werden."
                    )
                }
            })
            .build()

        transformer.start(editedMediaItem, outputFile.absolutePath)
    }
}
