package io.github.jeroenzzx.luxaeris

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What is left of a photo when only its shapes count. [flat] is the photo in quiet planes of colour. [lines] says for each
 * pixel how the nearest contour runs: red is how far away it is, up to [REACH] pixels, green its direction (dark is upright,
 * light is level) and blue the glow around it. So the lines stay smooth at any size, and the light can follow them.
 */
class Drawing(val flat: IntArray, val lines: IntArray)

/** How far from a contour its distance is still known, in pixels of the drawing. */
const val REACH = 10f

/** From the big shapes only to the small ones too: how much is smoothed, which edges count, how supple the lines are, and how long. */
private enum class Detail(val brush: Int, val blur: Float, val share: Float, val supple: Float, val length: Float) {
    LEAST(11, 5.0f, 0.88f, 16f, 170f), LESS(9, 4.0f, 0.82f, 13f, 120f), MIDDLE(7, 3.0f, 0.75f, 10f, 80f),
    MORE(5, 2.2f, 0.66f, 7f, 50f), MOST(3, 1.6f, 0.56f, 4f, 30f),
}

val DETAILS = 1..5

/**
 * Takes the contours out of a photo of [width] by [height] [pixels]. This takes a moment, so not on the main thread. Of a
 * [person], given as how much of each pixel that is, the outline always becomes a line.
 */
fun draw(pixels: IntArray, width: Int, height: Int, detail: Int, person: FloatArray? = null): Drawing {
    val how = Detail.entries[detail.coerceIn(DETAILS) - 1]
    val planes = Array(3) { c -> FloatArray(pixels.size) { (pixels[it] shr (16 - 8 * c) and 255) / 255f } }
    brush(planes, width, height, how.brush)
    for (plane in planes) blur(plane, width, height, how.blur * 0.9f)
    val flat = IntArray(pixels.size) { i ->
        planes.fold(255) { all, plane -> (all shl 8) or (plane[i] * 255f).roundToInt().coerceIn(0, 255) }
    }
    for (plane in planes) blur(plane, width, height, how.blur * 0.45f)
    val outline = person?.copyOf()?.also { blur(it, width, height, max(2.5f, how.blur)) }
    return Drawing(flat, trace(planes, width, height, how, outline))
}

/**
 * Paints over the photo with a brush: each pixel takes the mean of whichever of the four squares around it is the calmest.
 * Texture disappears and edges stay sharp (Kuwahara).
 */
private fun brush(planes: Array<FloatArray>, width: Int, height: Int, size: Int) {
    val row = width + 1
    val sums = Array(3) { DoubleArray(row * (height + 1)) }
    val squares = DoubleArray(row * (height + 1))
    for (y in 0 until height) {
        val line = DoubleArray(4)
        for (x in 0 until width) {
            for (c in 0..2) {
                val v = planes[c][y * width + x].toDouble()
                line[c] += v
                line[3] += v * v
                sums[c][(y + 1) * row + x + 1] = sums[c][y * row + x + 1] + line[c]
            }
            squares[(y + 1) * row + x + 1] = squares[y * row + x + 1] + line[3]
        }
    }
    for (y in 0 until height) for (x in 0 until width) {
        var calmest = Double.MAX_VALUE
        var red = 0.0
        var green = 0.0
        var blue = 0.0
        for (square in 0..3) {
            val left = max(0, if (square and 1 == 0) x - size else x)
            val right = min(width, (if (square and 1 == 0) x else x + size) + 1)
            val top = max(0, if (square and 2 == 0) y - size else y)
            val bottom = min(height, (if (square and 2 == 0) y else y + size) + 1)
            val a = top * row + left
            val b = top * row + right
            val c = bottom * row + left
            val d = bottom * row + right
            val count = (right - left) * (bottom - top).toDouble()
            val r = (sums[0][d] - sums[0][b] - sums[0][c] + sums[0][a]) / count
            val g = (sums[1][d] - sums[1][b] - sums[1][c] + sums[1][a]) / count
            val l = (sums[2][d] - sums[2][b] - sums[2][c] + sums[2][a]) / count
            val unrest = (squares[d] - squares[b] - squares[c] + squares[a]) / count - r * r - g * g - l * l
            if (unrest < calmest) {
                calmest = unrest
                red = r
                green = g
                blue = l
            }
        }
        val i = y * width + x
        planes[0][i] = red.toFloat()
        planes[1][i] = green.toFloat()
        planes[2][i] = blue.toFloat()
    }
}

