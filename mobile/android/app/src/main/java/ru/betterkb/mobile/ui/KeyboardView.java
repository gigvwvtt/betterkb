package ru.betterkb.mobile.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.input.EditorInfoSnapshot;
import ru.betterkb.mobile.input.EnterKeyAction;
import ru.betterkb.mobile.input.FlickGesture;
import ru.betterkb.mobile.panels.ClipboardPanel;
import ru.betterkb.mobile.panels.EditorPanel;
import ru.betterkb.mobile.panels.EmojiPanel;
import ru.betterkb.mobile.panels.PanelHost;
import ru.betterkb.mobile.panels.PanelMode;
import ru.betterkb.mobile.panels.QuickActionsPanel;
import ru.betterkb.mobile.panels.SnippetsPanel;
import ru.betterkb.mobile.panels.ThemePickerPanel;
import ru.betterkb.mobile.input.PunctuationCycle;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.settings.StripMotionSettings;
import ru.betterkb.mobile.theme.ThemeCycle;
import ru.betterkb.mobile.theme.ThemeResolver;

import java.util.List;

/**
 * Draws the betterkb keyboard (toolbar, candidate strip, keys, accent popup)
 * and routes taps, long-press accents and swipes to the Blood engine.
 * Uses bundled open fonts/icons and theme color roles.
 */
public class KeyboardView extends View implements PanelHost, KeyboardTouchRouter.Host {
    public interface Listener {
        void onTextChanged(String text);
        default void onOpenSettings() {}
        default void onOpenLauncher() {}
        default void onOpenThemes() {}
        default void onThemeChanged(Engine.Theme theme) {}
        default void onSelectionChanged(int start, int end) {}
        default void onEnterAction(EnterKeyAction.Decision decision) {}
        default void onHideKeyboard() {}
        default void onOneHandedChanged() {}
    }

    private static final String TAG = DebugLog.PERF_TAG;

    private static void logPerf(String message) {
        DebugLog.d(TAG, message);
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private final float toolbarH;
    private final float stripH;
    private final KeyboardCanvas kit;
    private final KeyboardFeedback feedback;
    private final KeyboardAccessibility accessibility;
    private final CandidateStrip candidateStrip;
    private final KeyPainter keyPainter;
    private final KeyboardTouchRouter router;
    private final KeyboardRenderer renderer;
    private final EmojiPanel emojiPanel;
    private final ClipboardPanel clipboardPanel;
    private final EditorPanel editorPanel;
    private final SnippetsPanel snippetsPanel;
    private final ThemePickerPanel themePickerPanel;
    private final QuickActionsPanel quickActions;
    private final StripTransition stripTransition = new StripTransition();
    private Runnable stripAnimTick;
    private PanelMode panelMode = PanelMode.LETTERS;
    private final int touchSlop;

    private Engine engine;
    private boolean starting;
    private int attachGeneration;
    private Listener listener;
    private String lastText = "";
    private String lastLayoutKey = "";
    private String lastThemeKey = "";
    private int themeIndex = 0;
    private static final long EMOJI_SEARCH_DEBOUNCE_MS = 0L;

    private Dialog activePopover;

    private boolean boxedKeys = false;
    private boolean transparentKeys = false;
    private boolean keyHintsEnabled = KeyHints.DEFAULT;
    private String keyTextSize = KeyboardTextSize.ADAPTIVE;
    private int bottomInset = 0;
    private final PunctuationCycle punctuation = new PunctuationCycle();
    private String spaceLabelMode = "layout";
    private String oneHandedSide = "off";
    private String sizeKey = "M";
    private float sizeScale = 1f;
    private boolean hasPendingInput = false;
    private int pendingInputType = 0;
    private int pendingCapsMode = 0;
    private int pendingImeOptions = 0;
    private boolean pendingInputNewField = false;
    private boolean hasPendingText = false;
    private String pendingText = "";
    private String pendingLanguage = "";
    private EditorInfoSnapshot editorInfoSnapshot;
    private Runnable candidatesListener;

    public KeyboardView(Context context) {
        this(context, null);
    }

    public KeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        kit = new KeyboardCanvas(context);
        feedback = new KeyboardFeedback(this, context);
        accessibility = new KeyboardAccessibility(this, context);
        candidateStrip = new CandidateStrip(this);
        keyPainter = new KeyPainter(kit);
        emojiPanel = new EmojiPanel(this);
        clipboardPanel = new ClipboardPanel(this);
        editorPanel = new EditorPanel(this);
        snippetsPanel = new SnippetsPanel(this);
        themePickerPanel = new ThemePickerPanel(this);
        quickActions = new QuickActionsPanel(this);
        toolbarH = 0f;
        stripH = 30f * kit.density;
        stripAnimTick = () -> {
            long now = SystemClock.uptimeMillis();
            boolean layoutChanged = stripTransition.update(now);
            if (layoutChanged) {
                requestLayout();
                logStripTransition("collapse", false, stripTransition.layoutVisible(), false);
            }
            invalidate();
            if (stripTransition.animating(now)) {
                removeCallbacks(stripAnimTick);
                postDelayed(stripAnimTick, Math.max(1L, stripTransition.remainingMs(now)));
                postInvalidateOnAnimation();
            }
        };
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription(context.getString(R.string.keyboard_content_description));
        SharedPreferences prefs = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        boxedKeys = prefs.getBoolean("boxed_keys", false);
        transparentKeys = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        keyHintsEnabled = KeyHints.normalize(prefs.getBoolean(
                KeyHints.PREFS_KEY, KeyHints.DEFAULT));
        keyTextSize = KeyboardTextSize.normalize(prefs.getString(
                KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        StripMotionSettings.Values stripMotion = loadStripMotion(prefs);
        stripTransition.configure(SystemClock.uptimeMillis(), stripMotion.durationMs,
                stripMotion.slideDp, stripMotion.easePercent);
        oneHandedSide = normalizeOneHandedSide(prefs.getString("one_handed_side", "off"));
        sizeKey = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        sizeScale = KeyboardSize.factor(sizeKey);
        String savedLabel = prefs.getString("space_label", "layout");
        if ("app".equals(savedLabel) || "off".equals(savedLabel)) spaceLabelMode = savedLabel;
        router = new KeyboardTouchRouter(this);
        renderer = new KeyboardRenderer(this);
    }

    public String spaceLabelMode() {
        return spaceLabelMode;
    }

    public void setSpaceLabelMode(String mode) {
        String value = "app".equals(mode) || "off".equals(mode) ? mode : "layout";
        if (value.equals(spaceLabelMode)) return;
        String old = spaceLabelMode;
        spaceLabelMode = value;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("space_label", spaceLabelMode).apply();
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.space_label.change");
            DebugLog.i("betterkb.state", "ev=space_label.change from=" + old + " to=" + spaceLabelMode);
        }
        invalidate();
    }

    public String keyboardSize() {
        return sizeKey;
    }

    public void setKeyboardSize(String key) {
        String normalized = KeyboardSize.normalize(key);
        if (normalized.equals(sizeKey)) return;
        String old = sizeKey;
        sizeKey = normalized;
        sizeScale = KeyboardSize.factor(sizeKey);
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("keyboard_size", sizeKey).apply();
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.layout_size.change");
            DebugLog.i("betterkb.state", "ev=layout.size.change from=" + old + " to=" + sizeKey);
        }
        requestLayout();
                invalidate();
    }

