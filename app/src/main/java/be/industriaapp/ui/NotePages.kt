package be.industriaapp.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.view.InputDevice
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import be.industriaapp.data.Area
import be.industriaapp.data.Mark
import be.industriaapp.data.NoteContent
import be.industriaapp.data.NotePage
import be.industriaapp.data.PAGE_WIDTH
import be.industriaapp.data.PaperLines
import be.industriaapp.data.Picture
import be.industriaapp.data.Shapes
import be.industriaapp.data.Spot
import be.industriaapp.data.Stroke
import be.industriaapp.data.Words
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.IdentityHashMap
import java.util.WeakHashMap
import kotlin.math.hypot
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.Stroke as Line

/** Draws a part of a page of the file, which is as wide as `width` as a whole. */
fun interface NoteArt {
    suspend fun draw(page: Int, width: Int, part: IntRect): Bitmap
}

/** Which part of the pages is on the screen. They are below each other, all equally wide. */
class NoteView {
    var size by mutableStateOf(IntSize.Zero)
        private set
    var scale by mutableFloatStateOf(1f)
        private set
    private var x by mutableFloatStateOf(0f)
    private var y by mutableFloatStateOf(0f)
    private var pages by mutableStateOf(emptyList<NotePage>())
    private val tops by derivedStateOf { pages.runningFold(GAP) { top, page -> top + page.ratio + GAP } }
    val width get() = size.width * scale

    fun show(pages: List<NotePage>) {
        this.pages = pages
        move(0f, 0f)
    }

    fun resize(to: IntSize) {
        if (size.width > 0) {
            val change = to.width / size.width.toFloat()
            x *= change
            y *= change
        }
        size = to
        move(0f, 0f)
    }

    fun move(dx: Float, dy: Float) {
        x = (x - dx).coerceIn(0f, maxOf(0f, width - size.width))
        y = (y - dy).coerceIn(0f, maxOf(0f, tops.last() * width - size.height))
    }

    fun zoom(factor: Float, around: Offset) {
        val old = scale
        val left = left
        scale = (scale * factor).coerceIn(0.5f, 6f)
        val change = scale / old
        x = (around.x - left) * change - around.x
        y = (around.y + y) * change - around.y
        move(0f, 0f)
    }

    fun goTo(index: Int) {
        y = tops[index] * width - GAP * width
        move(0f, 0f)
    }

    private val left get() = if (width < size.width) (size.width - width) / 2 else -x

    fun place(index: Int) = (tops[index] * width - y).let { top -> Rect(left, top, left + width, top + pages[index].ratio * width) }

    val visible: List<Int> get() = pages.indices.filter { i -> place(i).let { it.bottom > 0 && it.top < size.height } }

    /** The page in the middle of the screen. */
    val current: Int get() = pages.indices.lastOrNull { place(it).top <= size.height / 2f } ?: 0

    /** The page at a place on the screen, or the closest one, and where that is on the page. */
    fun find(at: Offset): Int = pages.indices.minByOrNull { i -> place(i).let { maxOf(it.top - at.y, at.y - it.bottom, 0f) } } ?: 0

    fun on(index: Int, at: Offset): Spot = place(index).let { Spot((at.x - it.left) / width * PAGE_WIDTH, (at.y - it.top) / width * PAGE_WIDTH) }

    private companion object {
        const val GAP = 0.015f
    }
}

/** Turns what the pen does into something on a page. */
class NoteWriter(private val view: NoteView, private val state: NoteState, private val tools: NoteTools, private val scope: CoroutineScope) {
    /** The student types on this page, at this place, or changes text that's there. */
    var typing by mutableStateOf<Typing?>(null)

    /** What is being written now, and its page. */
    var live by mutableStateOf<Pair<Int, Stroke>?>(null)
        private set
    /** Where the eraser is now. */
    var eraser by mutableStateOf<Offset?>(null)
        private set
    /** What is on a page while the eraser or the selection moves. */
    var changing by mutableStateOf<Pair<Int, List<Mark>>?>(null)
        private set
    /** The line that is being drawn around things. */
    var around by mutableStateOf<Pair<Int, List<Spot>>?>(null)
        private set
    var selection by mutableStateOf<Selection?>(null)
        private set
    var copied by mutableStateOf(emptyList<Mark>())
        private set

