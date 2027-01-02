package ru.betterkb.mobile

import android.content.Context
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ru.betterkb.mobile.panels.PanelMode

@RunWith(AndroidJUnit4::class)
class MagicQuickActionsTest {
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
    fun holdMagicAndSlideToClipboardOpensClipboardPanel() {
        val magic = harness.magicKeyPoint()
        val target = harness.quickActionCenter("clipboard")
        val clipboardIndex = harness.quickActionIds().indexOf("clipboard")
        val downTime = SystemClock.uptimeMillis()

        harness.gestures.down(downTime, downTime, magic)
        harness.waitUntil("quick actions panel opens after magic hold") {
            harness.withView { it.quickActions().active() }
        }

        harness.gestures.move(
            downTime,
            SystemClock.uptimeMillis(),
            listOf(TestPointer(0, target)),
        )
        assertEquals(
            "MOVE over clipboard target must select it",
            clipboardIndex,
            harness.withView { it.quickActions().selected() },
        )

        harness.gestures.up(downTime, SystemClock.uptimeMillis(), target)
        harness.waitUntil("clipboard panel opens") {
            harness.panelMode() == PanelMode.CLIPBOARD
        }
        assertEquals(PanelMode.CLIPBOARD, harness.panelMode())
        assertFalse(harness.withView { it.quickActions().active() })
    }

    @Test
    fun themesQuickActionCyclesThemeInline() {
        val magic = harness.magicKeyPoint()
        val target = harness.quickActionCenter("themes")
        val beforeStored = harness.withView { view ->
            view.context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("theme", "")
        }
        val downTime = SystemClock.uptimeMillis()

        harness.gestures.down(downTime, downTime, magic)
        harness.waitUntil("quick actions panel opens after magic hold") {
            harness.withView { it.quickActions().active() }
        }

        harness.gestures.move(
            downTime,
            SystemClock.uptimeMillis(),
            listOf(TestPointer(0, target)),
        )
        harness.gestures.up(downTime, SystemClock.uptimeMillis(), target)
        harness.waitUntil("themes quick action updates stored theme") {
            val stored = harness.withView { view ->
                view.context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                    .getString("theme", "")
            }
            stored != beforeStored
        }
        assertEquals(PanelMode.LETTERS, harness.panelMode())
        assertFalse(harness.withView { it.quickActions().active() })
    }

    @Test
    fun releasingMagicWithoutChoosingActionCancels() {
        val magic = harness.magicKeyPoint()
        val downTime = SystemClock.uptimeMillis()

        harness.gestures.down(downTime, downTime, magic)
        harness.waitUntil("quick actions panel opens after magic hold") {
            harness.withView { it.quickActions().active() }
        }

        harness.gestures.up(downTime, SystemClock.uptimeMillis(), magic)
        harness.waitUntil("quick actions panel closes") {
            harness.withView { !it.quickActions().active() }
        }
        assertEquals(PanelMode.LETTERS, harness.panelMode())
        assertEquals(-1, harness.withView { it.quickActions().selected() })
    }
}
