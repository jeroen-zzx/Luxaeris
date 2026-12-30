package io.github.jeroenzzx.luxaeris

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Whoever is in a photo, apart from what is behind. [mask] says for each pixel how much of it is the person: red exactly,
 * green a little wider and blue wider still. [behind] is the photo as if nobody was there, half as large.
 */
class Cutout(val mask: IntArray, val behind: IntArray, val behindWidth: Int, val behindHeight: Int)

/** A part of a photo, from [left], [top] up to but not including [right], [bottom]. */
data class Part(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/**
 * Finds people in photos with MODNet, a network that is inside the app and runs on the phone itself. This takes a moment,
 * so not on the main thread.
 */
class PeopleFinder(context: Context) : AutoCloseable {
    private val model = context.assets.openFd("modnet.tflite").use { file ->
        file.createInputStream().channel.use { it.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.declaredLength) }
    }
    private val network = Interpreter(model, Interpreter.Options().setNumThreads(4))

    override fun close() = network.close()

    /** How much of each pixel is a person, from 0 to 1, or null if there is nobody. */
    fun find(pixels: IntArray, width: Int, height: Int): FloatArray? {
        val whole = Part(0, 0, width, height)
        var found = look(pixels, width, whole)
        val around = found.around(width, height) ?: return null
        // The network sees everything at the same small size. So whoever is far away gets a second and closer look.
        if (around.width * around.height < 0.6f * width * height) {
            val near = look(pixels, width, around)
            val sharper = FloatArray(found.size)
            for (y in 0 until around.height) for (x in 0 until around.width) {
                sharper[(around.top + y) * width + around.left + x] = near[y * around.width + x]
            }
            if (sharper.around(width, height) != null) found = sharper
        }
        // In a view with nobody in it the network picks out all sorts of things, but not with conviction.
        if (found.doubt() > 0.4f) return null
        // The second time it starts from a better edge and gets closer still.
        return follow(follow(found, pixels, width, height), pixels, width, height)
    }

    private fun look(pixels: IntArray, width: Int, part: Part): FloatArray {
        // As large as fits, with an even edge around it, so that nobody gets thinner or fatter.
        val scale = SIDE / max(part.width, part.height).toFloat()
        val wide = max(1, (part.width * scale).roundToInt())
        val high = max(1, (part.height * scale).roundToInt())
        val left = (SIDE - wide) / 2
        val top = (SIDE - high) / 2
        val input = ByteBuffer.allocateDirect(3 * SIDE * SIDE * 4).order(ByteOrder.nativeOrder())
        val into = input.asFloatBuffer()
        for (y in 0 until high) for (x in 0 until wide) {
            val colour = mean(pixels, width, part, x, y, wide, high)
            for (c in 0..2) into.put((c * SIDE + top + y) * SIDE + left + x, colour[c] / 127.5f - 1f)
        }
        val output = ByteBuffer.allocateDirect(SIDE * SIDE * 4).order(ByteOrder.nativeOrder())
        network.run(input, output)
        // The network leaves the buffer at its end.
        output.rewind()
        val seen = output.asFloatBuffer()
        return FloatArray(part.width * part.height) { i ->
            val x = ((i % part.width + 0.5f) * wide / part.width - 0.5f).coerceIn(0f, wide - 1f)
            val y = ((i / part.width + 0.5f) * high / part.height - 0.5f).coerceIn(0f, high - 1f)
            val ix = min(x.toInt(), max(0, wide - 2))
            val iy = min(y.toInt(), max(0, high - 2))
            val fx = x - ix
            val fy = y - iy
            fun at(dx: Int, dy: Int) = seen[(top + min(iy + dy, high - 1)) * SIDE + left + min(ix + dx, wide - 1)]
            ((at(0, 0) * (1 - fx) + at(1, 0) * fx) * (1 - fy) + (at(0, 1) * (1 - fx) + at(1, 1) * fx) * fy).coerceIn(0f, 1f)
        }
    }

    /** The mean colour of all that comes together in one pixel of the small picture. */
    private fun mean(pixels: IntArray, width: Int, part: Part, x: Int, y: Int, wide: Int, high: Int): FloatArray {
        val x0 = part.left + x * part.width / wide
        val y0 = part.top + y * part.height / high
        val x1 = min(part.right, max(x0 + 1, part.left + (x + 1) * part.width / wide))
        val y1 = min(part.bottom, max(y0 + 1, part.top + (y + 1) * part.height / high))
        val sum = FloatArray(3)
        for (py in y0 until y1) for (px in x0 until x1) for (c in 0..2) sum[c] += (pixels[py * width + px] shr (16 - 8 * c) and 255).toFloat()
        for (c in 0..2) sum[c] /= ((x1 - x0) * (y1 - y0)).toFloat()
        return sum
    }

    private companion object {
        /** The network takes pictures of this size. */
        const val SIDE = 512
    }
}

