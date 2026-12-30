package io.github.jeroenzzx.luxaeris

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.PointF
import android.media.FaceDetector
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
 * shapes are the bronze, with more or less [detail]; the [line] of the look can lie over either. How [sharp] the photo itself
 * stays under the contours has nothing to do with how many there are. With a [spot] they gather there, and only as much of
 * them as [around] says is left outside it. Without [shine] and line a photo is just that photo.
 */
data class Photo(
    val file: String, val dark: Float = 0.3f, val across: Float = 0.5f, val down: Float = 0.5f, val line: Boolean = true,
    val contours: Boolean = false, val detail: Int = 3, val sharp: Float = 0.5f, val spot: Spot? = null, val around: Float = 0f,
    val shine: Boolean = true,
) {
    /** Each style starts with what suits it: a photo shows itself, contours come out best on something dark. */
    fun styled(contours: Boolean) = copy(contours = contours, line = !contours, dark = if (contours) 0.8f else 0.3f)
}

/** An upright oval in a photo, for whoever is in it. Its middle is a part of the width and the height, [size] one of the short side. */
data class Spot(val across: Float = 0.5f, val down: Float = 0.5f, val size: Float = 0.5f) {
    /** Half the width and half the height of the oval in a photo of [width] by [height]. */
    fun reach(width: Int, height: Int): Pair<Float, Float> = (size * 0.75f * min(width, height)).let { it * 0.62f to it }
}

/** The spot around a face with its eyes at [x], [y] and [eyes] apart: the head, and what there is of the shoulders. */
fun spotAround(x: Float, y: Float, eyes: Float, width: Int, height: Int) = Spot(
    (x / width).coerceIn(0f, 1f), ((y + 2.5f * eyes) / height).coerceIn(0f, 1f),
    (eyes * 6f / (0.75f * min(width, height))).coerceIn(SPOTS.start, SPOTS.endInclusive),
)

val SPOTS = 0.1f..1.5f

/** Which place in the photo is under a finger at [x], [y] on a screen of [width] by [height]. */
fun Photo.under(x: Float, y: Float, width: Int, height: Int, photoWidth: Int, photoHeight: Int): Pair<Float, Float> {
    val fit = on(width, height, photoWidth, photoHeight)
    return ((x - fit.left) / fit.zoom / photoWidth).coerceIn(0f, 1f) to ((y - fit.top) / fit.zoom / photoHeight).coerceIn(0f, 1f)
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

/** What is under the light on the home screen and on the lock screen. */
data class Scenes(val home: Photo?, val lock: Photo?)

/** Whether a wallpaper shows the lock screen. The system says for which screens it is, and if that is both, the lock decides. */
fun onLock(forHome: Boolean, forLock: Boolean, locked: Boolean) = forLock && (locked || !forHome)

/**
 * Keeps the own photos: one for the home screen and, only when they are [apart], another one for the lock screen. They are
 * copies inside the app, so the ones in the Gallery may go.
 */
class PhotoStore(private val context: Context) {
    val home = PhotoOf(this, prefsOf(context))
    val lock = PhotoOf(this, lockPrefsOf(context))

    var apart by mutableStateOf(lockPrefsOf(context).getBoolean(APART, false))
        private set

    val scenes get() = Scenes(home.photo, if (apart) lock.photo else home.photo)

    /** The first time the lock screen starts with what it already showed. After that it finds its own back. */
    fun split(on: Boolean) {
        val prefs = lockPrefsOf(context)
        if (on && !prefs.contains(APART)) lock.change(home.photo)
        prefs.edit().putBoolean(APART, on).apply()
        apart = on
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

    /** The spot around the clearest face in [file], or in the middle if there is none to be found. Not on the main thread. */
    fun spot(file: String): Spot = runCatching {
        val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(folder(context), file))) { decoder, info, _ ->
            val (width, height) = drawnSize(info.size.width, info.size.height)
            // The detector of Android only takes an even width.
            decoder.setTargetSize(width / 2 * 2, height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }.copy(Bitmap.Config.RGB_565, false)
        val faces = arrayOfNulls<FaceDetector.Face>(5)
        FaceDetector(picture.width, picture.height, faces.size).findFaces(picture, faces)
        faces.filterNotNull().filter { it.confidence() > 0.4f }.maxByOrNull { it.eyesDistance() }?.let {
            val middle = PointF().also(it::getMidPoint)
            spotAround(middle.x, middle.y, it.eyesDistance(), picture.width, picture.height)
        }
    }.getOrNull() ?: Spot()

    /** Removes the copies that are no longer in use. */
    fun tidy() {
        val used = listOfNotNull(home.photo?.file, lock.photo?.file)
        folder(context).listFiles().orEmpty().filter { file -> used.none(file.name::startsWith) }.forEach { it.delete() }
    }

    companion object {
        private const val FILE = "file"
        private const val APART = "apart"
        private val KEYS = listOf(
            FILE, "dark", "across", "down", "line", "contours", "detail", "sharp", "around", "shine", "spot", "spotAcross", "spotDown",
        )
        private val known = HashMap<String, WeakReference<Pictures>>()

        fun prefsOf(context: Context): SharedPreferences = context.getSharedPreferences("photo", Context.MODE_PRIVATE)
        fun lockPrefsOf(context: Context): SharedPreferences = context.getSharedPreferences("photo-lock", Context.MODE_PRIVATE)

        fun scenes(context: Context): Scenes {
            val home = read(prefsOf(context))
            val lock = lockPrefsOf(context)
            return Scenes(home, if (lock.getBoolean(APART, false)) read(lock) else home)
        }

        fun write(prefs: SharedPreferences, next: Photo?) = prefs.edit().apply {
            KEYS.forEach(::remove)
            if (next == null) return@apply
            putString(FILE, next.file).putFloat("dark", next.dark).putFloat("across", next.across).putFloat("down", next.down)
                .putBoolean("line", next.line).putBoolean("contours", next.contours).putInt("detail", next.detail)
                .putFloat("sharp", next.sharp).putFloat("around", next.around).putBoolean("shine", next.shine)
            next.spot?.let { putFloat("spot", it.size).putFloat("spotAcross", it.across).putFloat("spotDown", it.down) }
        }.apply()

        private fun folder(context: Context) = File(context.filesDir, "photo").apply { mkdirs() }

        fun read(prefs: SharedPreferences): Photo? {
            val file = prefs.getString(FILE, null) ?: return null
            return Photo(
                file, prefs.getFloat("dark", 0.3f), prefs.getFloat("across", 0.5f), prefs.getFloat("down", 0.5f), prefs.getBoolean("line", true),
                prefs.getBoolean("contours", false), prefs.getInt("detail", 3), prefs.getFloat("sharp", 0.5f),
                if (prefs.contains("spot")) Spot(prefs.getFloat("spotAcross", 0.5f), prefs.getFloat("spotDown", 0.5f), prefs.getFloat("spot", 0.5f)) else null,
                prefs.getFloat("around", 0f), prefs.getBoolean("shine", true),
            )
        }

        /** The pictures that go with [photo], once for the home screen and the lock screen together. Not on the main thread. */
        @Synchronized
        fun load(context: Context, photo: Photo): Pictures? {
            val name = if (photo.contours) "${photo.file}-${photo.detail}" else photo.file
            // The photo itself is large, so it only comes along if something of it shows.
            val fine = photo.contours && photo.sharp > 0f
            known[name]?.get()?.let { if (!fine || it.fine != null) return it }
            return runCatching {
                val folder = folder(context)
                if (photo.contours) contours(folder, photo, name, fine) else Pictures(read(File(folder, photo.file)), null)
            }.getOrNull()?.also {
                known.values.removeAll { old -> old.get() == null }
                known[name] = WeakReference(it)
            }
        }

        private fun read(file: File) = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file))

        /** The contours are worked out once and then kept, so that the wallpaper has them at once after a restart. */
        private fun contours(folder: File, photo: Photo, name: String, fine: Boolean): Pictures {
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
            return Pictures(read(flat), read(lines), if (fine) read(File(folder, photo.file)) else null)
        }
    }
}