    private enum class Action { WRITE, ERASE, SURROUND, MOVE, RESIZE, TYPE }

    private var action = Action.WRITE
    private var index = 0
    private var points = FloatArray(0)
    private var used = 0
    private var from = Spot(0f, 0f)
    private var still: Job? = null
    private var neat: Stroke? = null
    private val page get() = state.content.pages[index]
    private fun marks(id: Int) = state.content.marks[id].orEmpty()

    fun start(change: PointerInputChange, button: Boolean) {
        index = view.find(change.position)
        from = view.on(index, change.position)
        neat = null
        val selected = selection
        action = when {
            // The button on the pen, and the back of some pens, erase.
            button || change.type == PointerType.Eraser || tools.tool == NoteTool.ERASER -> Action.ERASE
            tools.tool == NoteTool.TEXT -> Action.TYPE
            tools.tool == NoteTool.SELECT && selected != null && selected.page == page.id && selected.corner().let { hypot(it.x - from.x, it.y - from.y) } < HANDLE / view.scale -> Action.RESIZE
            tools.tool == NoteTool.SELECT && selected != null && selected.page == page.id && selected.area.contains(from, 8f) -> Action.MOVE
            tools.tool == NoteTool.SELECT -> Action.SURROUND
            else -> Action.WRITE
        }
        if (action != Action.MOVE && action != Action.RESIZE) selection = null
        points = FloatArray(300)
        used = 0
        if (action == Action.SURROUND) around = page.id to listOf(from)
        add(change)
    }

    fun add(change: PointerInputChange) {
        val places = change.historical.map { it.position } + change.position
        when (action) {
            Action.WRITE -> write(places, if (change.type == PointerType.Stylus && tools.tool == NoteTool.FOUNTAIN) 0.3f + 1.4f * change.pressure.coerceIn(0f, 1f) else 1f)
            Action.ERASE -> places.forEach(::erase)
            Action.SURROUND -> around = page.id to around?.second.orEmpty() + places.map { view.on(index, it) }
            Action.MOVE, Action.RESIZE -> drag(view.on(index, change.position))
            Action.TYPE -> Unit
        }
    }

    private fun write(places: List<Offset>, pressure: Float) {
        if (neat != null) return
        var moved = used == 0
        for (at in places) {
            val spot = view.on(index, at).let { Spot(it.x.coerceIn(0f, PAGE_WIDTH), it.y.coerceIn(0f, page.ratio * PAGE_WIDTH)) }
            if (used > 0 && hypot(spot.x - points[used - 3], spot.y - points[used - 2]) < 0.4f) continue
            if (used == points.size) points = points.copyOf(used * 2)
            points[used++] = spot.x
            points[used++] = spot.y
            points[used++] = tools.size * pressure
            // A hand is never completely still.
            if (hypot(spot.x - from.x, spot.y - from.y) > 3f / view.scale) {
                from = spot
                moved = true
            }
        }
        val line = Stroke(tools.color, tools.tool == NoteTool.HIGHLIGHTER, points.copyOf(used))
        live = page.id to line
        if (!moved) return
        still?.cancel()
        still = scope.launch {
            delay(600)
            val id = live?.first ?: return@launch
            neat = Shapes.neat(live!!.second)?.also { live = id to it }
        }
    }

    private fun erase(at: Offset) {
        eraser = at
        val spot = view.on(index, at)
        val radius = ERASER / view.scale
        val now = changing?.second ?: marks(page.id)
        // Pictures and typed text go with the selection tool, not by accident.
        fun wanted(mark: Mark) = mark is Stroke && (!tools.onlyHighlighter || mark.highlighter)
        val left = if (tools.wholeLines) now.filterNot { wanted(it) && it.touches(spot, radius) } else now.flatMap { if (wanted(it)) (it as Stroke).without(spot, radius) else listOf(it) }
        if (left.size != now.size || left.indices.any { left[it] !== now[it] }) changing = page.id to left
    }

