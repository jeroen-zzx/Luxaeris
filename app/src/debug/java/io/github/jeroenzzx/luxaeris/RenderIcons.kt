package io.github.jeroenzzx.luxaeris

import android.app.Activity
import android.app.WallpaperColors
import android.os.Bundle
import android.util.Log
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread

/** Draws the icons that come with the app, see Glyphs.kt, and writes icons.zip. Only in the debug app. */
class RenderIcons : Activity() {
    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        val only = intent.getStringExtra("only")?.split(',')?.toSet()
        thread {
            val colours = WallpaperColors.fromBitmap(Backdrop(SHEET).still(1080, 2520, 2.8f, Look()))
            Log.i("RenderIcons", "photo: ${listOf(colours.primaryColor, colours.secondaryColor, colours.tertiaryColor).map { it?.toArgb()?.toUInt()?.toString(16) }}")
            val target = File(filesDir, "icons.zip")
            val part = File(filesDir, "icons.part")
            var count = 0
            ZipOutputStream(part.outputStream().buffered()).use { zip ->
                fun put(name: String, bytes: ByteArray) {
                    zip.putNextEntry(ZipEntry("$name.webp").apply {
                        method = ZipEntry.STORED
                        size = bytes.size.toLong()
                        crc = CRC32().apply { update(bytes) }.value
                    })
                    zip.write(bytes)
                }
                put("back", icon(null).webp())
                val workers = Executors.newFixedThreadPool(4)
                glyphs(only).entries.chunked(200).forEach { some ->
                    some.map { (name, glyph) -> name to workers.submit(Callable { icon(glyph).webp() }) }.forEach { (name, picture) ->
                        try {
                            put(name, picture.get())
                            count++
                        } catch (e: ExecutionException) {
                            Log.e("RenderIcons", "$name left out", e)
                        }
                    }
                }
                workers.shutdown()
            }
            part.renameTo(target)
            Log.i("RenderIcons", "done $count")
            runOnUiThread { finish() }
        }
    }
}
