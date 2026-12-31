package ru.betterkb.mobile

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SideSwipeAndDeadZoneTest {
    private lateinit var harness: KeyboardTestHarness

    @Before
    fun setUp() {
        harness = KeyboardTestHarness()
        harness.launch()
    }

    @After
    fun tearDown() {
        if (::harness.isInitialized) harness.close()
    }

    private fun setText(text: String) {
        harness.withView { it.resetText(text) }
        harness.waitUntil("text becomes '$text'") {
            harness.withEngine { it.text() } == text
        }
    }

    @Test
    fun tapInVerticalRowGapStillTypesNearestKey() {
        setText("")
        val point = harness.withView { view ->
            val engine = requireNotNull(view.engine())
            val rowKey = engine.layout().keys.first { it.kind == 1 && it.label == "а" }
            // Row 0 center is y=60, row 1 center is y=180, key height is 112.
            // y=121 is the 8-unit gap between rows, closer to row 1.
            Point(
                view.contentLeft() + rowKey.x * view.xScale(),
                view.stripHeight() + 121f * view.yScale(),
            )
        }
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, point)
        harness.gestures.up(downTime, downTime, point)
        harness.waitUntil("gap tap reaches the nearest key") {
            harness.withEngine { it.text() }.isNotEmpty()
        }
        assertTrue(harness.withEngine { it.text() }.isNotEmpty())
    }

    @Test
    fun slightDriftAcrossKeyBoundaryStillTypesStartKey() {
        setText("")
        val points = harness.withView { view ->
            val engine = requireNotNull(view.engine())
            val rowKey = engine.layout().keys.first { it.kind == 1 && it.label == "а" }
            val y = view.stripHeight() + rowKey.y * view.yScale()
            val start = Point(
                view.contentLeft() + (rowKey.x + rowKey.w * 0.45f) * view.xScale(),
                y,
            )
            val end = Point(
                view.contentLeft() + (rowKey.x + rowKey.w * 0.5f) * view.xScale() + 4f,
                y,
            )
            start to end
        }
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, points.first)
        harness.gestures.move(downTime, downTime + 40L, listOf(TestPointer(0, points.second)))
        harness.gestures.up(downTime, downTime + 80L, points.second)
        harness.waitUntil("slight drift still taps the start key") {
            harness.withEngine { it.text() } == "а"
        }
        assertEquals("а", harness.withEngine { it.text() })
    }

    @Test
    fun quickSwipeLeftDeletesWord() {
        setText("раз два")
        val m = harness.metrics()
        val start = harness.keyPoint(kind = 1, label = "о")
        val end = Point(start.x - m.contentWidth * 0.35f, start.y)
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, start)
        harness.gestures.move(downTime, downTime + 60L, listOf(TestPointer(0, end)))
        harness.gestures.up(downTime, downTime + 120L, end)
        harness.waitUntil("quick side swipe deletes the last word") {
            harness.withEngine { it.text() } == "раз "
        }
        assertEquals("раз ", harness.withEngine { it.text() })
    }

    @Test
    fun holdSwipeLeftOnLetterRepeatsWordDeletion() {
        setText("раз два три")
        val m = harness.metrics()
        val start = harness.keyPoint(kind = 1, label = "о")
        val end = Point(start.x - m.contentWidth * 0.35f, start.y)
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, start)
        harness.gestures.move(downTime, downTime + 50L, listOf(TestPointer(0, end)))
        harness.waitUntil("hold-swiping a letter clears all words", timeoutMs = 3_000L) {
            harness.withEngine { it.text() }.isBlank()
        }
        harness.gestures.up(downTime, SystemClock.uptimeMillis(), end)
        harness.waitUntil("text stays empty after release") {
            harness.withEngine { it.text() }.isBlank()
        }
        assertEquals("", harness.withEngine { it.text() })
    }

    @Test
    fun quickSwipeLeftOnSpaceSwitchesLanguage() {
        setText("раз два")
        val m = harness.metrics()
        val start = harness.keyPoint(kind = 5)
        val end = Point(start.x - m.contentWidth * 0.35f, start.y)
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, start)
        harness.gestures.move(downTime, downTime + 60L, listOf(TestPointer(0, end)))
        harness.gestures.up(downTime, downTime + 120L, end)
        harness.waitUntil("space swipe-left switches language") {
            harness.withEngine { it.lang() } == "en"
        }
        assertEquals("en", harness.withEngine { it.lang() })
        assertEquals("раз два", harness.withEngine { it.text() })
    }

    @Test
    fun quickSwipeRightOnSpaceSwitchesLanguage() {
        setText("привет")
        val m = harness.metrics()
        val start = harness.keyPoint(kind = 5)
        val end = Point(start.x + m.contentWidth * 0.20f, start.y)
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, start)
        harness.gestures.move(downTime, downTime + 60L, listOf(TestPointer(0, end)))
        harness.gestures.up(downTime, downTime + 120L, end)
        harness.waitUntil("space swipe-right switches language") {
            harness.withEngine { it.lang() } == "en"
        }
        assertEquals("en", harness.withEngine { it.lang() })
        assertEquals("привет", harness.withEngine { it.text() })
    }
}
