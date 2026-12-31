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
import ru.betterkb.mobile.panels.EmojiCatalog;
import ru.betterkb.mobile.input.FlickGesture;
import ru.betterkb.mobile.input.PunctuationCycle;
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
public class KeyboardView extends View {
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

    private final float density;
    private final float toolbarH;
    private final float stripH;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tracePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final List<RectF> candidateRects = new ArrayList<>();
    private int candidateRectCount = 0;
    private final List<String> candidateTexts = new ArrayList<>();
    private PanelMode panelMode = PanelMode.LETTERS;
    private final List<String> quickActionIds = new ArrayList<>();
    private boolean quickActionsActive = false;
    private int quickActionSelected = -1;
    private final List<RectF> quickActionRects = new ArrayList<>();
    private EmojiCatalog emojiCatalog;
    private final List<String> emojiItems = new ArrayList<>();
    private int emojiCategory = 0;
    private int emojiPage = 0;
    private boolean emojiSearchActive = false;
    private String emojiQuery = "";
    private int emojiSearchLang = 0;
    private final List<RectF> emojiGridRects = new ArrayList<>();
    private final List<String> emojiGridTexts = new ArrayList<>();
    private final List<RectF> emojiTabRects = new ArrayList<>();
    private final List<RectF> emojiMiniRects = new ArrayList<>();
    private final List<String> emojiMiniLabels = new ArrayList<>();
    private final List<RectF> emojiRibbonRects = new ArrayList<>();
    private final List<String> emojiRibbonTexts = new ArrayList<>();
    private final List<RectF> clipCardRects = new ArrayList<>();
    private final List<RectF> clipPinRects = new ArrayList<>();
    private final List<Integer> clipCardEntries = new ArrayList<>();
    private final RectF clipPasteRect = new RectF();
    private final RectF clipClearRect = new RectF();
    private final RectF clipSearchRect = new RectF();
    private float clipboardScrollY = 0f;
    private int panelDownKind = 0;
    private int panelDownIndex = -1;
    private float panelDragDx = 0f;
    private float panelDragDy = 0f;
    private float panelDownX = 0f;
    private float panelDownY = 0f;
    private float panelStartScroll = 0f;
    private boolean panelMoved = false;
    private boolean emojiSearchCursor = false;
    private final RectF contextFixRect = new RectF();
    private boolean contextFixPressed = false;
    private final List<RectF> toolbarRects = new ArrayList<>();
    private int toolbarRectCount = 0;
    private final List<float[]> trace = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int touchSlop;
    private Typeface keyFont;
    private Typeface boldFont;
    private final Typeface iconFont;
    private String fontFile = "Gilroy-Medium.ttf";
    private Accents accents;

    private Engine engine;
    private boolean starting;
    private Listener listener;
    private String lastText = "";
    private String lastLayoutKey = "";
    private int themeIndex = 0;
    private AudioManager audio;
    private AccessibilityManager accessibilityManager;
    private final List<String> animCandidates = new ArrayList<>();
    private String animFixOld = "";
    private String animFixNew = "";
    private long candidateAnimStart = 0L;
    private static final long CANDIDATE_ANIM_MS = 120L;
    private enum PanelMode { LETTERS, EMOJI, CLIPBOARD }
    private static final long EMOJI_SEARCH_DEBOUNCE_MS = 0L;
    private Engine.Theme cachedTheme;
    private boolean cachedBoxed;
    private ThemeRoles.Family cachedFamily;
    private ThemeRoles.Metrics cachedMetrics;
    private boolean cachedDarkSurface;
    private int cachedSurface;
    private Shader cachedGradient;
    private float cachedGradientW, cachedGradientH;
    private int cachedGradientSurface, cachedGradientStop2, cachedGradientStop3;
    private float cachedGradientTop;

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
    private boolean twoFingerActive = false;
    private boolean twoFingerEvaluated = false;
    private float twoFingerStartX;
    private float twoFingerStartY;
    private float twoFingerLastX;
    private float twoFingerLastY;
    private long twoFingerStartTime;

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

