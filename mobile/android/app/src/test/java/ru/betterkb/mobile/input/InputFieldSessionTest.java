package ru.betterkb.mobile.input;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InputFieldSessionTest {
    @Test
    public void firstStartAndFieldSwitchResetOnce() {
        InputFieldSession session = new InputFieldSession();
        assertFalse(session.consumeNewField());

        session.onStartInput(false);
        assertTrue(session.consumeNewField());
        assertFalse(session.consumeNewField());

        session.onFinishInput();
        session.onStartInput(false);
        assertTrue(session.consumeNewField());
        assertFalse(session.consumeNewField());
    }

    @Test
    public void sameFieldRestartOrReshowKeepsLayoutMode() {
        InputFieldSession session = new InputFieldSession();
        session.onStartInput(false);
        assertTrue(session.consumeNewField());

        session.onStartInput(true);
        assertFalse(session.consumeNewField());

        session.onFinishInput();
        session.onStartInput(true);
        assertFalse(session.consumeNewField());
    }

    @Test
    public void finishClearsPendingNewFieldBeforeViewStarts() {
        InputFieldSession session = new InputFieldSession();
        session.onStartInput(false);
        session.onFinishInput();
        assertFalse(session.consumeNewField());
    }
}
