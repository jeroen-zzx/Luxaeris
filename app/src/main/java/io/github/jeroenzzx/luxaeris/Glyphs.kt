package io.github.jeroenzzx.luxaeris

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.core.graphics.PathParser
import java.io.ByteArrayOutputStream

/*
 * Draws an icon: lines of satin bronze on a small sheet of frosted glass, lit by the same programs as the apps. The icons
 * that come with the app were drawn with this too, on an emulator.
 */

/** The pictures are this wide and high, enough for an icon of 60 dp on both screens of the Fold. */
internal const val SIZE = 192
private const val DP = SIZE / 60f

/** Room around the sheet, so its edge is not cut off. */
private const val MARGIN = 5f
private const val SCALE = 0.68f

/** Where the light comes from in a picture that cannot move: high, and a little from the left. */
private const val SUN_X = -0.60f
private const val SUN_Y = 0.95f

/** One line or shape of a glyph, as tools/icons.py writes them down. */
internal class Stroke(text: String) {
    private val parts = text.split(';')
    private val filled = parts[0] == "F"
    private val width = parts[1].toFloat()
    private val round = parts[2] == "r"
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

/** The lines of the glyphs called [wanted], or of all. */
internal fun Context.glyphs(wanted: Set<String>? = null): Map<String, List<Stroke>> = assets.open("glyphs.txt").bufferedReader().useLines { lines ->
    lines.map { it.split('\t') }.filter { wanted == null || it[0] in wanted }.associate { (name, parts) -> name to parts.split('|').map(::Stroke) }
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

/** The icon with the lines of [glyph], or only the glass. With a [tint] the [colours] of the app shine through. */
internal fun icon(glyph: List<Stroke>?, tint: Tint? = null, colours: AppColours? = null): Bitmap {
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
    if (tint != null && tint.way != Way.BRONZE && colours != null) {
        canvas.drawRect(0f, 0f, sheet, sheet, Paint().apply { shader = tint.onGlass(colours, sheet); blendMode = BlendMode.SCREEN })
    }
    canvas.restore()
    if (glyph != null) {
        // How the bronze bends away towards its edges follows from a blurred print of the lines.
        val print = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val on = Matrix().apply { setScale(SCALE, SCALE, SIZE / 2f, SIZE / 2f) }
        Canvas(print).apply {
            concat(on)
            glyph.forEach { drawPath(it.path, it.paint().apply { maskFilter = BlurMaskFilter(1.6f, BlurMaskFilter.Blur.NORMAL) }) }
        }
        // The shader is placed along with the lines, but should see the picture as it is.
        val back = Matrix().also(on::invert)
        val bronze = RuntimeShader(LIB + WIRE).apply {
            light(SIZE.toFloat(), SIZE.toFloat(), SIZE.toFloat())
            setFloatUniform("uOrigin", 0f, 0f)
            setFloatUniform("uGain", 1f, 1f, 0f)
            setInputShader("uPrint", BitmapShader(print, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
            setLocalMatrix(back)
        }
        canvas.concat(on)
        glyph.forEach { canvas.drawPath(it.path, it.paint().apply { shader = bronze }) }
        if (tint?.way == Way.BRONZE && colours != null) {
            val over = tint.onBronze(colours).apply { setLocalMatrix(back) }
            glyph.forEach { canvas.drawPath(it.path, it.paint().apply { shader = over }) }
        }
    }
    picture.endRecording()
    return Bitmap.createBitmap(picture, SIZE, SIZE, Bitmap.Config.HARDWARE).copy(Bitmap.Config.ARGB_8888, false)
}

internal fun Bitmap.webp(): ByteArray =
    ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, it) }.toByteArray().also { recycle() }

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

// The colours of the app --------------------------------------------------------------------------------------------

/** Where the own colours of an app come through. */
internal enum class Way(val title: Int) {
    CORNERS(R.string.way_corners), CENTRE(R.string.way_centre), SOFT(R.string.way_soft),
    SHEEN(R.string.way_sheen), EDGE(R.string.way_edge), BRONZE(R.string.way_bronze),
}

/** [corners] has a bit for each corner, as in reading: top left is 1, top right 2, bottom left 4, bottom right 8. */
internal data class Tint(val way: Way = Way.CORNERS, val corners: Int = 8, val strength: Float = 0.5f, val all: Boolean = true) {
    /** The corner where the light is strongest. */
    val main get() = (3 downTo 0).first { corners and (1 shl it) != 0 || it == 0 }

    /** With the corner [which] on or off. One always stays. */
    fun turned(which: Int) = (corners xor (1 shl which)).let { if (it == 0) this else copy(corners = it) }

    private fun RuntimeShader.fill(colours: AppColours) = apply {
        val some = if (all) colours.all else listOf(colours.main)
        val four = List(4) { some[it.coerceAtMost(some.lastIndex)] }
        setFloatUniform("uColours", four.flatMap { listOf(Color.red(it) / 255f, Color.green(it) / 255f, Color.blue(it) / 255f) }.toFloatArray())
        setFloatUniform("uCount", some.size.toFloat())
        setFloatUniform("uCorner", (main % 2).toFloat(), (main / 2).toFloat())
        setFloatUniform("uStrength", strength * 2)
    }

    fun onGlass(colours: AppColours, sheet: Float) = RuntimeShader(COLOURS + THROUGH).fill(colours).apply {
        val lit = (0..3).filter { corners and (1 shl it) != 0 }.ifEmpty { listOf(0) }
        setFloatUniform("uSheet", sheet)
        setFloatUniform("uUnit", DP)
        setFloatUniform("uWay", way.ordinal.toFloat())
        setFloatUniform("uAlone", if (lit.size == 1) 1f else 0f)
        setFloatUniform("uCorners", FloatArray(4) { if (it !in lit) 0f else if (lit.size == 1) 1f else if (it == main) 0.9f else 0.65f })
        setFloatUniform("uTurn", FloatArray(4) { lit.indexOf(it).coerceAtLeast(0) / (lit.size - 1).coerceAtLeast(1).toFloat() })
    }

    fun onBronze(colours: AppColours) = RuntimeShader(COLOURS + IN_BRONZE).fill(colours).apply { setFloatUniform("uSheet", SIZE.toFloat()) }
}

private const val COLOURS = """
uniform float3 uColours[4];
uniform float uCount;
uniform float2 uCorner;
uniform float uStrength;
uniform float uSheet;

float3 colour(float t) {
  t = clamp(t, 0.0, 1.0) * (uCount - 1.0);
  float3 c = mix(uColours[0], uColours[1], smoothstep(0.0, 1.0, t));
  c = mix(c, uColours[2], smoothstep(1.0, 2.0, t));
  return mix(c, uColours[3], smoothstep(2.0, 3.0, t));
}
"""

/** Light in the colours of the app, as if it lies behind the glass. */
private const val THROUGH = """
uniform float uUnit;
uniform float uWay;
uniform float uAlone;
uniform float4 uCorners; // how strong in each corner
uniform float4 uTurn;    // which colour in each corner

float corner(float r2, float edge) { return exp(-r2 / 0.20) * 0.62 + edge * exp(-r2 / 0.35) * 0.55; }

half4 main(float2 p) {
  float2 q = p / uSheet;
  float2 b = abs(p - uSheet * 0.5) - uSheet * 0.5 + 5.0 * uUnit;
  float d = length(max(b, 0.0)) + min(max(b.x, b.y), 0.0) - 5.0 * uUnit;
  float inside = clamp(0.5 - d, 0.0, 1.0);
  float edge = exp(d / (0.7 * uUnit));
  float a = 0.0;
  float t = 0.0;
  if (uWay < 0.5) {
    float2 o = 1.0 - q;
    float4 r2 = float4(dot(q, q), o.x * o.x + q.y * q.y, q.x * q.x + o.y * o.y, dot(o, o));
    a = uCorners.x * corner(r2.x, edge) + uCorners.y * corner(r2.y, edge) + uCorners.z * corner(r2.z, edge) + uCorners.w * corner(r2.w, edge);
    float4 near = uCorners * exp(-r2 / 0.5);
    float2 away = abs(q - uCorner);
    t = uAlone > 0.5 ? 0.5 + (away.y - away.x) / 1.05 : dot(near, uTurn) / (near.x + near.y + near.z + near.w);
  } else if (uWay < 1.5) {
    float2 m = q - 0.5;
    a = exp(-dot(m, m) / 0.085) * 0.60;
    t = (dot(m, float2(0.7, 0.7)) + 0.22) / 0.44;
  } else if (uWay < 2.5) {
    float s = q.x * 0.8 + q.y * 0.6 - 0.80;
    a = exp(-s * s / 0.030) * 0.44 + edge * exp(-s * s / 0.045) * 0.55;
    t = 0.5 + (q.y * 0.8 - q.x * 0.6 - 0.1);
  } else if (uWay < 3.5) {
    float s = q.x + q.y * 0.62 - 0.86;
    a = smoothstep(-0.20, -0.17, s) * (1.0 - smoothstep(-0.17, 0.26, s)) * 0.50;
    a += smoothstep(0.30, 0.315, s) * (1.0 - smoothstep(0.34, 0.40, s)) * 0.26;
    a += edge * smoothstep(-0.20, -0.16, s) * (1.0 - smoothstep(0.1, 0.4, s)) * 0.5;
    t = q.y;
  } else {
    float s = dot(q - 0.5, uCorner - 0.5) + 0.5;
    a = (edge * 1.05 + exp(d / (4.5 * uUnit)) * 0.22) * (0.22 + 0.78 * smoothstep(0.15, 0.85, s));
    t = dot(q - 0.5, uCorner.x == uCorner.y ? float2(1.0, -1.0) : float2(1.0, 1.0)) + 0.5;
  }
  a = clamp(a * uStrength, 0.0, 1.0) * inside;
  return half4(half3(colour(t) * a), a);
}
"""

/** The same colours, over the bronze itself. */
private const val IN_BRONZE = """
half4 main(float2 p) {
  float2 q = (p / uSheet - 0.5) / 0.66 + 0.5;
  float s = dot(q - 0.5, uCorner - 0.5) + 0.5;
  float a = smoothstep(0.28, 0.78, s) * 0.92 * min(uStrength, 1.08);
  float t = (dot(q - 0.5, uCorner.x == uCorner.y ? float2(0.5, -0.5) : float2(0.5, 0.5)) + 0.3) / 0.6;
  return half4(half3(colour(t) * a), a);
}
"""

/** The clearest colours of an app, at most four, in the order of the rainbow. */
internal class AppColours(val all: List<Int>, val main: Int)

/** For an icon in only black, white or grey. */
private const val PLAIN = 0xFFCDD4DE.toInt()

/** The colours that stand out among [pixels]. */
internal fun coloursOf(pixels: IntArray): AppColours {
    // Twelve parts of the rainbow: how much there is of each, and its red, green and blue.
    val sums = Array(12) { FloatArray(4) }
    for (c in pixels) {
        if (c ushr 24 < 200) continue
        val r = c shr 16 and 255
        val g = c shr 8 and 255
        val b = c and 255
        val most = maxOf(r, g, b)
        val span = most - minOf(r, g, b)
        if (most < 64 || span < most / 4) continue
        val turn = when (most) {
            r -> (g - b) / span.toFloat()
            g -> 2 + (b - r) / span.toFloat()
            else -> 4 + (r - g) / span.toFloat()
        }
        // A full and bright colour counts for more.
        val weight = span.toFloat() * span / most / 255f
        val sum = sums[Math.floorMod(Math.round(turn * 2), 12)]
        listOf(1, r, g, b).forEachIndexed { i, value -> sum[i] += weight * value }
    }
    val strongest = sums.withIndex().filter { it.value[0] > 0 }.sortedByDescending { it.value[0] }
    val most = strongest.firstOrNull()?.value?.get(0) ?: 0f
    if (strongest.isEmpty() || most < pixels.size * 0.003f) return AppColours(listOf(PLAIN), PLAIN)
    fun colour(sum: FloatArray) = (1..3).fold(255) { all, i -> (all shl 8) or (sum[i] / sum[0]).toInt().coerceIn(0, 255) }
    val some = strongest.takeWhile { it.value[0] > most * 0.16f }.take(4).sortedBy { it.index }
    return AppColours(some.map { colour(it.value) }, colour(strongest.first().value))
}
