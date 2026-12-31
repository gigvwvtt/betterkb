package ru.betterkb.mobile.ui;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;
import android.util.AttributeSet;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityManager;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.input.Accents;
import ru.betterkb.mobile.panels.ClipboardPanel;
import ru.betterkb.mobile.panels.EmojiCatalog;
import ru.betterkb.mobile.panels.EmojiPanel;
import ru.betterkb.mobile.panels.PanelHost;
import ru.betterkb.mobile.panels.PanelMode;
import ru.betterkb.mobile.panels.QuickActionsPanel;
import ru.betterkb.mobile.input.FlickGesture;
import ru.betterkb.mobile.input.PunctuationCycle;
import ru.betterkb.mobile.input.SwipeTrace;
import ru.betterkb.mobile.input.TwoFingerTracker;
import ru.betterkb.mobile.input.TwoFingerGesture;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardGeometry;
import ru.betterkb.mobile.ui.KeyboardSize;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import ru.betterkb.mobile.ui.UiDialogs;

/**
 * Draws the betterkb keyboard (toolbar, candidate strip, keys, accent popup)
 * and routes taps, long-press accents and swipes to the Blood engine.
 * Uses the Fleksy fonts/icons and theme color roles ported from the APK.
 */
public class KeyboardView extends View implements PanelHost, KeyboardTouchRouter.Host {
    public interface Listener {
        void onTextChanged(String text);
        default void onOpenSettings() {}
        default void onOpenEditor() {}
        default void onOpenLauncher() {}
        default void onOpenThemes() {}
        default void onThemeChanged(Engine.Theme theme) {}
        default void onSelectionChanged(int start, int end) {}
        default void onHideKeyboard() {}
        default void onOneHandedChanged() {}
    }

    private static final String ICON_SHIFT_OFF = "\ue606";
    private static final String ICON_SHIFT_ON = "\ue605";
    private static final String ICON_ENTER = "\ue607";
    private static final String ICON_BACKSPACE = "\ue609";
    private static final String ICON_NUMBERS = "\ue60a";
    private static final String ICON_EMOJI = "\ue60b";
    private static final String ICON_LETTERS = "\ue602";
    private static final String ICON_SYMBOLS = "\ue601";
    private static final String ICON_MIC = "\ue61d";
    private static final String ICON_CLIPBOARD = "\ue630";
    private static final String ICON_EDITOR = "\ue632";
    private static final String ICON_LAUNCHER = "\ue63a";
    private static final String ICON_SETTINGS = "\ue621";
    private static final String ICON_THEMES = "\ue90d";

    private static final String[] TOOLBAR_ACTIONS = {"lang", "emoji", "clipboard", "editor", "launcher", "themes", "settings"};
    private static final String[] TOOLBAR_ICONS = {ICON_EMOJI, ICON_CLIPBOARD, ICON_EDITOR, ICON_LAUNCHER, ICON_THEMES, ICON_SETTINGS};
    private static final String TAG = "betterkb.perf";
    private static final float ONE_HANDED_WIDTH_FRACTION = 0.78f;

    private static void logPerf(String message) {
        Log.d(TAG, message);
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
    private final EmojiPanel emojiPanel;
    private final ClipboardPanel clipboardPanel;
    private final QuickActionsPanel quickActions;
    private PanelMode panelMode = PanelMode.LETTERS;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int touchSlop;

    private Engine engine;
    private boolean starting;
    private Listener listener;
    private String lastText = "";
    private String lastLayoutKey = "";
    private int themeIndex = 0;
    private static final long EMOJI_SEARCH_DEBOUNCE_MS = 0L;

    private Dialog activePopover;



    private boolean boxedKeys = false;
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
    private boolean hasPendingText = false;
    private String pendingText = "";
    private String pendingLanguage = "";
    private String feedbackText = "";
    private long feedbackUntil = 0L;
    private final Runnable clearFeedback = () -> {
        feedbackText = "";
        invalidate();
    };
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
        quickActions = new QuickActionsPanel(this);
        toolbarH = 0f;
        stripH = 30f * kit.density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription(context.getString(R.string.keyboard_content_description));
        SharedPreferences prefs = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        boxedKeys = prefs.getBoolean("boxed_keys", false);
        oneHandedSide = normalizeOneHandedSide(prefs.getString("one_handed_side", "off"));
        sizeKey = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        sizeScale = KeyboardSize.factor(sizeKey);
        String savedLabel = prefs.getString("space_label", "layout");
        if ("app".equals(savedLabel) || "off".equals(savedLabel)) spaceLabelMode = savedLabel;
        router = new KeyboardTouchRouter(this);
    }

