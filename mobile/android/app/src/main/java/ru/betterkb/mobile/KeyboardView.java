package ru.betterkb.mobile;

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
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.PopupMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Draws the betterkb keyboard (toolbar, candidate strip, keys, accent popup)
 * and routes taps, long-press accents and swipes to the Blood engine.
 * Uses the Fleksy fonts/icons and theme color roles ported from the APK.
 */
public class KeyboardView extends View {
    public interface Listener {
        void onTextChanged(String text);
        default void onOpenSettings() {}
        default void onOpenEmoji() {}
        default void onOpenClipboard() {}
        default void onOpenEditor() {}
        default void onOpenLauncher() {}
        default void onOpenThemes() {}
        default void onThemeChanged(Engine.Theme theme) {}
        default void onSelectionChanged(int start, int end) {}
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
    private static final String TAG = "betterkb.perf";

    private final float density;
    private final float toolbarH;
    private final float stripH;
    private final float radius;
    private final float insets;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tracePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final List<RectF> candidateRects = new ArrayList<>();
    private final List<RectF> toolbarRects = new ArrayList<>();
    private final List<float[]> trace = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int touchSlop;
    private Typeface keyFont;
    private Typeface boldFont;
    private final Typeface iconFont;
    private String fontFile = "Gilroy-Medium.ttf";

    private Engine engine;
    private boolean starting;
    private Listener listener;
    private String lastText = "";
    private String lastLayoutKey = "";
    private int themeIndex = 0;
    private AudioManager audio;

    private int downKeyIndex = -1;
    private int pressedKeyIndex = -1;
    private int downCandidate = -1;
    private int pressedCandidate = -1;
    private String downCandidateText = "";
    private boolean candidateLongPressed = false;
    private Runnable longPressCandidate;
    private int pressedToolbar = -1;
    private int downToolbar = -1;
    private boolean tracking = false;
    private boolean swiping = false;
    private boolean deleteRepeated = false;
    private float downX;
    private float downY;
    private long downTime;
    private Runnable deleteRepeat;

    private boolean accentActive = false;
    private int accentKeyIndex = -1;
    private List<String> accentOptions = new ArrayList<>();
    private final RectF accentRect = new RectF();
    private int pressedAccent = -1;
    private int accentCols = 1;
    private Runnable longPressAccent;

    private boolean trackpadActive = false;
    private float trackpadLastX = 0f;
    private Runnable longPressTrackpad;
    private Runnable longPressMagic;
    private boolean magicMenuOpened = false;

    private boolean soundEnabled = true;
    private boolean vibrateEnabled = true;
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
    private String sizeKey = "M";
    private float sizeScale = 1f;
    private boolean hasPendingInput = false;
    private int pendingInputType = 0;
    private int pendingCapsMode = 0;
    private int pendingImeOptions = 0;
    private boolean hasPendingText = false;
    private String pendingText = "";
    private String pendingLanguage = "";
    private Runnable candidatesListener;

    public KeyboardView(Context context) {
        this(context, null);
    }

    public KeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        toolbarH = 0f;
        stripH = 30f * density;
        radius = 8f * density;
        insets = 2.2f * density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(false);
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
        boxedKeys = prefs.getBoolean("boxed_keys", false);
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
                invalidate();
            };
            engine.addOnCandidatesRefreshed(candidatesListener);
            SharedPreferences prefs = getContext().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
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
            lastText = engine.text();
            lastLayoutKey = engine.layoutKey();
            requestLayout();
            invalidate();
            android.util.Log.d(TAG, "keyboard ready " + engine.layout().keys.size() + " keys");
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
        String savedLabel = prefs.getString("space_label", "layout");
        spaceLabelMode = ("app".equals(savedLabel) || "off".equals(savedLabel)) ? savedLabel : "layout";
        soundEnabled = prefs.getBoolean("sound", true);
        vibrateEnabled = prefs.getBoolean("vibrate", true);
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
        lastText = engine.text();
        lastLayoutKey = engine.layoutKey();
        requestLayout();
        invalidate();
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
        if (engine != null && candidatesListener != null) {
            engine.removeOnCandidatesRefreshed(candidatesListener);
        }
        candidatesListener = null;
        engine = null;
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

    public void insertText(String value) {
        if (!isReady()) return;
        if (engine.insertText(value)) afterChange();
    }

