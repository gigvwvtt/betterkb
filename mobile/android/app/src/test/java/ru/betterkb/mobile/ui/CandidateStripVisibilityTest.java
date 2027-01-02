package ru.betterkb.mobile.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import ru.betterkb.mobile.panels.PanelMode;
import ru.betterkb.mobile.settings.StripMotionSettings;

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
        assertEquals(StripTransition.DURATION_MS - 70L, transition.remainingMs(1070L));

        long midMs = 1000L + StripTransition.DURATION_MS / 2;
        float midAlpha = transition.alpha(midMs);
        assertEquals(StripEasing.easeOut(0.5f, StripTransition.EASE_PERCENT),
                midAlpha, 0.0001f);
        assertTrue("eased reveal starts faster than linear", midAlpha > 0.5f);
        assertTrue("reveal stays bounded", midAlpha > 0f && midAlpha < 1f);
        float midOffset = transition.slideOffsetPx(midMs, 2.75f);
        assertEquals((1f - midAlpha) * -StripTransition.SLIDE_DP * 2.75f,
                midOffset, 0.0001f);
        assertTrue("slide stays within its configured bound",
                midOffset >= -StripTransition.SLIDE_DP * 2.75f
                        && midOffset <= 0f);
        assertFalse(transition.update(midMs));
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
        long midMs = 2000L + StripTransition.DURATION_MS / 2;
        assertFalse(transition.update(midMs));
        float midAlpha = transition.alpha(midMs);
        assertEquals(1f - StripEasing.easeOut(0.5f, StripTransition.EASE_PERCENT),
                midAlpha, 0.0001f);
        assertTrue(midAlpha > 0f && midAlpha < 0.5f);
        assertTrue(transition.layoutVisible());
        assertTrue(transition.update(2000L + StripTransition.DURATION_MS));
        assertFalse(transition.layoutVisible());
        assertEquals(0f, transition.alpha(2000L + StripTransition.DURATION_MS), 0.0001f);
        assertEquals(0f, transition.slideOffsetPx(2000L + StripTransition.DURATION_MS, 2f),
                0.0001f);
        assertFalse(transition.update(2000L + StripTransition.DURATION_MS + 50L));
        assertFalse(transition.setTarget(false, 3000L));
    }

    @Test
    public void transitionRetargetsFromCurrentVisibilityWithoutPop() {
        StripTransition transition = new StripTransition();
        transition.setTarget(true, 1000L);
        transition.setTarget(true, 1040L);
        long midMs = 1000L + StripTransition.DURATION_MS / 2;
        float shown = transition.alpha(midMs);
        assertTrue(shown > 0f && shown < 1f);

        assertFalse(transition.setTarget(false, midMs));
        assertTrue(transition.targetVisible() == false);
        assertTrue(transition.layoutVisible());
        assertEquals("hide interruption keeps current alpha", shown,
                transition.alpha(midMs), 0.0001f);
        float afterHideStep = transition.alpha(midMs + 20L);
        assertTrue(afterHideStep < shown);
        assertTrue(afterHideStep >= 0f);

        long reverseMs = midMs + 20L;
        float beforeReverse = transition.alpha(reverseMs);
        assertFalse(transition.setTarget(true, reverseMs));
        assertEquals("show interruption keeps current alpha", beforeReverse,
                transition.alpha(reverseMs), 0.0001f);
        assertTrue(transition.layoutVisible());
        assertTrue(transition.animating(reverseMs));
        long endMs = reverseMs + StripTransition.DURATION_MS;
        assertFalse(transition.update(endMs));
        assertEquals(1f, transition.alpha(endMs), 0.0001f);
        assertTrue(transition.layoutVisible());
        transition.reset();
        assertFalse(transition.layoutVisible());
        assertFalse(transition.targetVisible());
        assertEquals(0f, transition.alpha(endMs + 1L), 0.0001f);
    }

    @Test
    public void transitionSameFrameShowHideCollapsesInsteadOfStickingEmpty() {
        StripTransition transition = new StripTransition();
        assertTrue(transition.setTarget(true, 1000L));
        assertTrue(transition.setTarget(false, 1000L));
        assertFalse(transition.layoutVisible());
        assertFalse(transition.targetVisible());
        assertFalse(transition.animating(1000L));
        assertEquals(0f, transition.alpha(1000L), 0.0001f);
    }

    @Test
    public void transitionConfigurePreservesDrawnValueAndUsesBoundedSettings() {
        StripTransition transition = new StripTransition();
        transition.setTarget(true, 1000L);
        long midMs = 1000L + StripTransition.DURATION_MS / 4;
        float before = transition.alpha(midMs);
        assertTrue(before > 0f && before < 1f);

        transition.configure(midMs, 320, 9, 40);
        assertEquals(before, transition.alpha(midMs), 0.0001f);
        assertEquals(320L, transition.durationMs());
        assertEquals(9, transition.slideDp());
        assertEquals(40, transition.easePercent());
        assertEquals((1f - before) * -9f * 2f,
                transition.slideOffsetPx(midMs, 2f), 0.0001f);
        assertTrue(transition.animating(midMs));
        long endMs = midMs + 1000L;
        assertFalse(transition.update(endMs));
        assertEquals(1f, transition.alpha(endMs), 0.0001f);

        transition.configure(endMs, 1, 99, 500);
        assertEquals(StripMotionSettings.MIN_DURATION_MS, transition.durationMs());
        assertEquals(StripMotionSettings.MAX_SLIDE_DP, transition.slideDp());
        assertEquals(StripMotionSettings.MAX_EASE_PERCENT, transition.easePercent());

        StripTransition zeroSlide = new StripTransition();
        zeroSlide.configure(2000L, 200, 0, 65);
        zeroSlide.setTarget(true, 2000L);
        assertEquals(0f, zeroSlide.slideOffsetPx(2000L + 30L, 3f), 0.0001f);
    }
}