    public String spaceLabelMode() {
        return spaceLabelMode;
    }

    public void setSpaceLabelMode(String mode) {
        String value = "app".equals(mode) || "off".equals(mode) ? mode : "layout";
        if (value.equals(spaceLabelMode)) return;
        spaceLabelMode = value;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("space_label", spaceLabelMode).apply();
        invalidate();
    }

    public String keyboardSize() {
        return sizeKey;
    }

    public void setKeyboardSize(String key) {
        String normalized = KeyboardSize.normalize(key);
        if (normalized.equals(sizeKey)) return;
        sizeKey = normalized;
        sizeScale = KeyboardSize.factor(sizeKey);
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("keyboard_size", sizeKey).apply();
        requestLayout();
                invalidate();
    }

    private static String normalizeOneHandedSide(String side) {
        return "left".equals(side) || "right".equals(side) ? side : "off";
    }

    private String effectiveOneHandedSide() {
        if (!isReady() || engine == null || !engine.flag("flag_one_handed")) return "off";
        return normalizeOneHandedSide(oneHandedSide);
    }

    public String oneHandedSide() {
        return effectiveOneHandedSide();
    }

    public void setOneHandedSide(String side) {
        String value = normalizeOneHandedSide(side);
        oneHandedSide = value;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("one_handed_side", value).apply();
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

    public void start(String dataDir) {
        if (engine != null || starting) return;
        Engine ready = EngineHolder.peek();
        if (ready != null) {
            attachEngine(ready);
            return;
        }
        starting = true;
        EngineHolder.whenReady(getContext(), this::attachEngine);
    }

    private void attachEngine(Engine ready) {
        starting = false;
        if (engine != null || ready == null || !ready.isOpen()) return;
        engine = ready;
        feedback.setEngine(engine);
        {
            candidatesListener = () -> {
                if (!isReady()) return;
                updateAccessibilitySummary();
                invalidate();
            };
            engine.addOnCandidatesRefreshed(candidatesListener);
            SharedPreferences prefs = getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
            oneHandedSide = normalizeOneHandedSide(prefs.getString("one_handed_side", "off"));
            sizeKey = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
            sizeScale = KeyboardSize.factor(sizeKey);
            String savedLang = prefs.getString("language", "");
            if (!savedLang.isEmpty() && !savedLang.equals(engine.lang())) {
                engine.setLanguage(savedLang);
            }
            String saved = prefs.getString("theme", "");
            String currentTheme = engine.theme().key;
            if (saved.isEmpty()) {
                if (!"AMOLED".equals(currentTheme)) {
                    if (!engine.setTheme("AMOLED") && !engine.setTheme("Midnight")) {
                        engine.setTheme("Fresh");
                    }
                }
                rememberTheme();
            } else if (!saved.equals(currentTheme) && !engine.setTheme(saved)) {
                engine.setTheme("Midnight");
            }
            if (hasPendingInput) {
                engine.setInput(pendingInputType, pendingCapsMode, pendingImeOptions);
                hasPendingInput = false;
            }
            if (!pendingLanguage.isEmpty() && !pendingLanguage.equals(engine.lang())) {
                engine.setLanguage(pendingLanguage);
            }
            pendingLanguage = "";
            if (hasPendingText) {
                engine.setText(pendingText);
                hasPendingText = false;
            }
            engine.refresh();
            loadQuickActions();
            emojiPanel.warmCatalog();
            lastText = engine.text();
            lastLayoutKey = engine.layoutKey();
            requestLayout();
            invalidate();
            notifyOneHandedChanged();
            logPerf("keyboard ready " + engine.layout().keys.size() + " keys");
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
        return stripH;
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

    @Override
    public void longPressHaptic() {
        if (feedback.vibrateEnabled() && !feedback.hapticTicksOn()) {
            try {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void showCandidatePopover(String word) {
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

    public void reloadFromState() {
        if (!isReady()) return;
        SharedPreferences prefs = getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        sizeKey = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        sizeScale = KeyboardSize.factor(sizeKey);
        oneHandedSide = normalizeOneHandedSide(prefs.getString("one_handed_side", "off"));
        String savedLabel = prefs.getString("space_label", "layout");
        spaceLabelMode = ("app".equals(savedLabel) || "off".equals(savedLabel)) ? savedLabel : "layout";
        feedback.reload(getContext());
        boxedKeys = prefs.getBoolean("boxed_keys", false);
        kit.reloadFont(getContext());
        String savedTheme = prefs.getString("theme", "");
        if (!savedTheme.isEmpty()) engine.setTheme(savedTheme);
        String savedLang = prefs.getString("language", "");
        if (!savedLang.isEmpty()) engine.setLanguage(savedLang);
        loadQuickActions();
        emojiPanel.warmCatalog();
        emojiPanel.onReloadFromState();
        lastText = engine.text();
        lastLayoutKey = engine.layoutKey();
        requestLayout();
        invalidate();
        notifyOneHandedChanged();
        if (listener != null) listener.onThemeChanged(engine.theme());
    }

    public Engine engine() {
        return engine;
    }

    public void release() {
        router.cancelAllPending();
        dismissPopover();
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
        invalidate();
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
            engine.setLanguage(code);
            lastText = engine.text();
            invalidate();
        }
    }

    public String rememberedLanguage() {
        return getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("language", "");
    }

    public void toggleLanguage() {
        if (!isReady()) return;
        if (engine.toggleLanguage()) {
            getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                    .edit().putString("language", engine.lang()).apply();
            afterChange();
        }
    }

    public String cycleTheme() {
        if (!isReady()) return "";
        List<Engine.Theme> list = engine.themes();
        String current = engine.theme().key;
        int idx = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).key.equals(current)) {
                idx = i;
                break;
            }
        }
        if (list.isEmpty()) {
            engine.setTheme("Fresh");
        } else {
            Engine.Theme next = list.get((idx + 1 + list.size()) % list.size());
            engine.setTheme(next.key);
        }
        rememberTheme();
        invalidate();
        if (listener != null) listener.onThemeChanged(engine.theme());
        return engine.theme().name;
    }

    public boolean setTheme(String keyOrName) {
        if (!isReady()) return false;
        boolean ok = engine.setTheme(keyOrName);
        if (ok) {
            rememberTheme();
            if (listener != null) listener.onThemeChanged(engine.theme());
            invalidate();
        }
        return ok;
    }

    private void rememberTheme() {
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putString("theme", engine.theme().key).apply();
    }

    public String themeName() {
        return isReady() ? engine.theme().name : "";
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
        if (!isReady()) {
            hasPendingInput = true;
            pendingInputType = inputType;
            pendingCapsMode = capsMode;
            pendingImeOptions = imeOptions;
            return;
        }
        engine.setInput(inputType, capsMode, imeOptions);
        syncFromEngine();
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
        invalidate();
        long ms = elapsedMs(t0);
        if (ms >= 4) logPerf("afterChange " + ms + "ms");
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
        return "off".equals(effectiveOneHandedSide())
                ? viewWidth : viewWidth * ONE_HANDED_WIDTH_FRACTION;
    }

    private float contentLeftFor(float viewWidth) {
        if (!"right".equals(effectiveOneHandedSide())) return 0f;
        return viewWidth - viewWidth * ONE_HANDED_WIDTH_FRACTION;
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

    private float keyTopOffset() {
        return isEmojiSearchRowMode() ? emojiRibbonHeight() : 0f;
    }

    public float bottomRowTop() {
        return stripH + keyTopOffset() + (420f - 56f) * yScale();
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
                    stripH, engine.layout().height, contentWidthFor(w), sizeScale, bottomInset)
                    + (isEmojiSearchRowMode() ? emojiRibbonHeight() : 0f);
        } else {
            h = stripH + 190f * kit.density * sizeScale + bottomInset;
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
        return KeyboardGeometry.toLayoutY(px, stripH + keyTopOffset(), contentWidth(), sizeScale);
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
        int viewWidth = getWidth();
        int height = getHeight();
        if (viewWidth == 0 || height == 0) return;
        long drawStart = System.nanoTime();
        if (!isReady()) {
            kit.fill.setShader(null);
            kit.fill.setColor(0xFF141E30);
            canvas.drawRect(0, 0, viewWidth, height, kit.fill);
            return;
        }
        final float width = contentWidth();
        if (width <= 0f) return;
        final float offsetLeft = contentLeft();
        final String dockSide = effectiveOneHandedSide();
        final boolean docked = !"off".equals(dockSide);
        canvas.save();
        if (offsetLeft != 0f) canvas.translate(offsetLeft, 0f);

        Engine.Layout layout = engine.layout();
        Engine.Theme theme = engine.theme();
        kit.ensureTheme(theme, boxedKeys);
        ThemeRoles.Metrics metrics = kit.metrics();
        boolean darkSurface = kit.darkSurface();
        int surface = kit.surface();
        float scaleX = KeyboardGeometry.xScale(width, layout.width);
        float scaleY = KeyboardGeometry.yScale(width, sizeScale);
        float kbTop = stripH;

        Path dockPath = docked ? oneHandedDockPath(width, height, dockSide) : null;

        // Background: theme gradient (bg1 -> bg2 -> bg3) or flat kit.fill.
        if (dockPath != null) {
            canvas.save();
            canvas.clipPath(dockPath);
        }
        kit.fill.setShader(null);
        kit.fill.setColor(surface);
        canvas.drawRect(0, 0, width, height, kit.fill);
        Shader gradient = kit.backgroundGradient(theme, width, height, kbTop, surface);
        if (gradient != null) {
            kit.fill.setShader(gradient);
            canvas.drawRect(0, kbTop, width, height, kit.fill);
            kit.fill.setShader(null);
        }
        if (dockPath != null) canvas.restore();

        if (panelMode == PanelMode.LETTERS) {
            drawToolbarAndCandidates(canvas, width, theme, metrics, surface, darkSurface);
        } else {
            drawPanelStrip(canvas, width, theme, metrics, surface, darkSurface);
            if (panelMode == PanelMode.EMOJI && isEmojiSearchRowMode()) {
                drawEmojiRibbon(canvas, width, theme, metrics, surface, darkSurface);
            } else {
                drawPanelContent(canvas, width, theme, metrics, surface, darkSurface);
            }
        }

        float keysTop = kbTop + keyTopOffset();
        float radiusPx = metrics.radiusDp * kit.density;
        float insetX = metrics.insetXDp * kit.density;
        float insetY = metrics.insetYDp * kit.density;
        int keyShadow = ThemeRoles.keyShadowColor(darkSurface);
        keyPainter.drawKeys(canvas, engine, layout, theme, metrics, surface, darkSurface,
                panelMode == PanelMode.LETTERS, panelShowsLetterKeys(),
                router.pressedKeyIndex(), router.accentKeyIndex(), router.accentActive(),
                panelMode == PanelMode.EMOJI && !quickActions.active(),
                keysTop, scaleX, scaleY, radiusPx, insetX, insetY, keyShadow,
                punctuation, spaceLabelMode);

        SwipeTrace trace = router.swipeTrace();
        if (router.isSwiping() && trace.size() > 1) {
            int traceColor = (theme.swipe >>> 24) != 0 ? theme.swipe
                    : (theme.selectedFg >>> 24) != 0 ? theme.selectedFg
                    : ThemeRoles.readable(surface, theme.keyFg);
            kit.tracePaint.setColor(traceColor);
            Path path = new Path();
            for (int i = 0; i < trace.size(); i++) {
                float px = trace.x(i) * scaleX;
                float py = keysTop + trace.y(i) * scaleY;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            canvas.drawPath(path, kit.tracePaint);
        }
        int pressedKey = router.pressedKeyIndex();
        if (pressedKey >= 0 && pressedKey < layout.keys.size() && !router.accentActive()) {
            keyPainter.drawPreview(canvas, engine, layout.keys.get(pressedKey), theme,
                    scaleX, scaleY, keysTop, width, boxedKeys, punctuation, spaceLabelMode);
        }
        if (router.accentActive() && !router.accentOptions().isEmpty()) {
            keyPainter.drawAccentPopup(canvas, theme, router.accentRect(), router.accentOptions(),
                    router.pressedAccent(), router.accentCols(), boxedKeys);
        }
        if (quickActions.active()) {
            quickActions.draw(canvas, width, height, theme, surface, darkSurface);
        }
        if (dockPath != null) {
            drawOneHandedDockEdge(canvas, dockPath, theme, surface, darkSurface);
        }
        canvas.restore();
        long drawMs = elapsedMs(drawStart);
        if (drawMs >= 8) logPerf("draw " + viewWidth + "x" + height + " " + drawMs + "ms");
    }

    private Path oneHandedDockPath(float width, float height, String side) {
        float r = 14f * kit.density;
        float[] radii = "right".equals(side)
                ? new float[]{r, r, 0f, 0f, 0f, 0f, 0f, 0f}
                : new float[]{0f, 0f, r, r, 0f, 0f, 0f, 0f};
        Path path = new Path();
        path.addRoundRect(new RectF(0f, 0f, width, height), radii, Path.Direction.CW);
        return path;
    }

    private void drawOneHandedDockEdge(Canvas canvas, Path dockPath, Engine.Theme theme,
                                       int surface, boolean darkSurface) {
        int outline = ThemeRoles.outlineColor(theme.keyFg, theme.hoverFg, surface, darkSurface);
        kit.strokePaint.setColor(ThemeRoles.withAlpha(outline, 0x80));
        kit.strokePaint.setStrokeWidth(1f * kit.density);
        canvas.drawPath(dockPath, kit.strokePaint);
    }

    private void drawToolbarAndCandidates(Canvas canvas, float width, Engine.Theme theme,
                                          ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        candidateStrip.beginFrame();
        float top = toolbarH + 4f * kit.density;
        float bottom = stripH - 4f * kit.density;
        float radius = metrics.radiusDp * kit.density;
        if (!feedbackText.isEmpty() && SystemClock.uptimeMillis() < feedbackUntil) {
            candidateStrip.drawFeedback(canvas, kit, width, feedbackText, theme,
                    surface, darkSurface, (top + bottom) / 2f);
            return;
        }
        if (panelMode != PanelMode.LETTERS) return;
        candidateStrip.draw(canvas, kit, width, engine, theme, surface, darkSurface,
                top, bottom, radius);
    }



    public void openAction(String action) {
        if (listener == null || action == null) return;
        logPerf("action=" + action);
        switch (action) {
            case "emoji": toggleEmojiPanel(); break;
            case "clipboard": setPanelMode(PanelMode.CLIPBOARD); break;
            case "editor": setPanelMode(PanelMode.LETTERS); listener.onOpenEditor(); break;
            case "launcher": setPanelMode(PanelMode.LETTERS); listener.onOpenLauncher(); break;
            case "themes": setPanelMode(PanelMode.LETTERS); listener.onOpenThemes(); break;
            case "settings": setPanelMode(PanelMode.LETTERS); listener.onOpenSettings(); break;
            default: break;
        }
    }

    @Override
    public void showFeedback(String text) {
        if (text == null || text.isEmpty()) return;
        feedbackText = text;
        feedbackUntil = SystemClock.uptimeMillis() + 1200L;
        handler.removeCallbacks(clearFeedback);
        handler.postDelayed(clearFeedback, 1200L);
        invalidate();
    }


    // ------------------------------------------------------------ quick actions

    // ---------------------------------------------------------- one-handed swipe

    public void applyOneHandedSwipe(String side) {
        if (!isReady() || !engine.flag("flag_one_handed")) return;
        String current = oneHandedSide();
        String target = current.equals(side) ? "off" : side;
        logPerf("oneHanded side=" + target);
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
        panelMode = mode;
        emojiPanel.onModeChanged();
        clipboardPanel.onModeChanged();
        if (wasRow != isEmojiSearchRowMode()) requestLayout();
        invalidate();
    }

    public void toggleEmojiPanel() {
        if (panelMode == PanelMode.LETTERS) setPanelMode(PanelMode.EMOJI);
        else setPanelMode(PanelMode.LETTERS);
    }

    private void drawPanelStrip(Canvas canvas, float width, Engine.Theme theme,
                                ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        candidateStrip.beginFrame();
        emojiPanel.beginFrame();
        if (!feedbackText.isEmpty() && SystemClock.uptimeMillis() < feedbackUntil) {
            candidateStrip.drawFeedback(canvas, kit, width, feedbackText, theme,
                    surface, darkSurface, stripH / 2f);
            kit.textPaint.setAlpha(255);
            return;
        }
        if (panelMode == PanelMode.EMOJI) {
            emojiPanel.drawStrip(canvas, width, theme, surface, darkSurface);
        }
        kit.textPaint.setAlpha(255);
    }

    private void drawPanelContent(Canvas canvas, float width, Engine.Theme theme,
                                  ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        if (panelMode == PanelMode.EMOJI) {
            emojiPanel.drawContent(canvas, width, theme, surface, darkSurface);
        } else if (panelMode == PanelMode.CLIPBOARD) {
            clipboardPanel.drawContent(canvas, width, theme, surface, darkSurface);
        }
    }

    private void drawEmojiRibbon(Canvas canvas, float width, Engine.Theme theme,
                                 ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        emojiPanel.drawRibbon(canvas, width, theme, surface, darkSurface);
    }

    public String langCode() {
        return engine != null ? engine.lang() : "ru";
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        router.cancelAllPending();
        dismissPopover();
    }
}

