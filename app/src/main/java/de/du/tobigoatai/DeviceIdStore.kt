package de.du.tobigoatai

import android.content.Context
import java.io.File
import java.util.UUID

object DeviceIdStore {

    private const val FILE_NAME = "chat-device-id.txt"

    @Synchronized
    fun get(context: Context): String {
        val directory = context.applicationContext.noBackupFilesDir
        val file = File(directory, FILE_NAME)

        if (file.exists()) {
            val existing = file.readText().trim()

            val isValid = existing.length in 16..128 &&
                existing.all {
                    it.isLetterOrDigit() || it == '_' || it == '-'
                }

            if (isValid) {
                return existing
            }
        }

        val deviceId = UUID.randomUUID()
            .toString()
            .replace("-", "")

        file.writeText(deviceId)
        return deviceId
    }
}