/** An ordinary soft blur, first along the rows and then along the columns. */
private fun blur(plane: FloatArray, width: Int, height: Int, sigma: Float) {
    val reach = ceil(sigma * 2.5f).toInt()
    val weights = FloatArray(2 * reach + 1) { exp(-(it - reach) * (it - reach) / (2 * sigma * sigma)) }
    val all = weights.sum()
    for (i in weights.indices) weights[i] /= all
    val between = FloatArray(plane.size)
    for (y in 0 until height) for (x in 0 until width) {
        var sum = 0f
        for (k in -reach..reach) sum += weights[k + reach] * plane[y * width + (x + k).coerceIn(0, width - 1)]
        between[y * width + x] = sum
    }
    for (y in 0 until height) for (x in 0 until width) {
        var sum = 0f
        for (k in -reach..reach) sum += weights[k + reach] * between[(y + k).coerceIn(0, height - 1) * width + x]
        plane[y * width + x] = sum
    }
}

/** Finds the ridges of change, follows each as a supple line, and writes down how far each pixel is from one. */
private fun trace(planes: Array<FloatArray>, width: Int, height: Int, how: Detail, outline: FloatArray?): IntArray {
    val size = width * height
    val across = FloatArray(size)
    val down = FloatArray(size)
    val force = FloatArray(size)
    for (y in 1 until height - 1) for (x in 1 until width - 1) {
        val i = y * width + x
        for (p in planes) {
            val gx = (p[i + 1] - p[i - 1]) * 2 + p[i + 1 - width] - p[i - 1 - width] + p[i + 1 + width] - p[i - 1 + width]
            val gy = (p[i + width] - p[i - width]) * 2 + p[i + width - 1] - p[i - width - 1] + p[i + width + 1] - p[i - width + 1]
            val strong = gx * gx + gy * gy
            // The channel that changes most decides, so red against green counts as much as light against dark.
            if (strong > force[i]) {
                force[i] = strong
                across[i] = gx
                down[i] = gy
            }
        }
        if (outline != null && outline[i] in 0.04f..0.96f) {
            // Along the edge of the person only that edge counts, or there would be two lines side by side.
            val p = outline
            across[i] = 1.5f * ((p[i + 1] - p[i - 1]) * 2 + p[i + 1 - width] - p[i - 1 - width] + p[i + 1 + width] - p[i - 1 + width])
            down[i] = 1.5f * ((p[i + width] - p[i - width]) * 2 + p[i + width - 1] - p[i - width - 1] + p[i + width + 1] - p[i - width + 1])
            force[i] = across[i] * across[i] + down[i] * down[i]
        }
    }
    for (i in 0 until size) force[i] = sqrt(force[i])

    // Only the top of each ridge, and where exactly that top is between the pixels.
    val shift = FloatArray(size)
    val tops = IntArray(size)
    var found = 0
    for (y in 2 until height - 2) for (x in 2 until width - 2) {
        val i = y * width + x
        val here = force[i]
        if (here < FAINT) continue
        val nx = across[i] / here
        val ny = down[i] / here
        fun at(way: Float): Float {
            val px = x + nx * way
            val py = y + ny * way
            val ix = px.toInt()
            val iy = py.toInt()
            val fx = px - ix
            val fy = py - iy
            val j = iy * width + ix
            return (force[j] * (1 - fx) + force[j + 1] * fx) * (1 - fy) + (force[j + width] * (1 - fx) + force[j + width + 1] * fx) * fy
        }
        val before = at(-1f)
        val after = at(1f)
        if (here < before || here <= after) continue
        val bend = before - 2 * here + after
        shift[i] = if (abs(bend) < 1e-9f) 0f else (0.5f * (before - after) / bend).coerceIn(-0.6f, 0.6f)
        tops[found++] = i
    }
    val sorted = FloatArray(found) { force[tops[it]] }.also { it.sort() }
    val clear = if (found == 0) 0f else max(FAINT * 2, sorted[((found - 1) * how.share).toInt()])

    // From each clear point, the clearest first, both ways along the ridge for as long as it is not too faint.
    val free = BooleanArray(size)
    for (k in 0 until found) if (force[tops[k]] >= clear * 0.35f) free[tops[k]] = true
    fun follow(start: Int, way: Float): List<Int> {
        val line = ArrayList<Int>()
        var i = start
        var tx = -down[i] / force[i] * way
        var ty = across[i] / force[i] * way
        while (true) {
            var best = -1
            var good = 0.35f
            val x = i % width
            val y = i / width
            // A gap of one pixel in a ridge does not break the line.
            for (dy in -2..2) for (dx in -2..2) {
                if (dx == 0 && dy == 0 || x + dx !in 0 until width || y + dy !in 0 until height) continue
                val j = i + dy * width + dx
                if (!free[j]) continue
                val far = hypot(dx.toFloat(), dy.toFloat())
                val fits = (dx * tx + dy * ty) / far - far * 0.12f
                if (fits > good) {
                    good = fits
                    best = j
                }
            }
            if (best < 0) return line
            val dx = best % width - x
            val dy = best / width - y
            // What the line passes by belongs to it.
            for (py in max(0, y - 1)..min(height - 1, y + 1)) for (px in max(0, x - 1)..min(width - 1, x + 1)) free[py * width + px] = false
            free[best] = false
            line += best
            val far = hypot(dx.toFloat(), dy.toFloat())
            tx = tx * 0.6f + dx / far * 0.4f
            ty = ty * 0.6f + dy / far * 0.4f
            val norm = hypot(tx, ty)
            if (norm < 0.01f) return line
            tx /= norm
            ty /= norm
            i = best
        }
    }

    val away = FloatArray(size) { REACH }
    val level = FloatArray(size) { 0.5f }
    val glow = FloatArray(size)
    val order = (0 until found).map { tops[it] }.filter { force[it] >= clear }.sortedByDescending { force[it] }
    for (start in order) {
        if (!free[start]) continue
        free[start] = false
        val ahead = follow(start, 1f)
        val line = follow(start, -1f).asReversed() + start + ahead
        if (line.size < how.length * 0.6f) continue
        val xs = supple(FloatArray(line.size) { val i = line[it]; i % width + across[i] / force[i] * shift[i] }, how.supple)
        val ys = supple(FloatArray(line.size) { val i = line[it]; i / width + down[i] / force[i] * shift[i] }, how.supple)
        // Measured after smoothing: a scribble has become short by then, and is texture and not a contour.
        val run = FloatArray(xs.size)
        for (k in 1 until xs.size) run[k] = run[k - 1] + hypot(xs[k] - xs[k - 1], ys[k] - ys[k - 1])
        if (run.last() < how.length) continue
        for (k in 1 until xs.size) {
            val end = min(run[k], run.last() - run[k])
            // Both ends run out thin, as a line of a pen does.
            stroke(xs[k - 1], ys[k - 1], xs[k], ys[k], THIN * (1f - end / RUN_OUT).coerceAtLeast(0f), width, height, away, level, glow)
        }
    }
    blur(level, width, height, 2f)
    blur(glow, width, height, GLOW)
    return IntArray(size) { i ->
        val red = (away[i] / REACH * 255f).roundToInt().coerceIn(0, 255)
        val green = (level[i] * 255f).roundToInt().coerceIn(0, 255)
        // One straight contour gives 1 at its middle.
        val blue = (glow[i] * GLOW * 2.507f * 200f).roundToInt().coerceIn(0, 255)
        (255 shl 24) or (red shl 16) or (green shl 8) or blue
    }
}

