package ru.betterkb.mobile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;

/** Android IME that draws betterkb's Blood-driven keyboard. */
public class BetterKbService extends InputMethodService {
    private static WeakReference<BetterKbService> INSTANCE;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private KeyboardView keyboardView;
    private Drawable defaultWindowBackground;
    private boolean windowBackgroundCaptured;
    private boolean windowBackgroundTransparent;
    private String lastCommitted = "";
    private int lastSelection = -1;
    private int expectedSelection = -1;
    private boolean syncing = false;
    private boolean hadInput = false;
    private ClipboardManager clipboardManager;
    private ClipboardManager.OnPrimaryClipChangedListener clipListener;
    private ExecutorService clipExecutor;

    public static void notifySettingsChanged() {
        final BetterKbService service = INSTANCE == null ? null : INSTANCE.get();
        if (service == null) return;
        MAIN.post(() -> {
            if (service.keyboardView != null && service.keyboardView.isReady()) {
                service.keyboardView.reloadFromState();
            }
        });
    }

    @Override
    public void onCreate() {
        super.onCreate();
        INSTANCE = new WeakReference<>(this);
        EngineHolder.prewarm(this);
        keyboardView = new KeyboardView(this);
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                syncText(text);
            }

            @Override
            public void onOpenSettings() {
                startActivity(new Intent(BetterKbService.this, SettingsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }

            @Override
            public void onOpenEmoji() {
                UiDialogs.showEmoji(BetterKbService.this, keyboardView);
            }

            @Override
            public void onOpenClipboard() {
                UiDialogs.showClipboard(BetterKbService.this, keyboardView);
            }

            @Override
            public void onOpenEditor() {
                UiDialogs.showEditor(BetterKbService.this, keyboardView);
            }

            @Override
            public void onOpenLauncher() {
                UiDialogs.showLauncher(BetterKbService.this, keyboardView);
            }

            @Override
            public void onOpenThemes() {
                UiDialogs.showThemes(BetterKbService.this, keyboardView);
            }

            @Override
            public void onThemeChanged(Engine.Theme theme) {
                applySystemBars(theme);
            }

            @Override
            public void onSelectionChanged(int start, int end) {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null || syncing) return;
                syncing = true;
                try {
                    ic.setSelection(start, end);
                } catch (RuntimeException ignored) {
                } finally {
                    syncing = false;
                }
            }

            @Override
            public void onOneHandedChanged() {
                applyOneHandedWindowBackground();
            }

            @Override
            public void onHideKeyboard() {
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) {
                    try {
                        ic.finishComposingText();
                    } catch (RuntimeException ignored) {
                    }
                }
                if (keyboardView != null && keyboardView.isReady()) {
                    keyboardView.engine().flushState();
                }
                requestHideSelf(0);
            }
        });
        // Original WaveClipboard.listen: remember every clipboard change.
        clipboardManager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "betterkb-clip");
            t.setDaemon(true);
            return t;
        });
        if (clipboardManager != null) {
            final Context appContext = getApplicationContext();
            clipListener = () -> {
                if (keyboardView == null || !keyboardView.isReady()) return;
                if (keyboardView.engine().incognito()) return;
                ExecutorService executor = clipExecutor;
                if (executor == null || executor.isShutdown()) return;
                executor.execute(() -> {
                    try {
                        if (!clipboardManager.hasPrimaryClip()) return;
                        ClipData clip = clipboardManager.getPrimaryClip();
                        if (clip == null || clip.getItemCount() == 0) return;
                        CharSequence cs = clip.getItemAt(0).coerceToText(appContext);
                        if (cs == null) return;
                        final String text = cs.toString();
                        if (text.trim().isEmpty()) return;
                        MAIN.post(() -> {
                            if (keyboardView != null && keyboardView.isReady()
                                    && !keyboardView.engine().incognito()) {
                                keyboardView.rememberClip(text);
                            }
                        });
                    } catch (RuntimeException ignored) {
                    }
                });
            };
            clipboardManager.addPrimaryClipChangedListener(clipListener);
        }
        String dataDir = EngineData.ensure(this);
        keyboardView.start(dataDir);
    }

    @Override
    public View onCreateInputView() {
        updateNavigationBarInset();
        applyOneHandedWindowBackground();
        return keyboardView;
    }

    private void applyOneHandedWindowBackground() {
        if (keyboardView == null) return;
        boolean active = !"off".equals(keyboardView.oneHandedSide());
        if (active == windowBackgroundTransparent) return;
        if (getWindow() == null) return;
        Window w = getWindow().getWindow();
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

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        updateNavigationBarInset();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateNavigationBarInset();
    }

    private void updateNavigationBarInset() {
        if (keyboardView == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        int bottom = 0;
        WindowManager wm = getSystemService(WindowManager.class);
        if (wm != null) {
            WindowMetrics metrics = wm.getCurrentWindowMetrics();
            bottom = metrics.getWindowInsets()
                    .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
        }
        if (bottom == 0) {
            Window w = getWindow() == null ? null : getWindow().getWindow();
            WindowInsets root = w == null ? null : w.getDecorView().getRootWindowInsets();
            if (root != null) {
                bottom = root.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
            }
        }
        keyboardView.setBottomInset(bottom);
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        hadInput = false;
        lastSelection = -1;
        expectedSelection = -1;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (keyboardView == null) return;
        if (keyboardView.isReady()) updateNavigationBarInset();
        String savedLang = keyboardView.rememberedLanguage();
        if (!savedLang.isEmpty()) {
            keyboardView.setLanguage(savedLang);
        } else {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            InputMethodSubtype subtype = imm == null ? null : imm.getCurrentInputMethodSubtype();
            String loc = subtype == null ? null : subtype.getLocale();
            if (loc == null) {
                loc = getResources().getConfiguration().getLocales().get(0).getLanguage();
            }
            if (loc != null) {
                loc = loc.toLowerCase();
                if (loc.startsWith("en")) {
                    keyboardView.setLanguage("en");
                } else if (loc.startsWith("ru")) {
                    keyboardView.setLanguage("ru");
                }
            }
        }
        InputConnection ic = getCurrentInputConnection();
        int inputType = info == null ? 0 : info.inputType;
        int caps = 0;
        if (ic != null && inputType != 0) {
            try {
                caps = ic.getCursorCapsMode(inputType);
            } catch (RuntimeException ignored) {
            }
        }
        int imeOptions = info == null ? 0 : info.imeOptions;
        keyboardView.setInput(inputType, caps, imeOptions);
        if (ic != null) {
            CharSequence before = ic.getTextBeforeCursor(4096, 0);
            String text = before == null ? "" : before.toString();
            lastCommitted = text;
            lastSelection = -1;
            expectedSelection = -1;
            keyboardView.resetText(text);
            hadInput = true;
        }
        keyboardView.syncFromEngine();
    }

    @Override
    public void onFinishInput() {
        super.onFinishInput();
        hadInput = false;
        if (keyboardView != null && keyboardView.engine() != null) {
            keyboardView.engine().flushState();
        }
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                candidatesStart, candidatesEnd);
        if (syncing) return;
        if (!hadInput || keyboardView == null) return;
        if (newSelStart != newSelEnd) {
            lastSelection = -1;
            expectedSelection = -1;
            return;
        }
        if (expectedSelection >= 0 && newSelStart == expectedSelection) {
            lastSelection = newSelStart;
            expectedSelection = -1;
            return;
        }
        lastSelection = newSelEnd;
        expectedSelection = -1;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence before = ic.getTextBeforeCursor(4096, 0);
        String text = before == null ? "" : before.toString();
        if (!text.equals(lastCommitted)) {
            lastCommitted = text;
            keyboardView.resetText(text);
        }
    }

    /** Mirrors the engine text into the host field using the smallest suffix edit. */
    private void syncText(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            lastCommitted = text;
            expectedSelection = -1;
            return;
        }
        String old = lastCommitted;
        if (text.equals(old)) return;
        int prefix = 0;
        int min = Math.min(old.length(), text.length());
        while (prefix < min && old.charAt(prefix) == text.charAt(prefix)) {
            prefix++;
        }
        int deleteBefore = old.length() - prefix;
        int suffixLen = text.length() - prefix;
        String suffix = prefix < text.length() ? text.substring(prefix) : "";
        int expected = lastSelection >= 0 ? lastSelection - deleteBefore + suffixLen : -1;
        syncing = true;
        try {
            if (deleteBefore == 0 && prefix == old.length()) {
                if (suffixLen > 0) ic.commitText(suffix, 1);
            } else {
                ic.beginBatchEdit();
                try {
                    if (deleteBefore > 0) {
                        ic.deleteSurroundingText(deleteBefore, 0);
                    }
                    if (suffixLen > 0) {
                        ic.commitText(suffix, 1);
                    }
                } finally {
                    ic.endBatchEdit();
                }
            }
            lastCommitted = text;
            if (expected >= 0) {
                lastSelection = expected;
                expectedSelection = expected;
            }
        } finally {
            syncing = false;
        }
    }

    private void applySystemBars(Engine.Theme theme) {
        try {
            Window w = getWindow().getWindow();
            if (w == null || theme == null) return;
            int color = theme.bg1 | 0xFF000000;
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
                    int appearance = theme.dark ? 0 : mask;
                    controller.setSystemBarsAppearance(appearance, mask);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        Engine e = keyboardView != null ? keyboardView.engine() : null;
        if (e != null && e.isOpen()) {
            e.trimMemory();
            if (level >= TRIM_MEMORY_COMPLETE) e.flushState();
        }
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public void onComputeInsets(InputMethodService.Insets outInsets) {
        super.onComputeInsets(outInsets);
        if (keyboardView == null) return;
        outInsets.contentTopInsets = outInsets.visibleTopInsets;
        outInsets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION;
        outInsets.touchableRegion.set(0, 0, keyboardView.getWidth(), keyboardView.getHeight());
    }

    @Override
    public void onDestroy() {
        if (INSTANCE != null && INSTANCE.get() == this) INSTANCE = null;
        if (clipboardManager != null && clipListener != null) {
            try {
                clipboardManager.removePrimaryClipChangedListener(clipListener);
            } catch (Exception ignored) {
            }
        }
        if (clipExecutor != null) {
            clipExecutor.shutdownNow();
            clipExecutor = null;
        }
        if (keyboardView != null) {
            keyboardView.release();
            keyboardView = null;
        }
        super.onDestroy();
    }
}
