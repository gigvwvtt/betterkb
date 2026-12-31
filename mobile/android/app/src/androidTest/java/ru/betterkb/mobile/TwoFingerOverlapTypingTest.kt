package ru.betterkb.mobile

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TwoFingerOverlapTypingTest {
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
    fun overlappingSecondThumbStillTypesBothKeys() {
        harness.withView { it.resetText("") }
        harness.waitUntil("text is empty") {
            harness.withEngine { it.text().isEmpty() }
        }
        val first = harness.keyPoint(kind = 1, label = "а")
        val second = harness.keyPoint(kind = 1, label = "о")
        val downTime = SystemClock.uptimeMillis()
        harness.gestures.down(downTime, downTime, first, 0)
        harness.gestures.pointerDown(
            downTime,
            downTime + 30L,
            listOf(TestPointer(0, first), TestPointer(1, second)),
            1,
        )
        harness.gestures.pointerUp(
            downTime,
            downTime + 40L,
            listOf(TestPointer(0, first), TestPointer(1, second)),
            0,
        )
        harness.gestures.up(downTime, downTime + 80L, second, 1)
        harness.waitUntil("overlapping thumbs type both keys") {
            harness.withEngine { it.text() } == "ао"
        }
        assertEquals("ао", harness.withEngine { it.text() })
    }
}
