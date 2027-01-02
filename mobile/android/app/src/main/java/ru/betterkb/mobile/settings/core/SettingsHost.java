package ru.betterkb.mobile.settings.core;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import ru.betterkb.mobile.engine.Engine;

/** Activity-level host contract used by settings feature controllers. */
public interface SettingsHost {
    Activity activity();

    Context context();

    FrameLayout root();

    Screen currentScreen();

    boolean isRendered();

    boolean isEngineFailed();

    boolean isProfileSwitching();

    boolean isExternalAppearanceEntry();

    void navigate(Screen screen, String anchor);

    void render(String reason);

    void goBack();

    void saveScroll();

    void anchor(String key, View view);

    int offsetInContent(View view);

    void toast(String message);

    void bindEngine(Engine engine);

    void clearEngine();

    void setEngineFailed(boolean failed);

    void setProfileSwitching(boolean switching);

    void resetNavigationToHome();

    void showProfileSwitchOverlay(String requested);

    void dismissBlockingOverlay(boolean animate);

    void releaseKeyboard();

    void retryEngine();

    void syncStoredTheme();

    boolean pickPrivatePackFile();
}
