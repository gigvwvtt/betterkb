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
    fun quickSwipeLeftOnSpaceDeletesWordWithoutSwitchingLanguage() {
        setText("раз два")
        val m = harness.metrics()
        val start = harness.keyPoint(kind = 5)
        val end = Point(start.x - m.contentWidth * 0.35f, start.y)
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, start)
        harness.gestures.move(downTime, downTime + 60L, listOf(TestPointer(0, end)))
        harness.gestures.up(downTime, downTime + 120L, end)
        harness.waitUntil("space swipe-left deletes the last word") {
            harness.withEngine { it.text() } == "раз "
        }
        assertEquals("ru", harness.withEngine { it.lang() })
    }

    @Test
    fun holdSwipeLeftOnSpaceRepeatsWordDeletion() {
        setText("раз два три")
        val m = harness.metrics()
        val start = harness.keyPoint(kind = 5)
        val end = Point(start.x - m.contentWidth * 0.35f, start.y)
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, start)
        harness.gestures.move(downTime, downTime + 50L, listOf(TestPointer(0, end)))
        harness.waitUntil("hold-swiping the space bar clears all words", timeoutMs = 3_000L) {
            harness.withEngine { it.text() }.isBlank()
        }
        harness.gestures.up(downTime, SystemClock.uptimeMillis(), end)
        harness.waitUntil("text stays empty after release") {
            harness.withEngine { it.text() }.isBlank()
        }
        assertEquals("", harness.withEngine { it.text() })
    }

    @Test
    fun quickSwipeRightOnSpaceAddsSpaceWithoutSwitchingLanguage() {
        setText("привет")
        val m = harness.metrics()
        val start = harness.keyPoint(kind = 5)
        val end = Point(start.x + m.contentWidth * 0.20f, start.y)
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, start)
        harness.gestures.move(downTime, downTime + 60L, listOf(TestPointer(0, end)))
        harness.gestures.up(downTime, downTime + 120L, end)
        harness.waitUntil("space swipe-right adds a space") {
            harness.withEngine { it.text() } == "привет "
        }
        assertEquals("ru", harness.withEngine { it.lang() })
    }
}
