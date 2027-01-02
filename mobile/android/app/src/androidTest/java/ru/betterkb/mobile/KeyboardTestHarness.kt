package ru.betterkb.mobile

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import ru.betterkb.mobile.engine.Engine
import ru.betterkb.mobile.engine.EngineHolder
import ru.betterkb.mobile.input.TwoFingerGesture
import ru.betterkb.mobile.panels.EditorPanelLayout
import ru.betterkb.mobile.panels.PanelMode
import ru.betterkb.mobile.settings.QuickActionsPrefs
import ru.betterkb.mobile.ui.KeyboardView
import kotlin.math.max

data class Point(val x: Float, val y: Float)

data class TestPointer(val id: Int, val point: Point)

data class KeyboardMetrics(
    val contentLeft: Float,
    val contentWidth: Float,
    val stripHeight: Float,
    val height: Int,
    val touchSlop: Int,
    val density: Float,
    val flickDistance: Float,
)

class KeyboardTestHarness {
    private data class EngineSnapshot(
        val settings: Map<String, Boolean>,
        val language: String,
        val theme: String,
        val incognito: Boolean,
        val text: String,
        val mode: String,
        val shift: String,
    )

    private lateinit var scenario: ActivityScenario<DebugActivity>
    private lateinit var prefs: SharedPreferences
    private var originalPrefs: Map<String, *>? = null
    private var originalEngine: EngineSnapshot? = null

    val instrumentation
        get() = InstrumentationRegistry.getInstrumentation()

    val gestures: GestureInjector by lazy { GestureInjector(this) }

    fun launch() {
        prefs = instrumentation.targetContext
            .getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
        scenario = ActivityScenario.launch(DebugActivity::class.java)
        instrumentation.waitForIdleSync()
        waitUntil("keyboard view ready", timeoutMs = 10_000L) {
            withView { view ->
                view.isReady() &&
                    view.width > 0 &&
                    view.height > 0 &&
                    view.engine()?.layout()?.keys?.isNotEmpty() == true
            }
        }
        originalPrefs = prefs.all.toMap()
        originalEngine = withView { view ->
            val engine = requireNotNull(view.engine()) { "keyboard engine missing" }
            EngineSnapshot(
                settings = engine.settings().mapValues { (_, value) -> value == true },
                language = engine.lang(),
                theme = engine.theme().key,
                incognito = engine.incognito(),
                text = engine.text(),
                mode = engine.mode(),
                shift = engine.shift(),
            )
        }
        configureForTest()
    }

    fun close() {
        if (::scenario.isInitialized) {
            scenario.close()
        }
        originalPrefs?.let(::restorePrefs)
        originalEngine?.let(::restoreEngine)
    }

    private fun configureForTest() {
        withView { view ->
            val engine = requireNotNull(view.engine()) { "keyboard engine missing" }
            prefs.edit()
                .putString("quick_actions", QuickActionsPrefs.serialize(QuickActionsPrefs.defaultOrder()))
                .putString("language", "ru")
                .putString("keyboard_size", "M")
                .putString("one_handed_side", "off")
                .putString("space_label", "layout")
                .putBoolean("boxed_keys", false)
                .putBoolean("sound", false)
                .putBoolean("vibrate", false)
                .commit()
            DEFAULT_FLAGS.forEach { engine.setSetting(it, false) }
            DEFAULT_SETTINGS.forEach { (key, value) -> engine.setSetting(key, value) }
            engine.setLanguage("ru")
            engine.setIncognito(false)
            engine.setMode("letters")
            engine.setShift("off")
            engine.setText("")
            engine.flushState()
            view.reloadFromState()
            view.setPanelMode(PanelMode.LETTERS)
            view.quickActions().reset()
            view.resetText("")
            view.syncFromEngine()
            view.requestLayout()
            view.invalidate()
        }
        waitUntil("default Russian layout") {
            withView { view ->
                view.panelMode() == PanelMode.LETTERS &&
                    view.engine()?.layout()?.keys?.any { it.kind == MAGIC_KEY_KIND } == true
            }
        }
    }

