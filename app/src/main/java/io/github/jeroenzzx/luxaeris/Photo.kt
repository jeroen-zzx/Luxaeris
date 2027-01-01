package io.github.jeroenzzx.luxaeris

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * An own photo under the light: the [file] it is in, how much darker it gets, and which part shows. With [contours] its own
 * shapes are the bronze, with more or less [detail]; the [line] of the look can lie over either. How [sharp] the photo itself
 * stays under the contours has nothing to do with how many there are. With a [spot] they gather there, and only as much of
 * them as [around] says is left outside it; or they gather on the [person]. Without [shine] and line a photo is just that
 * photo. With [depth] whoever is in it comes away from what is behind when the phone tilts.
 */
data class Photo(
    val file: String, val dark: Float = 0.3f, val across: Float = 0.5f, val down: Float = 0.5f, val line: Boolean = true,
    val contours: Boolean = false, val detail: Int = 3, val sharp: Float = 0.5f, val spot: Spot? = null, val around: Float = 0f,
    val shine: Boolean = true, val person: Boolean = false, val depth: Float = 0f,
) {
    /** Whether the person has to be cut out for this. */
    val cut get() = depth > 0f || (contours && person)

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
        picture.into(File(folder(context), name), Bitmap.CompressFormat.JPEG, 94)
        picture.recycle()
        name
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
            FILE, "dark", "across", "down", "line", "contours", "detail", "sharp", "around", "shine", "person", "depth", "spot", "spotAcross", "spotDown",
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
                .putBoolean("person", next.person).putFloat("depth", next.depth)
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
                prefs.getBoolean("person", false), prefs.getFloat("depth", 0f),
            )
        }

        /** The pictures that go with [photo], once for the home screen and the lock screen together. Not on the main thread. */
        @Synchronized
        fun load(context: Context, photo: Photo): Pictures? {
            val name = photo.file + (if (photo.contours) "-${photo.detail}" else "") + (if (photo.cut) "-cut" else "")
            // The photo itself is large, so it only comes along if something of it shows.
            val fine = photo.contours && photo.sharp > 0f
            known[name]?.get()?.let { if (!fine || it.fine != null) return it }
            return runCatching {
                val folder = folder(context)
                // Should the cutting out fail, then the photo is still there, just flat.
                val cut = if (photo.cut) runCatching { cut(context, folder, photo) }.onFailure { Log.w("Luxaeris", "Not cut out", it) }.getOrNull() else null
                if (photo.contours) contours(folder, photo, name, fine, cut) else Pictures(read(File(folder, photo.file)), null, null, cut)
            }.onFailure { Log.w("Luxaeris", "No photo", it) }.getOrNull()?.also {
                known.values.removeAll { old -> old.get() == null }
                known[name] = WeakReference(it)
            }
        }

        private fun read(file: File) = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file))

        private fun small(folder: File, photo: Photo): Bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(folder, photo.file))) { decoder, info, _ ->
                val (width, height) = drawnSize(info.size.width, info.size.height)
                decoder.setTargetSize(width, height)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }

        private fun Bitmap.all() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

        /** Only done when it is really in the storage, so that a phone that goes out right after it has the whole file. */
        private fun Bitmap.into(file: File, format: Bitmap.CompressFormat, quality: Int) = file.outputStream().use {
            check(compress(format, quality, it))
            it.fd.sync()
        }

        /** Keeps a picture under another name first: half a file must never pass for a whole one. */
        private fun keep(file: File, colours: IntArray, width: Int, height: Int) {
            val making = File(file.path + ".part")
            Bitmap.createBitmap(colours, width, height, Bitmap.Config.ARGB_8888).into(making, Bitmap.CompressFormat.PNG, 100)
            check(making.renameTo(file))
        }

        /** Whoever is in the photo. Also worked out once. When there is nobody, that is kept as a mask of a single pixel. */
        private fun cut(context: Context, folder: File, photo: Photo): Cut? {
            val mask = File(folder, "${photo.file}-mask.png")
            val behind = File(folder, "${photo.file}-behind.png")
            return kept(listOf(mask), {
                val picture = small(folder, photo)
                val pixels = picture.all()
                val found = PeopleFinder(context).use { it.find(pixels, picture.width, picture.height) }
                // Contours from a time without this mask know nothing of the person.
                folder.listFiles().orEmpty().filter { it.name.startsWith(photo.file) && "-cut-" in it.name }.forEach { it.delete() }
                if (found == null) {
                    keep(mask, intArrayOf(0xFF000000.toInt()), 1, 1)
                } else {
                    val cutout = cutOut(pixels, picture.width, picture.height, found)
                    keep(behind, cutout.behind, cutout.behindWidth, cutout.behindHeight)
                    keep(mask, cutout.mask, picture.width, picture.height)
                }
            }) { read(mask).takeIf { it.width > 1 }?.let { Cut(it, read(behind)) } }
        }

        /** The contours are worked out once and then kept, so that the wallpaper has them at once after a restart. */
        private fun contours(folder: File, photo: Photo, name: String, fine: Boolean, cut: Cut?): Pictures {
            val flat = File(folder, "$name-flat.png")
            val lines = File(folder, "$name-lines.png")
            val (under, drawn) = kept(listOf(flat, lines), {
                val picture = small(folder, photo)
                val (width, height) = picture.width to picture.height
                val person = cut?.mask?.copy(Bitmap.Config.ARGB_8888, false)?.all()?.takeIf { it.size == width * height }
                val drawing = draw(picture.all(), width, height, photo.detail, person?.let { mask -> FloatArray(mask.size) { (mask[it] shr 16 and 255) / 255f } })
                keep(flat, drawing.flat, width, height)
                keep(lines, drawing.lines, width, height)
            }) { read(flat) to read(lines) }
            return Pictures(under, drawn, if (fine) read(File(folder, photo.file)) else null, cut)
        }
    }
}

