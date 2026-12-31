package ru.betterkb.mobile.ui;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.WindowMetrics;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Applies system bars, navigation inset and one-handed window background for the IME. */
public final class ImeWindowChrome {
    private final InputMethodService service;
    private Drawable defaultWindowBackground;
    private boolean windowBackgroundCaptured;
    private boolean windowBackgroundTransparent;

    public ImeWindowChrome(InputMethodService service) {
        this.service = service;
    }

    public void applyOneHandedBackground(boolean active) {
        if (active == windowBackgroundTransparent) return;
        if (service.getWindow() == null) return;
        Window w = service.getWindow().getWindow();
        if (w == null) return;
        if (active) {
            if (!windowBackgroundCaptured) {
                View decor = w.getDecorView();
                defaultWindowBackground = decor == null ? null : decor.getBackground();
                windowBackgroundCaptured = true;
            }
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            windowBackgroundTransparent = true;
        } else {
            w.setBackgroundDrawable(defaultWindowBackground);
            windowBackgroundTransparent = false;
        }
    }

    public void updateNavigationBarInset(KeyboardView keyboardView) {
        if (keyboardView == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        int bottom = 0;
        WindowManager wm = service.getSystemService(WindowManager.class);
        if (wm != null) {
            WindowMetrics metrics = wm.getCurrentWindowMetrics();
            bottom = metrics.getWindowInsets()
                    .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
        }
        if (bottom == 0) {
            Window w = service.getWindow() == null ? null : service.getWindow().getWindow();
            WindowInsets root = w == null ? null : w.getDecorView().getRootWindowInsets();
            if (root != null) {
                bottom = root.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
            }
        }
        keyboardView.setBottomInset(bottom);
    }

    public void applySystemBars(Engine.Theme theme) {
        try {
            Window w = service.getWindow().getWindow();
            if (w == null || theme == null) return;
            boolean darkSurface = ThemeRoles.isDarkSurface(
                    theme.bg1, theme.dark, theme.companionIsDark);
            int color = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, darkSurface);
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(color);
            w.setNavigationBarColor(color);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                w.setNavigationBarContrastEnforced(false);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsetsController controller = w.getInsetsController();
                if (controller != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    int appearance = darkSurface ? 0 : mask;
                    controller.setSystemBarsAppearance(appearance, mask);
                }
            }
        } catch (Exception ignored) {
        }
    }
}