    private fun restorePrefs(saved: Map<String, *>) {
        val editor = prefs.edit().clear()
        for ((key, value) in saved) {
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    editor.putStringSet(key, value as Set<String>)
                }
            }
        }
        editor.commit()
    }

    private fun restoreEngine(saved: EngineSnapshot) {
        val engine = EngineHolder.peek() ?: return
        saved.settings.forEach { (key, value) -> engine.setSetting(key, value) }
        engine.setLanguage(saved.language)
        engine.setTheme(saved.theme)
        engine.setIncognito(saved.incognito)
        engine.setText(saved.text)
        engine.setMode(saved.mode)
        engine.setShift(saved.shift)
        engine.flushState()
    }

    fun <T> onMain(block: (DebugActivity) -> T): T {
        var result: T? = null
        var failure: Throwable? = null
        scenario.onActivity { activity ->
            try {
                result = block(activity)
            } catch (t: Throwable) {
                failure = t
            }
        }
        failure?.let { throw it }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    fun <T> withView(block: (KeyboardView) -> T): T = onMain { activity ->
        val view = activity.findViewById<KeyboardView>(R.id.debug_keyboard_view)
        requireNotNull(view) { "debug keyboard view not found" }
        block(view)
    }

    fun <T> withEngine(block: (Engine) -> T): T = withView { view ->
        val engine = requireNotNull(view.engine()) { "keyboard engine missing" }
        block(engine)
    }

    fun waitUntil(what: String, timeoutMs: Long = 5_000L, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            if (condition()) return
            SystemClock.sleep(25L)
        }
        throw AssertionError("Timed out after ${timeoutMs}ms waiting for $what")
    }

    fun metrics(): KeyboardMetrics = withView { view ->
        KeyboardMetrics(
            contentLeft = view.contentLeft(),
            contentWidth = view.contentWidth(),
            stripHeight = view.stripHeight(),
            height = view.height,
            touchSlop = view.touchSlop(),
            density = view.density(),
            flickDistance = TwoFingerGesture.flickDistance(view.touchSlop(), view.density()),
        )
    }

    fun pointInContent(xFraction: Float, yFraction: Float): Point = withView { view ->
        val top = view.stripHeight()
        Point(
            x = view.contentLeft() + view.contentWidth() * xFraction,
            y = top + (view.height - top) * yFraction,
        )
    }

    fun keyPoint(kind: Int, label: String? = null, skip: Int = 0): Point = withView { view ->
        val engine = requireNotNull(view.engine()) { "keyboard engine missing" }
        val key = engine.layout().keys
            .filter { it.kind == kind && (label == null || it.label == label) }
            .drop(skip)
            .firstOrNull()
            ?: error("key kind=$kind label=$label skip=$skip not found")
        Point(
            x = view.contentLeft() + key.x * view.xScale(),
            y = view.stripHeight() + key.y * view.yScale(),
        )
    }

    fun magicKeyPoint(): Point = keyPoint(MAGIC_KEY_KIND)

    fun quickActionIds(): List<String> = withView { view ->
        QuickActionsPrefs.load(view.context)
    }

    fun quickActionCenter(id: String): Point = withView { view ->
        val ids = QuickActionsPrefs.load(view.context)
        val index = ids.indexOf(id)
        require(index >= 0) { "quick action $id is not enabled: $ids" }
        val density = view.density()
        val margin = 6f * density
        val gap = 4f * density
        val itemHeight = 56f * density
        val bottom = view.bottomRowTop() - 8f * density
        val top = bottom - itemHeight
        val total = view.contentWidth() - margin * 2f
        val itemWidth = (total - gap * (ids.size - 1)) / ids.size
        val left = margin + index * (itemWidth + gap)
        Point(
            x = view.contentLeft() + left + itemWidth / 2f,
            y = top + itemHeight / 2f,
        )
    }

    private fun editorLayout(view: KeyboardView): EditorPanelLayout {
        val density = view.density()
        val kit = view.canvas()
        val closeLabel = view.context.getString(R.string.dialog_close)
        kit.textPaint.typeface = kit.keyFont
        kit.textPaint.textSize = 10f * density
        val closeWidth = kit.textPaint.measureText(closeLabel) + 18f * density
        val layout = EditorPanelLayout()
        layout.compute(
            view.contentWidth(),
            view.stripHeight() + 4f * density,
            view.bottomRowTop() - 4f * density,
            density,
            closeWidth,
        )
        return layout
    }

    fun editorActionCenter(action: String): Point = withView { view ->
        val index = EditorPanelLayout.ACTIONS.indexOf(action)
        require(index >= 0) { "unknown editor action $action" }
        val layout = editorLayout(view)
        Point(
            x = view.contentLeft() + layout.actionCenterX(index),
            y = layout.actionCenterY(index),
        )
    }

    fun editorClosePoint(): Point = withView { view ->
        val layout = editorLayout(view)
        Point(
            x = view.contentLeft() + layout.closeCenterX(),
            y = layout.closeCenterY(),
        )
    }

    fun tap(point: Point) {
        val downTime = SystemClock.uptimeMillis()
        gestures.down(downTime, downTime, point)
        gestures.up(downTime, downTime, point)
    }

    fun panelMode(): PanelMode = withView { it.panelMode() }
    fun mode(): String = withEngine { it.mode() }
    fun shift(): String = withEngine { it.shift() }
    fun oneHandedSide(): String = withView { it.oneHandedSide() }

    fun setFlag(key: String, on: Boolean) {
        withView { view ->
            val engine = requireNotNull(view.engine()) { "keyboard engine missing" }
            engine.setSetting(key, on)
            engine.flushState()
            view.syncFromEngine()
        }
    }

    fun minimumFlickVerticalDelta(): Float {
        val m = metrics()
        val available = m.height - m.stripHeight
        val desired = max(m.flickDistance * 2f, 80f * m.density)
        return minOf(desired, available * 0.5f)
    }

    companion object {
        const val MAGIC_KEY_KIND = 13

        private val DEFAULT_FLAGS = listOf(
            "flag_emoji_search_split",
            "flag_emoji_search_row",
        )

        private val DEFAULT_SETTINGS = mapOf(
            "slide_modifiers" to true,
            "auto_correct" to true,
            "swipe_typing" to true,
            "next_word_predictions" to true,
            "emoji_suggestions" to true,
            "autoCapsBox" to false,
        )
    }
}

