package ru.betterkb.mobile.settings.core;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.util.List;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.settings.home.HomeReadiness;

/** Android framework adapter for IME enable/select detection and navigation. */
public final class AndroidImeGateway implements ImeGateway {
    private final Activity activity;
    private final SettingsTelemetry telemetry;
    private ContentObserver observer;

    public AndroidImeGateway(Activity activity, SettingsTelemetry telemetry) {
        this.activity = activity;
        this.telemetry = telemetry;
    }

    @Override
    public boolean isEnabled() {
        return HomeReadiness.effectiveEnabled(detectEnabled(), isCurrent());
    }

    @Override
    public boolean isCurrent() {
        try {
            String current = Settings.Secure.getString(activity.getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            return HomeReadiness.matchesIme(activity.getPackageName(),
                    BetterKbService.class.getName(), current);
        } catch (Exception ex) {
            telemetry.event("ime.current_failed", "reason=exception");
            return false;
        }
    }

    private boolean isOurImeInfo(InputMethodInfo info) {
        if (info == null) return false;
        String pkg = activity.getPackageName();
        if (!pkg.equals(info.getPackageName())) return false;
        String serviceClass = BetterKbService.class.getName();
        String service = info.getServiceName();
        if (serviceClass.equals(service)) return true;
        if (service != null && !service.isEmpty()
                && HomeReadiness.matchesIme(pkg, serviceClass, pkg + "/" + service)) {
            return true;
        }
        return HomeReadiness.matchesIme(pkg, serviceClass, info.getId());
    }

    private boolean detectEnabled() {
        String pkg = activity.getPackageName();
        String serviceClass = BetterKbService.class.getName();
        try {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                List<InputMethodInfo> installed = imm.getEnabledInputMethodList();
                if (installed != null) {
                    for (InputMethodInfo info : installed) {
                        if (isOurImeInfo(info)) return true;
                    }
                }
            }
        } catch (Exception ex) {
            telemetry.event("ime.enabled_list_failed", "reason=exception");
        }
        try {
            String enabled = Settings.Secure.getString(activity.getContentResolver(),
                    Settings.Secure.ENABLED_INPUT_METHODS);
            if (enabled != null) {
                for (String id : enabled.split(":")) {
                    if (HomeReadiness.matchesIme(pkg, serviceClass, id)) return true;
                }
            }
        } catch (Exception ex) {
            telemetry.event("ime.enabled_secure_failed", "reason=exception");
        }
        return false;
    }

    @Override
    public void openSettings() {
        telemetry.event("ime.enable", "");
        try {
            activity.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        } catch (Exception ex) {
            showPicker();
        }
    }

    @Override
    public void showPicker() {
        telemetry.event("ime.picker", "");
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    @Override
    public void showKeyboard(View view) {
        if (view == null) return;
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
    }

    @Override
    public void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                Context.INPUT_METHOD_SERVICE);
        View target = view != null ? view : activity.getCurrentFocus();
        if (imm != null && target != null) {
            imm.hideSoftInputFromWindow(target.getWindowToken(), 0);
        }
    }

    @Override
    public void startObserving(Runnable onChange) {
        if (observer != null) return;
        observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange) {
                if (onChange != null) onChange.run();
            }
        };
        try {
            ContentResolver resolver = activity.getContentResolver();
            resolver.registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.ENABLED_INPUT_METHODS),
                    false, observer);
            resolver.registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD),
                    false, observer);
        } catch (Exception ex) {
            observer = null;
            telemetry.event("ime.observer_failed", "reason=exception");
        }
    }

    @Override
    public void stopObserving() {
        if (observer == null) return;
        try {
            activity.getContentResolver().unregisterContentObserver(observer);
        } catch (Exception ignored) {
        }
        observer = null;
    }
}