/** The own photo of one screen. */
class PhotoOf(private val store: PhotoStore, private val prefs: SharedPreferences) {
    var photo by mutableStateOf(PhotoStore.read(prefs))
        private set

    fun change(next: Photo?) {
        photo = next
        PhotoStore.write(prefs, next)
    }

    fun bring(from: Uri) = store.bring(from)
    fun spot(file: String) = store.spot(file)
    fun tidy() = store.tidy()
}

/** What a [Backdrop] needs of a photo: the [photo] to draw and, if they are to be drawn, the [lines] in it and the [fine] photo from before. */
class Pictures(val photo: Bitmap, val lines: Bitmap?, val fine: Bitmap? = null)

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
uniform float uShine;
uniform float uDark;
uniform float uDrawn;
half4 main(float2 p) {
  float3 c = float3(uPhoto.eval(p).rgb) * (1.0 - uDark);
  float2 at = p / uWindow;
  float e = studio((at.y - 0.40) * 1.10 + (at.x - 0.5) * 0.55 + swing(1.0)) * uGain.y * uShine;
  // Light on light, so that a bright sky does not run into plain white.
  float3 shine = e * uLamp * float3(1.0, 0.93, 0.86) * (c * 0.35 + c * c * 0.75 + 0.032) * uShine;
  c = 1.0 - (1.0 - c) * exp(-shine);
$LINE_ON_TOP"""

/**
 * The shapes in a photo as bronze. Each contour mirrors the same surroundings as the line of the look, and because its
 * direction counts, the light runs along the lines when the phone moves.
 */
const val CONTOURS = """
uniform shader uPhoto;
uniform shader uFine;
uniform shader uLines;
uniform float uSharp;
uniform float4 uSpot;
uniform float uAround;
uniform float uZoom;
uniform float uDark;
uniform float uDrawn;
half4 main(float2 p) {
  float2 at = p / uWindow;
  float3 c = mix(float3(uPhoto.eval(p).rgb), float3(uFine.eval(p).rgb), uSharp);
  c = mix(c, float3(0.039, 0.039, 0.047), uDark);
  float3 m = float3(uLines.eval(p).rgb);
  float u = (at.y - 0.40) * 1.45 + (at.x - 0.5) * 0.45 + (m.g - 0.5) * 0.45 + swing(1.0 - m.g);
  float e = studio(u) * uGain.x;
  // Beyond the spot the lines run out softly.
  float keep = mix(1.0, uAround, smoothstep(0.85, 1.20, length((p - uSpot.xy) / uSpot.zw)));
  float w = (0.85 + 1.15 * lobe(around(u), 0.45)) * uDp;
  float core = lobe(m.r * 10.0 * uZoom, w) * step(m.r, 0.99) * (0.17 * uGain.x + e * 0.74) * keep;
  float t = core + m.b * e * 0.30 * keep;
  float3 light = bronzeRamp(t) * uLamp * smoothstep(0.0, 0.30, t);
  c = 1.0 - (1.0 - clamp(c, 0.0, 1.0)) * (1.0 - clamp(light, 0.0, 1.0));
  c = mix(c, light, smoothstep(0.40, 0.80, core));
$LINE_ON_TOP"""