/**
 * What [read] makes of the [files], after [make] has made them if they are not there. A file that is there can still be
 * empty or half, when the phone went out at the wrong moment. Then they are made once more.
 */
fun <T> kept(files: List<File>, make: () -> Unit, read: () -> T): T {
    if (files.all(File::exists)) {
        try {
            return read()
        } catch (_: IOException) {
            // Broken, so as good as not there.
        }
    }
    make()
    return read()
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
class Pictures(val photo: Bitmap, val lines: Bitmap?, val fine: Bitmap? = null, val cut: Cut? = null)

/** Whoever is in a photo: the [mask], and what is [behind]. See [Cutout]. */
class Cut(val mask: Bitmap, val behind: Bitmap)

/** What is left at night of a colour of the photo. See [Tone]. */
private const val TONED = """
uniform float4 uTone;
float3 toned(float3 c) {
  c = mix(c, float3(dot(c, float3(0.30, 0.59, 0.11))), uTone.y);
  return c * mix(float3(1.0), float3(1.0, 0.70, 0.42), uTone.z) * uTone.x;
}
"""

/** The bronze line of the look over whatever is in c, and then done. */
private const val LINE_ON_TOP = """  float t2 = bronzeLine(p, 0.0) * uDrawn;
  float3 light2 = bronzeRamp(t2) * uLamp * uTone.w * smoothstep(0.0, 0.30, t2);
  c = 1.0 - (1.0 - clamp(c, 0.0, 1.0)) * (1.0 - clamp(light2, 0.0, 1.0));
  c = mix(c, light2, smoothstep(0.40, 0.80, t2));
  float2 edge = uWide > 0.5 ? p : p.yx;
  float width = (uWide > 0.5 ? 9.0 : 7.0) * uDp;
  if (uLine > 1.5 && uDrawn > 0.5 && edge.x < width) {
    float far = uWide > 0.5 ? uWindow.y : uWindow.x;
    float v = 0.14 + 0.74 * studio((edge.y / far - 0.40) * 1.45 + swing(uWide)) * uGain.x;
    float lip = max(1.0 - edge.x / uDp, 1.0 - (width - edge.x) / uDp);
    c = bronzeRamp(v + 0.12 * max(lip, 0.0)) * uLamp * uTone.w;
  }
  return half4(half3(clamp(c + dither(p) * step(0.001, uTone.x + uTone.w), 0.0, 1.0)), 1.0);
}
"""

/** What there is of the photo at a place on the screen: just that. */
private const val FLAT = """
float3 seen(float2 p) { return base(p); }
"""

/**
 * The same with depth: the person is nearer than the screen and the rest further away, so they slide past each other. What
 * comes into sight behind the person is made up. All of it is a little larger, so that no edge shows.
 */
private const val DEEP = """
uniform shader uMask;
uniform shader uBehind;
uniform float2 uShift;
uniform float uGrow;
float2 nearby(float2 p) { return uWindow * 0.5 + (p - uWindow * 0.5) / uGrow + uShift; }
float2 beyond(float2 p) { return uWindow * 0.5 + (p - uWindow * 0.5) / uGrow - uShift * 0.7; }
float3 seen(float2 p) {
  float2 n = nearby(p);
  float2 b = beyond(p);
  float3 back = mix(base(b), float3(uBehind.eval(b).rgb), uMask.eval(b).b);
  return mix(back, base(n), uMask.eval(n).r);
}
"""

/** The program for a photo, with or without [contours] and depth. */
fun program(contours: Boolean, deep: Boolean) = when {
    contours -> TONED + CONTOUR_PARTS + (if (deep) DEEP + DEEP_LINES else FLAT + FLAT_LINES) + CONTOURS
    else -> TONED + PHOTO_PARTS + (if (deep) DEEP else FLAT) + OVER_PHOTO
}

private const val PHOTO_PARTS = """
uniform shader uPhoto;
uniform float uShine;
uniform float uDark;
uniform float uDrawn;
float3 base(float2 p) { return float3(uPhoto.eval(p).rgb); }
"""

/**
 * A photo behind the light. A wide band of light slides over it and wakes up what is bright in the photo, and the bronze
 * line lies on top. Both follow the sun and the hand, with the reflections of the shared library.
 */
private const val OVER_PHOTO = """
half4 main(float2 p) {
  float3 c = seen(p) * (1.0 - uDark);
  float2 at = p / uWindow;
  float e = studio((at.y - 0.40) * 1.10 + (at.x - 0.5) * 0.55 + swing(1.0)) * uGain.y * uShine;
  // Light on light, so that a bright sky does not run into plain white.
  float3 shine = e * uLamp * float3(1.0, 0.93, 0.86) * (c * 0.35 + c * c * 0.75 + 0.032) * uShine;
  c = toned(1.0 - (1.0 - c) * exp(-shine));
$LINE_ON_TOP"""

private const val CONTOUR_PARTS = """
uniform shader uPhoto;
uniform shader uFine;
uniform shader uLines;
uniform float uSharp;
uniform float4 uSpot;
uniform float uAround;
uniform float uZoom;
uniform float uDark;
uniform float uDrawn;
float3 base(float2 p) { return mix(float3(uPhoto.eval(p).rgb), float3(uFine.eval(p).rgb), uSharp); }
// How bright the lines are that the photo has at q, seen at p on the screen: with their glow, and without.
float2 lit(float2 q, float2 p, float zoom, float keep) {
  float2 at = p / uWindow;
  float3 m = float3(uLines.eval(q).rgb);
  float u = (at.y - 0.40) * 1.45 + (at.x - 0.5) * 0.45 + (m.g - 0.5) * 0.45 + swing(1.0 - m.g);
  float e = studio(u) * uGain.x;
  float w = (0.85 + 1.15 * lobe(around(u), 0.45)) * uDp;
  float core = lobe(m.r * 10.0 * zoom, w) * step(m.r, 0.99) * (0.17 * uGain.x + e * 0.74) * keep;
  return float2(core + m.b * e * 0.30 * keep, core);
}
"""

private const val FLAT_LINES = """
float2 bronze(float2 p) {
  // Beyond the spot the lines run out softly.
  return lit(p, p, uZoom, mix(1.0, uAround, smoothstep(0.85, 1.20, length((p - uSpot.xy) / uSpot.zw))));
}
"""

/** The lines on the person go along with the person, and the others stay behind. */
private const val DEEP_LINES = """
uniform float uPerson;
float2 bronze(float2 p) {
  float2 n = nearby(p);
  float2 b = beyond(p);
  float spot = mix(1.0, uAround, smoothstep(0.85, 1.20, length((n - uSpot.xy) / uSpot.zw)));
  float on = uMask.eval(n).g;
  float2 near = lit(n, p, uZoom * uGrow, on * mix(spot, 1.0, uPerson));
  float2 far = lit(b, p, uZoom * uGrow, (1.0 - uMask.eval(b).g) * (1.0 - on) * mix(spot, uAround, uPerson));
  return max(near, far);
}
"""

/**
 * The shapes in a photo as bronze. Each contour mirrors the same surroundings as the line of the look, and because its
 * direction counts, the light runs along the lines when the phone moves.
 */
private const val CONTOURS = """
half4 main(float2 p) {
  float3 c = mix(seen(p), float3(0.039, 0.039, 0.047), uDark);
  c = toned(c);
  float2 b = bronze(p);
  float3 light = bronzeRamp(b.x) * uLamp * uTone.w * smoothstep(0.0, 0.30, b.x);
  c = 1.0 - (1.0 - clamp(c, 0.0, 1.0)) * (1.0 - clamp(light, 0.0, 1.0));
  c = mix(c, light, smoothstep(0.40, 0.80, b.y));
$LINE_ON_TOP"""
