package ru.betterkb.mobile.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class QuickActionsLayoutTest {
    @Test
    public void iconAndLabelStayCenteredWithPaddingInsideCard() {
        for (float density : new float[]{1f, 2f, 2.75f, 3.5f}) {
            for (int count = 1; count <= 6; count++) {
                float width = 360f * density;
                float cardW = QuickActionsLayout.cardWidth(width, density, count);
                assertTrue("count " + count + " card width", cardW > 0f);
                float cardLeft = QuickActionsLayout.cardLeft(0, width, density, count);
                float cardH = QuickActionsLayout.CARD_HEIGHT_DP * density;
                float iconCy = QuickActionsLayout.iconCenterY(0f, cardH, density);
                float labelCy = QuickActionsLayout.labelCenterY(0f, cardH, density);
                float iconHalf = QuickActionsLayout.iconSizePx(density) / 2f;
                float labelHalf = QuickActionsLayout.labelLinePx(density) / 2f;
                float minPad = QuickActionsLayout.MIN_VERTICAL_PADDING_DP * density;
                assertTrue(iconCy - iconHalf >= minPad - 0.001f);
                assertTrue(labelCy + labelHalf <= cardH - minPad + 0.001f);
                assertTrue("icon above label", iconCy + iconHalf < labelCy - labelHalf);
                assertEquals(QuickActionsLayout.CONTENT_GAP_DP * density,
                        labelCy - labelHalf - (iconCy + iconHalf), 0.001f);
                assertTrue(QuickActionsLayout.labelMaxWidth(cardW, density) > 0f);
                assertEquals(QuickActionsLayout.CARD_MARGIN_DP * density,
                        cardLeft, 0.001f);
            }
        }
    }

    @Test
    public void cardGridStaysInsideContentWidthAcrossActionCounts() {
        float density = 2.75f;
        float width = 360f * density;
        for (int count = 1; count <= 6; count++) {
            float cardW = QuickActionsLayout.cardWidth(width, density, count);
            float first = QuickActionsLayout.cardLeft(0, width, density, count);
            float last = QuickActionsLayout.cardLeft(count - 1, width, density, count);
            assertEquals(QuickActionsLayout.CARD_MARGIN_DP * density, first, 0.001f);
            assertEquals(width - QuickActionsLayout.CARD_MARGIN_DP * density,
                    last + cardW, 0.001f);
            assertTrue(QuickActionsLayout.cardWidth(width, density, 0) == 0f);
        }
    }
}
