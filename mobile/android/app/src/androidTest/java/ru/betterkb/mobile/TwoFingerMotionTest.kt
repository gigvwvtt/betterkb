package ru.betterkb.mobile

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TwoFingerMotionTest {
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

    @Test
    fun twoFingerTapTogglesSymbolsAndBackToLetters() {
        harness.withEngine { it.setMode("letters") }
        val m = harness.metrics()
        val y = m.stripHeight + (m.height - m.stripHeight) * 0.45f
        val p0 = Point(m.contentLeft + m.contentWidth * 0.30f, y)
        val p1 = Point(m.contentLeft + m.contentWidth * 0.70f, y)

        tapTwoFingers(p0, p1)
        harness.waitUntil("two-finger tap switches to symbols") {
            harness.mode() == "symbols"
        }
        assertEquals("symbols", harness.mode())

        tapTwoFingers(p0, p1)
        harness.waitUntil("two-finger tap switches back to letters") {
            harness.mode() == "letters"
        }
        assertEquals("letters", harness.mode())
    }

    @Test
    fun twoFingerUpFlickTogglesShiftAndHeldFlickLocksCaps() {
        harness.withEngine {
            it.setMode("letters")
            it.setShift("off")
        }
        val m = harness.metrics()
        val delta = harness.minimumFlickVerticalDelta()
        val startY = m.stripHeight + (m.height - m.stripHeight) * 0.75f
        val endY = startY - delta
        val x0 = m.contentLeft + m.contentWidth * 0.35f
        val x1 = m.contentLeft + m.contentWidth * 0.65f

        flickTwoFingers(
            Point(x0, startY),
            Point(x1, startY),
            Point(x0, endY),
            Point(x1, endY),
            durationMs = 150L,
        )
        harness.waitUntil("up flick activates shift") {
            harness.shift() == "single"
        }
        assertEquals("single", harness.shift())

        harness.withEngine { it.setShift("off") }
        flickTwoFingers(
            Point(x0, startY),
            Point(x1, startY),
            Point(x0, endY),
            Point(x1, endY),
            durationMs = 500L,
        )
        harness.waitUntil("held up flick locks caps") {
            harness.shift() == "caps"
        }
        assertEquals("caps", harness.shift())
    }

    @Test
    fun horizontalTwoFingerSwipeDocksOneHandedLeftAndRight() {
        harness.withView { view ->
            view.setOneHandedSide("off")
        }
        harness.setFlag("flag_one_handed", true)
        harness.waitUntil("one-handed flag active with side off") {
            harness.oneHandedSide() == "off"
        }

        val left = harness.metrics()
        val leftY = left.stripHeight + (left.height - left.stripHeight) * 0.55f
        flickTwoFingers(
            Point(left.contentLeft + left.contentWidth * 0.55f, leftY),
            Point(left.contentLeft + left.contentWidth * 0.80f, leftY),
            Point(left.contentLeft + left.contentWidth * 0.20f, leftY),
            Point(left.contentLeft + left.contentWidth * 0.45f, leftY),
            durationMs = 180L,
        )
        harness.waitUntil("left swipe docks keyboard left") {
            harness.oneHandedSide() == "left"
        }
        assertEquals("left", harness.oneHandedSide())

        harness.withView { view ->
            view.setOneHandedSide("off")
        }
        harness.waitUntil("one-handed side reset to off") {
            harness.oneHandedSide() == "off"
        }

        val right = harness.metrics()
        val rightY = right.stripHeight + (right.height - right.stripHeight) * 0.55f
        flickTwoFingers(
            Point(right.contentLeft + right.contentWidth * 0.20f, rightY),
            Point(right.contentLeft + right.contentWidth * 0.45f, rightY),
            Point(right.contentLeft + right.contentWidth * 0.55f, rightY),
            Point(right.contentLeft + right.contentWidth * 0.80f, rightY),
            durationMs = 180L,
        )
        harness.waitUntil("right swipe docks keyboard right") {
            harness.oneHandedSide() == "right"
        }
        assertEquals("right", harness.oneHandedSide())
    }

    @Test
    fun accidentalSecondFingerWhileTypingKeepsLettersMode() {
        harness.withEngine { it.setMode("letters") }
        assertEquals("letters", harness.mode())
        val firstLetter = harness.keyPoint(kind = 1, skip = 0)
        val secondLetter = harness.keyPoint(kind = 1, skip = 1)
        val downTime = SystemClock.uptimeMillis()

        harness.gestures.down(downTime, downTime, firstLetter, 0)
        harness.gestures.pointerDown(
            downTime,
            downTime + 30L,
            listOf(TestPointer(0, firstLetter), TestPointer(1, secondLetter)),
            1,
        )
        harness.gestures.pointerUp(
            downTime,
            downTime + 70L,
            listOf(TestPointer(0, firstLetter), TestPointer(1, secondLetter)),
            1,
        )
        harness.gestures.up(downTime, downTime + 110L, firstLetter, 0)

        assertEquals("letters", harness.mode())
    }

    private fun tapTwoFingers(p0: Point, p1: Point) {
        val downTime = SystemClock.uptimeMillis()
        val pointers = listOf(TestPointer(0, p0), TestPointer(1, p1))
        harness.gestures.down(downTime, downTime, p0, 0)
        harness.gestures.pointerDown(downTime, downTime + 30L, pointers, 1)
        harness.gestures.move(downTime, downTime + 60L, pointers)
        harness.gestures.pointerUp(downTime, downTime + 90L, pointers, 1)
        harness.gestures.up(downTime, downTime + 110L, p0, 0)
    }

    private fun flickTwoFingers(
        start0: Point,
        start1: Point,
        end0: Point,
        end1: Point,
        durationMs: Long,
    ) {
        val downTime = SystemClock.uptimeMillis()
        val startPointers = listOf(TestPointer(0, start0), TestPointer(1, start1))
        val endPointers = listOf(TestPointer(0, end0), TestPointer(1, end1))
        val pointerDownTime = downTime + 10L
        val pointerUpTime = pointerDownTime + durationMs
        harness.gestures.down(downTime, downTime, start0, 0)
        harness.gestures.pointerDown(downTime, pointerDownTime, startPointers, 1)
        harness.gestures.move(
            downTime,
            pointerDownTime + durationMs / 2L,
            endPointers,
        )
        harness.gestures.pointerUp(downTime, pointerUpTime, endPointers, 1)
        harness.gestures.up(downTime, pointerUpTime + 20L, end0, 0)
    }
}
