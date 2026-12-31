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
public class KeyboardView extends View implements PanelHost {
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
    private final TwoFingerTracker twoFinger = new TwoFingerTracker();
    private final SwipeTrace swipeTrace = new SwipeTrace();
    private final EmojiPanel emojiPanel;
    private final ClipboardPanel clipboardPanel;
    private final QuickActionsPanel quickActions;
    private PanelMode panelMode = PanelMode.LETTERS;
    private boolean contextFixPressed = false;
    private final List<RectF> toolbarRects = new ArrayList<>();
    private int toolbarRectCount = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int touchSlop;
    private Accents accents;

    private Engine engine;
    private boolean starting;
    private Listener listener;
    private String lastText = "";
    private String lastLayoutKey = "";
    private int themeIndex = 0;
    private static final long EMOJI_SEARCH_DEBOUNCE_MS = 0L;

    private int downKeyIndex = -1;
    private int pressedKeyIndex = -1;
    private int downCandidate = -1;
    private String downCandidateText = "";
    private boolean candidateLongPressed = false;
    private Runnable longPressCandidate;
    private Dialog activePopover;
    private int pressedToolbar = -1;
    private int downToolbar = -1;
    private boolean tracking = false;
    private boolean swiping = false;
    private boolean slideModifierCandidate = false;
    private boolean deleteRepeated = false;
    private float downX;
    private float downY;
    private long downTime;
    private Runnable deleteRepeat;

    private boolean accentActive = false;
    private int accentKeyIndex = -1;
    private List<String> accentOptions = Collections.emptyList();
    private final RectF accentRect = new RectF();
    private int pressedAccent = -1;
    private int accentCols = 1;
    private Runnable longPressAccent;

    private Runnable longPressSpace;
    private Runnable longPressMagic;
    private boolean magicMenuOpened = false;

    private boolean boxedKeys = false;
    private int bottomInset = 0;
    private boolean spaceSwipeSwitch = false;
    private boolean spaceMenuOpened = false;
    private boolean punctFlickHandled = false;
    private boolean candidateFlickHandled = false;
    private boolean sideDeleteActive = false;
    private boolean sideDeleteCandidate = false;
    private float sideDeleteLastX;
    private float sideDeleteLastY;
    private int sideDeleteCount = 0;
    private Runnable sideDeleteRepeat;
    private Runnable sideDeleteHold;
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
        resetTouch();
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
        cancelDeleteRepeat();
        cancelAccentTimer();
        cancelSideDeleteRepeat();
        cancelCandidateLongPress();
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

    private void announceKey(Engine.Key key) {
        accessibility.announceKey(engine, key);
    }

    public void feedback() {
        feedback.feedback();
    }

    private void feedbackFor(Engine.Key key) {
        feedback.feedbackFor(key);
    }

    public void hapticCursorTick() {
        feedback.hapticCursorTick();
    }

    public void hapticGestureTick() {
        feedback.hapticGestureTick();
    }

