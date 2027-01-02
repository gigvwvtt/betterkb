package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.panels.PanelMode;

public class CandidateStripVisibilityTest {
    @Test
    public void stripShowsOnlyForContentFeedbackOrPanelsThatNeedIt() {
        assertTrue(CandidateStripVisibility.shouldShow(
                PanelMode.LETTERS, true, false, false, false));
        assertTrue(CandidateStripVisibility.shouldShow(
                PanelMode.LETTERS, false, true, false, false));
        assertFalse(CandidateStripVisibility.shouldShow(
                PanelMode.LETTERS, false, false, false, false));

        assertTrue(CandidateStripVisibility.shouldShow(
                PanelMode.EMOJI, false, false, false, true));
        assertFalse(CandidateStripVisibility.shouldShow(
                PanelMode.EMOJI, true, true, false, false));
        assertFalse(CandidateStripVisibility.shouldShow(
                PanelMode.CLIPBOARD, true, true, false, true));
        assertFalse(CandidateStripVisibility.shouldShow(
                PanelMode.EDITOR, true, true, false, true));

        for (PanelMode mode : PanelMode.values()) {
            assertTrue(mode + " keeps strip for feedback",
                    CandidateStripVisibility.shouldShow(
                            mode, false, false, true, false));
        }
    }

    @Test
    public void stripHeightReclaimsThirtyDpWithoutChangingKeyScale() {
        float density = 2.75f;
        assertEquals(30f * density, CandidateStripVisibility.heightPx(true, density), 0.001f);
        assertEquals(0f, CandidateStripVisibility.heightPx(false, density), 0.001f);
        float viewWidth = 1080f;
        float layoutHeight = 480f;
        float strip = 30f * density;
        float visible = KeyboardGeometry.keyboardHeight(strip, layoutHeight, viewWidth, 1f, 0f);
        float collapsed = KeyboardGeometry.keyboardHeight(0f, layoutHeight, viewWidth, 1f, 0f);
        assertEquals(strip, visible - collapsed, 0.001f);
        float yScale = KeyboardGeometry.yScale(viewWidth, 1f);
        assertTrue(112f * yScale > 0f);
        assertTrue(visible > collapsed);
    }

    @Test
    public void transitionFadesInWithImmediateLayoutHeightAndSlidesBounded() {
        StripTransition transition = new StripTransition();
        assertFalse(transition.layoutVisible());
        assertEquals(0f, transition.alpha(1000L), 0.0001f);
        assertTrue(transition.setTarget(true, 1000L));
        assertTrue(transition.layoutVisible());
        assertTrue(transition.targetVisible());
        assertEquals(0f, transition.alpha(1000L), 0.0001f);
        assertEquals(-StripTransition.SLIDE_DP * 2.75f,
                transition.slideOffsetPx(1000L, 2.75f), 0.0001f);
        assertTrue(transition.animating(1000L));
        assertEquals(StripTransition.DURATION_MS, transition.remainingMs(1000L));
        assertFalse(transition.setTarget(true, 1010L));
        assertEquals(70L, transition.remainingMs(1070L));

        assertEquals(0.5f, transition.alpha(1000L + StripTransition.DURATION_MS / 2),
                0.01f);
        assertFalse(transition.update(1000L + StripTransition.DURATION_MS / 2));
        assertFalse(transition.update(1000L + StripTransition.DURATION_MS));
        assertEquals(1f, transition.alpha(1000L + StripTransition.DURATION_MS), 0.0001f);
        assertEquals(0f, transition.slideOffsetPx(1000L + StripTransition.DURATION_MS, 2.75f),
                0.0001f);
        assertFalse(transition.animating(1000L + StripTransition.DURATION_MS));
    }

    @Test
    public void transitionKeepsHeightDuringFadeOutThenCollapses() {
        StripTransition transition = new StripTransition();
        transition.setTarget(true, 1000L);
        transition.update(1000L + StripTransition.DURATION_MS);

        assertFalse(transition.setTarget(false, 2000L));
        assertTrue(transition.layoutVisible());
        assertEquals(1f, transition.alpha(2000L), 0.0001f);
        assertFalse(transition.update(2000L + StripTransition.DURATION_MS / 2));
        assertEquals(0.5f, transition.alpha(2000L + StripTransition.DURATION_MS / 2),
                0.01f);
        assertTrue(transition.layoutVisible());
        assertTrue(transition.update(2000L + StripTransition.DURATION_MS));
        assertFalse(transition.layoutVisible());
        assertEquals(0f, transition.alpha(2000L + StripTransition.DURATION_MS), 0.0001f);
        assertFalse(transition.update(2000L + StripTransition.DURATION_MS + 50L));
        assertFalse(transition.setTarget(false, 3000L));
    }

    @Test
    public void transitionRetargetsBoundedlyWithoutExtraLayoutHeight() {
        StripTransition transition = new StripTransition();
        transition.setTarget(true, 1000L);
        assertFalse(transition.setTarget(false, 1040L));
        assertTrue(transition.layoutVisible());
        assertFalse(transition.setTarget(true, 1080L));
        assertTrue(transition.layoutVisible());
        assertEquals(0f, transition.alpha(1080L), 0.0001f);
        assertFalse(transition.update(1080L + StripTransition.DURATION_MS));
        assertEquals(1f, transition.alpha(1080L + StripTransition.DURATION_MS), 0.0001f);
        transition.reset();
        assertFalse(transition.layoutVisible());
        assertFalse(transition.targetVisible());
    }
}