    private fun drag(to: Spot) {
        val selected = selection ?: return
        val start = Spot(selected.area.left, selected.area.top)
        val moved = { mark: Mark ->
            if (action == Action.MOVE) mark.moved(to.x - from.x, to.y - from.y)
            else mark.moved(0f, 0f, ((to.x - start.x) / selected.area.width).coerceIn(0.1f, 10f), start)
        }
        changing = selected.page to marks(selected.page).map { if (it in selected) moved(it) else it }
    }

    fun end() {
        still?.cancel()
        val content = state.content
        when (action) {
            Action.WRITE -> live?.let { (id, line) -> state.change(content.on(id, marks(id) + line)) }
            Action.ERASE -> changing?.let { (id, left) -> state.change(content.on(id, left)) }
            Action.MOVE, Action.RESIZE -> changing?.let { (id, all) ->
                val old = marks(id)
                val selected = selection!!
                state.change(content.on(id, all))
                select(id, all.filterIndexed { i, _ -> old[i] in selected })
            }
            Action.SURROUND -> around?.let { (id, line) ->
                val all = marks(id)
                val found = all.filter { it.inside(line) }
                // A tap selects what's under it.
                select(id, found.ifEmpty { if (line.all { hypot(it.x - from.x, it.y - from.y) < 8f }) listOfNotNull(all.lastOrNull { it.touches(from, 8f) }) else emptyList() })
            }
            Action.TYPE -> typing = Typing(page.id, from, marks(page.id).filterIsInstance<Words>().lastOrNull { it.touches(from, 6f) })
        }
        cancel()
    }

    fun cancel() {
        still?.cancel()
        live = null
        changing = null
        around = null
        eraser = null
    }

    fun select(page: Int, marks: List<Mark>) {
        selection = if (marks.isEmpty()) null else Selection(page, marks)
    }

    fun unselect() {
        selection = null
    }

    fun copy() {
        copied = selection?.marks.orEmpty()
    }

    fun delete() {
        val selected = selection ?: return
        state.change(state.content.on(selected.page, marks(selected.page).filter { it !in selected }))
        selection = null
    }

    fun color(color: Int) {
        val selected = selection ?: return
        val new = selected.marks.associateWith { mark -> if (mark is Stroke) mark.colored(color) else if (mark is Words) mark.copy(color = color) else mark }
        state.change(state.content.on(selected.page, marks(selected.page).map { if (it in selected) new.getValue(it) else it }))
        select(selected.page, new.values.toList())
    }

    /** On the page in the middle of the screen, a bit lower when it's already there. */
    fun paste() {
        val page = state.content.pages[view.current]
        val step = if (copied.any { it in marks(page.id) }) 30f else 0f
        val new = copied.map { it.moved(step, step) }
        state.change(state.content.on(page.id, marks(page.id) + new))
        copied = new
        select(page.id, new)
    }

    /** Adds something in the part of the page that the student sees, ready to be moved. */
    fun add(mark: Mark) {
        val page = state.content.pages[view.current]
        val top = view.on(view.current, Offset(0f, view.size.height / 2f)).y - mark.area.height / 2
        val room = maxOf(0f, page.ratio * PAGE_WIDTH - mark.area.height)
        val placed = mark.moved((PAGE_WIDTH - mark.area.width) / 2, top.coerceIn(0f, room))
        state.change(state.content.on(page.id, marks(page.id) + placed))
        tools.tool = NoteTool.SELECT
        select(page.id, listOf(placed))
    }

    fun type(at: Typing, words: Words?) {
        val rest = marks(at.page).filter { it !== at.old }
        if (at.old != null || words != null) state.change(state.content.on(at.page, rest + listOfNotNull(words)))
        typing = null
    }

    companion object {
        const val ERASER = 9f
        const val HANDLE = 22f
    }
}

