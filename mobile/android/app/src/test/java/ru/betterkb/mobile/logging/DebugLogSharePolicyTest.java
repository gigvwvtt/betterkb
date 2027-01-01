package ru.betterkb.mobile.logging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DebugLogSharePolicyTest {
    @Test
    public void defaultsKeepBothProtectionsOn() {
        DebugLogSharePolicy.State state = DebugLogSharePolicy.defaults();
        assertTrue(state.redact);
        assertTrue(state.encrypt);
        assertEquals(DebugLogSharePolicy.Warning.NONE,
                DebugLogSharePolicy.warningFor(state.redact, state.encrypt));
    }

    @Test
    public void turningEncryptionOffRequiresWarningAndCancelRestoresIt() {
        DebugLogSharePolicy.State current = DebugLogSharePolicy.defaults();
        DebugLogSharePolicy.Transition transition =
                DebugLogSharePolicy.requestChange(current, true, false);
        assertTrue(transition.needsConfirmation);
        assertEquals(DebugLogSharePolicy.Warning.UNENCRYPTED, transition.warning);
        assertTrue(transition.state.encrypt);
        assertFalse(transition.proposed.encrypt);

        DebugLogSharePolicy.State cancelled = DebugLogSharePolicy.cancel(transition.state);
        assertTrue(cancelled.encrypt);
        assertTrue(cancelled.redact);

        DebugLogSharePolicy.State confirmed = DebugLogSharePolicy.confirm(transition.proposed);
        assertFalse(confirmed.encrypt);
        assertTrue(confirmed.redact);
        assertEquals(DebugLogSharePolicy.Warning.UNENCRYPTED,
                DebugLogSharePolicy.warningFor(confirmed.redact, confirmed.encrypt));
    }

    @Test
    public void turningRedactionOffRequiresWarningAndCancelRestoresIt() {
        DebugLogSharePolicy.State current = DebugLogSharePolicy.defaults();
        DebugLogSharePolicy.Transition transition =
                DebugLogSharePolicy.requestChange(current, false, true);
        assertTrue(transition.needsConfirmation);
        assertEquals(DebugLogSharePolicy.Warning.UNREDACTED, transition.warning);
        assertTrue(transition.state.redact);
        assertFalse(transition.proposed.redact);

        DebugLogSharePolicy.State cancelled = DebugLogSharePolicy.cancel(transition.state);
        assertTrue(cancelled.redact);
        assertTrue(cancelled.encrypt);

        DebugLogSharePolicy.State confirmed = DebugLogSharePolicy.confirm(transition.proposed);
        assertFalse(confirmed.redact);
        assertTrue(confirmed.encrypt);
    }

    @Test
    public void bothOffUsesCombinedWarning() {
        assertEquals(DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED,
                DebugLogSharePolicy.warningFor(false, false));

        DebugLogSharePolicy.State redactOff = new DebugLogSharePolicy.State(false, true);
        DebugLogSharePolicy.Transition disableEncrypt =
                DebugLogSharePolicy.requestChange(redactOff, false, false);
        assertTrue(disableEncrypt.needsConfirmation);
        assertEquals(DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED,
                disableEncrypt.warning);
        assertTrue(disableEncrypt.state.encrypt);
        assertFalse(disableEncrypt.state.redact);
        assertTrue(disableEncrypt.proposed.encrypt == false && disableEncrypt.proposed.redact == false);

        DebugLogSharePolicy.State bothOff = DebugLogSharePolicy.confirm(disableEncrypt.proposed);
        assertFalse(bothOff.redact);
        assertFalse(bothOff.encrypt);

        DebugLogSharePolicy.State encryptOff = new DebugLogSharePolicy.State(true, false);
        DebugLogSharePolicy.Transition disableRedact =
                DebugLogSharePolicy.requestChange(encryptOff, false, false);
        assertEquals(DebugLogSharePolicy.Warning.UNENCRYPTED_AND_UNREDACTED,
                disableRedact.warning);
        assertTrue(disableRedact.needsConfirmation);
    }

    @Test
    public void enablingProtectionNeedsNoWarning() {
        DebugLogSharePolicy.State bothOff = new DebugLogSharePolicy.State(false, false);
        DebugLogSharePolicy.Transition enableRedact =
                DebugLogSharePolicy.requestChange(bothOff, true, false);
        assertFalse(enableRedact.needsConfirmation);
        assertTrue(enableRedact.state.redact);
        assertEquals(DebugLogSharePolicy.Warning.NONE, enableRedact.warning);

        DebugLogSharePolicy.Transition enableBoth =
                DebugLogSharePolicy.requestChange(bothOff, true, true);
        assertFalse(enableBoth.needsConfirmation);
        assertTrue(enableBoth.state.redact);
        assertTrue(enableBoth.state.encrypt);
    }
}
