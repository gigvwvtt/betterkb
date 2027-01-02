package ru.betterkb.mobile

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ru.betterkb.mobile.panels.PanelMode

@RunWith(AndroidJUnit4::class)
class UiFeedbackPanelsTest {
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
    fun emptyCandidatesCollapseStripAndReclaimHeight() {
        val initial = harness.metrics()
        assertEquals("empty text has no candidate strip", 0f, initial.stripHeight, 0.01f)

        harness.withView { it.insertText("привет") }
        harness.waitUntil("candidates show the strip") {
            harness.metrics().stripHeight > 0f
        }
        val shown = harness.metrics()
        assertEquals(30f * shown.density, shown.stripHeight, 0.5f)
        assertEquals(
            "showing the strip grows the keyboard by exactly the strip height",
            30f * shown.density,
            (shown.height - initial.height).toFloat(),
            2f,
        )

        harness.withView { it.resetText("") }
        harness.waitUntil("empty candidates collapse the strip") {
            harness.metrics().stripHeight == 0f
        }
        harness.waitUntil("collapsed keyboard height returns") {
            harness.metrics().height == initial.height
        }
    }

    @Test
    fun clipboardAndEditorCollapseStripWhileEmojiSearchKeepsIt() {
        harness.withView { it.setPanelMode(PanelMode.CLIPBOARD) }
        harness.waitUntil("clipboard panel has no strip") {
            harness.metrics().stripHeight == 0f
        }
        harness.withView { it.setPanelMode(PanelMode.EDITOR) }
        harness.waitUntil("editor panel has no strip") {
            harness.metrics().stripHeight == 0f
        }
        harness.withView { it.setPanelMode(PanelMode.LETTERS) }

        harness.withView { view ->
            view.engine()?.setSetting("flag_emoji_search_row", true)
            view.syncFromEngine()
            view.setPanelMode(PanelMode.EMOJI)
        }
        harness.waitUntil("emoji search panel keeps its strip") {
            harness.metrics().stripHeight > 0f
        }
        harness.withView { view ->
            view.setPanelMode(PanelMode.LETTERS)
            view.engine()?.setSetting("flag_emoji_search_row", false)
            view.syncFromEngine()
        }
        harness.waitUntil("letters with empty text collapse strip again") {
            harness.metrics().stripHeight == 0f
        }
    }

    @Test
    fun editorPanelRunsClipboardActionsAndCloseReturnsToLetters() {
        harness.withView { it.resetText("hello") }
        harness.withView { it.setPanelMode(PanelMode.EDITOR) }
        harness.waitUntil("editor panel opens") {
            harness.panelMode() == PanelMode.EDITOR
        }

        harness.tap(harness.editorActionCenter("selectall"))
        harness.waitUntil("select all selects the text") {
            harness.withEngine { it.selStart() == 0 && it.selEnd() == 5 }
        }

        harness.tap(harness.editorActionCenter("copy"))
        harness.waitUntil("copy fills the engine clipboard") {
            harness.withEngine { it.systemClipboard() == "hello" }
        }

        harness.withView { it.resetText("") }
        harness.waitUntil("text clears") {
            harness.withEngine { it.text() == "" }
        }
        harness.tap(harness.editorActionCenter("paste"))
        harness.waitUntil("paste inserts the clipboard text") {
            harness.withEngine { it.text() == "hello" }
        }

        harness.tap(harness.editorClosePoint())
        harness.waitUntil("close returns to letters") {
            harness.panelMode() == PanelMode.LETTERS
        }
    }
}
