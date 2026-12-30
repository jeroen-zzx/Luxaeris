package io.github.jeroenzzx.luxaeris

import android.app.Activity
import android.app.WallpaperColors
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Bundle
import android.util.Log
import androidx.core.graphics.PathParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread

/**
 * Draws the icon pack: lines of satin bronze on a small sheet of frosted glass, lit by the same programs as the apps. Only
 * in the debug app. Reads glyphs.txt, made by tools/icons.py, and writes icons.zip.
 */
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
                File(filesDir, "glyphs.txt").useLines { lines ->
                    lines.map { it.split('\t') }.filter { only == null || it[0] in only }.chunked(200).forEach { some ->
                        some.map { (name, parts) -> name to workers.submit(Callable { icon(parts.split('|').map(::Stroke)).webp() }) }
                            .forEach { (name, picture) ->
                                try {
                                    put(name, picture.get())
                                    count++
                                } catch (e: ExecutionException) {
                                    Log.e("RenderIcons", "$name left out", e)
                                }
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

private fun Bitmap.webp() = ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, it) }.toByteArray().also { recycle() }

/** The pictures are this wide and high, enough for an icon of 60 dp on both screens of the Fold. */
private const val SIZE = 192
private const val DP = SIZE / 60f

/** Room around the sheet, so its edge is not cut off. */
private const val MARGIN = 5f
private const val SCALE = 0.68f

/** Where the light comes from in a picture that cannot move: high, and a little from the left. */
private const val SUN_X = -0.60f
private const val SUN_Y = 0.95f

private class Stroke(text: String) {
    private val parts = text.split(';')
    val filled = parts[0] == "F"
    val width = parts[1].toFloat()
    val round = parts[2] == "r"
    val path: Path = PathParser.createPathFromPathData(parts[4]).apply {
        val m = parts[3].split(' ').map(String::toFloat)
        transform(Matrix().apply { setValues(floatArrayOf(m[0], m[2], m[4], m[1], m[3], m[5], 0f, 0f, 1f)) })
    }

    fun paint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
        strokeWidth = width * 0.88f
        // Straight ends that reach as far as the round ones they replace, so lines that meet still do.
        strokeCap = if (round) Paint.Cap.SQUARE else Paint.Cap.BUTT
        strokeJoin = Paint.Join.MITER
        strokeMiter = 3f
    }
}

private fun RuntimeShader.light(width: Float, height: Float, window: Float) {
    setFloatUniform("uSize", width, height)
    setFloatUniform("uWindow", window, window)
    setFloatUniform("uDp", DP)
    setFloatUniform("uRadius", 5 * DP)
    setFloatUniform("uWide", 0f)
    setFloatUniform("uLine", 0f)
    setFloatUniform("uWarm", 0f)
    setFloatUniform("uSun", SUN_X, SUN_Y)
    setFloatUniform("uGlint", 0f, 0.15f)
    setFloatUniform("uLamp", 1f, 1f, 1f)
}

private fun icon(glyph: List<Stroke>?): Bitmap {
    val sheet = SIZE - 2 * MARGIN
    val picture = Picture()
    val canvas = picture.beginRecording(SIZE, SIZE)
    val glass = RuntimeShader(LIB + GLASS).apply {
        light(sheet, sheet, sheet)
        setFloatUniform("uOrigin", 0f, 0f)
        // No line behind it: the real one, in the wallpaper, shines through.
        setFloatUniform("uGain", 0f, 1.4f, 0f)
        setFloatUniform("uClear", 0.84f)
        setFloatUniform("uRim", 0f)
    }
    canvas.save()
    canvas.translate(MARGIN, MARGIN)
    canvas.drawRect(0f, 0f, sheet, sheet, Paint().apply { shader = glass })
    canvas.restore()
    if (glyph != null) {
        // How the bronze bends away towards its edges follows from a blurred print of the lines.
        val print = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val on = Matrix().apply { setScale(SCALE, SCALE, SIZE / 2f, SIZE / 2f) }
        Canvas(print).apply {
            concat(on)
            glyph.forEach { drawPath(it.path, it.paint().apply { maskFilter = BlurMaskFilter(1.6f, BlurMaskFilter.Blur.NORMAL) }) }
        }
        val bronze = RuntimeShader(LIB + WIRE).apply {
            light(SIZE.toFloat(), SIZE.toFloat(), SIZE.toFloat())
            setFloatUniform("uOrigin", 0f, 0f)
            setFloatUniform("uGain", 1f, 1f, 0f)
            setInputShader("uPrint", BitmapShader(print, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
            // The shader is placed along with the lines, but should see the picture as it is.
            setLocalMatrix(Matrix().also(on::invert))
        }
        canvas.concat(on)
        glyph.forEach { canvas.drawPath(it.path, it.paint().apply { shader = bronze }) }
    }
    picture.endRecording()
    return Bitmap.createBitmap(picture, SIZE, SIZE, Bitmap.Config.HARDWARE).copy(Bitmap.Config.ARGB_8888, false)
}

/** Satin bronze as in Materials.kt, for a line of any shape: only where the edge is comes from the print. */
private const val WIRE = """
uniform shader uPrint;

half4 main(float2 p) {
  // A flat strip, not a tube: only the very edge on the upper side catches the light.
  float2 slope = float2(uPrint.eval(p + float2(1.0, 0.0)).a - uPrint.eval(p - float2(1.0, 0.0)).a,
                        uPrint.eval(p + float2(0.0, 1.0)).a - uPrint.eval(p - float2(0.0, 1.0)).a);
  float2 l = (p - uSize * 0.5) / uSize.x;
  float s = studio(l.x * 1.05 + l.y * 0.80 + 0.17 + swing(0.0));
  float v = 0.47 + 0.46 * s;
  v += clamp(slope.y, 0.0, 1.0) * (0.04 + 0.14 * s) - clamp(-slope.y, 0.0, 1.0) * 0.06;
  return half4(half3(bronzeRamp(v)), 1.0);
}
"""