/** How much of what was found is neither here nor there: about 0.05 for clear edges and 0.2 for curls. */
internal fun FloatArray.doubt() = count { it > 0.1f && it < 0.9f } / max(1, count { it > 0.5f }).toFloat()

/** The part with somebody in it and some room around, or null when there is hardly anything. */
internal fun FloatArray.around(width: Int, height: Int): Part? {
    var left = width
    var top = height
    var right = 0
    var bottom = 0
    var many = 0
    for (y in 0 until height) for (x in 0 until width) if (this[y * width + x] > 0.5f) {
        many++
        left = min(left, x)
        right = max(right, x + 1)
        top = min(top, y)
        bottom = max(bottom, y + 1)
    }
    if (many < width * height * 0.004f) return null
    val room = (max(right - left, bottom - top) * 0.15f).toInt()
    return Part(max(0, left - room), max(0, top - room), min(width, right + room), min(height, bottom + room))
}

/**
 * Lets the soft edge of [found] follow the edges in the photo itself (a guided filter). Red, green and blue each have a say,
 * as far as that colour changes together with the edge. Where none does, the edge stays as it was.
 */
internal fun follow(found: FloatArray, pixels: IntArray, width: Int, height: Int): FloatArray {
    fun mean(of: (Int) -> Float) = FloatArray(pixels.size, of).also { box(it, width, height, NEAR_BY) }
    val meanFound = mean { found[it] }
    val spread = mean { found[it] * found[it] }
    for (i in spread.indices) spread[i] -= meanFound[i] * meanFound[i]
    val sum = FloatArray(pixels.size)
    val weight = FloatArray(pixels.size)
    val most = FloatArray(pixels.size)
    for (shift in intArrayOf(16, 8, 0)) {
        fun colour(i: Int) = (pixels[i] shr shift and 255) / 255f
        val meanColour = mean(::colour)
        val slope = mean { colour(it) * found[it] }
        val base = mean { colour(it) * colour(it) }
        val fits = FloatArray(pixels.size)
        for (i in fits.indices) {
            val both = slope[i] - meanColour[i] * meanFound[i]
            val own = base[i] - meanColour[i] * meanColour[i] + 0.0004f
            // How much of the edge this colour explains, from 0 to 1.
            fits[i] = (both * both / (own * (spread[i] + 0.0001f))).coerceIn(0f, 1f)
            slope[i] = both / own
            base[i] = meanFound[i] - slope[i] * meanColour[i]
        }
        for (plane in arrayOf(slope, base, fits)) box(plane, width, height, NEAR_BY)
        for (i in sum.indices) {
            val say = fits[i] * fits[i]
            sum[i] += (slope[i] * colour(i) + base[i]).coerceIn(0f, 1f) * say
            weight[i] += say
            most[i] = max(most[i], fits[i])
        }
    }
    return FloatArray(pixels.size) { i ->
        // What was certain stays so. Only the edge is up to the photo.
        val doubt = (8f * meanFound[i] * (1 - meanFound[i])).coerceIn(0f, 1f) * most[i]
        if (weight[i] < 0.0001f) found[i] else found[i] + (sum[i] / weight[i] - found[i]) * doubt
    }
}

/** How far around it a pixel looks to follow an edge. */
private const val NEAR_BY = 5

/** The mean of all pixels up to [reach] away, first along the rows and then along the columns. */
internal fun box(plane: FloatArray, width: Int, height: Int, reach: Int) {
    val line = FloatArray(max(width, height))
    fun pass(start: Int, step: Int, count: Int) {
        var sum = 0f
        for (k in 0..min(reach, count - 1)) sum += plane[start + k * step]
        for (k in 0 until count) {
            line[k] = sum / (min(count - 1, k + reach) - max(0, k - reach) + 1)
            if (k + reach + 1 < count) sum += plane[start + (k + reach + 1) * step]
            if (k - reach >= 0) sum -= plane[start + (k - reach) * step]
        }
        for (k in 0 until count) plane[start + k * step] = line[k]
    }
    for (y in 0 until height) pass(y * width, 1, width)
    for (x in 0 until width) pass(x, width, height)
}

