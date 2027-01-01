package ru.betterkb.mobile.customization;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CustomizationPagerTest {
    @Test
    public void wrapsNavigationBothWays() {
        CustomizationPager pager = new CustomizationPager(5, 0);
        assertEquals(1, pager.next());
        assertEquals(4, pager.previous());
        assertEquals(0, pager.next());
        assertEquals(4, pager.previous());
        assertEquals(2, pager.select(2));
        assertEquals(1, pager.step(-1));
    }

    @Test
    public void clampsWeirdIndicesAndHandlesEmptyLists() {
        CustomizationPager pager = new CustomizationPager(3, -7);
        assertEquals(2, pager.index());
        assertEquals(1, pager.findByPosition(10));
        CustomizationPager empty = new CustomizationPager(0, 4);
        assertTrue(empty.isEmpty());
        assertEquals(0, empty.next());
        assertEquals(0, empty.previous());
        assertEquals(0, empty.select(9));
        assertFalse(empty.isEmpty() == false);
        assertEquals(0, empty.count());
    }
}
