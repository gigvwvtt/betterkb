package ru.betterkb.mobile.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;

public class ImeTextMirrorTest {
    @Test
    public void syncTextUsesSuffixCommitAndBatchesReplacementBeforeAction() {
        FakeInputConnection ic = new FakeInputConnection();
        ImeTextMirror mirror = new ImeTextMirror();
        mirror.beginField("hello");
        ic.calls.clear();

        mirror.syncText("hello world", ic);
        assertEquals(Arrays.asList("commitText: world"), ic.calls);
        assertEquals(0, ic.maxBatchDepth);

        ic.calls.clear();
        mirror.syncText("hey world", ic);
        assertEquals(Arrays.asList("beginBatchEdit",
                "deleteSurroundingText:9,0",
                "commitText:y world",
                "endBatchEdit"), ic.calls);
        assertEquals(1, ic.maxBatchDepth);
        assertEquals(0, ic.batchDepth);
        assertEquals(Arrays.asList(" world", "y world"), ic.committed);
    }

    @Test
    public void expectedSelectionFiltersSelfTriggeredSelectionUpdate() {
        FakeInputConnection ic = new FakeInputConnection();
        ic.beforeText = "hello";
        ImeTextMirror mirror = new ImeTextMirror();
        mirror.beginField("hello");
        assertNull(mirror.handleSelection(5, 5, ic));
        assertEquals(1, ic.readTextCalls);

        ic.calls.clear();
        mirror.syncText("hey", ic);
        assertEquals(Arrays.asList("beginBatchEdit",
                "deleteSurroundingText:3,0",
                "commitText:y",
                "endBatchEdit"), ic.calls);
        assertNull(mirror.handleSelection(3, 3, ic));
        assertEquals(1, ic.readTextCalls);

        ic.beforeText = "hey";
        assertNull(mirror.handleSelection(4, 4, ic));
        assertEquals(2, ic.readTextCalls);
    }
}
