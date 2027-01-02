package ru.betterkb.mobile;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.input.ClipboardWatcher;
import ru.betterkb.mobile.input.EditorInfoSnapshot;
import ru.betterkb.mobile.input.EnterKeyAction;
import ru.betterkb.mobile.input.EnterKeyDispatcher;
import ru.betterkb.mobile.input.ImeTextMirror;
import ru.betterkb.mobile.input.InputFieldSession;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.ui.ImeWindowChrome;
import ru.betterkb.mobile.ui.KeyboardView;
import ru.betterkb.mobile.ui.UiDialogs;

import java.lang.ref.WeakReference;

/** Android IME that draws betterkb's Blood-driven keyboard. */
public class BetterKbService extends InputMethodService {
    private static WeakReference<BetterKbService> INSTANCE;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private KeyboardView keyboardView;
    private ImeWindowChrome windowChrome;
    private ClipboardWatcher clipboardWatcher;
    private final ImeTextMirror textMirror = new ImeTextMirror();
    private final InputFieldSession fieldSession = new InputFieldSession();
    private EditorInfoSnapshot inputSnapshot;
    private volatile boolean destroyed;
    private final Runnable profileReloadRunnable = () -> reloadAfterProfileChange();

    public static void notifySettingsChanged() {
        final BetterKbService service = INSTANCE == null ? null : INSTANCE.get();
        if (service == null) return;
        MAIN.post(() -> {
            if (service.keyboardView != null && service.keyboardView.isReady()) {
                service.keyboardView.reloadFromState();
            }
        });
    }

    /** Reattaches the IME view after a debug-only data profile reload. */
    public static void notifyProfileChanged() {
        final BetterKbService service = INSTANCE == null ? null : INSTANCE.get();
        if (service == null) return;
        service.scheduleProfileReload();
    }

    private void scheduleProfileReload() {
        if (destroyed) {
            logProfileReload("skip", "destroyed", 0L);
            return;
        }
        MAIN.removeCallbacks(profileReloadRunnable);
        MAIN.post(profileReloadRunnable);
    }

    private void reloadAfterProfileChange() {
        if (destroyed || keyboardView == null) {
            logProfileReload("skip", destroyed ? "destroyed" : "no_view", 0L);
            return;
        }
        long t0 = SystemClock.elapsedRealtime();
        keyboardView.release();
        keyboardView.start();
        long elapsedMs = SystemClock.elapsedRealtime() - t0;
        logProfileReload("restart", "profile_changed", elapsedMs);
    }

    private void logProfileReload(String action, String reason, long elapsedMs) {
        if (!DebugLog.isEnabled()) return;
        DebugLog.session("ime.profile_reload action=" + action + " reason=" + reason
                + " elapsed_ms=" + elapsedMs);
        DebugMetrics.increment("ime.profile_reload." + action);
        if ("restart".equals(action)) {
            DebugMetrics.observe("ime.profile_reload_ms", elapsedMs);
        }
    }

    private KeyboardView createKeyboardView() {
        KeyboardView view = new KeyboardView(this);
        view.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                textMirror.syncText(text, getCurrentInputConnection());
            }