class Typing(val page: Int, val at: Spot, val old: Words?)

class Selection(val page: Int, val marks: List<Mark>) {
    val area = marks.map { it.area }.reduce(Area::with)
    private val all: Set<Mark> = Collections.newSetFromMap(IdentityHashMap<Mark, Boolean>()).apply { addAll(marks) }
    operator fun contains(mark: Mark) = mark in all
    fun corner() = Spot(area.right, area.bottom)
}

@Composable
fun NotePages(content: NoteContent, view: NoteView, writer: NoteWriter, tools: NoteTools, art: NoteArt, scope: CoroutineScope, button: () -> Boolean, picture: (String) -> Bitmap?, modifier: Modifier) {
    // A whole page for scrolling, and a sharp part of it once it stands still.
    val whole = remember(art) { mutableStateMapOf<Int, Bitmap>() }
    var sharp by remember(art) { mutableStateOf(emptyList<Sharp>()) }
    val pages by rememberUpdatedState(content.pages)
    LaunchedEffect(art, view) {
        snapshotFlow { Triple(view.visible, view.size.width.coerceAtMost(1600), pages) }.collectLatest { (visible, width, all) ->
            if (visible.isEmpty() || width == 0) return@collectLatest
            val near = (visible + (visible.first() - 1) + (visible.last() + 1)).mapNotNull { all.getOrNull(it) }.filter { it.pdf != null }
            (whole.keys - near.map { it.id }.toSet()).forEach { whole.remove(it) }
            for (page in near) if (whole[page.id]?.width != width) quietly { art.draw(page.pdf!!, width, IntRect(0, 0, width, (width * page.ratio).roundToInt().coerceAtLeast(1))) }?.let { whole[page.id] = it }
        }
    }
    LaunchedEffect(art, view) {
        snapshotFlow { view.visible.map { it to view.place(it) } to pages }.collectLatest { (places, all) ->
            delay(200)
            val screen = Rect(Offset.Zero, Size(view.size.width.toFloat(), view.size.height.toFloat()))
            sharp = if (view.width <= 1650) emptyList() else places.mapNotNull { (index, place) ->
                val page = all.getOrNull(index)?.takeIf { it.pdf != null } ?: return@mapNotNull null
                val part = place.intersect(screen).translate(-place.left, -place.top)
                val pixels = IntRect(part.left.toInt(), part.top.toInt(), part.right.toInt(), part.bottom.toInt())
                if (pixels.width < 1 || pixels.height < 1) null else quietly { art.draw(page.pdf!!, view.width.roundToInt(), pixels) }?.let {
                    Sharp(page.id, Rect(part.left / view.width, part.top / view.width, part.right / view.width, part.bottom / view.width), it)
                }
            }
        }
    }
    // Every movement of the pen counts, not just one per picture on the screen.
    val screen = LocalView.current
    LaunchedEffect(screen) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) screen.requestUnbufferedDispatch(InputDevice.SOURCE_STYLUS) }

    val decay = rememberSplineBasedDecay<Float>()
    val gray = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
        modifier.fillMaxWidth().clipToBounds().background(gray).testTag("pages").onSizeChanged(view::resize).pointerInput(writer) {
            var fling: Job? = null
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                fling?.cancel()
                fun erases(change: PointerInputChange, event: PointerEvent) = change.type == PointerType.Stylus && (button() || event.buttons.isPrimaryPressed || event.buttons.isSecondaryPressed)
                fun PointerInputChange.isPen() = type == PointerType.Stylus || type == PointerType.Eraser
                var pen = down.takeIf { it.isPen() || tools.finger }
                var fingers = false
                if (pen != null) writer.start(pen, erases(pen, currentEvent))
                pen?.consume()
                val speed = VelocityTracker()
                var moved = Offset.Zero
                var moving = false
                var most = 1
                while (true) {
                    val event = try {
                        awaitPointerEvent()
                    } catch (e: CancellationException) {
                        writer.cancel()
                        throw e
                    }
                    val writing = pen
                    if (writing != null) {
                        val change = event.changes.find { it.id == writing.id }
                        // Two fingers always zoom.
                        if (!writing.isPen() && event.changes.count { it.pressed && !it.isPen() } > 1 || !writing.isPen() && event.changes.any { it.pressed && it.isPen() }) {
                            writer.cancel()
                            pen = null
                            fingers = true
                        } else {
                            if (change == null) writer.cancel()
                            else if (change.pressed) { if (change.positionChanged()) writer.add(change) }
                            else if (change.isConsumed) writer.cancel()
                            else writer.end()
                            event.changes.forEach { it.consume() }
                            if (change == null || !change.pressed) break
                            continue
                        }
                    }
                    // The hand often touches the screen just before the pen does.
                    val late = event.changes.find { it.pressed && it.isPen() }
                    if (late != null) {
                        pen = late
                        writer.start(late, erases(late, event))
                        event.changes.forEach { it.consume() }
                        continue
                    }
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) break
                    most = maxOf(most, pressed.size)
                    val pan = event.calculatePan()
                    moved += pan
                    if (!moving && (moved.getDistance() > viewConfiguration.touchSlop || pressed.size > 1)) moving = true
                    if (moving) {
                        val zoom = event.calculateZoom()
                        if (zoom != 1f) view.zoom(zoom, event.calculateCentroid())
                        view.move(pan.x, pan.y)
                        event.changes.forEach { it.consume() }
                    }
                    if (pressed.size == 1) speed.addPosition(pressed[0].uptimeMillis, pressed[0].position)
                }
                if (pen == null && moving && most == 1 && !fingers) {
                    val velocity = speed.calculateVelocity()
                    fling = scope.launch {
                        var last = 0f
                        AnimationState(0f, velocity.y).animateDecay(decay) {
                            view.move(0f, value - last)
                            last = value
                        }
                    }
                }
            }
        },
    ) {
        // In a layer of its own, so that it isn't drawn again for every movement of the pen.
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            val changing = writer.changing
            for (index in view.visible) {
                val page = content.pages.getOrNull(index) ?: continue
                val place = view.place(index)
                drawRect(Color.White, place.topLeft, place.size)
                fun image(bitmap: Bitmap, to: Rect) = drawImage(
                    bitmap.asImageBitmap(), dstOffset = IntOffset(to.left.roundToInt(), to.top.roundToInt()),
                    dstSize = IntSize(to.width.roundToInt(), to.height.roundToInt()),
                )
                whole[page.id]?.let { image(it, place) }
                sharp.find { it.page == page.id }?.let { image(it.bitmap, Rect(place.left + it.part.left * view.width, place.top + it.part.top * view.width, place.left + it.part.right * view.width, place.top + it.part.bottom * view.width)) }
                onPage(place) {
                    drawPage(page, changing?.takeIf { it.first == page.id }?.second ?: content.marks[page.id].orEmpty(), picture)
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            fun on(id: Int, block: DrawScope.() -> Unit) {
                val index = content.pages.indexOfFirst { it.id == id }
                if (index >= 0) onPage(view.place(index), block)
            }
            writer.live?.let { (id, stroke) -> on(id) { drawStroke(stroke, outline(stroke)) } }
            writer.eraser?.let { drawCircle(Color.Gray, NoteWriter.ERASER * view.size.width / PAGE_WIDTH, it, style = Line(2.dp.toPx())) }
            // Always equally thin, however much is zoomed in.
            val thin = 2.dp.toPx() / view.width * PAGE_WIDTH
            val dashes = Line(thin, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * thin, 4 * thin)))
            writer.around?.let { (id, line) ->
                on(id) {
                    drawPath(Path().apply {
                        moveTo(line[0].x, line[0].y)
                        line.forEach { lineTo(it.x, it.y) }
                    }, NavyBright, style = dashes)
                }
            }
            writer.selection?.takeIf { writer.changing == null }?.let { selected ->
                on(selected.page) {
                    val area = selected.area
                    drawRect(NavyBright, Offset(area.left, area.top), Size(area.width, area.height), style = dashes)
                    drawCircle(NavyBright, 5 * thin, Offset(area.right, area.bottom))
                }
            }
        }
    }
}

