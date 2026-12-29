package be.industriaapp.data

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The width of every page, so that everything on it stays in place at any size. */
const val PAGE_WIDTH = 1000f

/** A place on a page. */
data class Spot(val x: Float, val y: Float)

data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    fun with(other: Area) = Area(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))
    fun contains(at: Spot, margin: Float = 0f) = at.x in left - margin..right + margin && at.y in top - margin..bottom + margin
}

/** Something that the student put on a page. It never changes itself, so undo can put an earlier one back. */
sealed interface Mark {
    val area: Area
    /** The same, [scale] times as large as seen from [from], and then moved. */
    fun moved(dx: Float, dy: Float, scale: Float = 1f, from: Spot = Spot(0f, 0f)): Mark
    /** Whether it lies in a line that was drawn around it. */
    fun inside(line: List<Spot>): Boolean = within(line, Spot((area.left + area.right) / 2, (area.top + area.bottom) / 2))
    fun touches(at: Spot, radius: Float): Boolean = area.contains(at, radius)
}

/** One line of a pen. [points] has the x, y and thickness of each point. */
class Stroke(val color: Int, val highlighter: Boolean, val points: FloatArray) : Mark {
    val size get() = points.size / 3
    fun spot(i: Int) = Spot(points[i * 3], points[i * 3 + 1])

    override val area by lazy {
        var area = Area(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (i in 0 until size) (points[i * 3 + 2] / 2).let { r -> area = area.with(Area(points[i * 3] - r, points[i * 3 + 1] - r, points[i * 3] + r, points[i * 3 + 1] + r)) }
        area
    }

    override fun moved(dx: Float, dy: Float, scale: Float, from: Spot) = Stroke(color, highlighter, FloatArray(points.size) {
        when (it % 3) {
            0 -> from.x + (points[it] - from.x) * scale + dx
            1 -> from.y + (points[it] - from.y) * scale + dy
            else -> points[it] * scale
        }
    })

    override fun inside(line: List<Spot>) = (0 until size).count { within(line, spot(it)) } * 2 > size

    override fun touches(at: Spot, radius: Float): Boolean {
        if (!area.contains(at, radius)) return false
        return (0 until size).any { near(at, radius, it) }
    }

    /** Whether the part up to point [i] passes within [radius]. */
    private fun near(at: Spot, radius: Float, i: Int) = distance(at, spot(maxOf(i - 1, 0)), spot(i)) <= radius + points[i * 3 + 2] / 2

    /** What is left of it when the eraser takes away only what it touches. */
    fun without(at: Spot, radius: Float): List<Stroke> {
        if (!touches(at, radius)) return listOf(this)
        val parts = mutableListOf<Stroke>()
        var from = 0
        fun add(to: Int) {
            if (to - from > 1) parts += Stroke(color, highlighter, points.copyOfRange(from * 3, to * 3))
            from = to
        }
        for (i in 0 until size) if (near(at, radius, i)) {
            add(i)
            from = if (hypot(points[i * 3] - at.x, points[i * 3 + 1] - at.y) <= radius + points[i * 3 + 2] / 2) i + 1 else i
        }
        add(size)
        return parts
    }

    /** The points to draw: with extra ones in between where the pen went fast, so that curves stay round. */
    val smooth: FloatArray by lazy {
        val result = ArrayList<Float>(points.size)
        for (i in 0 until size) {
            if (i > 0) {
                val steps = (hypot(points[i * 3] - points[i * 3 - 3], points[i * 3 + 1] - points[i * 3 - 2]) / 5).toInt().coerceAtMost(20)
                // Two points alone are a straight line.
                if (size > 2) for (step in 1 until steps) for (part in 0..2) {
                    val at = step / steps.toFloat()
                    val b = points[i * 3 - 3 + part]
                    val c = points[i * 3 + part]
                    if (part == 2) { result += b + (c - b) * at; continue }
                    val a = points[maxOf(i - 2, 0) * 3 + part]
                    val d = points[minOf(i + 1, size - 1) * 3 + part]
                    // Catmull-Rom, which goes through every point.
                    result += 0.5f * (2 * b + (c - a) * at + (2 * a - 5 * b + 4 * c - d) * at * at + (3 * b - a - 3 * c + d) * at * at * at)
                }
            }
            for (part in 0..2) result += points[i * 3 + part]
        }
        result.toFloatArray()
    }

    fun colored(color: Int) = Stroke(color, highlighter, points)
}

/** Typed text. [height] is how tall it became with this [width]. */
data class Words(val text: String, val color: Int, val size: Float, val x: Float, val y: Float, val width: Float, val height: Float) : Mark {
    override val area get() = Area(x, y, x + width, y + height)
    override fun moved(dx: Float, dy: Float, scale: Float, from: Spot) =
        copy(x = from.x + (x - from.x) * scale + dx, y = from.y + (y - from.y) * scale + dy, size = size * scale, width = width * scale, height = height * scale)
}

/** A picture, kept in the folder of the note as [name]. */
data class Picture(val name: String, val x: Float, val y: Float, val width: Float, val height: Float) : Mark {
    override val area get() = Area(x, y, x + width, y + height)
    override fun moved(dx: Float, dy: Float, scale: Float, from: Spot) =
        copy(x = from.x + (x - from.x) * scale + dx, y = from.y + (y - from.y) * scale + dy, width = width * scale, height = height * scale)
}

private fun within(line: List<Spot>, at: Spot): Boolean {
    var inside = false
    var j = line.lastIndex
    for (i in line.indices) {
        val a = line[i]
        val b = line[j]
        if (a.y > at.y != b.y > at.y && at.x < (b.x - a.x) * (at.y - a.y) / (b.y - a.y) + a.x) inside = !inside
        j = i
    }
    return inside
}

private fun distance(at: Spot, a: Spot, b: Spot): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val length = dx * dx + dy * dy
    val along = if (length == 0f) 0f else (((at.x - a.x) * dx + (at.y - a.y) * dy) / length).coerceIn(0f, 1f)
    return hypot(a.x + along * dx - at.x, a.y + along * dy - at.y)
}