class GestureInjector(private val harness: KeyboardTestHarness) {
    fun down(downTime: Long, eventTime: Long, point: Point, id: Int = 0) {
        dispatch(downTime, eventTime, MotionEvent.ACTION_DOWN, listOf(TestPointer(id, point)))
    }

    fun move(downTime: Long, eventTime: Long, pointers: List<TestPointer>) {
        dispatch(downTime, eventTime, MotionEvent.ACTION_MOVE, pointers)
    }

    fun up(downTime: Long, eventTime: Long, point: Point, id: Int = 0) {
        dispatch(downTime, eventTime, MotionEvent.ACTION_UP, listOf(TestPointer(id, point)))
    }

    fun pointerDown(
        downTime: Long,
        eventTime: Long,
        pointers: List<TestPointer>,
        index: Int,
    ) {
        val action = MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(downTime, eventTime, action, pointers)
    }

    fun pointerUp(
        downTime: Long,
        eventTime: Long,
        pointers: List<TestPointer>,
        index: Int,
    ) {
        val action = MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        dispatch(downTime, eventTime, action, pointers)
    }

    fun cancel(downTime: Long, eventTime: Long, pointers: List<TestPointer>) {
        dispatch(downTime, eventTime, MotionEvent.ACTION_CANCEL, pointers)
    }

    private fun dispatch(
        downTime: Long,
        eventTime: Long,
        action: Int,
        pointers: List<TestPointer>,
    ) {
        val properties = Array(pointers.size) { index ->
            MotionEvent.PointerProperties().apply {
                id = pointers[index].id
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(pointers.size) { index ->
            MotionEvent.PointerCoords().apply {
                x = pointers[index].point.x
                y = pointers[index].point.y
                pressure = 1f
                size = 1f
            }
        }
        val event = MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            pointers.size,
            properties,
            coords,
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0,
        )
        try {
            harness.withView { view -> view.dispatchTouchEvent(event) }
        } finally {
            event.recycle()
        }
    }
}