    private void hapticLongPressTick() {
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

    private float contentWidth() {
        return contentWidthFor(getWidth());
    }

    private float contentLeft() {
        return contentLeftFor(getWidth());
    }

    private boolean emojiSearchAvailable() {
        return emojiPanel.searchAvailable();
    }

    private boolean isEmojiSearchRowMode() {
        return emojiPanel.isSearchRowMode();
    }

    private boolean panelShowsLetterKeys() {
        return isEmojiSearchRowMode();
    }

    private float emojiRibbonHeight() {
        return 36f * kit.density;
    }

    private float keyTopOffset() {
        return isEmojiSearchRowMode() ? emojiRibbonHeight() : 0f;
    }

    public float bottomRowTop() {
        return stripH + keyTopOffset() + (420f - 56f) * yScale();
    }

    private boolean slideModifiersOn() {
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

    private float xScale() {
        return KeyboardGeometry.xScale(contentWidth(), layoutWidth());
    }

    private float layoutWidth() {
        Engine.Layout l = engine != null ? engine.layout() : null;
        return l != null && l.width > 0f ? l.width : KeyboardGeometry.BASE_WIDTH;
    }

    private float yScale() {
        return KeyboardGeometry.yScale(contentWidth(), sizeScale);
    }

    private float toLayoutX(float px) {
        return KeyboardGeometry.toLayoutX(px, contentWidth(), layoutWidth());
    }

    private float toLayoutY(float px) {
        return KeyboardGeometry.toLayoutY(px, stripH + keyTopOffset(), contentWidth(), sizeScale);
    }

    private float verticalFlickThreshold(Engine.Key key, float minDp) {
        float keyHeightPx = key != null && key.h > 0f ? key.h * yScale() : 0f;
        return FlickGesture.threshold(touchSlop, kit.density, keyHeightPx, minDp, 0.45f);
    }

    private float candidateFlickThreshold() {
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
                pressedKeyIndex, accentKeyIndex, accentActive,
                panelMode == PanelMode.EMOJI && !quickActions.active(),
                keysTop, scaleX, scaleY, radiusPx, insetX, insetY, keyShadow,
                punctuation, spaceLabelMode);

        if (swiping && swipeTrace.size() > 1) {
            int traceColor = (theme.swipe >>> 24) != 0 ? theme.swipe
                    : (theme.selectedFg >>> 24) != 0 ? theme.selectedFg
                    : ThemeRoles.readable(surface, theme.keyFg);
            kit.tracePaint.setColor(traceColor);
            Path path = new Path();
            for (int i = 0; i < swipeTrace.size(); i++) {
                float px = swipeTrace.x(i) * scaleX;
                float py = keysTop + swipeTrace.y(i) * scaleY;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            canvas.drawPath(path, kit.tracePaint);
        }
        if (pressedKeyIndex >= 0 && pressedKeyIndex < layout.keys.size() && !accentActive) {
            keyPainter.drawPreview(canvas, engine, layout.keys.get(pressedKeyIndex), theme,
                    scaleX, scaleY, keysTop, width, boxedKeys, punctuation, spaceLabelMode);
        }
        if (accentActive && !accentOptions.isEmpty()) {
            keyPainter.drawAccentPopup(canvas, theme, accentRect, accentOptions,
                    pressedAccent, accentCols, boxedKeys);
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
        toolbarRectCount = 0;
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

    private void openHoldPanel(int keyIdx, List<String> options) {
        if (!isReady() || keyIdx < 0 || keyIdx >= engine.layout().keys.size()) return;
        if (options == null || options.isEmpty()) return;
        hapticLongPressTick();
        Engine.Key key = engine.layout().keys.get(keyIdx);
        accentOptions = new ArrayList<>(options);
        accentKeyIndex = keyIdx;
        accentActive = true;
        pressedAccent = -1;
        int n = accentOptions.size();
        int cols = Math.min(4, n);
        int rows = (n + cols - 1) / cols;
        accentCols = cols;
        float cellW = 40f * kit.density;
        float cellH = 44f * kit.density;
        if (rows > 0) {
            float maxCellH = (getHeight() - 8f * kit.density) / rows;
            if (maxCellH > 24f * kit.density && cellH > maxCellH) cellH = maxCellH;
        }
        float maxCellW = (contentWidth() - 8f * kit.density) / cols;
        if (maxCellW > 28f * kit.density && cellW > maxCellW) cellW = maxCellW;
        float popW = cols * cellW;
        float popH = rows * cellH;
        float scaleX = xScale();
        float scaleY = yScale();
        float cx = key.x * scaleX;
        float kh = key.h * scaleY;
        float keyTop = stripH + key.y * scaleY - kh / 2f;
        float keyBottom = stripH + key.y * scaleY + kh / 2f;
        float top = keyTop - popH - 4f * kit.density;
        if (top < 2f * kit.density) top = keyBottom + 4f * kit.density;
        if (top + popH > getHeight() - 2f * kit.density) top = Math.max(2f * kit.density, getHeight() - popH - 2f * kit.density);
        float left = Math.max(4f * kit.density, Math.min(contentWidth() - popW - 4f * kit.density, cx - popW / 2f));
        if (left < 4f * kit.density) left = 4f * kit.density;
        accentRect.set(left, top, left + popW, top + popH);
        logPerf("hold panel key=" + keyIdx + " options=" + n + " cols=" + cols);
        invalidate();
    }

    private int holdPanelIndex(float x, float y) {
        int n = accentOptions.size();
        if (n == 0 || accentActive == false) return -1;
        int cols = Math.max(1, Math.min(accentCols, n));
        int rows = (n + cols - 1) / cols;
        float cw = accentRect.width() / cols;
        float ch = accentRect.height() / rows;
        if (x < accentRect.left || y < accentRect.top) return -1;
        int col = (int) ((x - accentRect.left) / cw);
        int row = (int) ((y - accentRect.top) / ch);
        if (col < 0 || col >= cols || row < 0 || row >= rows) return -1;
        int idx = row * cols + col;
        return idx < n ? idx : -1;
    }

    private int findKey(float px, float py) {
        if (!isReady() || py < stripH || px < 0f || px > contentWidth()) return -1;
        float lx = toLayoutX(px);
        float ly = toLayoutY(py);
        Engine.Layout layout = engine.layout();
        for (int i = 0; i < layout.keys.size(); i++) {
            Engine.Key k = layout.keys.get(i);
            if (panelMode != PanelMode.LETTERS && !panelShowsLetterKeys() && k.y < 400f) continue;
            if (Math.abs(lx - k.x) <= k.w / 2f + 2f && Math.abs(ly - k.y) <= k.h / 2f + 2f) {
                return i;
            }
        }
        return -1;
    }

    private int nearestLetterKey(float px, float py) {
        if (!isReady() || px < 0f || px > contentWidth()) return -1;
        if (panelMode != PanelMode.LETTERS && !panelShowsLetterKeys()) return -1;
        float lx = toLayoutX(px);
        float ly = toLayoutY(py);
        Engine.Layout layout = engine.layout();
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < layout.keys.size(); i++) {
            Engine.Key k = layout.keys.get(i);
            if (k.kind != 1) continue;
            float dx = lx - k.x;
            float dy = ly - k.y;
            float d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return bestD <= 110f * 110f ? best : -1;
    }

    private int candidateAt(float x, float y) {
        if (x < 0f || x > contentWidth()) return -1;
        return candidateStrip.candidateAt(x, y);
    }

    private int toolbarAt(float x, float y) {
        if (y > toolbarH || x < 0f || x > contentWidth()) return -1;
        for (int i = 0; i < toolbarRectCount; i++) {
            if (toolbarRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    private void cancelDeleteRepeat() {
        if (deleteRepeat != null) {
            handler.removeCallbacks(deleteRepeat);
            deleteRepeat = null;
        }
    }

    private void scheduleDeleteRepeat() {
        cancelDeleteRepeat();
        deleteRepeated = false;
        deleteRepeat = () -> {
            if (!isReady() || pressedKeyIndex < 0) return;
            if (!deleteRepeated) hapticLongPressTick();
            deleteRepeated = true;
            if (engine.tap("⌫")) afterChange();
            handler.postDelayed(deleteRepeat, 45);
        };
        handler.postDelayed(deleteRepeat, 400);
    }

    private void cancelAccentTimer() {
        if (longPressAccent != null) {
            handler.removeCallbacks(longPressAccent);
            longPressAccent = null;
        }
        if (longPressSpace != null) {
            handler.removeCallbacks(longPressSpace);
            longPressSpace = null;
        }
        if (longPressMagic != null) {
            handler.removeCallbacks(longPressMagic);
            longPressMagic = null;
        }
    }

    private void cancelSideDeleteRepeat() {
        if (sideDeleteRepeat != null) {
            handler.removeCallbacks(sideDeleteRepeat);
            sideDeleteRepeat = null;
        }
    }

    private void cancelSideDeleteHold() {
        if (sideDeleteHold != null) {
            handler.removeCallbacks(sideDeleteHold);
            sideDeleteHold = null;
        }
    }

    private void deleteWordOnce() {
        if (!isReady()) return;
        long t0 = System.nanoTime();
        boolean ok = engine.deleteWord();
        logPerf("sideDelete ok=" + ok + " " + elapsedMs(t0) + "ms");
        if (ok) afterChange();
        feedback();
    }

    private void startSideDeleteRepeat() {
        sideDeleteActive = true;
        sideDeleteCount = 0;
        sideDeleteRepeat = () -> {
            if (!sideDeleteActive || !isReady()) return;
            deleteWordOnce();
            sideDeleteCount++;
            int delay = Math.max(60, 300 - sideDeleteCount * 50);
            handler.postDelayed(sideDeleteRepeat, delay);
        };
        sideDeleteRepeat.run();
    }

    private void scheduleSideDeleteHold() {
        cancelSideDeleteHold();
        sideDeleteHold = () -> {
            sideDeleteHold = null;
            if (!sideDeleteCandidate || sideDeleteActive || !isReady()) return;
            sideDeleteCandidate = false;
            swipeTrace.clear();
            hapticLongPressTick();
            startSideDeleteRepeat();
        };
        handler.postDelayed(sideDeleteHold, 300);
    }

    private void addTracePoint(float layoutX, float layoutY) {
        swipeTrace.add(layoutX, layoutY);
    }

    private void cancelCandidateLongPress() {
        if (longPressCandidate != null) {
            handler.removeCallbacks(longPressCandidate);
            longPressCandidate = null;
        }
    }

    private void resetTouch() {
        downKeyIndex = -1;
        contextFixPressed = false;
        pressedKeyIndex = -1;
        downCandidate = -1;
        downCandidateText = "";
        candidateLongPressed = false;
        cancelCandidateLongPress();
        pressedToolbar = -1;
        downToolbar = -1;
        tracking = false;
        swiping = false;
        slideModifierCandidate = false;
        deleteRepeated = false;
        swipeTrace.clear();
        cancelAccentTimer();
        accentActive = false;
        accentKeyIndex = -1;
        accentOptions = Collections.emptyList();
        pressedAccent = -1;
        spaceSwipeSwitch = false;
        spaceMenuOpened = false;
        magicMenuOpened = false;
        quickActions.reset();
        emojiPanel.resetTouch();
        clipboardPanel.resetTouch();
        punctFlickHandled = false;
        candidateFlickHandled = false;
        sideDeleteActive = false;
        sideDeleteCandidate = false;
        sideDeleteCount = 0;
        cancelSideDeleteRepeat();
        cancelSideDeleteHold();
        twoFinger.reset();
    }

    private void showKeyboardMenu() {
        if (listener != null) listener.onOpenSettings();
    }

    private void openToolbar(int index) {
        if (index < 0 || index >= TOOLBAR_ACTIONS.length) return;
        openAction(TOOLBAR_ACTIONS[index]);
    }

    void openAction(String action) {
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
    public boolean onTouchEvent(MotionEvent event) {
        if (!isReady()) return false;
        float x = event.getX() - contentLeft();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return handleTouchDown(x, y);
            case MotionEvent.ACTION_MOVE:
                if (twoFinger.isActive()) {
                    if (!twoFinger.isEvaluated()) readTwoFingerCentroid(event);
                    return true;
                }
                return handleTouchMove(event, x, y);
            case MotionEvent.ACTION_UP:
                if (twoFinger.isActive()) return handleTwoFingerUp(event);
                return handleTouchUp(x, y);
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!twoFinger.isActive()) {
                    cancelDeleteRepeat();
                    resetTouch();
                    startTwoFinger(event);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (twoFinger.isActive()) return handleTwoFingerPointerUp(event);
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelDeleteRepeat();
                resetTouch();
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void startTwoFinger(MotionEvent event) {
        float cx = centroidX(event);
        float cy = centroidY(event);
        twoFinger.start(cx, cy, event.getEventTime());
    }

    private void readTwoFingerCentroid(MotionEvent event) {
        twoFinger.update(centroidX(event), centroidY(event));
    }

    private float centroidX(MotionEvent event) {
        int count = event.getPointerCount();
        float sx = 0f;
        int n = 0;
        float offset = contentLeft();
        for (int i = 0; i < count; i++) {
            sx += event.getX(i) - offset;
            n++;
        }
        return n > 0 ? sx / n : event.getX() - offset;
    }

    private float centroidY(MotionEvent event) {
        int count = event.getPointerCount();
        float sy = 0f;
        int n = 0;
        for (int i = 0; i < count; i++) {
            sy += event.getY(i);
            n++;
        }
        return n > 0 ? sy / n : event.getY();
    }

    private boolean handleTwoFingerPointerUp(MotionEvent event) {
        if (!twoFinger.isEvaluated()) {
            readTwoFingerCentroid(event);
            if (event.getPointerCount() <= 2) {
                finishTwoFinger(event.getEventTime());
                twoFinger.markEvaluated();
            }
        }
        return true;
    }

    private boolean handleTwoFingerUp(MotionEvent event) {
        if (!twoFinger.isEvaluated()) {
            readTwoFingerCentroid(event);
            finishTwoFinger(event.getEventTime());
            twoFinger.markEvaluated();
        }
        resetTouch();
        invalidate();
        return true;
    }

    private void finishTwoFinger(long eventTime) {
        TwoFingerGesture.Action action = twoFinger.finish(eventTime,
                TwoFingerGesture.tapSlop(touchSlop, kit.density),
                TwoFingerGesture.flickDistance(touchSlop, kit.density));
        float dx = twoFinger.dx();
        float dy = twoFinger.dy();
        long duration = twoFinger.durationMs();
        logPerf("twoFinger action=" + action + " dx=" + Math.round(dx)
                + " dy=" + Math.round(dy) + " dur=" + duration);
        if (action == TwoFingerGesture.Action.NONE || !isReady()) return;
        long t0 = System.nanoTime();
        switch (action) {
            case TAP: {
                String mode = TwoFingerGesture.symbolsTarget(engine.mode());
                if (engine.setMode(mode)) {
                    logPerf("twoFinger tap mode=" + mode + " " + elapsedMs(t0) + "ms");
                    hapticGestureTick();
                    feedback();
                    afterChange();
                }
                break;
            }
            case SHIFT: {
                String shift = engine.shiftActive() ? "off" : "single";
                if (engine.setShift(shift)) {
                    logPerf("twoFinger shift=" + shift + " " + elapsedMs(t0) + "ms");
                    hapticGestureTick();
                    feedback();
                    afterChange();
                }
                break;
            }
            case CAPS_LOCK:
                if (engine.setShift("caps")) {
                    logPerf("twoFinger caps=true " + elapsedMs(t0) + "ms");
                    hapticGestureTick();
                    feedback();
                    afterChange();
                }
                break;
            case HIDE:
                logPerf("twoFinger hide " + elapsedMs(t0) + "ms");
                hapticGestureTick();
                feedback();
                if (listener != null) listener.onHideKeyboard();
                break;
            case LEFT:
                applyOneHandedSwipe("left");
                break;
            case RIGHT:
                applyOneHandedSwipe("right");
                break;
            default:
                break;
        }
    }

    private boolean handleTouchDown(float x, float y) {
        if (x < 0f || x > contentWidth()) return false;
        downX = x;
        downY = y;
        downTime = SystemClock.uptimeMillis();
        resetTouch();
        if (y < toolbarH) {
            return beginToolbarTouch(x, y);
        }
        if (y < stripH) {
            if (panelMode == PanelMode.LETTERS) return beginCandidateTouch(x, y);
            if (panelMode == PanelMode.EMOJI) return emojiPanel.beginStripTouch(x, y);
            return true;
        }
        if (panelMode == PanelMode.EMOJI && isEmojiSearchRowMode()) {
            if (y < stripH + emojiRibbonHeight()) return emojiPanel.beginRibbonTouch(x, y);
            return beginEmojiSearchRowKeyTouch(x, y);
        }
        if (panelMode != PanelMode.LETTERS && y < bottomRowTop()) {
            if (panelMode == PanelMode.EMOJI) return emojiPanel.beginTouch(x, y);
            return clipboardPanel.beginTouch(x, y);
        }
        beginKeyTouch(x, y);
        invalidate();
        return true;
    }

    private boolean beginToolbarTouch(float x, float y) {
        int ti = toolbarAt(x, y);
        downToolbar = ti;
        pressedToolbar = ti;
        invalidate();
        return true;
    }

    private boolean beginCandidateTouch(float x, float y) {
        if (engine.hasContextFix() && candidateStrip.contextFixContains(x, y)) {
            contextFixPressed = true;
            feedback();
            if (touchExplorationEnabled()) {
                announceForAccessibility(getContext().getString(R.string.a11y_fix,
                        engine.contextFixOld(), engine.contextFixNew()));
            }
            invalidate();
            return true;
        }
        int ci = candidateAt(x, y);
        downCandidate = ci;
        downCandidateText = "";
        if (ci >= 0 && ci < candidateStrip.count()) {
            downCandidateText = candidateStrip.candidateText(ci);
            if (touchExplorationEnabled()) announceForAccessibility(downCandidateText);
            feedback();
            final int key = ci;
            final String word = downCandidateText;
            longPressCandidate = () -> {
                longPressCandidate = null;
                if (downCandidate != key || candidateFlickHandled || !isReady()) return;
                if (word == null || word.isEmpty()) return;
                int cp = word.codePointAt(0);
                if (!Character.isLetter(cp)) return;
                candidateLongPressed = true;
                hapticLongPressTick();
                if (engine.flag("flag_candidate_popover")) {
                    logPerf("candidate popover " + word);
                    feedback();
                    invalidate();
                    UiDialogs.showCandidatePopover(getContext(), this, word);
                } else {
                    engine.blockWord(word);
                    logPerf("candidate forgotten " + word);
                    feedback();
                    invalidate();
                }
            };
            handler.postDelayed(longPressCandidate, 400);
        }
        invalidate();
        return true;
    }

    private void beginKeyTouch(float x, float y) {
        downKeyIndex = findKey(x, y);
        pressedKeyIndex = downKeyIndex;
        tracking = downKeyIndex >= 0;
        if (downKeyIndex < 0) return;
        Engine.Key k = engine.layout().keys.get(downKeyIndex);
        if (isReady() && slideModifiersOn() && isSlideModifierKey(k)) {
            slideModifierCandidate = true;
        }
        feedbackFor(k);
        announceKey(k);
        if (k.kind == 1) {
            addTracePoint(toLayoutX(x), toLayoutY(y));
        }
        if (k.kind == 6) {
            scheduleDeleteRepeat();
        }
        if (k.kind == 13) {
            scheduleMagicHold();
        }
        if (k.kind == 5) {
            scheduleSpaceHold();
        }
        if (accents == null) accents = Accents.get(getContext());
        if (k.kind == 1 && accents.hasAlternatives(langCode(), k.label)) {
            final int keyIdx = downKeyIndex;
            longPressAccent = () -> {
                if (!tracking || swiping || !isReady() || keyIdx >= engine.layout().keys.size()) return;
                Engine.Key key = engine.layout().keys.get(keyIdx);
                List<String> alts = accents.alternatives(langCode(), key.label);
                if (alts.isEmpty()) return;
                openHoldPanel(keyIdx, alts);
            };
            handler.postDelayed(longPressAccent, 300);
        }
        if (k.kind == 14) {
            final int keyIdx = downKeyIndex;
            longPressAccent = () -> {
                if (!tracking || swiping || !isReady() || keyIdx >= engine.layout().keys.size()) return;
                List<String> opts = new ArrayList<>();
                for (String symbol : PunctuationCycle.symbols()) opts.add(symbol);
                openHoldPanel(keyIdx, opts);
            };
            handler.postDelayed(longPressAccent, 300);
        }
    }

    private void scheduleMagicHold() {
        longPressMagic = () -> {
            logPerf("magic hold tracking=" + tracking
                    + " swiping=" + swiping + " active=" + quickActions.active()
                    + " ready=" + isReady());
            if (tracking && !swiping && !quickActions.active() && isReady()
                    && !quickActions.isEmpty()) {
                quickActions.open();
                hapticLongPressTick();
                feedback();
                invalidate();
            }
        };
        handler.postDelayed(longPressMagic, 300);
    }

    private void scheduleSpaceHold() {
        longPressSpace = () -> {
            if (tracking && !swiping && isReady() && !spaceSwipeSwitch && !spaceMenuOpened) {
                spaceMenuOpened = true;
                hapticLongPressTick();
                feedback();
                logPerf("space hold menu");
                showKeyboardMenu();
            }
        };
        handler.postDelayed(longPressSpace, 300);
    }

    private boolean handleTouchMove(MotionEvent event, float x, float y) {
        if (quickActions.active()) {
            int selected = quickActions.hit(x, y, contentWidth());
            if (selected != quickActions.selected()) {
                quickActions.setSelected(selected);
                if (selected >= 0) hapticLongPressTick();
                invalidate();
            }
            return true;
        }
        if (isEmojiSearchRowMode() && downKeyIndex >= 0) {
            int hit = findKey(x, y);
            int pressed = hit == downKeyIndex ? downKeyIndex : -1;
            if (pressed != pressedKeyIndex) {
                pressedKeyIndex = pressed;
                invalidate();
            }
            return true;
        }
        if (emojiPanel.hasPanelTouch()) {
            return emojiPanel.moveTouch(x, y);
        }
        if (clipboardPanel.hasPanelTouch()) {
            return clipboardPanel.moveTouch(x, y);
        }
        if (spaceMenuOpened) {
            return true;
        }
        if (downToolbar >= 0) {
            pressedToolbar = toolbarAt(x, y) == downToolbar ? downToolbar : -1;
            invalidate();
            return true;
        }
        if (contextFixPressed) {
            if (Math.abs(x - downX) > touchSlop || Math.abs(y - downY) > touchSlop) {
                contextFixPressed = false;
            }
            return true;
        }
        if (downCandidate >= 0) {
            return moveCandidate(x, y);
        }
        if (accentActive) {
            pressedAccent = holdPanelIndex(x, y);
            invalidate();
            return true;
        }
        if (!tracking) return true;
        if (sideDeleteActive) return true;
        float dx = x - downX;
        float dy = y - downY;
        float moveSlop = Math.max(touchSlop, 14f * kit.density);
        float swipeStartSlop = moveSlop;
        if (downKeyIndex >= 0 && downKeyIndex < engine.layout().keys.size()) {
            Engine.Key startKey0 = engine.layout().keys.get(downKeyIndex);
            if (startKey0.kind == 1) {
                swipeStartSlop = Math.max(moveSlop, startKey0.w * 0.8f * xScale());
            }
        }
        if (!swiping && downKeyIndex >= 0 && downKeyIndex < engine.layout().keys.size()) {
            Engine.Key startKey1 = engine.layout().keys.get(downKeyIndex);
            if (startKey1.kind != 5
                    && FlickGesture.withinDuration(SystemClock.uptimeMillis() - downTime)
                    && FlickGesture.vertical(dx, dy,
                            verticalFlickThreshold(startKey1, startKey1.kind == 14 ? 12f : 14f),
                            startKey1.kind == 14 ? 1f : 1.2f)) {
                cancelAccentTimer();
                cancelDeleteRepeat();
            }
        }
        boolean changed = false;
        if (!swiping && Math.hypot(dx, dy) > swipeStartSlop) {
            swiping = true;
            cancelAccentTimer();
            cancelDeleteRepeat();
            changed = true;
        }
        if (!slideModifierCandidate) {
            changed |= updateSideDeleteCandidate(x, y, dx, dy, moveSlop);
        }
        changed |= updateKeyGesture(event, x, y, dx, dy);
        if (changed) invalidate();
        return true;
    }

    private boolean moveCandidate(float x, float y) {
        float dx = x - downX;
        float dy = y - downY;
        if (Math.abs(dy) > touchSlop || Math.abs(dx) > touchSlop) {
            cancelCandidateLongPress();
        }
        if (!candidateFlickHandled
                && FlickGesture.withinDuration(SystemClock.uptimeMillis() - downTime)
                && FlickGesture.vertical(dx, dy, candidateFlickThreshold(), 1.2f)) {
            candidateFlickHandled = true;
            cycleCandidateFromFlick(FlickGesture.delta(dy));
        }
        return true;
    }

    public void showFeedback(String text) {
        if (text == null || text.isEmpty()) return;
        feedbackText = text;
        feedbackUntil = SystemClock.uptimeMillis() + 1200L;
        handler.removeCallbacks(clearFeedback);
        handler.postDelayed(clearFeedback, 1200L);
        invalidate();
    }

    private String toggleFeedback(int toggle) {
        Context context = getContext();
        switch (toggle) {
            case 1: return context.getString(R.string.feedback_learned);
            case 2: return context.getString(R.string.feedback_forgotten);
            case 3: return context.getString(R.string.feedback_already_in_dictionary);
            case 4: return context.getString(R.string.feedback_canceled);
            default: return "";
        }
    }

    private void cycleCandidateFromFlick(int delta) {
        long t0 = System.nanoTime();
        if (delta < 0) {
            // Fleksy candidate-row routing: revert autocorrection first, then
            // toggle the kept/user word; with other candidates visible the
            // gesture keeps cycling as before.
            int toggle = engine.toggleCandidateWord();
            if (toggle != 0) {
                logPerf("candFlick delta=" + delta + " toggle=" + toggle
                        + " cand=" + engine.candidates().size()
                        + " " + elapsedMs(t0) + "ms");
                afterChange();
                showFeedback(toggleFeedback(toggle));
                hapticGestureTick();
                feedback();
                return;
            }
        }
        boolean ok = engine.cycle(delta);
        logPerf("candFlick delta=" + delta + " ok=" + ok
                + " cand=" + engine.candidates().size()
                + " " + elapsedMs(t0) + "ms");
        if (ok) {
            afterChange();
            hapticGestureTick();
            feedback();
        }
    }

    private boolean updateSideDeleteCandidate(float x, float y, float dx, float dy, float moveSlop) {
        boolean changed = false;
        float sideDx = Math.max(48f * kit.density, contentWidth() * 0.09f);
        float sideDy = Math.max(32f * kit.density, touchSlop * 2f);
        if (sideDeleteCandidate) {
            if (Math.abs(dy) > sideDy || dx > -moveSlop) {
                sideDeleteCandidate = false;
                cancelSideDeleteHold();
                changed = true;
            } else if (Math.hypot(x - sideDeleteLastX, y - sideDeleteLastY) > 3f * kit.density) {
                sideDeleteLastX = x;
                sideDeleteLastY = y;
                scheduleSideDeleteHold();
            }
        }
        boolean holdDeleteOn = Boolean.TRUE.equals(engine.settings().get("holdSwipeDelete"));
        if (swiping && !sideDeleteActive && !sideDeleteCandidate && holdDeleteOn && downKeyIndex >= 0
                && dx < -sideDx && Math.abs(dy) < sideDy) {
            Engine.Key startKey = engine.layout().keys.get(downKeyIndex);
            if (startKey.kind != 5 && startKey.kind != 14) {
                cancelAccentTimer();
                sideDeleteCandidate = true;
                sideDeleteLastX = x;
                sideDeleteLastY = y;
                scheduleSideDeleteHold();
                changed = true;
            }
        }
        return changed;
    }

    private boolean updateKeyGesture(MotionEvent event, float x, float y, float dx, float dy) {
        if (!swiping || downKeyIndex < 0) return false;
        if (slideModifierCandidate) {
            int hit = findSlideTarget(x, y);
            if (hit != pressedKeyIndex) {
                pressedKeyIndex = hit;
                return true;
            }
            return false;
        }
        Engine.Key startKey = engine.layout().keys.get(downKeyIndex);
        if (startKey.kind == 5) {
            float threshold = Math.max(28f * kit.density, contentWidth() * 0.06f);
            if (!spaceSwipeSwitch && Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(dy)) {
                spaceSwipeSwitch = true;
                pressedKeyIndex = -1;
                cancelAccentTimer();
                return true;
            }
            return false;
        }
        if (startKey.kind == 14 && ".".equals(startKey.label)) {
            if (!punctFlickHandled
                    && FlickGesture.withinDuration(SystemClock.uptimeMillis() - downTime)
                    && FlickGesture.vertical(dx, dy, verticalFlickThreshold(startKey, 12f), 1f)) {
                applyPunctFlick(FlickGesture.delta(dy));
                return true;
            }
            return false;
        }
        if (startKey.kind == 1) {
            boolean changed = false;
            if (event.getPointerCount() <= 1) {
                int hist = event.getHistorySize();
                float offset = contentLeft();
                for (int h = 0; h < hist; h++) {
                    addTracePoint(toLayoutX(event.getHistoricalX(0, h) - offset),
                            toLayoutY(event.getHistoricalY(0, h)));
                }
                addTracePoint(toLayoutX(x), toLayoutY(y));
                changed = true;
            }
            int hit = nearestLetterKey(x, y);
            if (hit >= 0 && hit != pressedKeyIndex) {
                pressedKeyIndex = hit;
                changed = true;
            }
            return changed;
        }
        int nextPressed = findKey(x, y) == downKeyIndex ? downKeyIndex : -1;
        if (nextPressed != pressedKeyIndex) {
            pressedKeyIndex = nextPressed;
            return true;
        }
        return false;
    }

    private void applyPunctFlick(int delta) {
        punctFlickHandled = true;
        punctuation.cycle(delta);
        logPerf("punctFlick delta=" + delta + " sign=" + punctuation.current());
        feedback();
        invalidate();
    }

    private boolean handleTouchUp(float x, float y) {
        cancelDeleteRepeat();
        cancelAccentTimer();
        if (SystemClock.uptimeMillis() - downTime > 200 && feedback.vibrateEnabled() && !feedback.hapticTicksOn()) {
            try {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } catch (Exception ignored) {
            }
        }
        if (quickActions.active()) {
            int selected = quickActions.selected();
            String id = quickActions.idAt(selected);
            quickActions.reset();
            resetTouch();
            invalidate();
            if (id != null) handleQuickAction(id);
            return true;
        }
        if (isEmojiSearchRowMode() && downKeyIndex >= 0) {
            int endKey = findKey(x, y);
            int startKey = downKeyIndex;
            resetTouch();
            if (endKey == startKey && startKey >= 0 && startKey < engine.layout().keys.size()) {
                emojiPanel.handleSearchRowKey(startKey);
            }
            invalidate();
            return true;
        }
        if (emojiPanel.hasPanelTouch()) {
            return emojiPanel.finishTouch(x, y);
        }
        if (clipboardPanel.hasPanelTouch()) {
            return clipboardPanel.finishTouch(x, y);
        }
        if (spaceMenuOpened) {
            resetTouch();
            return true;
        }
        if (downToolbar >= 0) {
            return finishToolbarTouch(x, y);
        }
        if (contextFixPressed) {
            return finishContextFixTouch(x, y);
        }
        if (downCandidate >= 0) {
            return finishCandidateTouch(x, y);
        }
        if (accentActive) {
            return finishHoldPanelTouch();
        }
        if (slideModifierCandidate && swiping) {
            return finishSlideModifier(x, y);
        }
        if (spaceSwipeSwitch) {
            resetTouch();
            feedback();
            toggleLanguage();
            invalidate();
            return true;
        }
        if (!punctFlickHandled && downKeyIndex >= 0 && downKeyIndex < engine.layout().keys.size()) {
            Engine.Key startKey = engine.layout().keys.get(downKeyIndex);
            if (startKey.kind == 14 && ".".equals(startKey.label)) {
                long duration = SystemClock.uptimeMillis() - downTime;
                float dxUp = x - downX;
                float dyUp = y - downY;
                if (FlickGesture.withinDuration(duration)
                        && FlickGesture.vertical(dxUp, dyUp, verticalFlickThreshold(startKey, 12f), 1f)) {
                    applyPunctFlick(FlickGesture.delta(dyUp));
                }
            }
        }
        if (punctFlickHandled) {
            resetTouch();
            invalidate();
            return true;
        }
        if (sideDeleteActive) {
            resetTouch();
            invalidate();
            return true;
        }
        if (sideDeleteCandidate && !sideDeleteActive) {
            cancelSideDeleteHold();
            sideDeleteCandidate = false;
        }
        if (downKeyIndex >= 0 && finishFlick(x, y)) {
            return true;
        }
        return finishSwipeOrTap(x, y);
    }

    private boolean finishToolbarTouch(float x, float y) {
        int chosen = downToolbar;
        boolean fire = toolbarAt(x, y) == chosen;
        resetTouch();
        if (fire) {
            if (chosen == 0) {
                engine.toggleLanguage();
                afterChange();
            } else {
                feedback();
                openToolbar(chosen);
            }
        }
        invalidate();
        return true;
    }

    private boolean finishContextFixTouch(float x, float y) {
        boolean fire = candidateStrip.contextFixContains(x, y);
        resetTouch();
        if (fire && engine != null && engine.acceptContextFix()) {
            logPerf("context fix accepted");
            feedback();
            afterChange();
        }
        invalidate();
        return true;
    }

    private boolean finishCandidateTouch(float x, float y) {
        int c = candidateAt(x, y);
        int chosen = downCandidate;
        String chosenText = downCandidateText;
        boolean flicked = candidateFlickHandled;
        boolean forgotten = candidateLongPressed;
        long duration = SystemClock.uptimeMillis() - downTime;
        float dxUp = x - downX;
        float dyUp = y - downY;
        int flickDelta = 0;
        if (!flicked && !forgotten
                && FlickGesture.withinDuration(duration)
                && FlickGesture.vertical(dxUp, dyUp, candidateFlickThreshold(), 1.2f)) {
            flickDelta = FlickGesture.delta(dyUp);
        }
        resetTouch();
        if (flickDelta != 0) {
            cycleCandidateFromFlick(flickDelta);
        } else if (!flicked && !forgotten && c == chosen && chosen >= 0) {
            if (!chosenText.isEmpty()) engine.chooseText(chosenText);
            else engine.choose(chosen);
            afterChange();
        }
        invalidate();
        return true;
    }

    private boolean finishHoldPanelTouch() {
        int chosen = pressedAccent;
        List<String> opts = accentOptions;
        int keyIdx = accentKeyIndex;
        boolean punct = keyIdx >= 0 && keyIdx < engine.layout().keys.size()
                && engine.layout().keys.get(keyIdx).kind == 14;
        String picked = chosen >= 0 && chosen < opts.size() ? opts.get(chosen) : null;
        resetTouch();
        if (chosen >= 0 && chosen < opts.size()) {
            if (punct) engine.tap(opts.get(chosen));
            else engine.insertAccent(opts.get(chosen));
        } else if (keyIdx >= 0 && keyIdx < engine.layout().keys.size()) {
            engine.tap(engine.layout().keys.get(keyIdx).label);
        }
        logPerf("hold pick key=" + keyIdx + " value=" + (picked != null ? picked : "base")
                + " punct=" + punct);
        afterChange();
        invalidate();
        return true;
    }

    private boolean finishFlick(float x, float y) {
        if (downKeyIndex < 0 || downKeyIndex >= engine.layout().keys.size()) return false;
        Engine.Key startKey = engine.layout().keys.get(downKeyIndex);
        if (startKey.kind != 1) return false;
        long duration = SystemClock.uptimeMillis() - downTime;
        float dxUp = x - downX;
        float dyUp = y - downY;
        if (!FlickGesture.withinDuration(duration)
                || !FlickGesture.vertical(dxUp, dyUp, verticalFlickThreshold(startKey, 14f), 1.2f)) {
            return false;
        }
        int delta = FlickGesture.delta(dyUp);
        long t0 = System.nanoTime();
        if (delta < 0) {
            // Swipe up reverts autocorrection first, then toggles the kept
            // typed word (learn/forget/re-learn) on later swipes.
            int toggle = engine.toggleCurrentWord();
            if (toggle != 0) {
                logPerf("flick delta=" + delta + " dur=" + duration
                        + " toggle=" + toggle + " cand=" + engine.candidates().size()
                        + " " + elapsedMs(t0) + "ms");
                afterChange();
                showFeedback(toggleFeedback(toggle));
                feedback();
                resetTouch();
                invalidate();
                return true;
            }
        }
        boolean ok = engine.cycle(delta);
        logPerf("flick delta=" + delta + " dur=" + duration
                + " ok=" + ok + " cand=" + engine.candidates().size()
                + " " + elapsedMs(t0) + "ms");
        if (ok) {
            afterChange();
            hapticGestureTick();
            feedback();
        }
        resetTouch();
        invalidate();
        return true;
    }

    private boolean finishSwipeOrTap(float x, float y) {
        boolean wasSwiping = swiping;
        int startKey = downKeyIndex;
        float dxUp = x - downX;
        float dyUp = y - downY;
        long swipeDuration = Math.max(1L, SystemClock.uptimeMillis() - downTime);
        if (wasSwiping && startKey >= 0 && startKey < engine.layout().keys.size()) {
            Engine.Key key = engine.layout().keys.get(startKey);
            if (key.kind == 1) {
                addTracePoint(toLayoutX(x), toLayoutY(y));
                if (FlickGesture.withinDuration(swipeDuration)
                        && FlickGesture.vertical(dxUp, dyUp, verticalFlickThreshold(key, 14f), 1.2f)) {
                    resetTouch();
                    invalidate();
                    return true;
                }
            }
        }
        if (wasSwiping && swipeTrace.size() >= 3) {
            double[] xs = swipeTrace.xs();
            double[] ys = swipeTrace.ys();
            long duration = swipeDuration;
            Engine eng = engine;
            resetTouch();
            final long swipedAt = System.nanoTime();
            final int pointCount = xs.length;
            eng.swipeAsync(xs, ys, duration, done -> {
                long ms = elapsedMs(swipedAt);
                logPerf("swipe trace=" + pointCount + " dur=" + duration + " done=" + done + " " + ms + "ms");
                if (!isReady()) return;
                if (done) {
                    afterChange();
                    hapticGestureTick();
                }
                invalidate();
            });
            invalidate();
            return true;
        }
        if (startKey >= 0 && !deleteRepeated) {
            finishTap(startKey, x, y);
        } else {
            resetTouch();
        }
        invalidate();
        return true;
    }

    private static boolean isSlideModifierKey(Engine.Key key) {
        if (key == null) return false;
        if (key.kind == 2 || key.kind == 15) return true;
        if (key.kind == 17) {
            return "symbols".equals(key.label) || "ABC".equals(key.label);
        }
        return false;
    }

    private float slideMoveSlop() {
        return Math.max(touchSlop, 14f * kit.density);
    }

    private int findSlideTarget(float x, float y) {
        if (!isReady() || downKeyIndex < 0 || downKeyIndex >= engine.layout().keys.size()) {
            return -1;
        }
        int idx = findKey(x, y);
        if (idx < 0 || idx == downKeyIndex || idx >= engine.layout().keys.size()) return -1;
        Engine.Key start = engine.layout().keys.get(downKeyIndex);
        Engine.Key target = engine.layout().keys.get(idx);
        if (target.label == null || target.label.isEmpty()) return -1;
        if (target.label.codePointCount(0, target.label.length()) != 1) return -1;
        int cp = target.label.codePointAt(0);
        if (start.kind == 2) {
            return target.kind == 1 && Character.isLetter(cp) ? idx : -1;
        }
        if (target.kind == 1 || target.kind == 13 || target.kind == 14) {
            if (cp == 0x21E7) return -1;
            return idx;
        }
        return -1;
    }

    private boolean finishSlideModifier(float x, float y) {
        int startKey = downKeyIndex;
        boolean hasStart = startKey >= 0 && startKey < engine.layout().keys.size();
        Engine.Key modKey = hasStart ? engine.layout().keys.get(startKey) : null;
        boolean fromShift = modKey != null && modKey.kind == 2;
        float dx = x - downX;
        float dy = y - downY;
        boolean moved = Math.hypot(dx, dy) > slideMoveSlop();
        int targetIdx = moved ? findSlideTarget(x, y) : -1;
        Engine.Key target = hasStart && targetIdx >= 0 && targetIdx < engine.layout().keys.size()
                ? engine.layout().keys.get(targetIdx) : null;
        String modLabel = modKey != null ? modKey.label : "?";
        int modKind = modKey != null ? modKey.kind : -1;
        String targetLabel = target != null ? target.label : "";
        resetTouch();
        long t0 = System.nanoTime();
        boolean ok = false;
        if (target != null && isReady()) {
            ok = engine.slideTap(targetLabel, fromShift);
            logPerf("slide mod=" + modLabel + " kind=" + modKind + " target=" + targetLabel
                    + " shift=" + fromShift + " ok=" + ok + " " + elapsedMs(t0) + "ms");
        } else {
            logPerf("slide mod=" + modLabel + " kind=" + modKind + " target=- cancel");
        }
        if (ok) {
            afterChange();
            hapticGestureTick();
        }
        invalidate();
        return true;
    }

    private void finishTap(int startKey, float x, float y) {
        int endKey = findKey(x, y);
        boolean fire = endKey == startKey;
        if (!fire && isReady()) {
            Engine.Key k = engine.layout().keys.get(startKey);
            fire = (k.kind == 5 || k.kind == 6 || k.kind == 3 || k.kind == 2)
                    && y >= stripH && Math.abs(x - downX) < contentWidth() * 0.08f;
        }
        Engine.Key tapped = fire ? engine.layout().keys.get(startKey) : null;
        resetTouch();
        if (tapped == null) return;
        if (tapped.kind == 13) {
            feedback();
            toggleEmojiPanel();
        } else if (tapped.kind == 14 && punctuation.isPeriodKey(tapped.label)) {
            String symbol = punctuation.takeAndReset();
            long t0 = System.nanoTime();
            boolean ok = engine.tap(symbol);
            logPerf("tap punct=" + symbol + " ok=" + ok
                    + " " + elapsedMs(t0) + "ms");
            if (ok) afterChange();
        } else {
            long t0 = System.nanoTime();
            double tapDx = 0.0, tapDy = 0.0;
            if (tapped.w > 0f && tapped.h > 0f) {
                tapDx = (toLayoutX(x) - tapped.x) / tapped.w;
                tapDy = (toLayoutY(y) - tapped.y) / tapped.h;
                if (tapDx < -1.0) tapDx = -1.0;
                if (tapDx > 1.0) tapDx = 1.0;
                if (tapDy < -1.0) tapDy = -1.0;
                if (tapDy > 1.0) tapDy = 1.0;
            }
            boolean ok = tapped.kind == 1
                    ? engine.tapAt(tapped.label, tapDx, tapDy)
                    : engine.tap(tapped.label);
            long ms = elapsedMs(t0);
            if (ms >= 3) {
                logPerf("tap=" + tapped.label + " ok=" + ok + " " + ms
                        + "ms cand=" + engine.candidates().size() + " text=" + engine.text().length());
            }
            if (ok) afterChange();
        }
    }


    // ------------------------------------------------------------ quick actions

    private void handleQuickAction(String id) {
        if (id == null) return;
        logPerf("quickAction=" + id);
        feedback();
        openAction(id);
    }

    // ---------------------------------------------------------- one-handed swipe

    private void applyOneHandedSwipe(String side) {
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

    private void toggleEmojiPanel() {
        if (panelMode == PanelMode.LETTERS) setPanelMode(PanelMode.EMOJI);
        else setPanelMode(PanelMode.LETTERS);
    }

    private boolean beginEmojiSearchRowKeyTouch(float x, float y) {
        downKeyIndex = findKey(x, y);
        pressedKeyIndex = downKeyIndex;
        tracking = downKeyIndex >= 0;
        if (downKeyIndex >= 0) {
            feedbackFor(engine.layout().keys.get(downKeyIndex));
        }
        invalidate();
        return true;
    }

    private void drawPanelStrip(Canvas canvas, float width, Engine.Theme theme,
                                ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        toolbarRectCount = 0;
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

    private String langCode() {
        return engine != null ? engine.lang() : "ru";
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelDeleteRepeat();
        cancelAccentTimer();
        cancelSideDeleteRepeat();
        cancelCandidateLongPress();
        dismissPopover();
    }
}