/** Makes a neat line, triangle, rectangle or ellipse of a rough one. */
object Shapes {
    fun neat(stroke: Stroke): Stroke? {
        val line = (0 until stroke.size).map(stroke::spot)
        if (line.size < 3) return null
        val left = line.minOf { it.x }
        val right = line.maxOf { it.x }
        val top = line.minOf { it.y }
        val bottom = line.maxOf { it.y }
        val across = hypot(right - left, bottom - top)
        if (across < 15) return null
        val first = line.first()
        val last = line.last()
        val gap = hypot(last.x - first.x, last.y - first.y)
        val corners = when {
            line.all { distance(it, first, last) < 0.07f * gap } -> listOf(first, straight(first, last))
            gap > 0.3f * across -> return null
            else -> {
                val found = corners(line, 0.09f * across).dropLast(1).toMutableList()
                // Where the line starts doesn't have to be a corner.
                if (found.size > 3 && distance(found[0], found.last(), found[1]) < 0.09f * across) found.removeAt(0)
                val a = (right - left) / 2
                val b = (bottom - top) / 2
                val round = a > 4 && b > 4 && line.all { abs(hypot((it.x - left - a) / a, (it.y - top - b) / b) - 1) < 0.2f }
                when {
                    round && found.size != 3 -> List(73) { (it / 72.0 * 2 * Math.PI).toFloat() }.map { Spot(left + a + a * cos(it), top + b + b * sin(it)) }
                    found.size == 3 -> found + found[0]
                    found.size == 4 -> {
                        // Upright when it nearly was.
                        val box = listOf(Spot(left, top), Spot(right, top), Spot(right, bottom), Spot(left, bottom))
                        if (box.all { corner -> found.any { hypot(it.x - corner.x, it.y - corner.y) < 0.16f * across } }) box + box[0] else found + found[0]
                    }
                    else -> return null
                }
            }
        }
        // Points close to each other, so that a part can be erased.
        val points = mutableListOf(corners[0])
        for ((a, b) in corners.zipWithNext()) {
            val steps = maxOf(1, (hypot(b.x - a.x, b.y - a.y) / 4).toInt())
            for (i in 1..steps) points += Spot(a.x + (b.x - a.x) * i / steps, a.y + (b.y - a.y) * i / steps)
        }
        val thickness = (0 until stroke.size).map { stroke.points[it * 3 + 2] }.average().toFloat()
        return Stroke(stroke.color, stroke.highlighter, points.flatMap { listOf(it.x, it.y, thickness) }.toFloatArray())
    }

    /** Exactly level or upright when it nearly was. */
    private fun straight(from: Spot, to: Spot) = when {
        abs(to.y - from.y) < 0.06f * abs(to.x - from.x) -> Spot(to.x, from.y)
        abs(to.x - from.x) < 0.06f * abs(to.y - from.y) -> Spot(from.x, to.y)
        else -> to
    }

    /** Douglas-Peucker: the points where the line really turns. */
    private fun corners(line: List<Spot>, margin: Float): List<Spot> {
        val closed = hypot(line.last().x - line[0].x, line.last().y - line[0].y) < 3 * margin
        fun split(from: Int, to: Int): List<Spot> {
            val far = (from + 1 until to).maxByOrNull { if (closed && from == 0 && to == line.lastIndex) hypot(line[it].x - line[0].x, line[it].y - line[0].y) else distance(line[it], line[from], line[to]) } ?: return listOf(line[from])
            return if ((from != 0 || to != line.lastIndex) && distance(line[far], line[from], line[to]) < margin) listOf(line[from]) else split(from, far) + split(far, to)
        }
        return split(0, line.lastIndex) + line.last()
    }
}