private class Sharp(val page: Int, val part: Rect, val bitmap: Bitmap)

private suspend fun <T> quietly(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

fun DrawScope.onPage(place: Rect, block: DrawScope.() -> Unit) = withTransform({
    clipRect(place.left, place.top, place.right, place.bottom)
    translate(place.left, place.top)
    scale(place.width / PAGE_WIDTH, place.width / PAGE_WIDTH, Offset.Zero)
}, block)

/** Everything on a page except the file under it, with the page [PAGE_WIDTH] wide. */
fun DrawScope.drawPage(page: NotePage, marks: List<Mark>, picture: (String) -> Bitmap?) {
    if (page.pdf == null) PaperLines.of(page).forEach { (from, to) -> drawLine(Color(PaperLines.COLOR), Offset(from.x, from.y), Offset(to.x, to.y), PaperLines.THICKNESS) }
    for (mark in marks) when (mark) {
        is Stroke -> drawStroke(mark, paths.getOrPut(mark) { outline(mark) })
        is Words -> drawIntoCanvas {
            it.save()
            it.translate(mark.x, mark.y)
            textLayout(mark.text, mark.color, mark.size, mark.width).draw(it.nativeCanvas)
            it.restore()
        }
        is Picture -> picture(mark.name)?.let { bitmap ->
            drawIntoCanvas { it.nativeCanvas.drawBitmap(bitmap, null, RectF(mark.x, mark.y, mark.x + mark.width, mark.y + mark.height), smooth) }
        }
    }
}

private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

fun textLayout(text: String, color: Int, size: Float, width: Float): StaticLayout {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
    paint.color = color
    paint.textSize = size
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.roundToInt().coerceAtLeast(1)).build()
}