/** Grows what is in [plane] by [reach] pixels, with an edge that is soft over [soft] pixels. */
internal fun grown(plane: FloatArray, width: Int, height: Int, reach: Int, soft: Int): FloatArray {
    val out = FloatArray(plane.size) { if (plane[it] > 0.08f) 1f else 0f }
    // Anything at all within reach makes it whole.
    box(out, width, height, reach)
    for (i in out.indices) out[i] = if (out[i] > 0.0005f) 1f else 0f
    if (soft > 0) box(out, width, height, soft)
    return out
}

/** Takes the person [found] in a photo apart from what is behind, and makes up what that person hides. */
fun cutOut(pixels: IntArray, width: Int, height: Int, found: FloatArray): Cutout {
    val unit = min(width, height) / 100f
    val close = grown(found, width, height, max(2, (1.2f * unit).roundToInt()), max(1, (0.6f * unit).roundToInt()))
    // Whole wherever anything is made up, and only runs out where [Cutout.behind] is the photo itself. So no seam shows.
    val wide = grown(found, width, height, max(5, (3.6f * unit).roundToInt()), max(2, (1.4f * unit).roundToInt()))
    val mask = IntArray(pixels.size) { i ->
        fun part(of: Float) = (of * 255f).roundToInt().coerceIn(0, 255)
        (255 shl 24) or (part(found[i]) shl 16) or (part(close[i]) shl 8) or part(wide[i])
    }
    val w = max(1, width / 2)
    val h = max(1, height / 2)
    val planes = Array(3) { FloatArray(w * h) }
    val known = FloatArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val i = min(height - 1, y * 2) * width + min(width - 1, x * 2)
        val there = if (close[i] > 0.02f) 0f else 1f
        known[y * w + x] = there
        for (c in 0..2) planes[c][y * w + x] = (pixels[i] shr (16 - 8 * c) and 255) * there
    }
    fill(planes, known, w, h)
    val behind = IntArray(w * h) { i -> planes.fold(255) { all, plane -> (all shl 8) or plane[i].roundToInt().coerceIn(0, 255) } }
    return Cutout(mask, behind, w, h)
}

/**
 * Fills what is not [known] with the colours around it: smaller and smaller until every hole has closed, and back again. The
 * [planes] come with every colour already times how well it is known.
 */
private fun fill(planes: Array<FloatArray>, known: FloatArray, width: Int, height: Int) {
    if (width > 1 || height > 1) {
        val w = (width + 1) / 2
        val h = (height + 1) / 2
        val smaller = Array(3) { FloatArray(w * h) }
        val less = FloatArray(w * h)
        for (y in 0 until height) for (x in 0 until width) {
            val to = y / 2 * w + x / 2
            val from = y * width + x
            less[to] += known[from]
            for (c in 0..2) smaller[c][to] += planes[c][from]
        }
        for (i in less.indices) if (less[i] > 1f) {
            for (c in 0..2) smaller[c][i] /= less[i]
            less[i] = 1f
        }
        fill(smaller, less, w, h)
        for (y in 0 until height) for (x in 0 until width) {
            val i = y * width + x
            val rest = 1f - known[i]
            if (rest <= 0f) continue
            // Between the four nearest, or the fill would show its squares.
            val px = ((x - 0.5f) / 2f).coerceIn(0f, w - 1f)
            val py = ((y - 0.5f) / 2f).coerceIn(0f, h - 1f)
            val ix = px.toInt()
            val iy = py.toInt()
            val jx = min(ix + 1, w - 1)
            val jy = min(iy + 1, h - 1)
            for (c in 0..2) {
                val s = smaller[c]
                val top = s[iy * w + ix] + (s[iy * w + jx] - s[iy * w + ix]) * (px - ix)
                val bottom = s[jy * w + ix] + (s[jy * w + jx] - s[jy * w + ix]) * (px - ix)
                planes[c][i] += (top + (bottom - top) * (py - iy)) * rest
            }
        }
    } else if (known[0] <= 0f) {
        // Nothing but person: then there is no telling what is behind.
        for (plane in planes) plane[0] = 20f
    } else if (known[0] < 1f) {
        for (plane in planes) plane[0] /= known[0]
    }
    for (i in known.indices) known[i] = 1f
}