            @Override
            public void onOpenSettings() {
                startActivity(new Intent(BetterKbService.this, SettingsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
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
                windowChrome.applySystemBars(theme);
            }

            @Override
            public void onSelectionChanged(int start, int end) {
                textMirror.setSelection(getCurrentInputConnection(), start, end);
            }

            @Override
            public void onEnterAction(EnterKeyAction.Decision decision) {
                dispatchEnter(decision);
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
        return view;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        INSTANCE = new WeakReference<>(this);
        destroyed = false;
        DebugLog.init(this);
        DebugLog.session("ime.create");
        EngineHolder.prewarm(this);
        windowChrome = new ImeWindowChrome(this);
        long t0 = SystemClock.elapsedRealtime();
        keyboardView = createKeyboardView();
        long elapsedMs = SystemClock.elapsedRealtime() - t0;
        logInputView("create", ImeInputViewAttachment.PARENT_NONE,
                ImeInputViewAttachment.STATE_NONE, elapsedMs, "onCreate");
        clipboardWatcher = new ClipboardWatcher(this, new ClipboardWatcher.Listener() {
            @Override
            public boolean canRecord() {
                return keyboardView != null && keyboardView.isReady()
                        && !keyboardView.engine().incognito();
            }

            @Override
            public void onClipboardText(String text) {
                if (keyboardView != null) keyboardView.rememberClip(text);
            }
        });
        keyboardView.start();
    }

    @Override
    public View onCreateInputView() {
        long t0 = SystemClock.elapsedRealtime();
        String action;
        String reason;
        KeyboardView view = keyboardView;
        if (view == null) {
            if (destroyed) {
                long elapsedMs = SystemClock.elapsedRealtime() - t0;
                logInputView("skip", ImeInputViewAttachment.PARENT_NONE,
                        ImeInputViewAttachment.STATE_NONE, elapsedMs, "destroyed");
                return null;
            }
            view = createKeyboardView();
            keyboardView = view;
            view.start();
            action = "recreate";
            reason = "null_view";
        } else {
            action = "reuse";
            reason = "onCreateInputView";
        }
        ImeInputViewAttachment.Result detach = ImeInputViewAttachment.detach(view);
        updateNavigationBarInset();
        applyOneHandedWindowBackground();
        long elapsedMs = SystemClock.elapsedRealtime() - t0;
        logInputView(action, detach.parentType, detach.state, elapsedMs, reason);
        return view;
    }

    @Override
    public void setInputView(View view) {
        long t0 = SystemClock.elapsedRealtime();
        ImeInputViewAttachment.Result detach = ImeInputViewAttachment.detach(view);
        if (detach.hadParent) {
            long elapsedMs = SystemClock.elapsedRealtime() - t0;
            logInputView("attach", detach.parentType, detach.state, elapsedMs, "setInputView");
        }
        super.setInputView(view);
    }

    private void logInputView(String action, String parentType, String detachState,
                              long elapsedMs, String reason) {
        if (!DebugLog.isEnabled()) return;
        DebugLog.session("ime.input_view action=" + action
                + " parent=" + parentType
                + " detach=" + detachState
                + " elapsed_ms=" + elapsedMs
                + " reason=" + reason);
        DebugMetrics.increment("ime.input_view.action." + action);
        DebugMetrics.observe("ime.input_view_ms", elapsedMs);
        if (ImeInputViewAttachment.STATE_REMOVED.equals(detachState)) {
            DebugMetrics.increment("ime.input_view.detach");
        } else if (ImeInputViewAttachment.STATE_FAILED.equals(detachState)) {
            DebugMetrics.increment("ime.input_view.detach_failed");
        }
    }

    private void applyOneHandedWindowBackground() {
        if (keyboardView == null) return;
        windowChrome.applyOneHandedBackground(!"off".equals(keyboardView.oneHandedSide()));
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        updateNavigationBarInset();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (keyboardView != null) keyboardView.applySystemThemeResolution();
        updateNavigationBarInset();
    }

    private void updateNavigationBarInset() {
        windowChrome.updateNavigationBarInset(keyboardView);
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        updateEditorInfo(attribute, "onStartInput", restarting);
        fieldSession.onStartInput(restarting);
        textMirror.resetForNewInput();
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        updateEditorInfo(info, "onStartInputView", restarting);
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
            } catch (RuntimeException ex) {
                if (DebugLog.isEnabled()) DebugMetrics.increment("exception.cursor_caps");
                DebugLog.w("betterkb.ime", "cursor caps failed", ex);
            }
        }
        int imeOptions = info == null ? 0 : info.imeOptions;
        boolean newField = fieldSession.consumeNewField();
        String modeBefore = keyboardView.isReady() ? keyboardView.engine().mode() : "pending";
        if (DebugLog.isEnabled()) {
            DebugLog.session("ime.start_input type=" + inputType + " caps=" + caps
                    + " options=" + imeOptions + " restarting=" + restarting
                    + " new_field=" + newField + " mode_before=" + modeBefore);
            DebugMetrics.increment(newField
                    ? "ime.start_input.new_field" : "ime.start_input.same_field");
        }
        keyboardView.setInput(inputType, caps, imeOptions, newField);
        if (ic != null) {
            String text = textMirror.readFieldText(ic);
            textMirror.beginField(text);
            keyboardView.resetText(text);
        }
        keyboardView.syncFromEngine();
    }

    @Override
    public void onFinishInput() {
        super.onFinishInput();
        DebugLog.session("ime.finish_input");
        fieldSession.onFinishInput();
        updateEditorInfo(null, "onFinishInput", false);
        textMirror.finishInput();
        if (keyboardView != null && keyboardView.engine() != null) {
            keyboardView.engine().flushState();
        }
    }

