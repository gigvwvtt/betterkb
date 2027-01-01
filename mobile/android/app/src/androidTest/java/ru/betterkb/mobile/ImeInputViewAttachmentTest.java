package ru.betterkb.mobile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.widget.FrameLayout;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import ru.betterkb.mobile.ui.KeyboardView;

@RunWith(AndroidJUnit4.class)
public class ImeInputViewAttachmentTest {
    @Test
    public void repeatedParentedInputViewDetachAllowsFrameworkReattach() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            FrameLayout firstHost = new FrameLayout(context);
            FrameLayout secondHost = new FrameLayout(context);
            KeyboardView view = new KeyboardView(context);
            firstHost.addView(view);
            assertSame(firstHost, view.getParent());

            ImeInputViewAttachment.Result first = ImeInputViewAttachment.detach(view);
            assertTrue(first.hadParent);
            assertTrue(first.detached);
            assertEquals("removed", first.state);
            assertEquals("FrameLayout", first.parentType);
            assertNull(view.getParent());

            for (int i = 0; i < 3; i++) {
                firstHost.addView(view);
                assertSame(firstHost, view.getParent());
                ImeInputViewAttachment.Result repeated = ImeInputViewAttachment.detach(view);
                assertTrue(repeated.hadParent);
                assertTrue(repeated.detached);
                assertEquals("removed", repeated.state);
                assertNull(view.getParent());
            }

            secondHost.addView(view);
            assertSame(secondHost, view.getParent());
            ImeInputViewAttachment.Result second = ImeInputViewAttachment.detach(view);
            assertTrue(second.detached);
            assertNull(view.getParent());

            ImeInputViewAttachment.Result none = ImeInputViewAttachment.detach(view);
            assertFalse(none.hadParent);
            assertFalse(none.detached);
            assertEquals("none", none.parentType);
            assertEquals("none", none.state);
        });
    }

    @Test
    public void detachNullViewIsSafe() {
        ImeInputViewAttachment.Result result = ImeInputViewAttachment.detach(null);
        assertFalse(result.hadParent);
        assertFalse(result.detached);
        assertEquals("none", result.parentType);
        assertEquals("none", result.state);
    }
}