    public boolean transparentKeys() {
        return transparentKeys;
    }

    public void setTransparentKeys(boolean enabled) {
        boolean old = transparentKeys;
        transparentKeys = enabled;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putBoolean(KeySurfaceStyle.PREFS_KEY, enabled).apply();
        if (enabled == old) return;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.transparent_keys.change");
            DebugLog.i("betterkb.state", "ev=transparent_keys.change transparent_keys="
                    + enabled + " from=" + old);
        }
        invalidate();
    }

    public boolean keyHintsEnabled() {
        return keyHintsEnabled;
    }

    public void setKeyHintsEnabled(boolean enabled) {
        boolean normalized = KeyHints.normalize(enabled);
        boolean old = keyHintsEnabled;
        keyHintsEnabled = normalized;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putBoolean(KeyHints.PREFS_KEY, normalized).apply();
        if (normalized == old) return;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.key_hints.change");
            DebugLog.i("betterkb.state", "ev=key_hints.change key_hints="
                    + normalized + " from=" + old);
        }
        invalidate();
    }

    public String keyTextSize() {
        return keyTextSize;
    }

    public void setKeyTextSize(String key) {
        String normalized = KeyboardTextSize.normalize(key);
        String old = keyTextSize;
        keyTextSize = normalized;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString(KeyboardTextSize.PREFS_KEY, normalized).apply();
        if (normalized.equals(old)) return;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.key_text_size.change");
            DebugLog.i("betterkb.state", "ev=key_text_size.change key_text_size="
                    + normalized + " from=" + old);
        }
        invalidate();
    }

    public int stripAnimationDurationMs() {
        return (int) stripTransition.durationMs();
    }

    public int stripAnimationSlideDp() {
        return stripTransition.slideDp();
    }

    public int stripAnimationEasePercent() {
        return stripTransition.easePercent();
    }

    public void setStripMotion(int durationMs, int slideDp, int easePercent) {
        StripMotionSettings.Values values = StripMotionSettings.normalize(
                durationMs, slideDp, easePercent);
        int oldDuration = stripAnimationDurationMs();
        int oldSlide = stripAnimationSlideDp();
        int oldEase = stripAnimationEasePercent();
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit()
                .putInt(StripMotionSettings.DURATION_KEY, values.durationMs)
                .putInt(StripMotionSettings.SLIDE_KEY, values.slideDp)
                .putInt(StripMotionSettings.EASE_KEY, values.easePercent)
                .apply();
        if (oldDuration == values.durationMs && oldSlide == values.slideDp
                && oldEase == values.easePercent) {
            return;
        }
        stripTransition.configure(SystemClock.uptimeMillis(), values.durationMs,
                values.slideDp, values.easePercent);
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.strip_motion.change");
            DebugLog.i("betterkb.state", "ev=strip.motion.change gate=settings"
                    + " duration_ms=" + values.durationMs + " slide_dp=" + values.slideDp
                    + " ease_pct=" + values.easePercent
                    + " from_duration_ms=" + oldDuration
                    + " from_slide_dp=" + oldSlide
                    + " from_ease_pct=" + oldEase);
        }
        refreshStripTransition();
        invalidate();
    }

    private static StripMotionSettings.Values loadStripMotion(SharedPreferences prefs) {
        return StripMotionSettings.normalize(
                prefs.getInt(StripMotionSettings.DURATION_KEY,
                        StripMotionSettings.DEFAULT_DURATION_MS),
                prefs.getInt(StripMotionSettings.SLIDE_KEY,
                        StripMotionSettings.DEFAULT_SLIDE_DP),
                prefs.getInt(StripMotionSettings.EASE_KEY,
                        StripMotionSettings.DEFAULT_EASE_PERCENT));
    }

    private void reloadStripMotion(SharedPreferences prefs, long now) {
        StripMotionSettings.Values values = loadStripMotion(prefs);
        int oldDuration = stripAnimationDurationMs();
        int oldSlide = stripAnimationSlideDp();
        int oldEase = stripAnimationEasePercent();
        boolean changed = oldDuration != values.durationMs || oldSlide != values.slideDp
                || oldEase != values.easePercent;
        stripTransition.configure(now, values.durationMs, values.slideDp, values.easePercent);
        if (!changed || !DebugLog.isEnabled()) return;
        DebugMetrics.increment("state.strip_motion.reload");
        DebugLog.i("betterkb.state", "ev=strip.motion.change gate=reload"
                + " duration_ms=" + values.durationMs + " slide_dp=" + values.slideDp
                + " ease_pct=" + values.easePercent
                + " from_duration_ms=" + oldDuration
                + " from_slide_dp=" + oldSlide
                + " from_ease_pct=" + oldEase);
    }

    private static String normalizeOneHandedSide(String side) {
        return "left".equals(side) || "right".equals(side) ? side : "off";
    }

    private String effectiveOneHandedSide() {
        if ("off".equals(oneHandedSide)) return "off";
        return normalizeOneHandedSide(oneHandedSide);
    }

    public String oneHandedSide() {
        return effectiveOneHandedSide();
    }

    public void setOneHandedSide(String side) {
        String value = normalizeOneHandedSide(side);
        String old = oneHandedSide;
        oneHandedSide = value;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("one_handed_side", value).apply();
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.one_handed.change");
            DebugLog.i("betterkb.state", "ev=one_handed.change from=" + old + " to=" + value);
        }
        router.resetTouch();
        reloadFromState();
        requestLayout();
        invalidate();
        notifyOneHandedChanged();
    }

    private void notifyOneHandedChanged() {
        if (listener != null) listener.onOneHandedChanged();
    }

    public void setBottomInset(int px) {
        int value = Math.max(0, px);
        if (value == bottomInset) return;
        bottomInset = value;
        requestLayout();
        invalidate();
    }

    public void setFeedback(boolean sound, boolean vibrate) {
        feedback.setFeedback(getContext(), sound, vibrate);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return router != null && router.onTouchEvent(event);
    }

    private void loadQuickActions() {
        quickActions.load(getContext());
    }



    public boolean soundEnabled() { return feedback.soundEnabled(); }
    public boolean vibrateEnabled() { return feedback.vibrateEnabled(); }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void start() {
        start("");
    }

    public void start(String dataDir) {
        if (engine != null || starting) return;
        starting = true;
        final int generation = ++attachGeneration;
        Engine ready = EngineHolder.peek();
        if (ready != null) {
            attachEngine(ready, generation);
            return;
        }
        EngineHolder.whenReady(getContext(), readyEngine -> attachEngine(readyEngine, generation));
    }

    private void attachEngine(Engine ready, int generation) {
        if (generation != attachGeneration) return;
        starting = false;
        if (engine != null || ready == null || !ready.isOpen()) return;
        engine = ready;
        feedback.setEngine(engine);
        {
            candidatesListener = () -> {
                if (!isReady()) return;
                updateAccessibilitySummary();
                refreshStripTransition();
            };
            engine.addOnCandidatesRefreshed(candidatesListener);
            SharedPreferences prefs = getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
            oneHandedSide = normalizeOneHandedSide(prefs.getString("one_handed_side", "off"));
            sizeKey = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
            sizeScale = KeyboardSize.factor(sizeKey);
            boxedKeys = prefs.getBoolean("boxed_keys", false);
            transparentKeys = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
            keyHintsEnabled = KeyHints.normalize(prefs.getBoolean(
                    KeyHints.PREFS_KEY, KeyHints.DEFAULT));
            keyTextSize = KeyboardTextSize.normalize(prefs.getString(
                    KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
            reloadStripMotion(prefs, SystemClock.uptimeMillis());
            String savedLang = prefs.getString("language", "");
            if (!savedLang.isEmpty() && !savedLang.equals(engine.lang())) {
                engine.setLanguage(savedLang);
            }
            String saved = prefs.getString("theme", "");
            String currentTheme = engine.theme().key;
            if (saved.isEmpty()) {
                engine.setTheme("fresh");
                rememberThemeKey("fresh");
            } else {
                String requested = ThemeResolver.resolveRequestedKey(saved, isNightMode());
                if (!requested.equals(currentTheme) && !engine.setTheme(requested)) {
                    engine.setTheme("fresh");
                    rememberThemeKey("fresh");
                }
            }
            if (hasPendingInput) {
                engine.setInput(pendingInputType, pendingCapsMode, pendingImeOptions,
                        pendingInputNewField);
                hasPendingInput = false;
                pendingInputNewField = false;
            }
            if (!pendingLanguage.isEmpty() && !pendingLanguage.equals(engine.lang())) {
                engine.setLanguage(pendingLanguage);
            }
            pendingLanguage = "";
            if (hasPendingText) {
                engine.setText(pendingText);
                hasPendingText = false;
            }
            loadQuickActions();
            lastText = engine.text();
            lastLayoutKey = engine.layoutKey();
            refreshStripTransition();
            requestLayout();
            invalidate();
            notifyOneHandedChanged();
            if (DebugLog.isEnabled()) logPerf("keyboard ready " + engine.layout().keys.size() + " keys");
            lastThemeKey = engine.theme().key;
            if (listener != null) listener.onThemeChanged(engine.theme());
        }
    }

    public boolean isReady() {
        return engine != null && engine.isOpen();
    }

    @Override
    public Context context() {
        return getContext();
    }

    @Override
    public KeyboardCanvas canvas() {
        return kit;
    }

    @Override
    public PanelMode panelMode() {
        return panelMode;
    }

    @Override
    public float stripHeight() {
        return stripTransition.layoutVisible() ? stripH : 0f;
    }

    float stripAlpha() {
        return stripTransition.alpha(SystemClock.uptimeMillis());
    }

    float stripSlideOffset() {
        long now = SystemClock.uptimeMillis();
        return stripTransition.slideOffsetPx(now, kit.density);
    }

    void onFeedbackEnded() {
        refreshStripTransition();
    }

    private boolean stripTargetVisible() {
        if (!isReady()) return false;
        boolean hasCandidates = !engine.text().isEmpty() && !engine.candidates().isEmpty();
        return CandidateStripVisibility.shouldShow(panelMode, hasCandidates,
                engine.hasContextFix(), renderer.hasVisibleFeedback(SystemClock.uptimeMillis()),
                emojiPanel.searchAvailable());
    }

    private void logStripTransition(String gate, boolean target, boolean layout,
                                    boolean interrupted) {
        if (!DebugLog.isEnabled()) return;
        DebugMetrics.increment("ui.strip." + gate);
        DebugLog.d("betterkb.ui", "ev=strip.transition gate=" + gate
                + " target=" + (target ? "show" : "hide")
                + " layout=" + (layout ? "expanded" : "collapsed")
                + " duration_ms=" + stripTransition.durationMs()
                + " slide_dp=" + stripTransition.slideDp()
                + " ease_pct=" + stripTransition.easePercent()
                + " interrupted=" + (interrupted ? 1 : 0));
    }

    void refreshStripTransition() {
        long now = SystemClock.uptimeMillis();
        boolean beforeTarget = stripTransition.targetVisible();
        boolean wasAnimating = stripTransition.animating(now);
        boolean layoutChanged = stripTransition.setTarget(stripTargetVisible(), now);
        boolean targetChanged = beforeTarget != stripTransition.targetVisible();
        if (DebugLog.isEnabled() && (targetChanged || layoutChanged)) {
            logStripTransition("target", stripTransition.targetVisible(),
                    stripTransition.layoutVisible(), wasAnimating && targetChanged);
        }
        removeCallbacks(stripAnimTick);
        if (stripTransition.animating(now)) {
            postDelayed(stripAnimTick, Math.max(1L, stripTransition.remainingMs(now)));
            postInvalidateOnAnimation();
        }
        if (layoutChanged) requestLayout();
        invalidate();
    }

    @Override
    public int touchSlop() {
        return touchSlop;
    }

    @Override
    public void announce(String text) {
        announceForAccessibility(text);
    }

    @Override
    public float density() {
        return kit.density;
    }

    @Override
    public float toolbarHeight() {
        return toolbarH;
    }

    @Override
    public int viewHeight() {
        return getHeight();
    }

    @Override
    public CandidateStrip candidateStrip() {
        return candidateStrip;
    }

    @Override
    public EmojiPanel emojiPanel() {
        return emojiPanel;
    }

    @Override
    public ClipboardPanel clipboardPanel() {
        return clipboardPanel;
    }

    public EditorPanel editorPanel() {
        return editorPanel;
    }

    @Override
    public SnippetsPanel snippetsPanel() {
        return snippetsPanel;
    }

    @Override
    public ThemePickerPanel themePickerPanel() {
        return themePickerPanel;
    }

    @Override
    public QuickActionsPanel quickActions() {
        return quickActions;
    }

    @Override
    public KeyboardFeedback keyboardFeedback() {
        return feedback;
    }

    @Override
    public PunctuationCycle punctuation() {
        return punctuation;
    }

    KeyboardTouchRouter router() {
        return router;
    }

    KeyPainter keyPainter() {
        return keyPainter;
    }

    boolean boxedKeys() {
        return boxedKeys;
    }

    float sizeScale() {
        return sizeScale;
    }

    @Override
    public void longPressHaptic() {
        if (feedback.vibrateEnabled() && !feedback.hapticTicksOn()) {
            try {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } catch (Exception ex) {
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("exception.haptic");
                    DebugLog.w("betterkb.ui", "ev=exception.haptic", ex);
                }
            }
        }
    }

    @Override
    public void showCandidatePopover(String word) {
        if (!isReady()) return;
        engine.expandCandidates();
        invalidate();
        UiDialogs.showCandidatePopover(getContext(), this, word);
    }

    @Override
    public void openSettingsMenu() {
        if (listener != null) listener.onOpenSettings();
    }

    @Override
    public void hideKeyboard() {
        if (listener != null) listener.onHideKeyboard();
    }

    /** Re-reads persisted font and icon style preferences without recreating the view. */
    public void reloadAppearance() {
        kit.reloadFont(getContext());
        kit.reloadIconStyle(getContext());
        invalidate();
    }

    public void reloadFromState() {
        if (!isReady()) return;
        SharedPreferences prefs = getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        sizeKey = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        sizeScale = KeyboardSize.factor(sizeKey);
        oneHandedSide = normalizeOneHandedSide(prefs.getString("one_handed_side", "off"));
        String savedLabel = prefs.getString("space_label", "layout");
        spaceLabelMode = ("app".equals(savedLabel) || "off".equals(savedLabel)) ? savedLabel : "layout";
        feedback.reload(getContext());
        boolean oldBoxed = boxedKeys;
        boolean oldTransparent = transparentKeys;
        boolean oldKeyHints = keyHintsEnabled;
        String oldKeyTextSize = keyTextSize;
        boxedKeys = prefs.getBoolean("boxed_keys", false);
        transparentKeys = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        keyHintsEnabled = KeyHints.normalize(prefs.getBoolean(
                KeyHints.PREFS_KEY, KeyHints.DEFAULT));
        keyTextSize = KeyboardTextSize.normalize(prefs.getString(
                KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        reloadStripMotion(prefs, SystemClock.uptimeMillis());
        if (DebugLog.isEnabled() && boxedKeys != oldBoxed) {
            DebugMetrics.increment("state.boxed_keys.reload");
            DebugLog.i("betterkb.state", "ev=boxed_keys.reload boxed_keys=" + boxedKeys);
        }
        if (DebugLog.isEnabled() && transparentKeys != oldTransparent) {
            DebugMetrics.increment("state.transparent_keys.reload");
            DebugLog.i("betterkb.state", "ev=transparent_keys.reload transparent_keys="
                    + transparentKeys + " from=" + oldTransparent);
        }
        if (DebugLog.isEnabled() && keyHintsEnabled != oldKeyHints) {
            DebugMetrics.increment("state.key_hints.reload");
            DebugLog.i("betterkb.state", "ev=key_hints.reload key_hints="
                    + keyHintsEnabled + " from=" + oldKeyHints);
        }
        if (DebugLog.isEnabled() && !keyTextSize.equals(oldKeyTextSize)) {
            DebugMetrics.increment("state.key_text_size.reload");
            DebugLog.i("betterkb.state", "ev=key_text_size.reload key_text_size="
                    + keyTextSize + " from=" + oldKeyTextSize);
        }
        kit.reloadFont(getContext());
        kit.reloadIconStyle(getContext());
        String savedTheme = prefs.getString("theme", "");
        if (!savedTheme.isEmpty()) {
            String requested = ThemeResolver.resolveRequestedKey(savedTheme, isNightMode());
            if (!requested.equals(engine.theme().key)) {
                if (!engine.setTheme(requested)) {
                    engine.setTheme("fresh");
                    rememberThemeKey("fresh");
                }
            }
        }
        String savedLang = prefs.getString("language", "");
        if (!savedLang.isEmpty() && !savedLang.equals(engine.lang())) {
            engine.setLanguage(savedLang);
        }
        loadQuickActions();
        emojiPanel.onReloadFromState();
        lastText = engine.text();
        lastLayoutKey = engine.layoutKey();
        refreshStripTransition();
        requestLayout();
        invalidate();
        notifyOneHandedChanged();
        String themeKey = engine.theme().key;
        if (!themeKey.equals(lastThemeKey)) {
            lastThemeKey = themeKey;
            if (listener != null) listener.onThemeChanged(engine.theme());
        }
    }

    public Engine engine() {
        return engine;
    }

    public void release() {
        attachGeneration++;
        starting = false;
        router.cancelAllPending();
        dismissPopover();
        removeCallbacks(stripAnimTick);
        stripTransition.reset();
        if (engine != null && candidatesListener != null) {
            engine.removeOnCandidatesRefreshed(candidatesListener);
        }
        candidatesListener = null;
        feedback.setEngine(null);
        engine = null;
    }

    public void attachPopover(Dialog dialog) {
        if (dialog == null) {
            dismissPopover();
            return;
        }
        if (activePopover != null && activePopover != dialog) activePopover.dismiss();
        activePopover = dialog;
        dialog.setOnDismissListener(d -> {
            if (activePopover == dialog) activePopover = null;
        });
    }

    public void dismissPopover() {
        Dialog dialog = activePopover;
        activePopover = null;
        if (dialog != null) dialog.dismiss();
    }

    public boolean chooseCandidateText(String text) {
        if (!isReady() || text == null || text.isEmpty()) return false;
        if (!engine.chooseText(text)) return false;
        afterChange();
        return true;
    }

    /** External text reset (IME field sync or demo EditText change) without a listener callback. */
    public void resetText(String value) {
        String v = value == null ? "" : value;
        if (!isReady()) {
            hasPendingText = true;
            pendingText = v;
            return;
        }
        engine.setText(v);
        lastText = engine.text();
        refreshStripTransition();
    }

    public void setLanguage(String code) {
        if (code == null || code.isEmpty()) return;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("language", code).apply();
        if (!isReady()) {
            pendingLanguage = code;
            return;
        }
        if (!code.equals(engine.lang())) {
            String old = engine.lang();
            engine.setLanguage(code);
            lastText = engine.text();
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("state.language.change");
                DebugLog.i("betterkb.state", "ev=language.change from=" + old + " to=" + code);
            }
            refreshStripTransition();
        }
    }

    public String rememberedLanguage() {
        return getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("language", "");
    }

    public void toggleLanguage() {
        if (!isReady()) return;
        String old = engine.lang();
        if (engine.toggleLanguage()) {
            getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                    .edit().putString("language", engine.lang()).apply();
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("state.language.change");
                DebugLog.i("betterkb.state", "ev=language.change from=" + old + " to=" + engine.lang());
            }
            afterChange();
        }
    }

    public String cycleTheme() {
        if (!isReady()) return "";
        List<Engine.Theme> list = engine.themes();
        String saved = savedThemePreference();
        String current = ThemeResolver.isSystem(saved) ? ThemeResolver.SYSTEM_KEY : engine.theme().key;
        String displayName;
        String result = "applied";
        Engine.Theme next = ThemeCycle.next(list, current);
        if (next == null) {
            result = "fallback";
            engine.setTheme("Fresh");
            rememberThemeKey(engine.theme().key);
            displayName = engine.theme().name;
        } else {
            String resolved = ThemeResolver.resolveRequestedKey(next.key, isNightMode());
            boolean ok = engine.setTheme(resolved);
            if (!ok && !resolved.equals(next.key)) ok = engine.setTheme(next.key);
            if (!ok) {
                result = "fallback";
                engine.setTheme("Fresh");
                rememberThemeKey(engine.theme().key);
            } else {
                rememberThemeKey(ThemeResolver.storedPreference(next.key, engine.theme().key));
            }
            displayName = ThemeResolver.isSystem(next.key)
                    ? getContext().getString(R.string.theme_system_name)
                    : engine.theme().name;
        }
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("state.theme.change");
            DebugLog.i("betterkb.state", "ev=theme.change from=" + current
                    + " to=" + engine.theme().key + " source=cycle"
                    + " result=" + result + " themes=" + list.size());
        }
        invalidate();
        lastThemeKey = engine.theme().key;
        if (listener != null) listener.onThemeChanged(engine.theme());
        return displayName == null ? "" : displayName;
    }

    @Override
    public boolean setTheme(String keyOrName) {
        if (!isReady()) return false;
        String old = engine.theme().key;
        boolean requestSystem = ThemeResolver.isSystem(keyOrName);
        String requested = ThemeResolver.resolveRequestedKey(keyOrName, isNightMode());
        boolean ok = engine.setTheme(requested);
        if (ok) {
            rememberThemeKey(requestSystem ? ThemeResolver.SYSTEM_KEY : engine.theme().key);
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("state.theme.change");
                DebugLog.i("betterkb.state", "ev=theme.change from=" + old + " to=" + engine.theme().key);
            }
            lastThemeKey = engine.theme().key;
            if (listener != null) listener.onThemeChanged(engine.theme());
            invalidate();
        }
        return ok;
    }

    private SharedPreferences uiPrefs() {
        return getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
    }

    private boolean isNightMode() {
        return ThemeResolver.isNightMode(getResources().getConfiguration().uiMode);
    }

    private String savedThemePreference() {
        return uiPrefs().getString("theme", "");
    }

    private void rememberThemeKey(String key) {
        uiPrefs().edit().putString("theme", key).apply();
    }

    private void rememberTheme() {
        rememberThemeKey(engine.theme().key);
    }

    /** Re-resolves a persisted System choice after a configuration change. */
    public boolean applySystemThemeResolution() {
        if (!isReady()) return false;
        if (!ThemeResolver.isSystem(savedThemePreference())) return false;
        String target = ThemeResolver.resolveSystemKey(isNightMode());
        if (target.equals(engine.theme().key)) return false;
        boolean ok = engine.setTheme(target);
        if (ok) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("state.theme.change");
                DebugLog.i("betterkb.state", "ev=theme.system from=" + lastThemeKey + " to=" + target);
            }
            lastThemeKey = engine.theme().key;
            if (listener != null) listener.onThemeChanged(engine.theme());
            invalidate();
        }
        return ok;
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applySystemThemeResolution();
    }

    public String themeName() {
        if (!isReady()) return "";
        if (ThemeResolver.isSystem(savedThemePreference())) {
            return getContext().getString(R.string.theme_system_name);
        }
        return engine.theme().name;
    }

    public void syncFromEngine() {
        afterChange();
        invalidate();
    }

    public void toggleIncognito() {
        if (!isReady()) return;
        boolean on = !engine.incognito();
        if (engine.setIncognito(on)) {
            showFeedback(getContext().getString(on
                    ? R.string.feedback_incognito_on : R.string.feedback_incognito_off));
            updateAccessibilitySummary();
            invalidate();
        }
    }

    public void insertText(String value) {
        if (!isReady()) return;
        if (engine.insertText(value)) afterChange();
    }

    public void rememberClip(String value) {
        if (isReady() && !engine.incognito()) engine.rememberClip(value);
    }

    public void setClipboardText(String value) {
        if (isReady()) engine.setClipboardText(value);
    }

    public void setInput(int inputType, int capsMode, int imeOptions) {
        setInput(inputType, capsMode, imeOptions, false);
    }

    public void setInput(int inputType, int capsMode, int imeOptions, boolean newField) {
        if (!isReady()) {
            hasPendingInput = true;
            pendingInputType = inputType;
            pendingCapsMode = capsMode;
            pendingImeOptions = imeOptions;
            pendingInputNewField = pendingInputNewField || newField;
            return;
        }
        engine.setInput(inputType, capsMode, imeOptions, newField);
        syncFromEngine();
    }

    public void setEditorInfoSnapshot(EditorInfoSnapshot snapshot) {
        editorInfoSnapshot = snapshot;
    }

    @Override
    public EnterKeyAction.Decision enterDecision() {
        EditorInfoSnapshot snapshot = editorInfoSnapshot;
        return snapshot == null
                ? EnterKeyAction.noEditorInfo() : snapshot.decision();
    }

    @Override
    public void dispatchEnter(EnterKeyAction.Decision decision) {
        if (listener != null) listener.onEnterAction(decision);
    }

    public void afterChange() {
        if (!isReady()) return;
        long t0 = System.nanoTime();
        String now = engine.text();
        String layoutKey = engine.layoutKey();
        if (!layoutKey.equals(lastLayoutKey)) {
            lastLayoutKey = layoutKey;
            requestLayout();
        }
        if (!now.equals(lastText)) {
            lastText = now;
            if (listener != null) listener.onTextChanged(now);
        }
        updateAccessibilitySummary();
        refreshStripTransition();
        long ms = elapsedMs(t0);
        if (DebugLog.isEnabled() && ms >= 4) logPerf("afterChange " + ms + "ms");
    }

    private void updateAccessibilitySummary() {
        accessibility.updateSummary(engine);
    }

    public boolean touchExplorationEnabled() {
        return accessibility.touchExplorationEnabled();
    }

    public void announceKey(Engine.Key key) {
        accessibility.announceKey(engine, key);
    }

    public void feedback() {
        feedback.feedback();
    }

    public void feedbackFor(Engine.Key key) {
        feedback.feedbackFor(key);
    }

    public void hapticCursorTick() {
        feedback.hapticCursorTick();
    }

    public void hapticGestureTick() {
        feedback.hapticGestureTick();
    }

    public void hapticLongPressTick() {
        feedback.hapticLongPressTick();
    }

    private float contentWidthFor(float viewWidth) {
        return KeyboardGeometry.contentWidth(viewWidth,
                !"off".equals(effectiveOneHandedSide()));
    }

    private float contentLeftFor(float viewWidth) {
        String side = effectiveOneHandedSide();
        return KeyboardGeometry.contentLeft(viewWidth, !"off".equals(side),
                "right".equals(side));
    }

    public float contentWidth() {
        return contentWidthFor(getWidth());
    }

    public float contentLeft() {
        return contentLeftFor(getWidth());
    }

    private boolean emojiSearchAvailable() {
        return emojiPanel.searchAvailable();
    }

    public boolean isEmojiSearchRowMode() {
        return emojiPanel.isSearchRowMode();
    }

    public boolean panelShowsLetterKeys() {
        return isEmojiSearchRowMode();
    }

    public float emojiRibbonHeight() {
        return 36f * kit.density;
    }

    float keyTopOffset() {
        return isEmojiSearchRowMode() ? emojiRibbonHeight() : 0f;
    }

    public float bottomRowTop() {
        return stripHeight() + keyTopOffset() + (420f - 56f) * yScale();
    }

    public boolean slideModifiersOn() {
        if (!isReady()) return false;
        Boolean value = engine.settings().get("slide_modifiers");
        return value == null || value;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        float h;
        if (isReady() && engine.layout().width > 0f) {
            h = KeyboardGeometry.keyboardHeight(
                    stripHeight(), engine.layout().height, contentWidthFor(w), sizeScale, bottomInset)
                    + (isEmojiSearchRowMode() ? emojiRibbonHeight() : 0f);
        } else {
            h = stripHeight() + 190f * kit.density * sizeScale + bottomInset;
        }
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int measuredH;
        if (heightMode == MeasureSpec.EXACTLY) {
            measuredH = MeasureSpec.getSize(heightMeasureSpec);
        } else if (heightMode == MeasureSpec.AT_MOST) {
            measuredH = Math.min((int) Math.ceil(h), MeasureSpec.getSize(heightMeasureSpec));
        } else {
            measuredH = (int) Math.ceil(h);
        }
        setMeasuredDimension(w, measuredH);
    }

    public float xScale() {
        return KeyboardGeometry.xScale(contentWidth(), layoutWidth());
    }

    private float layoutWidth() {
        Engine.Layout l = engine != null ? engine.layout() : null;
        return l != null && l.width > 0f ? l.width : KeyboardGeometry.BASE_WIDTH;
    }

    public float yScale() {
        return KeyboardGeometry.yScale(contentWidth(), sizeScale);
    }

    public float toLayoutX(float px) {
        return KeyboardGeometry.toLayoutX(px, contentWidth(), layoutWidth());
    }

    public float toLayoutY(float px) {
        return KeyboardGeometry.toLayoutY(px, stripHeight() + keyTopOffset(), contentWidth(), sizeScale);
    }

    public float verticalFlickThreshold(Engine.Key key, float minDp) {
        float keyHeightPx = key != null && key.h > 0f ? key.h * yScale() : 0f;
        return FlickGesture.threshold(touchSlop, kit.density, keyHeightPx, minDp, 0.45f);
    }

    public float candidateFlickThreshold() {
        return FlickGesture.threshold(touchSlop, kit.density, stripH, 12f, 0.45f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        renderer.draw(canvas);
        if (stripTransition.animating(SystemClock.uptimeMillis())) {
            postInvalidateOnAnimation();
        }
    }

    public void openAction(String action) {
        if (listener == null || action == null) return;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("action." + action);
            logPerf("action=" + action);
        }
        switch (action) {
            case "emoji": toggleEmojiPanel(); break;
            case "clipboard": setPanelMode(PanelMode.CLIPBOARD); break;
            case "editor": setPanelMode(PanelMode.EDITOR); break;
            case "launcher": setPanelMode(PanelMode.LETTERS); listener.onOpenLauncher(); break;
            case "themes": setPanelMode(PanelMode.THEMES); break;
            case "snippets": setPanelMode(PanelMode.SNIPPETS); break;
            case "settings": setPanelMode(PanelMode.LETTERS); listener.onOpenSettings(); break;
            default: break;
        }
    }

    @Override
    public void showFeedback(String text) {
        renderer.showFeedback(text);
        refreshStripTransition();
    }


    // ------------------------------------------------------------ quick actions

    // ---------------------------------------------------------- one-handed swipe

    public void applyOneHandedSwipe(String side) {
        if (!isReady()) return;
        String current = oneHandedSide();
        String target = current.equals(side) ? "off" : side;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("gesture.two_finger.one_handed");
            logPerf("oneHanded side=" + target);
        }
        setOneHandedSide(target);
        hapticGestureTick();
        feedback();
        String msg;
        if ("left".equals(target)) msg = getContext().getString(R.string.action_one_handed_left);
        else if ("right".equals(target)) msg = getContext().getString(R.string.action_one_handed_right);
        else msg = getContext().getString(R.string.action_one_handed_full);
        showFeedback(msg);
    }

    // ------------------------------------------------------------- panel helpers

    @Override
    public void setPanelMode(PanelMode mode) {
        boolean wasRow = isEmojiSearchRowMode();
        PanelMode old = panelMode;
        panelMode = mode;
        emojiPanel.onModeChanged();
        clipboardPanel.onModeChanged();
        editorPanel.onModeChanged();
        snippetsPanel.onModeChanged();
        themePickerPanel.onModeChanged();
        if (DebugLog.isEnabled() && old != mode) {
            String name = mode.name().toLowerCase(java.util.Locale.US);
            DebugMetrics.increment("panel.open." + name);
            DebugLog.i("betterkb.panel", "ev=panel.change from=" + old.name().toLowerCase(java.util.Locale.US)
                    + " to=" + name);
        }
        if (wasRow != isEmojiSearchRowMode()) requestLayout();
        refreshStripTransition();
    }

    public void toggleEmojiPanel() {
        if (panelMode == PanelMode.LETTERS) setPanelMode(PanelMode.EMOJI);
        else setPanelMode(PanelMode.LETTERS);
    }

    public String langCode() {
        return engine != null ? engine.lang() : "ru";
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(stripAnimTick);
        router.cancelAllPending();
        dismissPopover();
    }
}