/** Typed text or a picture, to put in a PDF. */
fun markPicture(mark: Mark, picture: (String) -> Bitmap?): Bitmap? = when (mark) {
    is Picture -> picture(mark.name)
    is Words -> Bitmap.createBitmap((mark.width * 3).roundToInt().coerceAtLeast(1), (mark.height * 3).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
        android.graphics.Canvas(it).apply { scale(3f, 3f) }.let(textLayout(mark.text, mark.color, mark.size, mark.width)::draw)
    }
    is Stroke -> null
}

private val paths = WeakHashMap<Stroke, Path>()

private fun DrawScope.drawStroke(stroke: Stroke, path: Path) =
    if (stroke.highlighter) drawPath(path, Color(stroke.color), style = Line(stroke.points[2], cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Multiply)
    else drawPath(path, Color(stroke.color))

/** The line of a highlighter, or the shape of a line whose thickness changes. */
private fun outline(stroke: Stroke) = Path().apply {
    val p = stroke.smooth
    if (stroke.highlighter) {
        moveTo(p[0], p[1])
        for (i in 0 until p.size / 3) lineTo(p[i * 3], p[i * 3 + 1])
        return@apply
    }
    // All parts turn the same way round, so where they overlap stays filled.
    for (i in 0 until p.size / 3) {
        val x = p[i * 3]
        val y = p[i * 3 + 1]
        val r = p[i * 3 + 2] / 2
        addOval(Rect(x - r, y - r, x + r, y + r), Path.Direction.CounterClockwise)
        if (i == 0) continue
        val bx = p[i * 3 - 3]
        val by = p[i * 3 - 2]
        val br = p[i * 3 - 1] / 2
        val length = hypot(x - bx, y - by)
        if (length == 0f) continue
        val nx = -(y - by) / length
        val ny = (x - bx) / length
        moveTo(bx + nx * br, by + ny * br)
        lineTo(x + nx * r, y + ny * r)
        lineTo(x - nx * r, y - ny * r)
        lineTo(bx - nx * br, by - ny * br)
        close()
    }
}
