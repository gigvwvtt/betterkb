package ru.betterkb.mobile.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;

/** Applies edge-to-edge window flags and pads the root view for system bars. */
public final class EdgeToEdge {
    private EdgeToEdge() {}

    public static void apply(Activity activity, View root) {
        apply(activity, root, false);
    }

    public static void applyWithIme(Activity activity, View root) {
        apply(activity, root, true);
    }

    private static void apply(Activity activity, View root, boolean includeIme) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        Window window = activity.getWindow();
        window.setDecorFitsSystemWindows(false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.setNavigationBarContrastEnforced(false);
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int bottomInset = bars.bottom;
            if (includeIme) {
                bottomInset = Math.max(bottomInset, insets.getInsets(WindowInsets.Type.ime()).bottom);
            }
            v.setPadding(left + bars.left, top + bars.top,
                    right + bars.right, bottom + bottomInset);
            return insets;
        });
        root.requestApplyInsets();
    }
}