    public void rememberClip(String value) {
        if (isReady()) engine.rememberClip(value);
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
        invalidate();
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        if (ms >= 4) android.util.Log.d(TAG, "afterChange " + ms + "ms");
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

    private void feedbackSound(int effect) {
        if (vibrateEnabled) {
            try {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            } catch (Exception ignored) {
            }
        }
        if (soundEnabled && audio != null) {
            try {
                audio.playSoundEffect(effect, 0.6f);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        float h;
        if (isReady() && engine.layout().width > 0f) {
            float yScale = w / engine.layout().width * sizeScale;
            h = stripH + (engine.layout().height - 4f) * yScale + bottomInset;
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
        Engine.Layout l = engine != null ? engine.layout() : null;
        float width = l != null && l.width > 0f ? l.width : 1000f;
        return getWidth() / width;
    }

    private float layoutWidth() {
        Engine.Layout l = engine != null ? engine.layout() : null;
        return l != null && l.width > 0f ? l.width : 1000f;
    }

    private float yScale() {
        return getWidth() / layoutWidth() * sizeScale;
    }

    private float toLayoutX(float px) {
        return px / xScale();
    }

    private float toLayoutY(float px) {
        return (px - stripH) / yScale();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (width == 0 || height == 0) return;
        if (!isReady()) {
            fill.setShader(null);
            fill.setColor(0xFF141E30);
            canvas.drawRect(0, 0, width, height, fill);
            return;
        }
        Engine.Layout layout = engine.layout();
        Engine.Theme theme = engine.theme();
        float scaleX = width / (layout.width > 0f ? layout.width : 1000f);
        float scaleY = width / layoutWidth() * sizeScale;
        float kbTop = stripH;

        // Background: theme gradient (bg1 -> bg2 -> bg3) or flat fill.
        fill.setShader(null);
        fill.setColor(theme.bg1);
        canvas.drawRect(0, 0, width, height, fill);
        if (theme.style == null || !"flat".equals(theme.style)) {
            int c3 = theme.bg3 != 0 ? theme.bg3 : theme.bg2;
            fill.setShader(new LinearGradient(0, kbTop, 0, height,
                    new int[]{theme.bg1, theme.bg2, c3}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, kbTop, width, height, fill);
            fill.setShader(null);
        }

        drawToolbarAndCandidates(canvas, width, theme);

        for (int i = 0; i < layout.keys.size(); i++) {
            Engine.Key key = layout.keys.get(i);
            float kx = key.x * scaleX;
            float ky = kbTop + key.y * scaleY;
            float kw = key.w * scaleX;
            float kh = key.h * scaleY;
            rect.set(kx - kw / 2f + insets, ky - kh / 2f + insets,
                    kx + kw / 2f - insets, ky + kh / 2f - insets);
            boolean pressed = i == pressedKeyIndex || (i == accentKeyIndex && accentActive);
            boolean flat = !boxedKeys && (key.kind == 1 || key.kind == 2 || key.kind == 6 || key.kind == 15
                    || key.kind == 13 || key.kind == 14 || key.kind == 3 || key.kind == 17
                    || (key.kind == 5 && theme.prefersNoSpaceShape && !pressed));
            int bg = flat && !pressed ? theme.bg1 : keyBackground(key, theme, pressed);
            if (!flat || pressed) {
                fill.setColor(bg);
                canvas.drawRoundRect(rect, radius, radius, fill);
            }
            drawKeyLabel(canvas, key, rect, theme, bg, layout, false);
        }

        if (swiping && trace.size() > 1) {
            tracePaint.setColor(theme.swipe);
            Path path = new Path();
            boolean first = true;
            for (float[] p : trace) {
                float px = p[0] * scaleX;
                float py = kbTop + p[1] * scaleY;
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
            drawKeyPreview(canvas, layout.keys.get(pressedKeyIndex), layout, theme, scaleX, scaleY, kbTop);
        }
        if (accentActive && !accentOptions.isEmpty()) {
            drawAccentPopup(canvas, theme);
        }
    }

    private void drawKeyPreview(Canvas canvas, Engine.Key key, Engine.Layout layout,
                                Engine.Theme theme, float scaleX, float scaleY, float kbTop) {
        if (key.kind == 5) return;
        float kx = key.x * scaleX;
        float ky = kbTop + key.y * scaleY;
        float popW = Math.max(42f * density, key.w * scaleX * 0.9f);
        float popH = 74f * density;
        float left = Math.max(4f * density, Math.min(getWidth() - popW - 4f * density, kx - popW / 2f));
        float top = ky - key.h * scaleY / 2f - popH - 4f * density;
        if (top < kbTop + 2f * density) top = kbTop + 2f * density;
        rect.set(left, top, left + popW, top + popH);
        int bg = theme.hoverBg;
        if ((bg >>> 24) == 0) bg = blend(theme.bg1, theme.actionBg, 0.5f);
        fill.setShader(null);
        fill.setColor(0x55000000);
        canvas.drawRoundRect(left + 1f * density, top + 2f * density,
                left + popW + 1f * density, top + popH + 2f * density, 3f * density, 3f * density, fill);
        fill.setColor(bg);
        canvas.drawRoundRect(rect, 3f * density, 3f * density, fill);
        drawKeyLabel(canvas, key, rect, theme, bg, layout, true);
    }

    private void drawToolbarAndCandidates(Canvas canvas, int width, Engine.Theme theme) {
        toolbarRects.clear();
        candidateRects.clear();
        float top = toolbarH + 4f * density;
        float bottom = stripH - 4f * density;

        // Toolbar row: language pill + six extension buttons.
        if (toolbarH > 0f) {
        float btnW = 34f * density;
        float x = 6f * density;
        float t = 4f * density;
        float b = toolbarH - 3f * density;
        RectF lang = new RectF(x, t, x + 50f * density, b);
        toolbarRects.add(lang);
        fill.setColor(pressedToolbar == 0 ? theme.actionBg : theme.buttonBg);
        canvas.drawRoundRect(lang, radius, radius, fill);
        textPaint.setTypeface(boldFont);
        textPaint.setTextSize(12f * density);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(readableOn(pressedToolbar == 0 ? theme.actionBg : theme.buttonBg,
                pressedToolbar == 0 ? theme.actionFg : theme.buttonFg, theme));
        drawCentered(canvas, "ru".equals(engine.lang()) ? "РУ" : "EN", lang.centerX(), lang.centerY(), textPaint);
        x = lang.right + 4f * density;
        float avail = width - x - 6f * density;
        float gap = Math.max(1f * density, (avail - TOOLBAR_ACTIONS.length * btnW) / Math.max(1, TOOLBAR_ACTIONS.length - 1));
        String[] icons = {ICON_EMOJI, ICON_CLIPBOARD, ICON_EDITOR, ICON_LAUNCHER, ICON_THEMES, ICON_SETTINGS};
        for (int i = 1; i < TOOLBAR_ACTIONS.length; i++) {
            RectF r = new RectF(x, t, x + btnW, b);
            toolbarRects.add(r);
            boolean active = extensionsActive(TOOLBAR_ACTIONS[i]);
            fill.setColor(pressedToolbar == i ? theme.actionBg : (active ? theme.keyBg : theme.buttonBg));
            canvas.drawRoundRect(r, radius, radius, fill);
            textPaint.setTypeface(iconFont);
            textPaint.setTextSize(17f * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(readableOn(pressedToolbar == i ? theme.actionBg : (active ? theme.keyBg : theme.buttonBg),
                    pressedToolbar == i ? theme.actionFg : theme.buttonFg, theme));
            drawCentered(canvas, icons[i - 1], r.centerX(), r.centerY(), textPaint);
            x += btnW + gap;
        }
        }

        // Candidate row.
        float cx = 6f * density;
        float limit = width - 6f * density;
        textPaint.setTypeface(keyFont);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(17f * density);
        List<String> candidates = engine.candidates();
        boolean drawn = false;
        for (int i = 0; i < candidates.size() && i < 6; i++) {
            String c = candidates.get(i);
            if (c == null || c.isEmpty()) continue;
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(17f * density);
            float tw = textPaint.measureText(c);
            float cw = Math.min(tw + 22f * density, 160f * density);
            if (cx + cw > limit) break;
            RectF r = new RectF(cx, top, cx + cw, bottom);
            candidateRects.add(r);
            textPaint.setColor(i == 0 ? theme.selectedFg : theme.suggestionFg);
            textPaint.setColor(readableOn(theme.bg1, textPaint.getColor(), theme));
            canvas.save();
            canvas.clipRect(r.left + 8f * density, r.top, r.right - 8f * density, r.bottom);
            drawCenteredLeft(canvas, c, r.left + 11f * density, r.centerY(), textPaint);
            canvas.restore();
            cx += cw + 2f * density;
            drawn = true;
        }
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

    private int keyBackground(Engine.Key key, Engine.Theme theme, boolean pressed) {
        int bg;
        switch (key.kind) {
            case 1: // Letter
                bg = theme.keyBg;
                break;
            case 2: // Shift
                bg = engine.shiftActive() ? theme.actionBg : theme.buttonBg;
                break;
            case 3: // Enter
                bg = theme.actionBg;
                break;
            case 5: // Space
                bg = theme.spaceBg;
                break;
            case 6: // Delete
            case 15: // Numbers
            case 17: // Action (ABC/symbols/mic)
            case 13: // Magic comma
            case 14: // Punctuation
            default:
                bg = theme.buttonBg;
                break;
        }
        if (pressed) {
            int hover = theme.hoverBg;
            if ((hover >>> 24) != 0) {
                bg = blend(bg, hover, 0.55f);
            } else {
                bg = blend(bg, theme.actionBg, 0.30f);
            }
        }
        return bg;
    }

    private void drawKeyLabel(Canvas canvas, Engine.Key key, RectF r, Engine.Theme theme,
                              int bg, Engine.Layout layout, boolean hover) {
        String label = key.label;
        String shown;
        float size = 22f * density;
        Typeface tf = keyFont;
        int preferred;
        switch (key.kind) {
            case 1: // Letter
                shown = engine.shiftActive() ? label.toUpperCase(Locale.forLanguageTag("ru-RU")) : label.toLowerCase(Locale.forLanguageTag("ru-RU"));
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
        if (hover && theme.hoverFg != 0) preferred = theme.hoverFg;
        textPaint.setTypeface(tf);
        textPaint.setTextSize(size);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(readableOn(bg, preferred, theme));
        drawCentered(canvas, shown, r.centerX(), r.centerY(), textPaint);
        if (key.kind == 1 && key.hint != null && !key.hint.isEmpty()) {
            textPaint.setTypeface(keyFont);
            textPaint.setTextSize(11f * density);
            textPaint.setTextAlign(Paint.Align.RIGHT);
            int hintColor = theme.keyFg;
            hintColor = (hintColor & 0x00FFFFFF) | 0x80000000;
            textPaint.setColor(readableOn(bg, hintColor, theme));
            canvas.drawText(key.hint, r.right - 5f * density, r.top + 14f * density, textPaint);
        }
    }

    private void openHoldPanel(int keyIdx, List<String> options) {
        if (!isReady() || keyIdx < 0 || keyIdx >= engine.layout().keys.size()) return;
        if (options == null || options.isEmpty()) return;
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
        float maxCellW = (getWidth() - 8f * density) / cols;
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
        float left = Math.max(4f * density, Math.min(getWidth() - popW - 4f * density, cx - popW / 2f));
        if (left < 4f * density) left = 4f * density;
        accentRect.set(left, top, left + popW, top + popH);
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
        fill.setColor(theme.buttonBg);
        canvas.drawRoundRect(accentRect, radius, radius, fill);
        textPaint.setTypeface(keyFont);
        textPaint.setTextSize(21f * density);
        textPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            int row = i / cols;
            int col = i % cols;
            RectF r = new RectF(accentRect.left + col * cw, accentRect.top + row * ch,
                    accentRect.left + (col + 1) * cw, accentRect.top + (row + 1) * ch);
            if (i == pressedAccent) {
                fill.setColor(theme.actionBg);
                canvas.drawRoundRect(r, radius, radius, fill);
            }
            textPaint.setColor(readableOn(i == pressedAccent ? theme.actionBg : theme.buttonBg,
                    i == pressedAccent ? theme.actionFg : theme.keyFg, theme));
            drawCentered(canvas, accentOptions.get(i), r.centerX(), r.centerY(), textPaint);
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

    private static int blend(int a, int b, float t) {
        float inv = 1f - t;
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int oa = Math.round(aa * inv + ba * t);
        int or = Math.round(ar * (aa / 255f) * inv + br * (ba / 255f) * t);
        int og = Math.round(ag * (aa / 255f) * inv + bg * (ba / 255f) * t);
        int ob = Math.round(ab * (aa / 255f) * inv + bb * (ba / 255f) * t);
        if (oa <= 0) return 0;
        or = Math.min(255, Math.round(or * 255f / oa));
        og = Math.min(255, Math.round(og * 255f / oa));
        ob = Math.min(255, Math.round(ob * 255f / oa));
        return (oa << 24) | (or << 16) | (og << 8) | ob;
    }

    private static int composite(int color, int background) {
        return blend(background, color, (color >>> 24) / 255f);
    }

    private static double luminance(int color) {
        double r = ((color >> 16) & 0xFF) / 255.0;
        double g = ((color >> 8) & 0xFF) / 255.0;
        double b = (color & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static int readableOn(int bg, int preferred, Engine.Theme theme) {
        int solid = composite(bg, theme.bg1);
        double lb = luminance(solid);
        double lp = luminance(preferred);
        double hi = Math.max(lb, lp);
        double lo = Math.min(lb, lp);
        double ratio = (hi + 0.05) / (lo + 0.05);
        if (ratio >= 2.4) return preferred;
        return lb > 0.5 ? 0xFF111827 : 0xFFFFFFFF;
    }

    private int findKey(float px, float py) {
        if (!isReady() || py < stripH) return -1;
        float lx = toLayoutX(px);
        float ly = toLayoutY(py);
        Engine.Layout layout = engine.layout();
        for (int i = 0; i < layout.keys.size(); i++) {
            Engine.Key k = layout.keys.get(i);
            if (Math.abs(lx - k.x) <= k.w / 2f + 2f && Math.abs(ly - k.y) <= k.h / 2f + 2f) {
                return i;
            }
        }
        return -1;
    }

    private int nearestLetterKey(float px, float py) {
        if (!isReady()) return -1;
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
        for (int i = 0; i < candidateRects.size(); i++) {
            if (candidateRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    private int toolbarAt(float x, float y) {
        if (y > toolbarH) return -1;
        for (int i = 0; i < toolbarRects.size(); i++) {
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
        if (longPressTrackpad != null) {
            handler.removeCallbacks(longPressTrackpad);
            longPressTrackpad = null;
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
        android.util.Log.d(TAG, "sideDelete ok=" + ok + " " + ((System.nanoTime() - t0) / 1_000_000L) + "ms");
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
        pressedKeyIndex = -1;
        downCandidate = -1;
        pressedCandidate = -1;
        downCandidateText = "";
        candidateLongPressed = false;
        cancelCandidateLongPress();
        pressedToolbar = -1;
        downToolbar = -1;
        tracking = false;
        swiping = false;
        deleteRepeated = false;
        trace.clear();
        cancelAccentTimer();
        accentActive = false;
        accentKeyIndex = -1;
        accentOptions = new ArrayList<>();
        pressedAccent = -1;
        trackpadActive = false;
        spaceSwipeSwitch = false;
        spaceMenuOpened = false;
        magicMenuOpened = false;
        punctFlickHandled = false;
        candidateFlickHandled = false;
        sideDeleteActive = false;
        sideDeleteCandidate = false;
        sideDeleteCount = 0;
        cancelSideDeleteRepeat();
        cancelSideDeleteHold();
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
        switch (action) {
            case "emoji": listener.onOpenEmoji(); break;
            case "clipboard": listener.onOpenClipboard(); break;
            case "editor": listener.onOpenEditor(); break;
            case "launcher": listener.onOpenLauncher(); break;
            case "themes": listener.onOpenThemes(); break;
            case "settings": listener.onOpenSettings(); break;
            default: break;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isReady()) return false;
        float x = event.getX();
        float y = event.getY();
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                downX = x;
                downY = y;
                downTime = SystemClock.uptimeMillis();
                resetTouch();
                if (y < toolbarH) {
                    int ti = toolbarAt(x, y);
                    downToolbar = ti;
                    pressedToolbar = ti;
                    invalidate();
                    return true;
                }
                if (y < stripH) {
                    int ci = candidateAt(x, y);
                    downCandidate = ci;
                    pressedCandidate = ci;
                    downCandidateText = "";
                    if (ci >= 0) {
                        List<String> cs = engine.candidates();
                        if (ci < cs.size()) downCandidateText = cs.get(ci);
                        feedback();
                        final int key = ci;
                        longPressCandidate = () -> {
                            longPressCandidate = null;
                            if (downCandidate != key || candidateFlickHandled || !isReady()) return;
                            List<String> candList = engine.candidates();
                            if (key < 0 || key >= candList.size()) return;
                            String word = candList.get(key);
                            if (word == null || word.isEmpty()) return;
                            int cp = word.codePointAt(0);
                            if (!Character.isLetter(cp)) return;
                            candidateLongPressed = true;
                            engine.blockWord(word);
                            android.util.Log.d(TAG, "candidate forgotten " + word);
                            feedback();
                            invalidate();
                        };
                        handler.postDelayed(longPressCandidate, 400);
                    }
                    invalidate();
                    return true;
                }
                downKeyIndex = findKey(x, y);
                pressedKeyIndex = downKeyIndex;
                tracking = downKeyIndex >= 0;
                if (downKeyIndex >= 0) {
                    Engine.Key k = engine.layout().keys.get(downKeyIndex);
                    feedbackFor(k);
                    if (k.kind == 1) {
                        addTracePoint(toLayoutX(x), toLayoutY(y));
                    }
                    if (k.kind == 6) {
                        scheduleDeleteRepeat();
                    }
                    if (k.kind == 13) {
                        longPressMagic = () -> {
                            android.util.Log.d(TAG, "magic hold tracking=" + tracking
                                    + " swiping=" + swiping + " opened=" + magicMenuOpened
                                    + " ready=" + isReady());
                            if (tracking && !swiping && !magicMenuOpened && isReady()) {
                                magicMenuOpened = true;
                                feedback();
                                UiDialogs.showActions(getContext(), this);
                            }
                        };
                        handler.postDelayed(longPressMagic, 300);
                    }
                    if (k.kind == 5) {
                        longPressTrackpad = () -> {
                            if (tracking && !swiping && isReady() && !spaceSwipeSwitch && !spaceMenuOpened) {
                                spaceMenuOpened = true;
                                feedback();
                                showKeyboardMenu();
                            }
                        };
                        handler.postDelayed(longPressTrackpad, 300);
                    }
                    if (k.kind == 1 && Accents.get(getContext()).alternatives(langCode(), k.label).size() > 0) {
                        final int keyIdx = downKeyIndex;
                        longPressAccent = () -> {
                            if (!tracking || swiping || !isReady() || keyIdx >= engine.layout().keys.size()) return;
                            Engine.Key key = engine.layout().keys.get(keyIdx);
                            List<String> alts = Accents.get(getContext()).alternatives(langCode(), key.label);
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
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (spaceMenuOpened || magicMenuOpened) {
                    return true;
                }
                if (downToolbar >= 0) {
                    pressedToolbar = toolbarAt(x, y) == downToolbar ? downToolbar : -1;
                    invalidate();
                    return true;
                }
                if (downCandidate >= 0) {
                    float dy = y - downY;
                    if (Math.abs(dy) > touchSlop || Math.abs(x - downX) > touchSlop) {
                        cancelCandidateLongPress();
                    }
                    if (!candidateFlickHandled && Math.abs(dy) > Math.max(20f * density, touchSlop * 1.5f)) {
                        candidateFlickHandled = true;
                        long t0 = System.nanoTime();
                        boolean ok = engine.cycle(dy > 0 ? 1 : -1);
                        android.util.Log.d(TAG, "candFlick delta=" + (dy > 0 ? 1 : -1) + " ok=" + ok
                                + " cand=" + engine.candidates().size()
                                + " " + ((System.nanoTime() - t0) / 1_000_000L) + "ms");
                        if (ok) {
                            afterChange();
                            feedback();
                        }
                    }
                    return true;
                }
                if (accentActive) {
                    pressedAccent = holdPanelIndex(x, y);
                    invalidate();
                    return true;
                }
                if (trackpadActive) {
                    float step = 22f * density;
                    float dx = x - trackpadLastX;
                    while (dx >= step) {
                        if (engine.trackpadMove(1)) {
                            if (listener != null) listener.onSelectionChanged(engine.selStart(), engine.selEnd());
                        }
                        trackpadLastX += step;
                        dx -= step;
                    }
                    while (dx <= -step) {
                        if (engine.trackpadMove(-1)) {
                            if (listener != null) listener.onSelectionChanged(engine.selStart(), engine.selEnd());
                        }
                        trackpadLastX -= step;
                        dx += step;
                    }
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
                if (!swiping && Math.hypot(dx, dy) > swipeStartSlop) {
                    swiping = true;
                    cancelAccentTimer();
                    cancelDeleteRepeat();
                }
                float sideDx = Math.max(48f * density, getWidth() * 0.09f);
                float sideDy = Math.max(32f * density, touchSlop * 2f);
                if (sideDeleteCandidate) {
                    if (Math.abs(dy) > sideDy || dx > -moveSlop) {
                        sideDeleteCandidate = false;
                        cancelSideDeleteHold();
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
                    }
                }
                if (swiping && downKeyIndex >= 0) {
                    Engine.Key startKey = engine.layout().keys.get(downKeyIndex);
                    if (startKey.kind == 5) {
                        float threshold = Math.max(28f * density, getWidth() * 0.06f);
                        if (!spaceSwipeSwitch && Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(dy)) {
                            spaceSwipeSwitch = true;
                            pressedKeyIndex = -1;
                            cancelAccentTimer();
                        }
                        if (spaceSwipeSwitch) {
                            invalidate();
                            return true;
                        }
                    } else if (startKey.kind == 14 && ".".equals(startKey.label)) {
                        float flick = Math.max(24f * density, touchSlop * 1.5f);
                        if (!punctFlickHandled && Math.abs(dy) > flick && Math.abs(dy) > Math.abs(dx)) {
                            punctFlickHandled = true;
                            punctuation.cycle(dy > 0 ? 1 : -1);
                            feedback();
                        }
                        invalidate();
                        return true;
                    } else if (startKey.kind == 1) {
                        if (event.getPointerCount() <= 1) {
                            int hist = event.getHistorySize();
                            for (int h = 0; h < hist; h++) {
                                addTracePoint(toLayoutX(event.getHistoricalX(0, h)),
                                        toLayoutY(event.getHistoricalY(0, h)));
                            }
                            addTracePoint(toLayoutX(x), toLayoutY(y));
                        }
                        int hit = nearestLetterKey(x, y);
                        if (hit >= 0) pressedKeyIndex = hit;
                    } else {
                        pressedKeyIndex = findKey(x, y) == downKeyIndex ? downKeyIndex : -1;
                    }
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP: {
                cancelDeleteRepeat();
                cancelAccentTimer();
                if (SystemClock.uptimeMillis() - downTime > 200 && vibrateEnabled) {
                    try {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    } catch (Exception ignored) {
                    }
                }
                if (spaceMenuOpened || magicMenuOpened) {
                    resetTouch();
                    return true;
                }
                if (downToolbar >= 0) {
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
                if (downCandidate >= 0) {
                    int c = candidateAt(x, y);
                    int chosen = downCandidate;
                    String chosenText = downCandidateText;
                    boolean flicked = candidateFlickHandled;
                    boolean forgotten = candidateLongPressed;
                    resetTouch();
                    if (!flicked && !forgotten && c == chosen && chosen >= 0) {
                        if (!chosenText.isEmpty()) engine.chooseText(chosenText);
                        else engine.choose(chosen);
                        afterChange();
                    }
                    invalidate();
                    return true;
                }
                if (accentActive) {
                    int chosen = pressedAccent;
                    List<String> opts = accentOptions;
                    int keyIdx = accentKeyIndex;
                    boolean punct = keyIdx >= 0 && keyIdx < engine.layout().keys.size()
                            && engine.layout().keys.get(keyIdx).kind == 14;
                    resetTouch();
                    if (chosen >= 0 && chosen < opts.size()) {
                        if (punct) engine.tap(opts.get(chosen));
                        else engine.insertAccent(opts.get(chosen));
                    } else if (keyIdx >= 0 && keyIdx < engine.layout().keys.size()) {
                        engine.tap(engine.layout().keys.get(keyIdx).label);
                    }
                    afterChange();
                    invalidate();
                    return true;
                }
                if (trackpadActive) {
                    resetTouch();
                    if (listener != null) listener.onSelectionChanged(engine.selStart(), engine.selEnd());
                    invalidate();
                    return true;
                }
                if (spaceSwipeSwitch) {
                    resetTouch();
                    feedback();
                    toggleLanguage();
                    invalidate();
                    return true;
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
                if (swiping && downKeyIndex >= 0) {
                    long duration = SystemClock.uptimeMillis() - downTime;
                    float dxUp = x - downX;
                    float dyUp = y - downY;
                    float flickThreshold = Math.max(24f * density, touchSlop * 1.5f);
                    if (duration <= 200 && Math.abs(dyUp) > flickThreshold
                            && Math.abs(dyUp) > Math.abs(dxUp) * 1.2f) {
                        long t0 = System.nanoTime();
                        boolean ok = engine.cycle(dyUp > 0 ? 1 : -1);
                        android.util.Log.d(TAG, "flick delta=" + (dyUp > 0 ? 1 : -1) + " dur=" + duration
                                + " ok=" + ok + " cand=" + engine.candidates().size()
                                + " " + ((System.nanoTime() - t0) / 1_000_000L) + "ms");
                        if (ok) {
                            afterChange();
                            feedback();
                        }
                        resetTouch();
                        invalidate();
                        return true;
                    }
                }
                boolean wasSwiping = swiping;
                int startKey = downKeyIndex;
                if (wasSwiping && startKey >= 0 && startKey < engine.layout().keys.size()
                        && engine.layout().keys.get(startKey).kind == 1) {
                    addTracePoint(toLayoutX(x), toLayoutY(y));
                }
                if (wasSwiping && trace.size() >= 3) {
                    double[] xs = new double[trace.size()];
                    double[] ys = new double[trace.size()];
                    for (int i = 0; i < trace.size(); i++) {
                        xs[i] = trace.get(i)[0];
                        ys[i] = trace.get(i)[1];
                    }
                    long duration = Math.max(1L, SystemClock.uptimeMillis() - downTime);
                    Engine eng = engine;
                    resetTouch();
                    final long swipedAt = System.nanoTime();
                    final int pointCount = xs.length;
                    eng.swipeAsync(xs, ys, duration, done -> {
                        long ms = (System.nanoTime() - swipedAt) / 1_000_000L;
                        android.util.Log.d(TAG, "swipe trace=" + pointCount + " dur=" + duration + " done=" + done + " " + ms + "ms");
                        if (!isReady()) return;
                        if (done) afterChange();
                        invalidate();
                    });
                    invalidate();
                    return true;
                }
                if (startKey >= 0 && !deleteRepeated) {
                    int endKey = findKey(x, y);
                    boolean fire = endKey == startKey;
                    if (!fire && isReady()) {
                        Engine.Key k = engine.layout().keys.get(startKey);
                        fire = (k.kind == 5 || k.kind == 6 || k.kind == 3 || k.kind == 2)
                                && y >= stripH && Math.abs(x - downX) < getWidth() * 0.08f;
                    }
                    Engine.Key tapped = fire ? engine.layout().keys.get(startKey) : null;
                    resetTouch();
                    if (tapped != null) {
                        if (tapped.kind == 13) {
                            feedback();
                            if (listener != null) listener.onOpenEmoji();
                        } else if (tapped.kind == 14 && punctuation.isPeriodKey(tapped.label)) {
                            String symbol = punctuation.takeAndReset();
                            long t0 = System.nanoTime();
                            boolean ok = engine.tap(symbol);
                            android.util.Log.d(TAG, "tap punct=" + symbol + " ok=" + ok
                                    + " " + ((System.nanoTime() - t0) / 1_000_000L) + "ms");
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
                            long ms = (System.nanoTime() - t0) / 1_000_000L;
                            android.util.Log.d(TAG, "tap=" + tapped.label + " ok=" + ok + " " + ms
                                    + "ms cand=" + engine.candidates().size() + " text=" + engine.text().length());
                            if (ok) afterChange();
                        }
                    }
                } else {
                    resetTouch();
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                resetTouch();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                cancelDeleteRepeat();
                resetTouch();
                invalidate();
                return true;
            }
            default:
                return super.onTouchEvent(event);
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
    }
}