    private boolean soundEnabled = true;
    private boolean vibrateEnabled = true;
    private float soundVolume = 0.6f;
    private int hapticDurationMs = HapticSettings.DEFAULT_DURATION_MS;
    private Vibrator vibrator;
    private long lastHapticPulseAt = 0L;
    private static final long HAPTIC_THROTTLE_MS = 30L;
    private static final int HAPTIC_TICK_CURSOR_MS = 8;
    private static final int HAPTIC_TICK_GESTURE_MS = 12;
    private static final int HAPTIC_TICK_LONG_MS = 20;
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
        density = context.getResources().getDisplayMetrics().density;
        toolbarH = 0f;
        stripH = 30f * density;
        strokePaint.setStyle(Paint.Style.STROKE);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription(context.getString(R.string.keyboard_content_description));
        accessibilityManager = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        tracePaint.setStyle(Paint.Style.STROKE);
        tracePaint.setStrokeCap(Paint.Cap.ROUND);
        tracePaint.setStrokeJoin(Paint.Join.ROUND);
        tracePaint.setStrokeWidth(4f * density);
        iconFont = loadFont(context, "data/fonts/flicon.ttf", Typeface.DEFAULT);
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        SharedPreferences prefs = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        fontFile = prefs.getString("keyboard_font", "Gilroy-Medium.ttf");
        keyFont = loadFont(context, "data/fonts/" + fontFile, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        boldFont = loadFont(context, "data/fonts/Gilroy-Bold.otf", Typeface.DEFAULT_BOLD);
        soundEnabled = prefs.getBoolean("sound", true);
        vibrateEnabled = prefs.getBoolean("vibrate", true);
        soundVolume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60))) / 100f;
        hapticDurationMs = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        initVibrator();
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

    private static Typeface loadFont(Context context, String path, Typeface fallback) {
        try {
            return Typeface.createFromAsset(context.getAssets(), path);
        } catch (Exception e) {
            return fallback;
        }
    }

    public void setBottomInset(int px) {
        int value = Math.max(0, px);
        if (value == bottomInset) return;
        bottomInset = value;
        requestLayout();
        invalidate();
    }

    public void setFeedback(boolean sound, boolean vibrate) {
        soundEnabled = sound;
        vibrateEnabled = vibrate;
        getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putBoolean("sound", sound).putBoolean("vibrate", vibrate).apply();
    }

    private void loadQuickActions() {
        quickActionIds.clear();
        quickActionIds.addAll(QuickActionsPrefs.load(getContext()));
    }

    private void ensureEmojiCatalog() {
        if (emojiCatalog == null) emojiCatalog = EmojiCatalog.load(getContext());
    }

    public boolean soundEnabled() { return soundEnabled; }
    public boolean vibrateEnabled() { return vibrateEnabled; }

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
            ensureEmojiCatalog();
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

    public void reloadFromState() {
        if (!isReady()) return;
        SharedPreferences prefs = getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        sizeKey = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        sizeScale = KeyboardSize.factor(sizeKey);
        oneHandedSide = normalizeOneHandedSide(prefs.getString("one_handed_side", "off"));
        String savedLabel = prefs.getString("space_label", "layout");
        spaceLabelMode = ("app".equals(savedLabel) || "off".equals(savedLabel)) ? savedLabel : "layout";
        soundEnabled = prefs.getBoolean("sound", true);
        vibrateEnabled = prefs.getBoolean("vibrate", true);
        soundVolume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60))) / 100f;
        hapticDurationMs = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        initVibrator();
        boxedKeys = prefs.getBoolean("boxed_keys", false);
        String wantedFont = prefs.getString("keyboard_font", "Gilroy-Medium.ttf");
        if (!wantedFont.equals(fontFile)) {
            fontFile = wantedFont;
            keyFont = loadFont(getContext(), "data/fonts/" + fontFile,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        String savedTheme = prefs.getString("theme", "");
        if (!savedTheme.isEmpty()) engine.setTheme(savedTheme);
        String savedLang = prefs.getString("language", "");
        if (!savedLang.isEmpty()) engine.setLanguage(savedLang);
        loadQuickActions();
        ensureEmojiCatalog();
        if (panelMode == PanelMode.EMOJI && !emojiSearchAvailable()) emojiSearchActive = false;
        refreshEmojiItems();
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

    private void afterChange() {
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
        if (engine == null || !engine.isOpen()) return;
        if (accessibilityManager == null || !accessibilityManager.isEnabled()) return;
        Context context = getContext();
        StringBuilder sb = new StringBuilder(context.getString(R.string.keyboard_content_description));
        if (engine.hasContextFix()) {
            sb.append(context.getString(R.string.a11y_summary_fix,
                    engine.contextFixOld(), engine.contextFixNew()));
        }
        List<String> cs = engine.candidates();
        if (!cs.isEmpty()) {
            StringBuilder suggestions = new StringBuilder();
            int n = Math.min(3, cs.size());
            for (int i = 0; i < n; i++) {
                if (i > 0) suggestions.append(", ");
                suggestions.append(cs.get(i));
            }
            sb.append(context.getString(R.string.a11y_summary_suggestions, suggestions));
        }
        setContentDescription(sb.toString());
    }

    private boolean touchExplorationEnabled() {
        return accessibilityManager != null && accessibilityManager.isTouchExplorationEnabled();
    }

    private void announceKey(Engine.Key key) {
        if (!touchExplorationEnabled() || key == null) return;
        Context context = getContext();
        if (key.kind == 5) {
            announceForAccessibility(context.getString(R.string.a11y_space));
        } else if (key.kind == 6) {
            announceForAccessibility(context.getString(R.string.a11y_delete));
        } else if (key.kind == 3) {
            announceForAccessibility(context.getString(R.string.a11y_enter));
        } else if (key.kind == 13) {
            announceForAccessibility(context.getString(R.string.a11y_emoji_actions));
        } else if (key.kind == 1) {
            String label = engine != null && engine.shiftActive()
                    ? key.labelUpper : key.labelLower;
            announceForAccessibility(label);
        } else if (key.kind == 14) {
            announceForAccessibility(key.label);
        }
    }

    private void feedback() {
        feedbackSound(AudioManager.FX_KEY_CLICK);
    }

    private void feedbackFor(Engine.Key key) {
        int effect = AudioManager.FX_KEY_CLICK;
        if (key.kind == 5) {
            effect = AudioManager.FX_KEYPRESS_SPACEBAR;
        } else if (key.kind == 6) {
            effect = AudioManager.FX_KEYPRESS_DELETE;
        } else if (key.kind == 3) {
            effect = AudioManager.FX_KEYPRESS_RETURN;
        } else if (key.kind == 1 || key.kind == 2 || key.kind == 14 || key.kind == 15) {
            effect = AudioManager.FX_KEYPRESS_STANDARD;
        }
        feedbackSound(effect);
    }

    private void initVibrator() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager manager = (VibratorManager) getContext()
                        .getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                vibrator = manager != null ? manager.getDefaultVibrator() : null;
            } else {
                vibrator = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            }
        } catch (Exception ignored) {
            vibrator = null;
        }
    }

    private boolean hapticTicksOn() {
        return engine != null && engine.flag("flag_haptic_ticks");
    }

    private boolean hapticsAllowedBySystem() {
        if (!vibrateEnabled) return false;
        try {
            if (audio != null && audio.getRingerMode() == AudioManager.RINGER_MODE_SILENT) {
                return false;
            }
        } catch (Exception ignored) {
        }
        try {
            if (Settings.System.getInt(getContext().getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) {
                return false;
            }
        } catch (Exception ignored) {
        }
        return true;
    }

    private void hapticPulse(int durationMs) {
        if (!hapticsAllowedBySystem()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastHapticPulseAt < HAPTIC_THROTTLE_MS) return;
        lastHapticPulseAt = now;
        try {
            Vibrator v = vibrator;
            if (v == null || !v.hasVibrator()) return;
            int ms = Math.max(1, Math.min(HapticSettings.MAX_DURATION_MS, durationMs));
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {
        }
    }

    public void hapticCursorTick() {
        if (hapticTicksOn()) hapticPulse(HAPTIC_TICK_CURSOR_MS);
    }

    private void hapticGestureTick() {
        if (hapticTicksOn()) hapticPulse(HAPTIC_TICK_GESTURE_MS);
    }

    private void hapticLongPressTick() {
        if (hapticTicksOn()) hapticPulse(HAPTIC_TICK_LONG_MS);
    }

    private void feedbackSound(int effect) {
        if (vibrateEnabled) {
            if (hapticTicksOn()) {
                hapticPulse(hapticDurationMs);
            } else {
                try {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                } catch (Exception ignored) {
                }
            }
        }
        if (soundEnabled && audio != null) {
            try {
                audio.playSoundEffect(effect, soundVolume);
            } catch (Exception ignored) {
            }
        }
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

    private boolean emojiSearchSplitEnabled() {
        return isReady() && engine.flag("flag_emoji_search_split");
    }

    private boolean emojiSearchRowEnabled() {
        return isReady() && engine.flag("flag_emoji_search_row") && !emojiSearchSplitEnabled();
    }

    private boolean emojiSearchAvailable() {
        return emojiSearchSplitEnabled() || emojiSearchRowEnabled();
    }

    private boolean isEmojiSearchRowMode() {
        return panelMode == PanelMode.EMOJI && emojiSearchActive && emojiSearchRowEnabled();
    }

    private boolean panelShowsLetterKeys() {
        return isEmojiSearchRowMode();
    }

    private float emojiRibbonHeight() {
        return 36f * density;
    }

    private float keyTopOffset() {
        return isEmojiSearchRowMode() ? emojiRibbonHeight() : 0f;
    }

    private float bottomRowTop() {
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
            h = stripH + 190f * density * sizeScale + bottomInset;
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
        return FlickGesture.threshold(touchSlop, density, keyHeightPx, minDp, 0.45f);
    }

    private float candidateFlickThreshold() {
        return FlickGesture.threshold(touchSlop, density, stripH, 12f, 0.45f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int viewWidth = getWidth();
        int height = getHeight();
        if (viewWidth == 0 || height == 0) return;
        long drawStart = System.nanoTime();
        if (!isReady()) {
            fill.setShader(null);
            fill.setColor(0xFF141E30);
            canvas.drawRect(0, 0, viewWidth, height, fill);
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
        ensureThemeCache(theme);
        ThemeRoles.Metrics metrics = cachedMetrics;
        boolean darkSurface = cachedDarkSurface;
        int surface = cachedSurface;
        float scaleX = KeyboardGeometry.xScale(width, layout.width);
        float scaleY = KeyboardGeometry.yScale(width, sizeScale);
        float kbTop = stripH;

        Path dockPath = docked ? oneHandedDockPath(width, height, dockSide) : null;

        // Background: theme gradient (bg1 -> bg2 -> bg3) or flat fill.
        if (dockPath != null) {
            canvas.save();
            canvas.clipPath(dockPath);
        }
        fill.setShader(null);
        fill.setColor(surface);
        canvas.drawRect(0, 0, width, height, fill);
        int stop2 = ThemeRoles.gradientStop(theme.bg2, surface, surface);
        int stop3 = ThemeRoles.gradientStop(theme.bg3, stop2, stop2);
        if (ThemeRoles.shouldDrawGradient(metrics.gradient, surface, stop2, stop3)) {
            if (cachedGradient == null || cachedGradientW != width || cachedGradientH != height
                    || cachedGradientSurface != surface || cachedGradientStop2 != stop2
                    || cachedGradientStop3 != stop3 || cachedGradientTop != kbTop) {
                cachedGradient = new LinearGradient(0, kbTop, 0, height,
                        new int[]{surface, stop2, stop3}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
                cachedGradientW = width;
                cachedGradientH = height;
                cachedGradientSurface = surface;
                cachedGradientStop2 = stop2;
                cachedGradientStop3 = stop3;
                cachedGradientTop = kbTop;
            }
            fill.setShader(cachedGradient);
            canvas.drawRect(0, kbTop, width, height, fill);
            fill.setShader(null);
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
        float radiusPx = metrics.radiusDp * density;
        float insetX = metrics.insetXDp * density;
        float insetY = metrics.insetYDp * density;
        int keyShadow = ThemeRoles.keyShadowColor(darkSurface);
        for (int i = 0; i < layout.keys.size(); i++) {
            Engine.Key key = layout.keys.get(i);
            if (panelMode != PanelMode.LETTERS && !panelShowsLetterKeys() && key.y < 400f) continue;
            float kx = key.x * scaleX;
            float ky = keysTop + key.y * scaleY;
            float kw = key.w * scaleX;
            float kh = key.h * scaleY;
            float ix = Math.min(insetX, kw * 0.18f);
            float iy = Math.min(insetY, kh * 0.18f);
            rect.set(kx - kw / 2f + ix, ky - kh / 2f + iy,
                    kx + kw / 2f - ix, ky + kh / 2f - iy);
            boolean pressed = i == pressedKeyIndex || (i == accentKeyIndex && accentActive)
                    || (key.kind == 13 && panelMode == PanelMode.EMOJI && !quickActionsActive);
            boolean drawCap;
            if (key.kind == 5) {
                drawCap = !theme.prefersNoSpaceShape || pressed;
            } else if (key.kind == 1) {
                drawCap = metrics.letterKeycaps || pressed;
            } else {
                drawCap = metrics.buttonKeycaps || pressed;
            }
            int bg = drawCap ? keyBackground(key, theme, pressed, surface, darkSurface) : surface;
            if (drawCap) {
                if (metrics.shadowHeightDp > 0f && !metrics.outline) {
                    float sh = metrics.shadowHeightDp * density;
                    fill.setColor(keyShadow);
                    canvas.drawRoundRect(rect.left, rect.top + sh, rect.right, rect.bottom + sh,
                            radiusPx, radiusPx, fill);
                }
                fill.setColor(bg);
                canvas.drawRoundRect(rect, radiusPx, radiusPx, fill);
                if (metrics.outline) {
                    strokePaint.setColor(ThemeRoles.outlineColor(theme.keyFg, theme.hoverFg, bg, darkSurface));
                    strokePaint.setStrokeWidth(1f * density);
                    canvas.drawRoundRect(rect, radiusPx, radiusPx, strokePaint);
                }
            }
            drawKeyLabel(canvas, key, rect, theme, bg, layout, false, darkSurface);
        }

        if (swiping && trace.size() > 1) {
            int traceColor = (theme.swipe >>> 24) != 0 ? theme.swipe
                    : (theme.selectedFg >>> 24) != 0 ? theme.selectedFg
                    : ThemeRoles.readable(surface, theme.keyFg);
            tracePaint.setColor(traceColor);
            Path path = new Path();
            boolean first = true;
            for (float[] p : trace) {
                float px = p[0] * scaleX;
                float py = keysTop + p[1] * scaleY;
                if (first) {
                    path.moveTo(px, py);
                    first = false;
                } else {
                    path.lineTo(px, py);
                }
            }
            canvas.drawPath(path, tracePaint);
        }
        if (pressedKeyIndex >= 0 && pressedKeyIndex < layout.keys.size() && !accentActive) {
            drawKeyPreview(canvas, layout.keys.get(pressedKeyIndex), layout, theme,
                    scaleX, scaleY, keysTop, width);
        }
        if (accentActive && !accentOptions.isEmpty()) {
            drawAccentPopup(canvas, theme);
        }
        if (quickActionsActive) {
            drawQuickActions(canvas, width, theme, metrics, surface, darkSurface);
        }
        if (dockPath != null) {
            drawOneHandedDockEdge(canvas, dockPath, theme, surface, darkSurface);
        }
        canvas.restore();
        long drawMs = elapsedMs(drawStart);
        if (drawMs >= 8) logPerf("draw " + viewWidth + "x" + height + " " + drawMs + "ms");
    }

    private Path oneHandedDockPath(float width, float height, String side) {
        float r = 14f * density;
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
        strokePaint.setColor(ThemeRoles.withAlpha(outline, 0x80));
        strokePaint.setStrokeWidth(1f * density);
        canvas.drawPath(dockPath, strokePaint);
    }

    private void ensureThemeCache(Engine.Theme theme) {
        if (theme == cachedTheme && boxedKeys == cachedBoxed) return;
        cachedTheme = theme;
        cachedBoxed = boxedKeys;
        cachedFamily = ThemeRoles.family(theme.style, theme.extra);
        cachedMetrics = ThemeRoles.metrics(cachedFamily, boxedKeys);
        cachedDarkSurface = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        cachedSurface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, cachedDarkSurface);
    }

    private static RectF pooledRect(List<RectF> pool, int index,
                                    float left, float top, float right, float bottom) {
        RectF r;
        if (index < pool.size()) {
            r = pool.get(index);
        } else {
            r = new RectF();
            pool.add(r);
        }
        r.set(left, top, right, bottom);
        return r;
    }

    private void drawKeyPreview(Canvas canvas, Engine.Key key, Engine.Layout layout,
                                Engine.Theme theme, float scaleX, float scaleY, float kbTop,
                                float width) {
        if (key.kind == 5) return;
        ensureThemeCache(theme);
        ThemeRoles.Metrics metrics = cachedMetrics;
        boolean darkSurface = cachedDarkSurface;
        float kx = key.x * scaleX;
        float ky = kbTop + key.y * scaleY;
        float popW = Math.max(42f * density, key.w * scaleX * 0.9f);
        float popH = 74f * density;
        float left = Math.max(4f * density, Math.min(width - popW - 4f * density, kx - popW / 2f));
        float top = ky - key.h * scaleY / 2f - popH - 4f * density;
        if (top < kbTop + 2f * density) top = kbTop + 2f * density;
        rect.set(left, top, left + popW, top + popH);
        int bg = ThemeRoles.hoverPopupBg(theme.hoverBg, theme.buttonBg, theme.bg1, darkSurface);
        float r = Math.max(1f, metrics.hoverRadiusDp) * density;
        int shadow = ThemeRoles.keyShadowColor(darkSurface);
        fill.setShader(null);
        fill.setColor(shadow);
        canvas.drawRoundRect(left, top + 2.5f * density, left + popW, top + popH + 2.5f * density, r, r, fill);
        fill.setColor(ThemeRoles.withAlpha(shadow, 0x55));
        canvas.drawRoundRect(left + 0.5f * density, top + 1.25f * density,
                left + popW + 0.5f * density, top + popH + 1.25f * density, r, r, fill);
        fill.setColor(bg);
        canvas.drawRoundRect(rect, r, r, fill);
        drawKeyLabel(canvas, key, rect, theme, bg, layout, true, darkSurface);
    }

    private void drawToolbarAndCandidates(Canvas canvas, float width, Engine.Theme theme,
                                          ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        toolbarRectCount = 0;
        candidateRectCount = 0;
        candidateRects.clear();
        candidateTexts.clear();
        contextFixRect.setEmpty();
        float top = toolbarH + 4f * density;
        float bottom = stripH - 4f * density;
        float radius = metrics.radiusDp * density;
        if (!feedbackText.isEmpty() && SystemClock.uptimeMillis() < feedbackUntil) {
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(15f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(ThemeRoles.candidateColor(
                    theme.selectedFg, theme.keyFg, surface, darkSurface));
            drawCentered(canvas, feedbackText, width / 2f, (top + bottom) / 2f, textPaint);
            return;
        }
        if (panelMode != PanelMode.LETTERS) return;
        List<String> candidates = engine.text().isEmpty()
                ? Collections.emptyList() : new ArrayList<>(engine.candidates());
        boolean hasFix = engine.hasContextFix();
        String fixOld = hasFix ? engine.contextFixOld() : "";
        String fixNew = hasFix ? engine.contextFixNew() : "";
        long now = SystemClock.uptimeMillis();
        if (!animFixOld.equals(fixOld) || !animFixNew.equals(fixNew)
                || !animCandidates.equals(candidates)) {
            animCandidates.clear();
            animCandidates.addAll(candidates);
            animFixOld = fixOld;
            animFixNew = fixNew;
            candidateAnimStart = now;
        }
        float animT = Math.min(1f, (now - candidateAnimStart) / (float) CANDIDATE_ANIM_MS);
        if (animT < 1f) postInvalidateOnAnimation();
        int animAlpha = Math.round(0.45f * 255f + 0.55f * 255f * animT);
        int selectedColor = ThemeRoles.candidateColor(theme.selectedFg, theme.keyFg, surface, darkSurface);
        int suggestionColor = ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface);
        String left = candidates.size() > 1 ? candidates.get(candidates.size() - 1) : "";
        String center = candidates.isEmpty() ? "" : candidates.get(0);
        String right = candidates.size() > 1 ? candidates.get(1) : "";
        String[] slots = {left, center, right};
        float margin = 6f * density;
        float gap = 3f * density;
        float slotW = (width - margin * 2f - gap * 2f) / 3f;
        candidateRects.clear();
        for (int i = 0; i < 3; i++) {
            String text = slots[i];
            if (text == null || text.isEmpty()) continue;
            float leftX = margin + i * (slotW + gap);
            RectF r = new RectF(leftX, top, leftX + slotW, bottom);
            candidateRects.add(r);
            candidateTexts.add(text);
            textPaint.setTypeface(i == 1 ? boldFont : keyFont);
            textPaint.setTextSize(17f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(i == 1 ? selectedColor : suggestionColor);
            textPaint.setAlpha(animAlpha);
            canvas.save();
            canvas.clipRect(r.left + 4f * density, r.top, r.right - 4f * density, r.bottom);
            drawCentered(canvas, text, r.centerX(), r.centerY(), textPaint);
            canvas.restore();
        }
        candidateRectCount = candidateRects.size();
        if (hasFix) {
            String fixLabel = engine.contextFixOld() + " → " + engine.contextFixNew();
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(14f * density);
            textPaint.setTextAlign(Paint.Align.LEFT);
            float tw = textPaint.measureText(fixLabel);
            float cw = Math.min(tw + 20f * density, 180f * density);
            RectF r = new RectF(6f * density, top + 2f * density,
                    6f * density + cw, bottom - 2f * density);
            contextFixRect.set(r);
            int pill = solidOrFallback(theme.actionBg,
                    ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
            fill.setColor(pill);
            canvas.drawRoundRect(r, radius, radius, fill);
            textPaint.setColor(readableOn(pill, theme.actionFg, theme));
            textPaint.setAlpha(animAlpha);
            canvas.save();
            canvas.clipRect(r.left + 6f * density, r.top, r.right - 6f * density, r.bottom);
            drawCenteredLeft(canvas, fixLabel, r.left + 10f * density, r.centerY(), textPaint);
            canvas.restore();
        }
        textPaint.setAlpha(255);
    }

    private boolean extensionsActive(String action) {
        if (engine == null) return false;
        List<String> ext = engine.extensions();
        switch (action) {
            case "editor": return ext.contains("extension_key_editor");
            case "launcher": return ext.contains("extension_key_launcher");
            default: return false;
        }
    }

    private static int solidOrFallback(int color, int fallback, int surface) {
        if ((color >>> 24) == 0) return fallback;
        return ThemeRoles.compositeOver(color, surface);
    }

    private int keyBackground(Engine.Key key, Engine.Theme theme, boolean pressed,
                               int surface, boolean darkSurface) {
        int bg;
        switch (key.kind) {
            case 1: // Letter
                bg = solidOrFallback(theme.keyBg,
                        ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 2: // Shift
                bg = solidOrFallback(engine.shiftActive() ? theme.actionBg : theme.buttonBg,
                        ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 3: // Enter
                bg = solidOrFallback(theme.actionBg,
                        ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 5: // Space
                bg = solidOrFallback(theme.spaceBg,
                        ThemeRoles.spaceFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 6: // Delete
            case 15: // Numbers
            case 17: // Action (ABC/symbols/mic)
            case 13: // Magic comma
            case 14: // Punctuation
            default:
                bg = solidOrFallback(theme.buttonBg,
                        ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
                break;
        }
        if (pressed) {
            bg = ThemeRoles.pressedBg(bg, theme.hoverBg, theme.actionBg, surface);
        }
        return bg;
    }

    private void drawKeyLabel(Canvas canvas, Engine.Key key, RectF r, Engine.Theme theme,
                              int bg, Engine.Layout layout, boolean hover, boolean darkSurface) {
        String label = key.label;
        String shown;
        float size = 22f * density;
        Typeface tf = keyFont;
        int preferred;
        switch (key.kind) {
            case 1: // Letter
                shown = engine.shiftActive() ? key.labelUpper : key.labelLower;
                size = Math.min(24f * density, r.height() * 0.50f);
                tf = keyFont;
                preferred = theme.keyFg;
                break;
            case 2: // Shift
                shown = engine.shiftActive() ? ICON_SHIFT_ON : ICON_SHIFT_OFF;
                size = 22f * density;
                tf = iconFont;
                preferred = engine.shiftActive() ? theme.actionFg : theme.buttonFg;
                break;
            case 3: // Enter
                shown = ICON_ENTER;
                size = 22f * density;
                tf = iconFont;
                preferred = theme.buttonFg;
                break;
            case 5: // Space
                if ("off".equals(spaceLabelMode)) {
                    shown = "";
                } else if ("app".equals(spaceLabelMode)) {
                    shown = "betterkb";
                } else {
                    shown = "ru".equals(engine.lang()) ? "RU" : "EN";
                }
                size = 13f * density;
                tf = boldFont;
                preferred = theme.spaceFg;
                break;
            case 6: // Delete
                shown = ICON_BACKSPACE;
                size = 22f * density;
                tf = iconFont;
                preferred = theme.buttonFg;
                break;
            case 15: // Numbers
                shown = ICON_NUMBERS;
                size = 20f * density;
                tf = iconFont;
                preferred = theme.buttonFg;
                break;
            case 13: // Magic / emoji key
                shown = ICON_EMOJI;
                size = 22f * density;
                tf = iconFont;
                preferred = theme.buttonFg;
                break;
            case 14: // Punctuation (period cycles through signs on flick)
                shown = punctuation.isPeriodKey(label) ? punctuation.current() : label;
                size = 22f * density;
                tf = keyFont;
                preferred = theme.buttonFg;
                break;
            case 17: // Action
                if ("ABC".equals(label)) {
                    shown = ICON_LETTERS;
                    tf = iconFont;
                    size = 20f * density;
                } else if ("symbols".equals(label)) {
                    shown = ICON_SYMBOLS;
                    tf = iconFont;
                    size = 20f * density;
                } else if ("mic".equals(label)) {
                    shown = ICON_MIC;
                    tf = iconFont;
                    size = 20f * density;
                } else {
                    shown = label;
                    tf = boldFont;
                    size = 16f * density;
                }
                preferred = theme.buttonFg;
                break;
            default:
                shown = label;
                size = key.w > 60f ? 18f * density : 21f * density;
                tf = keyFont;
                preferred = theme.buttonFg;
                break;
        }
        if (hover && (theme.hoverFg >>> 24) != 0) preferred = theme.hoverFg;
        if ((preferred >>> 24) == 0) {
            preferred = darkSurface ? 0xFFFFFFFF : 0xFF111827;
        }
        textPaint.setTypeface(tf);
        textPaint.setTextSize(size);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(readableOn(bg, preferred, theme));
        drawCentered(canvas, shown, r.centerX(), r.centerY(), textPaint);
        if (key.kind == 1 && key.hint != null && !key.hint.isEmpty()) {
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(11f * density);
            textPaint.setTextAlign(Paint.Align.RIGHT);
            int hintColor = ThemeRoles.hintColor(theme.keyFg, theme.suggestionFg);
            textPaint.setColor(readableOn(bg, hintColor, theme));
            canvas.drawText(key.hint, r.right - 5f * density, r.top + 14f * density, textPaint);
        }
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
        float cellW = 40f * density;
        float cellH = 44f * density;
        if (rows > 0) {
            float maxCellH = (getHeight() - 8f * density) / rows;
            if (maxCellH > 24f * density && cellH > maxCellH) cellH = maxCellH;
        }
        float maxCellW = (contentWidth() - 8f * density) / cols;
        if (maxCellW > 28f * density && cellW > maxCellW) cellW = maxCellW;
        float popW = cols * cellW;
        float popH = rows * cellH;
        float scaleX = xScale();
        float scaleY = yScale();
        float cx = key.x * scaleX;
        float kh = key.h * scaleY;
        float keyTop = stripH + key.y * scaleY - kh / 2f;
        float keyBottom = stripH + key.y * scaleY + kh / 2f;
        float top = keyTop - popH - 4f * density;
        if (top < 2f * density) top = keyBottom + 4f * density;
        if (top + popH > getHeight() - 2f * density) top = Math.max(2f * density, getHeight() - popH - 2f * density);
        float left = Math.max(4f * density, Math.min(contentWidth() - popW - 4f * density, cx - popW / 2f));
        if (left < 4f * density) left = 4f * density;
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

    private void drawAccentPopup(Canvas canvas, Engine.Theme theme) {
        int n = accentOptions.size();
        int cols = Math.max(1, Math.min(accentCols, n));
        int rows = (n + cols - 1) / cols;
        float cw = accentRect.width() / cols;
        float ch = accentRect.height() / rows;
        ThemeRoles.Metrics metrics = ThemeRoles.metrics(
                ThemeRoles.family(theme.style, theme.extra), boxedKeys);
        boolean darkSurface = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        int panelBg = ThemeRoles.hoverPanelBg(theme.hoverBg, theme.buttonBg, theme.bg1, darkSurface);
        int panelFg = ThemeRoles.hoverPanelFg(theme.hoverFg, theme.keyFg, panelBg, darkSurface);
        int selectedBg = ThemeRoles.hoverSelectedBg(panelBg, theme.hoverBg, theme.hoverFg,
                theme.actionBg, theme.bg1, darkSurface);
        int selectedFg = ThemeRoles.hoverSelectedFg(selectedBg, theme.hoverBg, theme.hoverFg,
                theme.actionFg, darkSurface);
        float r = Math.max(3f, metrics.hoverRadiusDp) * density;
        int shadow = ThemeRoles.keyShadowColor(darkSurface);
        fill.setShader(null);
        fill.setColor(shadow);
        canvas.drawRoundRect(accentRect.left, accentRect.top + 2f * density,
                accentRect.right, accentRect.bottom + 2f * density, r, r, fill);
        fill.setColor(ThemeRoles.withAlpha(shadow, 0x55));
        canvas.drawRoundRect(accentRect.left + 0.5f * density, accentRect.top + 1f * density,
                accentRect.right + 0.5f * density, accentRect.bottom + 1f * density, r, r, fill);
        fill.setColor(panelBg);
        canvas.drawRoundRect(accentRect, r, r, fill);
        strokePaint.setColor(ThemeRoles.outlineColor(theme.keyFg, theme.hoverFg, panelBg, darkSurface));
        strokePaint.setStrokeWidth(1f * density);
        canvas.drawRoundRect(accentRect, r, r, strokePaint);
        textPaint.setTypeface(keyFont);
        textPaint.setTextSize(21f * density);
        textPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            int row = i / cols;
            int col = i % cols;
            RectF cell = new RectF(accentRect.left + col * cw, accentRect.top + row * ch,
                    accentRect.left + (col + 1) * cw, accentRect.top + (row + 1) * ch);
            if (i == pressedAccent) {
                fill.setColor(selectedBg);
                canvas.drawRoundRect(cell, r, r, fill);
            }
            textPaint.setColor(i == pressedAccent ? selectedFg : panelFg);
            drawCentered(canvas, accentOptions.get(i), cell.centerX(), cell.centerY(), textPaint);
        }
    }

    private void drawCentered(Canvas canvas, String s, float cx, float cy, Paint p) {
        Paint.FontMetrics fm = p.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(s, cx, baseline, p);
    }

    private void drawCenteredLeft(Canvas canvas, String s, float left, float cy, Paint p) {
        Paint.FontMetrics fm = p.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(s, left, baseline, p);
    }

    private static int readableOn(int bg, int preferred, Engine.Theme theme) {
        boolean darkSurface = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        int surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, darkSurface);
        int solid = (bg >>> 24) == 0 ? surface : ThemeRoles.compositeOver(bg, surface);
        return ThemeRoles.readable(solid, preferred);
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
        for (int i = 0; i < candidateRectCount; i++) {
            if (candidateRects.get(i).contains(x, y)) return i;
        }
        return -1;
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
            trace.clear();
            hapticLongPressTick();
            startSideDeleteRepeat();
        };
        handler.postDelayed(sideDeleteHold, 300);
    }

    private void addTracePoint(float layoutX, float layoutY) {
        if (trace.size() >= 320) {
            List<float[]> thinned = new ArrayList<>(160);
            thinned.add(trace.get(0));
            for (int i = 2; i < trace.size(); i += 2) {
                thinned.add(trace.get(i));
            }
            trace.clear();
            trace.addAll(thinned);
        }
        trace.add(new float[]{layoutX, layoutY});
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
        trace.clear();
        cancelAccentTimer();
        accentActive = false;
        accentKeyIndex = -1;
        accentOptions = Collections.emptyList();
        pressedAccent = -1;
        spaceSwipeSwitch = false;
        spaceMenuOpened = false;
        magicMenuOpened = false;
        quickActionsActive = false;
        quickActionSelected = -1;
        panelDownKind = 0;
        panelDownIndex = -1;
        panelDragDx = 0f;
        panelDragDy = 0f;
        panelMoved = false;
        punctFlickHandled = false;
        candidateFlickHandled = false;
        sideDeleteActive = false;
        sideDeleteCandidate = false;
        sideDeleteCount = 0;
        cancelSideDeleteRepeat();
        cancelSideDeleteHold();
        twoFingerActive = false;
        twoFingerEvaluated = false;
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
                if (twoFingerActive) {
                    if (!twoFingerEvaluated) readTwoFingerCentroid(event, false);
                    return true;
                }
                return handleTouchMove(event, x, y);
            case MotionEvent.ACTION_UP:
                if (twoFingerActive) return handleTwoFingerUp(event);
                return handleTouchUp(x, y);
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!twoFingerActive) {
                    cancelDeleteRepeat();
                    resetTouch();
                    startTwoFinger(event);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (twoFingerActive) return handleTwoFingerPointerUp(event);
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
        twoFingerActive = true;
        twoFingerEvaluated = false;
        readTwoFingerCentroid(event, true);
    }

    private void readTwoFingerCentroid(MotionEvent event, boolean start) {
        int count = event.getPointerCount();
        float sx = 0f;
        float sy = 0f;
        int n = 0;
        float offset = contentLeft();
        for (int i = 0; i < count; i++) {
            sx += event.getX(i) - offset;
            sy += event.getY(i);
            n++;
        }
        float cx = n > 0 ? sx / n : event.getX() - offset;
        float cy = n > 0 ? sy / n : event.getY();
        if (start) {
            twoFingerStartX = cx;
            twoFingerStartY = cy;
            twoFingerStartTime = event.getEventTime();
        }
        twoFingerLastX = cx;
        twoFingerLastY = cy;
    }

    private boolean handleTwoFingerPointerUp(MotionEvent event) {
        if (!twoFingerEvaluated) {
            readTwoFingerCentroid(event, false);
            if (event.getPointerCount() <= 2) {
                finishTwoFinger(event.getEventTime());
                twoFingerEvaluated = true;
            }
        }
        return true;
    }

    private boolean handleTwoFingerUp(MotionEvent event) {
        if (!twoFingerEvaluated) {
            readTwoFingerCentroid(event, false);
            finishTwoFinger(event.getEventTime());
            twoFingerEvaluated = true;
        }
        resetTouch();
        invalidate();
        return true;
    }

    private void finishTwoFinger(long eventTime) {
        float dx = twoFingerLastX - twoFingerStartX;
        float dy = twoFingerLastY - twoFingerStartY;
        long duration = Math.max(0L, eventTime - twoFingerStartTime);
        TwoFingerGesture.Action action = TwoFingerGesture.classify(
                dx, dy, duration,
                TwoFingerGesture.tapSlop(touchSlop, density),
                TwoFingerGesture.flickDistance(touchSlop, density));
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
            if (panelMode != PanelMode.LETTERS) return beginPanelStripTouch(x, y);
            return beginCandidateTouch(x, y);
        }
        if (panelMode == PanelMode.EMOJI && isEmojiSearchRowMode()) {
            if (y < stripH + emojiRibbonHeight()) return beginEmojiRibbonTouch(x, y);
            return beginEmojiSearchRowKeyTouch(x, y);
        }
        if (panelMode != PanelMode.LETTERS && y < bottomRowTop()) {
            return beginPanelTouch(x, y);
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
        if (engine.hasContextFix() && contextFixRect.contains(x, y)) {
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
        if (ci >= 0 && ci < candidateTexts.size()) {
            downCandidateText = candidateTexts.get(ci);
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
                    + " swiping=" + swiping + " active=" + quickActionsActive
                    + " ready=" + isReady());
            if (tracking && !swiping && !quickActionsActive && isReady()
                    && !quickActionIds.isEmpty()) {
                quickActionsActive = true;
                quickActionSelected = -1;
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
        if (quickActionsActive) {
            int selected = quickActionAt(x, y);
            if (selected != quickActionSelected) {
                quickActionSelected = selected;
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
        if (panelDownKind != 0) {
            return movePanelTouch(x, y);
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
        float moveSlop = Math.max(touchSlop, 14f * density);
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

    private void showFeedback(String text) {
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
        float sideDx = Math.max(48f * density, contentWidth() * 0.09f);
        float sideDy = Math.max(32f * density, touchSlop * 2f);
        if (sideDeleteCandidate) {
            if (Math.abs(dy) > sideDy || dx > -moveSlop) {
                sideDeleteCandidate = false;
                cancelSideDeleteHold();
                changed = true;
            } else if (Math.hypot(x - sideDeleteLastX, y - sideDeleteLastY) > 3f * density) {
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
            float threshold = Math.max(28f * density, contentWidth() * 0.06f);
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
        if (SystemClock.uptimeMillis() - downTime > 200 && vibrateEnabled && !hapticTicksOn()) {
            try {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } catch (Exception ignored) {
            }
        }
        if (quickActionsActive) {
            int selected = quickActionSelected;
            resetTouch();
            invalidate();
            if (selected >= 0 && selected < quickActionIds.size()) {
                handleQuickAction(quickActionIds.get(selected));
            }
            return true;
        }
        if (isEmojiSearchRowMode() && downKeyIndex >= 0) {
            int endKey = findKey(x, y);
            int startKey = downKeyIndex;
            resetTouch();
            if (endKey == startKey && startKey >= 0 && startKey < engine.layout().keys.size()) {
                handleEmojiSearchRowKey(startKey);
            }
            invalidate();
            return true;
        }
        if (panelDownKind != 0) {
            return finishPanelTouch(x, y);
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
        boolean fire = contextFixRect.contains(x, y);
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
        if (wasSwiping && trace.size() >= 3) {
            double[] xs = new double[trace.size()];
            double[] ys = new double[trace.size()];
            for (int i = 0; i < trace.size(); i++) {
                xs[i] = trace.get(i)[0];
                ys[i] = trace.get(i)[1];
            }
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
        return Math.max(touchSlop, 14f * density);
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

    private String quickActionIcon(String id) {
        switch (id) {
            case "clipboard": return ICON_CLIPBOARD;
            case "editor": return ICON_EDITOR;
            case "launcher": return ICON_LAUNCHER;
            case "themes": return ICON_THEMES;
            case "settings": return ICON_SETTINGS;
            default: return "";
        }
    }

    private int quickActionLabelRes(String id) {
        switch (id) {
            case "clipboard": return R.string.action_clipboard;
            case "editor": return R.string.action_editor;
            case "launcher": return R.string.action_launcher;
            case "themes": return R.string.action_themes;
            case "settings": return R.string.action_settings;
            default: return R.string.action_settings;
        }
    }

    private void buildQuickActionRects(float width) {
        quickActionRects.clear();
        int n = quickActionIds.size();
        if (n <= 0) return;
        float margin = 6f * density;
        float gap = 4f * density;
        float itemH = 56f * density;
        float bottom = bottomRowTop() - 8f * density;
        float top = bottom - itemH;
        float total = width - margin * 2f;
        float itemW = (total - gap * (n - 1)) / n;
        for (int i = 0; i < n; i++) {
            float left = margin + i * (itemW + gap);
            quickActionRects.add(new RectF(left, top, left + itemW, bottom));
        }
    }

    private int quickActionAt(float x, float y) {
        buildQuickActionRects(contentWidth());
        for (int i = 0; i < quickActionRects.size(); i++) {
            if (quickActionRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    private void drawQuickActions(Canvas canvas, float width, Engine.Theme theme,
                                  ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        buildQuickActionRects(width);
        int n = quickActionIds.size();
        if (n <= 0) return;
        fill.setShader(null);
        fill.setColor(0xB8000000);
        canvas.drawRect(0, stripH, width, getHeight(), fill);
        float radius = 14f * density;
        for (int i = 0; i < n; i++) {
            if (i >= quickActionRects.size()) break;
            RectF r = quickActionRects.get(i);
            String id = quickActionIds.get(i);
            boolean selected = i == quickActionSelected;
            int bg = solidOrFallback(selected ? theme.actionBg : theme.buttonBg,
                    selected ? ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface)
                            : ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
            fill.setColor(bg);
            canvas.drawRoundRect(r, radius, radius, fill);
            int fg = readableOn(bg, selected ? theme.actionFg : theme.buttonFg, theme);
            float cx = r.centerX();
            float iconCy = r.top + r.height() * 0.38f;
            textPaint.setTypeface(iconFont);
            textPaint.setTextSize(22f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(fg);
            drawCentered(canvas, quickActionIcon(id), cx, iconCy, textPaint);
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(9.5f * density);
            textPaint.setColor(fg);
            String label = getContext().getString(quickActionLabelRes(id));
            drawCentered(canvas, label, cx, r.top + r.height() * 0.76f, textPaint);
        }
        textPaint.setAlpha(255);
    }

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

    private void setPanelMode(PanelMode mode) {
        boolean wasRow = isEmojiSearchRowMode();
        panelMode = mode;
        emojiSearchActive = false;
        emojiQuery = "";
        emojiPage = 0;
        emojiSearchLang = "en".equals(engine != null ? engine.lang() : "ru") ? 1 : 0;
        clipboardScrollY = 0f;
        panelDownKind = 0;
        panelDownIndex = -1;
        panelDragDx = 0f;
        panelDragDy = 0f;
        panelMoved = false;
        if (panelMode == PanelMode.EMOJI) {
            ensureEmojiCatalog();
            refreshEmojiItems();
        }
        if (wasRow != isEmojiSearchRowMode()) requestLayout();
        invalidate();
    }

    private void toggleEmojiPanel() {
        if (panelMode == PanelMode.LETTERS) setPanelMode(PanelMode.EMOJI);
        else setPanelMode(PanelMode.LETTERS);
    }

    private void toggleEmojiSearch() {
        if (panelMode != PanelMode.EMOJI || !emojiSearchAvailable()) return;
        emojiSearchActive = !emojiSearchActive;
        emojiQuery = "";
        emojiPage = 0;
        if (emojiSearchActive) {
            emojiSearchLang = "en".equals(engine.lang()) ? 1 : 0;
        }
        refreshEmojiItems();
        requestLayout();
        invalidate();
    }

    private void refreshEmojiItems() {
        if (panelMode != PanelMode.EMOJI) return;
        ensureEmojiCatalog();
        emojiItems.clear();
        if (emojiSearchActive) {
            if (!emojiQuery.trim().isEmpty()) {
                emojiItems.addAll(emojiCatalog.search(engine, emojiQuery, 240));
            }
        } else {
            emojiItems.addAll(emojiCatalog.category(emojiCategory));
        }
        int per = emojiPerPage();
        int pages = Math.max(1, (emojiItems.size() + per - 1) / per);
        if (emojiPage >= pages) emojiPage = pages - 1;
        if (emojiPage < 0) emojiPage = 0;
    }

    private int emojiPerPage() {
        if (isEmojiSearchRowMode()) return 8;
        if (panelMode == PanelMode.EMOJI && emojiSearchActive && emojiSearchSplitEnabled()) return 12;
        return 18;
    }

    private int emojiPageCount() {
        int per = emojiPerPage();
        return Math.max(1, (emojiItems.size() + per - 1) / per);
    }

    private void chooseEmoji(String emoji) {
        if (emoji == null || emoji.isEmpty() || !isReady()) return;
        if (engine.insertText(emoji)) {
            hapticGestureTick();
            feedback();
            afterChange();
        }
    }

    private void handleEmojiSearchRowKey(int keyIndex) {
        if (!isReady() || keyIndex < 0 || keyIndex >= engine.layout().keys.size()) return;
        Engine.Key key = engine.layout().keys.get(keyIndex);
        if (key.kind == 13) {
            setPanelMode(PanelMode.LETTERS);
            return;
        }
        if (key.kind == 6) {
            handleEmojiSearchKey("⌫");
            return;
        }
        if (key.kind == 5) {
            handleEmojiSearchKey("space");
            return;
        }
        if (key.kind == 2 || key.kind == 3 || key.kind == 4 || key.kind == 15 || key.kind == 17) {
            return;
        }
        handleEmojiSearchKey(key.label);
    }

    private void handleEmojiSearchKey(String label) {
        if (label == null) return;
        if ("⌫".equals(label)) {
            if (emojiQuery.isEmpty()) {
                toggleEmojiSearch();
                return;
            }
            int n = emojiQuery.offsetByCodePoints(0, emojiQuery.codePointCount(0, emojiQuery.length()) - 1);
            emojiQuery = emojiQuery.substring(0, n);
            emojiPage = 0;
            refreshEmojiItems();
            invalidate();
            return;
        }
        if ("RU".equals(label) || "EN".equals(label)) {
            emojiSearchLang = "RU".equals(label) ? 0 : 1;
            invalidate();
            return;
        }
        if ("space".equals(label)) {
            if (emojiQuery.length() < 32 && !emojiQuery.endsWith(" ")) emojiQuery += " ";
            emojiPage = 0;
            refreshEmojiItems();
            invalidate();
            return;
        }
        if (label.length() == 1) {
            char c = label.charAt(0);
            if (Character.isLetterOrDigit(c)) {
                if (emojiQuery.length() < 32) {
                    emojiQuery += Character.toLowerCase(c);
                    emojiPage = 0;
                    refreshEmojiItems();
                    invalidate();
                }
            }
        }
    }

    private int panelAccentBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return solidOrFallback(theme.actionBg,
                ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
    }

    private int panelButtonBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return solidOrFallback(theme.buttonBg,
                ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
    }

    private int panelKeyBg(Engine.Theme theme, int surface, boolean darkSurface) {
        return solidOrFallback(theme.keyBg,
                ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
    }

    private void drawPanelStrip(Canvas canvas, float width, Engine.Theme theme,
                                ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        toolbarRectCount = 0;
        candidateRectCount = 0;
        candidateRects.clear();
        candidateTexts.clear();
        contextFixRect.setEmpty();
        clipSearchRect.setEmpty();
        if (!feedbackText.isEmpty() && SystemClock.uptimeMillis() < feedbackUntil) {
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(15f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(ThemeRoles.candidateColor(
                    theme.selectedFg, theme.keyFg, surface, darkSurface));
            drawCentered(canvas, feedbackText, width / 2f, stripH / 2f, textPaint);
            textPaint.setAlpha(255);
            return;
        }
        if (panelMode == PanelMode.EMOJI && emojiSearchAvailable()) {
            float margin = 6f * density;
            RectF pill = new RectF(margin, 4f * density, width - margin, stripH - 4f * density);
            clipSearchRect.set(pill);
            int bg = panelButtonBg(theme, surface, darkSurface);
            fill.setColor(bg);
            canvas.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, fill);
            int fg = readableOn(bg, theme.buttonFg, theme);
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(13.5f * density);
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(emojiSearchActive ? fg : ThemeRoles.candidateColor(
                    theme.suggestionFg, theme.keyFg, surface, darkSurface));
            String label = emojiSearchActive
                    ? (emojiQuery.isEmpty() ? getContext().getString(R.string.emoji_search_hint) : emojiQuery)
                    : getContext().getString(R.string.emoji_search_hint);
            drawCenteredLeft(canvas, label, pill.left + 14f * density, pill.centerY(), textPaint);
            if (emojiSearchActive) {
                float tw = textPaint.measureText(label);
                float cx = pill.left + 14f * density + tw + 2f * density;
                textPaint.setColor(ThemeRoles.candidateColor(theme.selectedFg, theme.keyFg, surface, darkSurface));
                canvas.drawRect(cx, pill.top + 6f * density, cx + 1.5f * density,
                        pill.bottom - 6f * density, textPaint);
            }
        }
        textPaint.setAlpha(255);
    }

    private void drawPanelContent(Canvas canvas, float width, Engine.Theme theme,
                                  ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        emojiGridRects.clear();
        emojiGridTexts.clear();
        emojiTabRects.clear();
        emojiMiniRects.clear();
        emojiMiniLabels.clear();
        emojiRibbonRects.clear();
        emojiRibbonTexts.clear();
        clipCardRects.clear();
        clipPinRects.clear();
        clipCardEntries.clear();
        clipPasteRect.setEmpty();
        clipClearRect.setEmpty();
        if (panelMode == PanelMode.EMOJI) {
            drawEmojiContent(canvas, width, theme, metrics, surface, darkSurface);
        } else if (panelMode == PanelMode.CLIPBOARD) {
            drawClipboardContent(canvas, width, theme, metrics, surface, darkSurface);
        }
    }

    private void drawEmojiContent(Canvas canvas, float width, Engine.Theme theme,
                                  ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        ensureEmojiCatalog();
        boolean split = emojiSearchActive && emojiSearchSplitEnabled();
        if (split) {
            float gridTop = stripH + 4f * density;
            float panelBottom = bottomRowTop() - 4f * density;
            float gridBottom = gridTop + (panelBottom - gridTop) * 0.46f;
            int cols = 6;
            int per = 12;
            int gridRows = 2;
            float cellW = (width - 12f * density) / cols;
            float cellH = (gridBottom - gridTop) / gridRows;
            int start = emojiPage * per;
            int color = readableOn(panelKeyBg(theme, surface, darkSurface), theme.keyFg, theme);
            textPaint.setTypeface(Typeface.DEFAULT);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(22f * density);
            textPaint.setColor(color);
            for (int i = 0; i < per && start + i < emojiItems.size(); i++) {
                int col = i % cols;
                int row = i / cols;
                float l = 6f * density + col * cellW;
                RectF r = new RectF(l, gridTop + row * cellH, l + cellW, gridTop + (row + 1) * cellH);
                RectF stored = new RectF(r);
                emojiGridRects.add(stored);
                String emoji = emojiItems.get(start + i);
                emojiGridTexts.add(emoji);
                drawCentered(canvas, emoji, r.centerX(), r.centerY(), textPaint);
            }
            drawEmojiPageDots(canvas, width, theme, surface, darkSurface, gridBottom - 3f * density);
            // compact query keyboard
            float keysTop = gridBottom + 6f * density;
            float keysBottom = panelBottom;
            int rowsCount = 4;
            float rowH = (keysBottom - keysTop) / rowsCount;
            String[] letterRows = emojiSearchLang == 0
                    ? new String[]{"йцукенгшщзх", "фывапролджэ", "ячсмитьбю"}
                    : new String[]{"qwertyuiop", "asdfghjkl", "zxcvbnm"};
            int kbBg = panelKeyBg(theme, surface, darkSurface);
            int btnBg = panelButtonBg(theme, surface, darkSurface);
            int kbFg = readableOn(kbBg, theme.keyFg, theme);
            int btnFg = readableOn(btnBg, theme.buttonFg, theme);
            for (int row = 0; row < 3; row++) {
                String chars = letterRows[row];
                int n = chars.length();
                float cw = (width - 4f * density) / n;
                for (int i = 0; i < n; i++) {
                    String ch = chars.substring(i, i + 1);
                    float l = 2f * density + i * cw;
                    RectF r = new RectF(l + 1f * density, keysTop + row * rowH + 1.5f * density,
                            l + cw - 1f * density, keysTop + (row + 1) * rowH - 1.5f * density);
                    emojiMiniRects.add(new RectF(r));
                    emojiMiniLabels.add(ch);
                    fill.setColor(kbBg);
                    canvas.drawRoundRect(r, 6f * density, 6f * density, fill);
                    textPaint.setTypeface(keyFont);
                    textPaint.setTextSize(16f * density);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    textPaint.setColor(kbFg);
                    drawCentered(canvas, ch, r.centerX(), r.centerY(), textPaint);
                }
            }
            // bottom query row: [lang] [space] [backspace]
            float[] weights = {0.20f, 0.55f, 0.25f};
            String[] labels = {emojiSearchLang == 0 ? "RU" : "EN", "space", "⌫"};
            float x = 2f * density;
            float avail = width - 4f * density;
            for (int i = 0; i < 3; i++) {
                float w = avail * weights[i];
                RectF r = new RectF(x + 1f * density, keysTop + 3 * rowH + 1.5f * density,
                        x + w - 1f * density, keysTop + 4 * rowH - 1.5f * density);
                emojiMiniRects.add(new RectF(r));
                emojiMiniLabels.add(labels[i]);
                boolean last = i == 2;
                fill.setColor(last ? btnBg : kbBg);
                canvas.drawRoundRect(r, 6f * density, 6f * density, fill);
                textPaint.setTypeface(last ? iconFont : keyFont);
                textPaint.setTextSize(last ? 18f * density : 13f * density);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(last ? btnFg : kbFg);
                drawCentered(canvas, labels[i], r.centerX(), r.centerY(), textPaint);
                x += w;
            }
            textPaint.setAlpha(255);
            return;
        }
        // categories + grid
        float tabsTop = stripH + 4f * density;
        float tabH = 28f * density;
        float tabsBottom = tabsTop + tabH;
        int catCount = Math.max(1, emojiCatalog.categoryCount());
        float tabGap = 3f * density;
        float tabW = (width - 12f * density - tabGap * (catCount - 1)) / catCount;
        int accent = panelAccentBg(theme, surface, darkSurface);
        int btnBg = panelButtonBg(theme, surface, darkSurface);
        int accentFg = readableOn(accent, theme.actionFg, theme);
        int btnFg = readableOn(btnBg, theme.buttonFg, theme);
        for (int i = 0; i < catCount; i++) {
            float l = 6f * density + i * (tabW + tabGap);
            RectF r = new RectF(l, tabsTop, l + tabW, tabsBottom);
            emojiTabRects.add(new RectF(r));
            boolean sel = i == emojiCategory && !emojiSearchActive;
            fill.setColor(sel ? accent : btnBg);
            canvas.drawRoundRect(r, tabH / 2f, tabH / 2f, fill);
            textPaint.setTypeface(Typeface.DEFAULT);
            textPaint.setTextSize(15f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(sel ? accentFg : btnFg);
            String icon = i < EmojiCatalog.CATEGORY_ICONS.length
                    ? EmojiCatalog.CATEGORY_ICONS[i] : "•";
            drawCentered(canvas, icon, r.centerX(), r.centerY(), textPaint);
        }
        float gridTop = tabsBottom + 6f * density;
        float gridBottom = bottomRowTop() - 4f * density;
        int cols = 6;
        int rows = 3;
        int per = 18;
        float cellW = width / cols;
        float cellH = (gridBottom - gridTop) / rows;
        int start = emojiPage * per;
        int fg = readableOn(panelKeyBg(theme, surface, darkSurface), theme.keyFg, theme);
        textPaint.setTypeface(Typeface.DEFAULT);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(24f * density);
        textPaint.setColor(fg);
        for (int i = 0; i < per && start + i < emojiItems.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            float l = col * cellW;
            RectF r = new RectF(l, gridTop + row * cellH, l + cellW, gridTop + (row + 1) * cellH);
            emojiGridRects.add(new RectF(r));
            String emoji = emojiItems.get(start + i);
            emojiGridTexts.add(emoji);
            drawCentered(canvas, emoji, r.centerX(), r.centerY(), textPaint);
        }
        drawEmojiPageDots(canvas, width, theme, surface, darkSurface, gridBottom - 2f * density);
        textPaint.setAlpha(255);
    }

    private void drawEmojiPageDots(Canvas canvas, float width, Engine.Theme theme,
                                   int surface, boolean darkSurface, float cy) {
        int pages = emojiPageCount();
        if (pages <= 1) return;
        int maxDots = 7;
        int show = Math.min(pages, maxDots);
        float dot = 4f * density;
        float gap = 5f * density;
        float total = show * dot + (show - 1) * gap;
        float x = width / 2f - total / 2f;
        int active = panelAccentBg(theme, surface, darkSurface);
        int idle = ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface);
        for (int i = 0; i < show; i++) {
            int pageIdx = pages <= maxDots ? i
                    : Math.round(emojiPage * (show - 1) / (float) Math.max(1, pages - 1));
            fill.setColor(i == pageIdx ? active : idle);
            canvas.drawCircle(x + i * (dot + gap) + dot / 2f, cy, dot / 2f, fill);
        }
    }

    private void drawEmojiRibbon(Canvas canvas, float width, Engine.Theme theme,
                                 ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        emojiRibbonRects.clear();
        emojiRibbonTexts.clear();
        float top = stripH + 3f * density;
        float bottom = stripH + emojiRibbonHeight() - 3f * density;
        int per = 8;
        int start = emojiPage * per;
        float cellW = width / per;
        int fg = readableOn(panelKeyBg(theme, surface, darkSurface), theme.keyFg, theme);
        textPaint.setTypeface(Typeface.DEFAULT);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(21f * density);
        textPaint.setColor(fg);
        for (int i = 0; i < per && start + i < emojiItems.size(); i++) {
            float l = i * cellW;
            RectF r = new RectF(l, top, l + cellW, bottom);
            emojiRibbonRects.add(r);
            String emoji = emojiItems.get(start + i);
            emojiRibbonTexts.add(emoji);
            drawCentered(canvas, emoji, r.centerX(), r.centerY(), textPaint);
        }
        int pages = emojiPageCount();
        if (pages > 1) {
            int active = panelAccentBg(theme, surface, darkSurface);
            int idle = ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface);
            float dot = 3.5f * density;
            float total = pages * dot * 2f + (pages - 1) * dot;
            float x = width / 2f - total / 2f;
            for (int i = 0; i < pages; i++) {
                fill.setColor(i == emojiPage ? active : idle);
                canvas.drawCircle(x + i * dot * 3f, bottom - dot, dot, fill);
            }
        }
        textPaint.setAlpha(255);
    }

    private String formatClipTime(long timeMs) {
        if (timeMs <= 0L) return "";
        try {
            return new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(new Date(timeMs));
        } catch (Exception e) {
            return "";
        }
    }

    private void drawClipboardContent(Canvas canvas, float width, Engine.Theme theme,
                                      ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        float margin = 6f * density;
        float top = stripH + 4f * density;
        float bottom = bottomRowTop() - 4f * density;
        boolean pro = engine.flag("flag_clipboard_pro");
        float headerH = 28f * density;
        int accent = panelAccentBg(theme, surface, darkSurface);
        int btnBg = panelButtonBg(theme, surface, darkSurface);
        int cardBg = panelKeyBg(theme, surface, darkSurface);
        int fg = readableOn(cardBg, theme.keyFg, theme);
        int btnFg = readableOn(btnBg, theme.buttonFg, theme);
        int accentFg = readableOn(accent, theme.actionFg, theme);
        // header title + buttons
        textPaint.setTypeface(boldFont);
        textPaint.setTextSize(14f * density);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setColor(fg);
        drawCenteredLeft(canvas, getContext().getString(R.string.clipboard_title),
                margin, top + headerH / 2f, textPaint);
        float btnH = headerH - 4f * density;
        float clearW = textPaint.measureText(getContext().getString(R.string.clipboard_clear)) + 18f * density;
        float pasteW = textPaint.measureText(getContext().getString(R.string.clipboard_paste_system)) + 16f * density;
        float right = width - margin;
        clipClearRect.set(right - clearW, top + 2f * density, right, top + 2f * density + btnH);
        clipPasteRect.set(clipClearRect.left - 4f * density - pasteW, clipClearRect.top,
                clipClearRect.left - 4f * density, clipClearRect.bottom);
        fill.setColor(btnBg);
        canvas.drawRoundRect(clipPasteRect, btnH / 2f, btnH / 2f, fill);
        canvas.drawRoundRect(clipClearRect, btnH / 2f, btnH / 2f, fill);
        textPaint.setTypeface(keyFont);
        textPaint.setTextSize(9.5f * density);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(btnFg);
        drawCentered(canvas, getContext().getString(R.string.clipboard_paste_system),
                clipPasteRect.centerX(), clipPasteRect.centerY(), textPaint);
        drawCentered(canvas, getContext().getString(R.string.clipboard_clear),
                clipClearRect.centerX(), clipClearRect.centerY(), textPaint);
        // list
        float listTop = top + headerH + 4f * density;
        List<Engine.ClipboardEntry> entries = engine.clipboardEntries();
        float cardH = 52f * density;
        float gap = 4f * density;
        float contentH = entries.size() * (cardH + gap);
        float visibleH = bottom - listTop;
        float maxScroll = Math.max(0f, contentH - visibleH);
        if (clipboardScrollY > maxScroll) clipboardScrollY = maxScroll;
        if (clipboardScrollY < 0f) clipboardScrollY = 0f;
        if (entries.isEmpty()) {
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(13f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface));
            drawCentered(canvas, getContext().getString(R.string.clipboard_empty),
                    width / 2f, (listTop + bottom) / 2f, textPaint);
            return;
        }
        canvas.save();
        canvas.clipRect(0f, listTop, width, bottom);
        float y = listTop - clipboardScrollY;
        for (int i = 0; i < entries.size(); i++) {
            Engine.ClipboardEntry entry = entries.get(i);
            RectF card = new RectF(margin, y, width - margin, y + cardH);
            if (card.bottom >= listTop && card.top <= bottom) {
                clipCardRects.add(new RectF(card));
                clipCardEntries.add(i);
                fill.setColor(cardBg);
                canvas.drawRoundRect(card, 10f * density, 10f * density, fill);
                if (pro && entry.pinned) {
                    strokePaint.setColor(accent);
                    strokePaint.setStrokeWidth(1.5f * density);
                    canvas.drawRoundRect(card, 10f * density, 10f * density, strokePaint);
                }
                float textLeft = card.left + 10f * density;
                float pinW = 42f * density;
                RectF pin = new RectF(card.right - pinW - 4f * density, card.top + 4f * density,
                        card.right - 4f * density, card.bottom - 4f * density);
                clipPinRects.add(new RectF(pin));
                float titleCy = pro ? card.top + cardH * 0.36f : card.centerY();
                textPaint.setTypeface(keyFont);
                textPaint.setTextSize(13.5f * density);
                textPaint.setTextAlign(Paint.Align.LEFT);
                textPaint.setColor(fg);
                String shown = entry.text.replace('\n', ' ');
                if (pro && entry.pinned) {
                    shown = getContext().getString(R.string.clipboard_pinned_marker) + " " + shown;
                }
                canvas.save();
                canvas.clipRect(textLeft, card.top + 2f * density, pin.left - 2f * density, card.bottom - 2f * density);
                drawCenteredLeft(canvas, shown, textLeft, titleCy, textPaint);
                canvas.restore();
                if (pro) {
                    String meta = formatClipTime(entry.time);
                    if (!meta.isEmpty()) {
                        textPaint.setTextSize(9.5f * density);
                        textPaint.setColor(ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface));
                        drawCenteredLeft(canvas, meta, textLeft, card.top + cardH * 0.70f, textPaint);
                    }
                    fill.setColor(entry.pinned ? accent : btnBg);
                    canvas.drawRoundRect(pin, pin.height() / 2f, pin.height() / 2f, fill);
                    textPaint.setTypeface(keyFont);
                    textPaint.setTextSize(9.5f * density);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    textPaint.setColor(entry.pinned ? accentFg : btnFg);
                    drawCentered(canvas, getContext().getString(entry.pinned
                            ? R.string.clipboard_unpin : R.string.clipboard_pin),
                            pin.centerX(), pin.centerY(), textPaint);
                }
            }
            y += cardH + gap;
        }
        canvas.restore();
        if (pro && entries.size() > 1) {
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(9f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface));
            drawCentered(canvas, getContext().getString(R.string.clipboard_swipe_hint),
                    width / 2f, bottom - 5f * density, textPaint);
        }
        textPaint.setAlpha(255);
    }

    // ------------------------------------------------------------ panel touch

    private boolean beginPanelStripTouch(float x, float y) {
        if (panelMode == PanelMode.EMOJI && emojiSearchAvailable() && clipSearchRect.contains(x, y)) {
            toggleEmojiSearch();
        }
        return true;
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

    private boolean beginEmojiRibbonTouch(float x, float y) {
        panelDownKind = 20;
        panelDownIndex = -1;
        for (int i = 0; i < emojiRibbonRects.size(); i++) {
            if (emojiRibbonRects.get(i).contains(x, y)) {
                panelDownIndex = i;
                break;
            }
        }
        panelDownX = x;
        panelDownY = y;
        panelDragDx = 0f;
        panelDragDy = 0f;
        panelMoved = false;
        if (panelDownIndex >= 0 && panelDownIndex < emojiRibbonTexts.size()) {
            if (touchExplorationEnabled()) announceForAccessibility(emojiRibbonTexts.get(panelDownIndex));
            feedback();
        }
        invalidate();
        return true;
    }

    private boolean beginPanelTouch(float x, float y) {
        panelDownKind = 0;
        panelDownIndex = -1;
        panelDownX = x;
        panelDownY = y;
        panelDragDx = 0f;
        panelDragDy = 0f;
        panelMoved = false;
        panelStartScroll = clipboardScrollY;
        if (panelMode == PanelMode.EMOJI) {
            for (int i = 0; i < emojiTabRects.size(); i++) {
                if (emojiTabRects.get(i).contains(x, y)) {
                    panelDownKind = 1;
                    panelDownIndex = i;
                    break;
                }
            }
            if (panelDownKind == 0) {
                for (int i = 0; i < emojiGridRects.size(); i++) {
                    if (emojiGridRects.get(i).contains(x, y)) {
                        panelDownKind = 2;
                        panelDownIndex = i;
                        break;
                    }
                }
            }
            if (panelDownKind == 0) {
                for (int i = 0; i < emojiMiniRects.size(); i++) {
                    if (emojiMiniRects.get(i).contains(x, y)) {
                        panelDownKind = 3;
                        panelDownIndex = i;
                        break;
                    }
                }
            }
        } else if (panelMode == PanelMode.CLIPBOARD) {
            if (clipPasteRect.contains(x, y)) {
                panelDownKind = 4;
            } else if (clipClearRect.contains(x, y)) {
                panelDownKind = 5;
            } else {
                for (int i = 0; i < clipCardRects.size(); i++) {
                    if (clipCardRects.get(i).contains(x, y)) {
                        boolean onPin = engine.flag("flag_clipboard_pro")
                                && i < clipPinRects.size() && clipPinRects.get(i).contains(x, y);
                        panelDownKind = onPin ? 11 : 10;
                        panelDownIndex = i;
                        break;
                    }
                }
            }
        }
        if (panelDownKind == 2 && panelDownIndex >= 0 && panelDownIndex < emojiGridTexts.size()) {
            if (touchExplorationEnabled()) announceForAccessibility(emojiGridTexts.get(panelDownIndex));
        }
        if (panelDownKind == 3 && panelDownIndex >= 0 && panelDownIndex < emojiMiniLabels.size()) {
            if (touchExplorationEnabled()) announceForAccessibility(emojiMiniLabels.get(panelDownIndex));
        }
        if (panelDownKind != 0) feedback();
        invalidate();
        return true;
    }

    private boolean movePanelTouch(float x, float y) {
        panelDragDx = x - panelDownX;
        panelDragDy = y - panelDownY;
        float slop = Math.max(touchSlop, 8f * density);
        if (Math.hypot(panelDragDx, panelDragDy) > slop) panelMoved = true;
        if ((panelDownKind == 10 || panelDownKind == 11) && panelMode == PanelMode.CLIPBOARD) {
            if (Math.abs(panelDragDy) > Math.abs(panelDragDx)) {
                clipboardScrollY = panelStartScroll - panelDragDy;
                invalidate();
            }
        }
        return true;
    }

    private boolean finishPanelTouch(float x, float y) {
        int kind = panelDownKind;
        int index = panelDownIndex;
        float dx = panelDragDx;
        float dy = panelDragDy;
        boolean moved = panelMoved;
        panelDownKind = 0;
        panelDownIndex = -1;
        panelDragDx = 0f;
        panelDragDy = 0f;
        panelMoved = false;
        if (kind == 20) {
            if (moved && Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 32f * density) {
                int pages = emojiPageCount();
                if (dx < 0f && emojiPage + 1 < pages) emojiPage++;
                else if (dx > 0f && emojiPage > 0) emojiPage--;
                invalidate();
                return true;
            }
            if (!moved && index >= 0 && index < emojiRibbonTexts.size()) {
                chooseEmoji(emojiRibbonTexts.get(index));
            }
            invalidate();
            return true;
        }
        if (panelMode == PanelMode.EMOJI) {
            if (kind == 1 && index >= 0) {
                emojiCategory = index;
                emojiPage = 0;
                emojiSearchActive = false;
                refreshEmojiItems();
            } else if (kind == 2) {
                if (moved) {
                    if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > 24f * density) {
                        int pages = emojiPageCount();
                        if (dy < 0f && emojiPage + 1 < pages) emojiPage++;
                        else if (dy > 0f && emojiPage > 0) emojiPage--;
                    } else if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 40f * density) {
                        int cats = Math.max(1, emojiCatalog.categoryCount());
                        emojiCategory = (emojiCategory + (dx < 0f ? 1 : cats - 1)) % cats;
                        emojiPage = 0;
                        refreshEmojiItems();
                    }
                } else if (index >= 0 && index < emojiGridTexts.size()) {
                    chooseEmoji(emojiGridTexts.get(index));
                }
            } else if (kind == 3 && !moved && index >= 0 && index < emojiMiniLabels.size()) {
                handleEmojiSearchKey(emojiMiniLabels.get(index));
            }
        } else if (panelMode == PanelMode.CLIPBOARD) {
            List<Engine.ClipboardEntry> entries = engine.clipboardEntries();
            if (kind == 4 && !moved) {
                pasteSystemClipboard();
            } else if (kind == 5 && !moved) {
                engine.clipboardClear();
                clipboardScrollY = 0f;
                invalidate();
            } else if ((kind == 10 || kind == 11) && index >= 0 && index < clipCardEntries.size()) {
                int entryIdx = clipCardEntries.get(index);
                if (entryIdx < 0 || entryIdx >= entries.size()) {
                    invalidate();
                    return true;
                }
                Engine.ClipboardEntry entry = entries.get(entryIdx);
                if (kind == 11) {
                    if (!moved) {
                        engine.setClipboardPinned(entry.text, !entry.pinned);
                        invalidate();
                    }
                } else {
                    if (moved && dx < -48f * density && Math.abs(dy) < 48f * density) {
                        engine.clipboardDelete(entry.text);
                        toastText(getContext().getString(R.string.clipboard_deleted));
                        invalidate();
                    } else if (!moved) {
                        insertClipText(entry.text);
                    }
                }
            }
        }
        invalidate();
        return true;
    }

    private void toastText(String text) {
        showFeedback(text);
    }

    private void insertClipText(String text) {
        if (text == null) return;
        if (engine.insertText(text)) {
            setPanelMode(PanelMode.LETTERS);
            hapticGestureTick();
            feedback();
            afterChange();
        }
    }

    private void pasteSystemClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getContext()
                    .getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return;
            CharSequence cs = clip.getItemAt(0).coerceToText(getContext());
            if (cs == null) return;
            String text = cs.toString();
            if (text.trim().isEmpty()) return;
            if (engine.insertText(text)) {
                if (!engine.incognito()) engine.rememberClip(text);
                setPanelMode(PanelMode.LETTERS);
                hapticGestureTick();
                feedback();
                afterChange();
            }
        } catch (RuntimeException ignored) {
        }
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