    private void updateEditorInfo(EditorInfo info, String phase, boolean restarting) {
        EditorInfoSnapshot snapshot = info == null ? null : new EditorInfoSnapshot(
                info.inputType,
                info.imeOptions,
                info.actionId,
                info.actionLabel == null ? "" : info.actionLabel.toString(),
                info.packageName);
        inputSnapshot = snapshot;
        if (keyboardView != null) keyboardView.setEditorInfoSnapshot(snapshot);
        if (DebugLog.isEnabled()) {
            DebugLog.session("ime.editor_info phase=" + phase
                    + " input_type=" + (snapshot == null ? 0 : snapshot.inputType)
                    + " ime_options=" + (snapshot == null ? 0 : snapshot.imeOptions)
                    + " action_id=" + (snapshot == null ? 0 : snapshot.actionId)
                    + " has_action_label=" + (snapshot != null && snapshot.hasActionLabel())
                    + " multiline=" + (snapshot != null && snapshot.multiline())
                    + " no_enter_action=" + (snapshot != null && snapshot.noEnterAction())
                    + " package=" + (snapshot == null || snapshot.packageName.isEmpty()
                    ? "none" : snapshot.packageName)
                    + " restarting=" + restarting);
        }
    }

    private void dispatchEnter(EnterKeyAction.Decision decision) {
        EnterKeyAction.Decision actual = decision == null
                ? EnterKeyAction.noEditorInfo() : decision;
        EnterKeyDispatcher.Result result =
                EnterKeyDispatcher.dispatch(getCurrentInputConnection(), actual);
        if (DebugLog.isEnabled()) logEnter(actual, result);
    }

    private void logEnter(EnterKeyAction.Decision decision, EnterKeyDispatcher.Result result) {
        EditorInfoSnapshot snapshot = inputSnapshot;
        String line = "enter.action=" + enterKindName(decision.kind)
                + " reason=" + decision.reason
                + " outcome=" + result.outcome()
                + " input_type=" + (snapshot == null ? 0 : snapshot.inputType)
                + " ime_options=" + (snapshot == null ? 0 : snapshot.imeOptions)
                + " action_id=" + decision.actionId
                + " field_action_id=" + (snapshot == null ? 0 : snapshot.actionId)
                + " multiline=" + (snapshot != null && snapshot.multiline())
                + " no_enter_action=" + (snapshot != null && snapshot.noEnterAction())
                + " has_action_label=" + (snapshot != null && snapshot.hasActionLabel())
                + " fallback=" + result.fallback
                + " key_down=" + result.keyEventDownSent
                + " key_up=" + result.keyEventUpSent
                + (result.exception == null ? "" : " exception=" + result.exception)
                + " package=" + (snapshot == null || snapshot.packageName.isEmpty()
                ? "none" : snapshot.packageName);
        DebugLog.i("betterkb.enter", line);
        DebugMetrics.increment("enter.action." + enterKindName(decision.kind));
        if (result.fallback) DebugMetrics.increment("enter.fallback");
        if (result.exception != null) DebugMetrics.increment("enter.exception");
    }

    private static String enterKindName(EnterKeyAction.Kind kind) {
        switch (kind) {
            case NEWLINE:
                return "newline";
            case EDITOR_ACTION:
                return "editor_action";
            case KEY_EVENT:
                return "key_event";
            default:
                return "unknown";
        }
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                candidatesStart, candidatesEnd);
        if (keyboardView == null) return;
        String changed = textMirror.handleSelection(newSelStart, newSelEnd,
                getCurrentInputConnection());
        if (changed != null) keyboardView.resetText(changed);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        Engine e = keyboardView != null ? keyboardView.engine() : null;
        if (e == null) e = EngineHolder.peek();
        if (e != null && e.isOpen()) {
            e.trimMemory();
            if (level >= TRIM_MEMORY_COMPLETE) e.flushStateAsync();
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
        destroyed = true;
        MAIN.removeCallbacks(profileReloadRunnable);
        DebugLog.session("ime.destroy");
        if (INSTANCE != null && INSTANCE.get() == this) INSTANCE = null;
        if (clipboardWatcher != null) {
            clipboardWatcher.stop();
            clipboardWatcher = null;
        }
        if (keyboardView != null) {
            ImeInputViewAttachment.detach(keyboardView);
            keyboardView.release();
            keyboardView = null;
        }
        super.onDestroy();
    }
}