/** Smooths a row of places along a line. The ends stay where they are. */
private fun supple(places: FloatArray, sigma: Float): FloatArray {
    val last = places.size - 1
    val reach = min(ceil(sigma * 2.5f).toInt(), last)
    val weights = FloatArray(reach + 1) { exp(-it * it / (2 * sigma * sigma)) }
    val all = weights[0] + 2 * (1..reach).sumOf { weights[it].toDouble() }.toFloat()
    fun at(i: Int) = when {
        i < 0 -> 2 * places[0] - places[-i]
        i > last -> 2 * places[last] - places[2 * last - i]
        else -> places[i]
    }
    return FloatArray(places.size) { i ->
        var sum = weights[0] * places[i]
        for (k in 1..reach) sum += weights[k] * (at(i - k) + at(i + k))
        sum / all
    }
}

/** One piece of a line: for the pixels around it, how far it is and how level it runs. */
private fun stroke(
    x0: Float, y0: Float, x1: Float, y1: Float, thin: Float, width: Int, height: Int, away: FloatArray, level: FloatArray, glow: FloatArray,
) {
    val dx = x1 - x0
    val dy = y1 - y0
    val long = dx * dx + dy * dy
    if (long < 1e-6f) return
    val flat = dx * dx / long
    for (y in max(0, (min(y0, y1) - REACH).toInt())..min(height - 1, (max(y0, y1) + REACH).toInt() + 1)) {
        for (x in max(0, (min(x0, x1) - REACH).toInt())..min(width - 1, (max(x0, x1) + REACH).toInt() + 1)) {
            val part = (((x - x0) * dx + (y - y0) * dy) / long).coerceIn(0f, 1f)
            val far = hypot(x - x0 - part * dx, y - y0 - part * dy) + thin
            val i = y * width + x
            if (far < away[i]) {
                away[i] = far
                level[i] = flat
            }
        }
    }
    val x = ((x0 + x1) / 2).roundToInt()
    val y = ((y0 + y1) / 2).roundToInt()
    if (x in 0 until width && y in 0 until height) glow[y * width + x] += sqrt(long) * (1f - thin / THIN)
}

private const val THIN = 2.2f
private const val RUN_OUT = 45f
private const val FAINT = 0.02f
private const val GLOW = 9f

/** The size in which a photo of [width] by [height] is drawn: fine enough for the large screen, and quick enough to wait for. */
fun drawnSize(width: Int, height: Int): Pair<Int, Int> {
    val scale = min(1f, min(800f / min(width, height), 1600f / max(width, height)))
    return max(8, (width * scale).roundToInt()) to max(8, (height * scale).roundToInt())
}
