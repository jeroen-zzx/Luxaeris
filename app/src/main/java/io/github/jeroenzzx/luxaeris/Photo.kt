package io.github.jeroenzzx.luxaeris

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.lang.ref.WeakReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * An own photo under the light: the [file] it is in, how much darker it gets, and which part shows. With [contours] its own
 * shapes are the bronze, with more or less [detail]; the [line] of the look can lie over either.
 */
data class Photo(
    val file: String, val dark: Float = 0.3f, val across: Float = 0.5f, val down: Float = 0.5f, val line: Boolean = true,
    val contours: Boolean = false, val detail: Int = 3,
) {
    /** Each style starts with what suits it: a photo shows itself, contours come out best on something dark. */
    fun styled(contours: Boolean) = copy(contours = contours, line = !contours, dark = if (contours) 0.8f else 0.3f)
}

/** How a photo lies on a screen: [zoom] times as large, and moved by [left] and [top]. */
data class Fit(val zoom: Float, val left: Float, val top: Float)

/** Fills a screen of [width] by [height] with the photo. What sticks out is divided as the photo says. */
fun Photo.on(width: Int, height: Int, photoWidth: Int, photoHeight: Int): Fit {
    val zoom = max(width / photoWidth.toFloat(), height / photoHeight.toFloat())
    return Fit(zoom, (width - photoWidth * zoom) * across, (height - photoHeight * zoom) * down)
}

/** The size in which a photo is kept: enough to fill either screen of the phone, and no more. */
fun keptSize(width: Int, height: Int): Pair<Int, Int> {
    val scale = min(1f, min(SHORT / min(width, height), 2 * SHORT / max(width, height)))
    return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
}

private const val SHORT = 2520f

/** Keeps the own photo. It is a copy inside the app, so the one in the Gallery may go. */
class PhotoStore(private val context: Context) {
    private val prefs = prefsOf(context)

    var photo by mutableStateOf(read(prefs))
        private set

    fun change(next: Photo?) {
        photo = next
        prefs.edit().clear().apply {
            if (next != null) {
                putString(FILE, next.file).putFloat("dark", next.dark).putFloat("across", next.across)
                    .putFloat("down", next.down).putBoolean("line", next.line)
                    .putBoolean("contours", next.contours).putInt("detail", next.detail)
            }
        }.apply()
    }

    /** Copies the photo at [from] into the app. Not on the main thread. Gives the name of the file, or null if it can't be read. */
    fun bring(from: Uri): String? = runCatching {
        val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, from)) { decoder, info, _ ->
            val (width, height) = keptSize(info.size.width, info.size.height)
            decoder.setTargetSize(width, height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val name = "photo-${System.currentTimeMillis()}.jpg"
        val written = File(folder(context), name).outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 94, it) }
        picture.recycle()
        name.takeIf { written }
    }.getOrNull()

    /** Removes the copies that are no longer in use. */
    fun tidy() {
        val used = photo?.file
        folder(context).listFiles().orEmpty().filter { used == null || !it.name.startsWith(used) }.forEach { it.delete() }
    }

    companion object {
        private const val FILE = "file"
        private var last: Pair<String, WeakReference<Pictures>>? = null

        fun prefsOf(context: Context): SharedPreferences = context.getSharedPreferences("photo", Context.MODE_PRIVATE)

        private fun folder(context: Context) = File(context.filesDir, "photo").apply { mkdirs() }

        fun read(prefs: SharedPreferences): Photo? {
            val file = prefs.getString(FILE, null) ?: return null
            return Photo(
                file, prefs.getFloat("dark", 0.3f), prefs.getFloat("across", 0.5f), prefs.getFloat("down", 0.5f), prefs.getBoolean("line", true),
                prefs.getBoolean("contours", false), prefs.getInt("detail", 3),
            )
        }

        /** The pictures that go with [photo], once for the home screen and the lock screen together. Not on the main thread. */
        @Synchronized
        fun load(context: Context, photo: Photo): Pictures? {
            val name = if (photo.contours) "${photo.file}-${photo.detail}" else photo.file
            last?.let { (known, pictures) -> if (known == name) pictures.get()?.let { return it } }
            return runCatching {
                val folder = folder(context)
                if (photo.contours) contours(folder, photo, name) else Pictures(read(File(folder, photo.file)), null)
            }.getOrNull()?.also { last = name to WeakReference(it) }
        }

        private fun read(file: File) = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file))

        /** The contours are worked out once and then kept, so that the wallpaper has them at once after a restart. */
        private fun contours(folder: File, photo: Photo, name: String): Pictures {
            val flat = File(folder, "$name-flat.png")
            val lines = File(folder, "$name-lines.png")
            if (!flat.exists() || !lines.exists()) {
                val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(folder, photo.file))) { decoder, info, _ ->
                    val (width, height) = drawnSize(info.size.width, info.size.height)
                    decoder.setTargetSize(width, height)
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val (width, height) = picture.width to picture.height
                val pixels = IntArray(width * height).also { picture.getPixels(it, 0, width, 0, 0, width, height) }
                val drawing = draw(pixels, width, height, photo.detail)
                for ((file, colours) in listOf(flat to drawing.flat, lines to drawing.lines)) {
                    // Under another name first: half a file must never pass for a whole one.
                    val making = File(folder, file.name + ".part")
                    making.outputStream().use {
                        check(Bitmap.createBitmap(colours, width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    check(making.renameTo(file))
                }
            }
            return Pictures(read(flat), read(lines))
        }
    }
}

