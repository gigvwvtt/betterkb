package ru.betterkb.mobile.settings.core;

import android.view.View;

/** IME activation, picker and soft-keyboard boundary used by settings. */
public interface ImeGateway {
    boolean isEnabled();

    boolean isCurrent();

    void openSettings();

    void showPicker();

    void showKeyboard(View view);

    void hideKeyboard(View view);

    void startObserving(Runnable onChange);

    void stopObserving();
}
