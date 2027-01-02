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
import ru.betterkb.mobile.theme.ThemePickerModel
import ru.betterkb.mobile.theme.ThemeResolver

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
    fun themesQuickActionOpensPickerWithoutChangingTheme() {
        val magic = harness.magicKeyPoint()
        val target = harness.quickActionCenter("themes")
        val beforeStored = harness.withView { view ->
            view.context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("theme", "")
        }
        val beforeEngineTheme = harness.withEngine { it.theme().key }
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
        harness.waitUntil("themes quick action opens in-place picker") {
            harness.panelMode() == PanelMode.THEMES
        }
        assertEquals(PanelMode.THEMES, harness.panelMode())
        assertFalse(harness.withView { it.quickActions().active() })
        val afterStored = harness.withView { view ->
            view.context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("theme", "")
        }
        assertEquals(beforeStored, afterStored)
        assertEquals(beforeEngineTheme, harness.withEngine { it.theme().key })

        harness.gestures.down(downTime, SystemClock.uptimeMillis(), pickerClosePoint())
        harness.gestures.up(downTime, SystemClock.uptimeMillis(), pickerClosePoint())
        harness.waitUntil("picker Close returns to letters") {
            harness.panelMode() == PanelMode.LETTERS
        }
        assertEquals(PanelMode.LETTERS, harness.panelMode())
        assertEquals(true, harness.withView { it.isReady() && it.visibility == android.view.View.VISIBLE })
    }

    @Test
    fun themePickerCardTapAppliesThemeAndReturnsToLetters() {
        val magic = harness.magicKeyPoint()
        val target = harness.quickActionCenter("themes")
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
        harness.waitUntil("themes quick action opens in-place picker") {
            harness.panelMode() == PanelMode.THEMES
        }

        val choice = harness.withView { view ->
            val engine = requireNotNull(view.engine())
            val prefs = view.context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
            val stored = prefs.getString("theme", "") ?: ""
            val selected = ThemePickerModel.selectedKey(stored, engine.theme().key)
            val choices = ThemePickerModel.choices(
                engine.themes(),
                view.context.getString(R.string.variant_final_theme_system),
            )
            var found = -1
            var key = ""
            for (index in choices.indices) {
                val candidate = choices[index]
                if (!ThemeResolver.isSystem(candidate.key) &&
                    selected.isNotEmpty() &&
                    !candidate.key.equals(selected, ignoreCase = true)
                ) {
                    found = index
                    key = candidate.key
                    break
                }
            }
            require(found >= 0) { "no alternate theme in ${choices.map { it.key }}" }
            Pair(found, key)
        }
        val cardPoint = pickerCardPoint(choice.first)

        harness.gestures.down(downTime, SystemClock.uptimeMillis(), cardPoint)
        harness.gestures.up(downTime, SystemClock.uptimeMillis(), cardPoint)
        harness.waitUntil("theme picker applies selected theme and closes") {
            harness.panelMode() == PanelMode.LETTERS &&
                harness.withEngine { it.theme().key == choice.second }
        }
        assertEquals(choice.second, harness.withEngine { it.theme().key })
        val stored = harness.withView { view ->
            view.context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("theme", "")
        }
        assertEquals(choice.second, stored)
        assertEquals(PanelMode.LETTERS, harness.panelMode())
        assertEquals(true, harness.withView { it.isReady() && it.visibility == android.view.View.VISIBLE })
    }

    @Test
    fun holdMagicAndSlideToEditorOpensInlinePanel() {
        val magic = harness.magicKeyPoint()
        val target = harness.quickActionCenter("editor")
        val editorIndex = harness.quickActionIds().indexOf("editor")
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
            "MOVE over editor target must select it",
            editorIndex,
            harness.withView { it.quickActions().selected() },
        )

        harness.gestures.up(downTime, SystemClock.uptimeMillis(), target)
        harness.waitUntil("inline editor panel opens") {
            harness.panelMode() == PanelMode.EDITOR
        }
        assertEquals(PanelMode.EDITOR, harness.panelMode())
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

    private fun pickerClosePoint(): Point = harness.withView { view ->
        val density = view.density()
        val top = view.stripHeight() + 4f * density
        Point(
            x = view.contentLeft() + view.contentWidth() - 6f * density - 12f * density,
            y = top + 2f * density + 12f * density,
        )
    }

    private fun pickerCardPoint(choiceIndex: Int): Point = harness.withView { view ->
        val density = view.density()
        val margin = 6f * density
        val gap = 4f * density
        val listTop = view.stripHeight() + 4f * density + 28f * density + 4f * density
        val cardW = (view.contentWidth() - margin * 2f - gap) / 2f
        val cardH = 54f * density
        val row = choiceIndex / 2
        val col = choiceIndex % 2
        val left = margin + col * (cardW + gap)
        Point(
            x = view.contentLeft() + left + cardW / 2f,
            y = listTop + row * (cardH + gap) + cardH / 2f,
        )
    }
}