/** What a [Backdrop] needs of a photo: the [photo] itself and, if they are to be drawn, the [lines] in it. */
class Pictures(val photo: Bitmap, val lines: Bitmap?)

/** The bronze line of the look over whatever is in c, and then done. */
private const val LINE_ON_TOP = """  float t2 = bronzeLine(p, 0.0) * uDrawn;
  float3 light2 = bronzeRamp(t2) * uLamp * smoothstep(0.0, 0.30, t2);
  c = 1.0 - (1.0 - clamp(c, 0.0, 1.0)) * (1.0 - clamp(light2, 0.0, 1.0));
  c = mix(c, light2, smoothstep(0.40, 0.80, t2));
  float2 edge = uWide > 0.5 ? p : p.yx;
  float width = (uWide > 0.5 ? 9.0 : 7.0) * uDp;
  if (uLine > 1.5 && uDrawn > 0.5 && edge.x < width) {
    float far = uWide > 0.5 ? uWindow.y : uWindow.x;
    float v = 0.14 + 0.74 * studio((edge.y / far - 0.40) * 1.45 + swing(uWide)) * uGain.x;
    float lip = max(1.0 - edge.x / uDp, 1.0 - (width - edge.x) / uDp);
    c = bronzeRamp(v + 0.12 * max(lip, 0.0)) * uLamp;
  }
  return half4(half3(clamp(c + dither(p), 0.0, 1.0)), 1.0);
}
"""

/**
 * A photo behind the light. A wide band of light slides over it and wakes up what is bright in the photo, and the bronze
 * line lies on top. Both follow the sun and the hand, with the reflections of the shared library.
 */
const val OVER_PHOTO = """
uniform shader uPhoto;
uniform float uDark;
uniform float uDrawn;
half4 main(float2 p) {
  float3 c = float3(uPhoto.eval(p).rgb) * (1.0 - uDark);
  float2 at = p / uWindow;
  float e = studio((at.y - 0.40) * 1.10 + (at.x - 0.5) * 0.55 + swing(1.0)) * uGain.y;
  // Light on light, so that a bright sky does not run into plain white.
  float3 shine = e * uLamp * float3(1.0, 0.93, 0.86) * (c * 0.35 + c * c * 0.75 + 0.032);
  c = 1.0 - (1.0 - c) * exp(-shine);
$LINE_ON_TOP"""

/**
 * The shapes in a photo as bronze. Each contour mirrors the same surroundings as the line of the look, and because its
 * direction counts, the light runs along the lines when the phone moves.
 */
const val CONTOURS = """
uniform shader uPhoto;
uniform shader uLines;
uniform float uZoom;
uniform float uDark;
uniform float uDrawn;
half4 main(float2 p) {
  float2 at = p / uWindow;
  float3 c = mix(float3(uPhoto.eval(p).rgb), float3(0.039, 0.039, 0.047), uDark);
  float3 m = float3(uLines.eval(p).rgb);
  float u = (at.y - 0.40) * 1.45 + (at.x - 0.5) * 0.45 + (m.g - 0.5) * 0.45 + swing(1.0 - m.g);
  float e = studio(u) * uGain.x;
  float w = (0.85 + 1.15 * lobe(around(u), 0.45)) * uDp;
  float core = lobe(m.r * 10.0 * uZoom, w) * step(m.r, 0.99) * (0.17 * uGain.x + e * 0.74);
  float t = core + m.b * e * 0.30;
  float3 light = bronzeRamp(t) * uLamp * smoothstep(0.0, 0.30, t);
  c = 1.0 - (1.0 - clamp(c, 0.0, 1.0)) * (1.0 - clamp(light, 0.0, 1.0));
  c = mix(c, light, smoothstep(0.40, 0.80, core));
$LINE_ON_TOP"""
