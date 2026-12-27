package de.du.tobigoatai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import java.io.File

object CrashLog {
    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "last_crash.txt")

    fun install(ctx: Context) {
        val f = file(ctx)
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { f.writeText(android.util.Log.getStackTraceString(e)) } catch (_: Throwable) {}
            prev?.uncaughtException(t, e)
        }
    }

    fun showPrevious(ctx: Context) {
        val f = file(ctx)
        if (!f.exists()) return
        val txt = f.readText().take(3500)
        f.delete()
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("crash", txt))
        Toast.makeText(ctx, "Absturzbericht in Zwischenablage", Toast.LENGTH_LONG).show()
    }
}
