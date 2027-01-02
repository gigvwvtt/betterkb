package ru.betterkb.mobile.ui;

import android.content.Context;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.input.Accents;
import ru.betterkb.mobile.input.EnterKeyAction;
import ru.betterkb.mobile.input.FlickGesture;
import ru.betterkb.mobile.input.PunctuationCycle;
import ru.betterkb.mobile.input.SwipeTrace;
import ru.betterkb.mobile.input.TwoFingerGesture;
import ru.betterkb.mobile.input.TwoFingerTracker;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.panels.ClipboardPanel;
import ru.betterkb.mobile.panels.EditorPanel;
import ru.betterkb.mobile.panels.EmojiPanel;
import ru.betterkb.mobile.panels.PanelMode;
import ru.betterkb.mobile.panels.QuickActionsPanel;
import ru.betterkb.mobile.panels.SnippetsPanel;
import ru.betterkb.mobile.panels.ThemePickerPanel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Routes touch events for keys, candidate strip, toolbar, hold accents,
 * quick actions, side-delete, swipe tracing and two-finger gestures.
 */
final class KeyboardTouchRouter {
    interface Host {
        Context context();
        Engine engine();
        boolean isReady();
        float density();
        int touchSlop();
        float stripHeight();
        float toolbarHeight();
        float contentWidth();
        float contentLeft();
        float bottomRowTop();
        float emojiRibbonHeight();
        boolean isEmojiSearchRowMode();
        boolean panelShowsLetterKeys();
        PanelMode panelMode();
        float xScale();
        float yScale();
        float toLayoutX(float px);
        float toLayoutY(float py);
        float verticalFlickThreshold(Engine.Key key, float minDp);
        float candidateFlickThreshold();
        CandidateStrip candidateStrip();
        EmojiPanel emojiPanel();
        ClipboardPanel clipboardPanel();
        EditorPanel editorPanel();
        SnippetsPanel snippetsPanel();
        ThemePickerPanel themePickerPanel();
        QuickActionsPanel quickActions();
        KeyboardFeedback keyboardFeedback();
        PunctuationCycle punctuation();
        boolean touchExplorationEnabled();
        void feedback();
        void feedbackFor(Engine.Key key);
        void hapticLongPressTick();
        void hapticGestureTick();
        void afterChange();
        EnterKeyAction.Decision enterDecision();
        void dispatchEnter(EnterKeyAction.Decision decision);
        void showFeedback(String text);
        void invalidate();
        void announce(String text);
        void announceKey(Engine.Key key);
        void longPressHaptic();
        void showCandidatePopover(String word);
        void toggleEmojiPanel();
        void applyOneHandedSwipe(String side);
        void openAction(String action);
        void openSettingsMenu();
        void hideKeyboard();
        boolean slideModifiersOn();
        String langCode();
        void toggleLanguage();
        int viewHeight();
    }

    private static final String TAG = DebugLog.PERF_TAG;
    private static final String[] TOOLBAR_ACTIONS = {"lang", "emoji", "clipboard", "editor", "launcher", "themes", "settings"};

    private static void logPerf(String message) {
        DebugLog.d(TAG, message);
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TwoFingerTracker twoFinger = new TwoFingerTracker();
    private final SwipeTrace swipeTrace = new SwipeTrace();
    private Accents accents;

    private int downKeyIndex = -1;
    private int pressedKeyIndex = -1;
    private int downCandidate = -1;
    private String downCandidateText = "";
    private boolean candidateLongPressed = false;
    private boolean candidateFlickHandled = false;
    private Runnable longPressCandidate;
    private Runnable longPressAccent;
    private final Runnable candidateLongPressTask;
    private int pressedToolbar = -1;
    private int downToolbar = -1;
    private boolean tracking = false;
    private boolean swiping = false;
    private boolean slideModifierCandidate = false;
    private boolean deleteRepeated = false;
    private float downX;
    private float downY;
    private float hitLayoutX;
    private float hitLayoutY;
    private long downTime;
    private Runnable deleteRepeat;
    private boolean accentActive = false;
    private int accentKeyIndex = -1;
    private int pendingAccentKeyIndex = -1;
    private List<String> accentOptions = Collections.emptyList();
    private final RectF accentRect = new RectF();
    private final HoldPanelLayout holdPanel = new HoldPanelLayout();
    private final Runnable accentHoldTask;
    private int pressedAccent = -1;
    private int accentCols = 1;
    private Runnable longPressSpace;
    private Runnable longPressMagic;
    private boolean magicMenuOpened = false;
    private boolean spaceSwipeSwitch = false;
    private boolean spaceMenuOpened = false;
    private int twoFingerPrimaryKey = -1;
    private int twoFingerSecondKey = -1;
    private float twoFingerPrimaryX;
    private float twoFingerPrimaryY;
    private float twoFingerSecondX;
    private float twoFingerSecondY;
    private boolean punctFlickHandled = false;
    private boolean sideDeleteActive = false;
    private boolean sideDeleteCandidate = false;
    private float sideDeleteLastX;
    private float sideDeleteLastY;
    private int sideDeleteCount = 0;
    private Runnable sideDeleteRepeat;
    private Runnable sideDeleteHold;
    private boolean contextFixPressed = false;
    private final List<RectF> toolbarRects = new ArrayList<>();
    private int toolbarRectCount = 0;
    private final KeyHitCache keyHit = new KeyHitCache();

    KeyboardTouchRouter(Host host) {
        this.host = host;
        this.candidateLongPressTask = this::handleCandidateLongPress;
        this.accentHoldTask = this::handleAccentHold;
    }

    private void handleCandidateLongPress() {
        longPressCandidate = null;
        if (candidateFlickHandled || !host.isReady()) return;
        String word = downCandidateText;
        if (word == null || word.isEmpty()) return;
        int cp = word.codePointAt(0);
        if (!Character.isLetter(cp)) return;
        candidateLongPressed = true;
        host.hapticLongPressTick();
        if (DebugLog.isEnabled()) logPerf("candidate popover " + word);
        host.feedback();
        host.invalidate();
        host.showCandidatePopover(word);
    }

    private void handleAccentHold() {
        longPressAccent = null;
        if (!tracking || swiping || !host.isReady()) return;
        Engine.Key key = keyAt(pendingAccentKeyIndex);
        if (key == null) return;
        List<String> opts;
        if (key.kind == 14) {
            opts = new ArrayList<>();
            for (String symbol : PunctuationCycle.symbols()) opts.add(symbol);
        } else {
            if (accents == null) accents = Accents.get(host.context());
            opts = accents.options(host.langCode(), key.label, key.hint);
            if (opts.isEmpty()) return;
        }
        openHoldPanel(pendingAccentKeyIndex, opts);
    }

    int pressedKeyIndex() { return pressedKeyIndex; }
    int accentKeyIndex() { return accentKeyIndex; }
    boolean accentActive() { return accentActive; }
    List<String> accentOptions() { return accentOptions; }
    RectF accentRect() { return accentRect; }
    int pressedAccent() { return pressedAccent; }
    int accentCols() { return accentCols; }
    boolean isSwiping() { return swiping; }
    SwipeTrace swipeTrace() { return swipeTrace; }


    private void syncLayoutKeys() {
        keyHit.sync(host.engine().layout());
    }

    private Engine.Key keyAt(int index) {
        syncLayoutKeys();
        return keyHit.keyAt(index);
    }

    private int findKey(float px, float py) {
        if (!host.isReady() || py < host.stripHeight() || px < 0f || px > host.contentWidth()) return -1;
        float lx = host.toLayoutX(px);
        float ly = host.toLayoutY(py);
        hitLayoutX = lx;
        hitLayoutY = ly;
        syncLayoutKeys();
        boolean allowTopRows = host.panelMode() == PanelMode.LETTERS || host.panelShowsLetterKeys();
        return keyHit.find(lx, ly, allowTopRows);
    }

    private int nearestLetterKey(float px, float py) {
        if (!host.isReady() || px < 0f || px > host.contentWidth()) return -1;
        float lx = host.toLayoutX(px);
        float ly = host.toLayoutY(py);
        return nearestLetterKeyAt(px, py, lx, ly);
    }

    private int nearestLetterKeyAt(float px, float py, float lx, float ly) {
        if (!host.isReady() || px < 0f || px > host.contentWidth()) return -1;
        if (host.panelMode() != PanelMode.LETTERS && !host.panelShowsLetterKeys()) return -1;
        syncLayoutKeys();
        return keyHit.nearestLetter(lx, ly);
    }

    private int candidateAt(float x, float y) {
        if (x < 0f || x > host.contentWidth()) return -1;
        return host.candidateStrip().candidateAt(x, y);
    }

    private int toolbarAt(float x, float y) {
        if (y > host.toolbarHeight() || x < 0f || x > host.contentWidth()) return -1;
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
            if (!host.isReady() || pressedKeyIndex < 0) return;
            if (!deleteRepeated) host.hapticLongPressTick();
            deleteRepeated = true;
            if (host.engine().tap("⌫")) host.afterChange();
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
        if (!host.isReady()) return;
        long t0 = System.nanoTime();
        boolean ok = host.engine().deleteWord();
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("gesture.side_delete");
            if (ok) DebugMetrics.increment("gesture.side_delete.ok");
            DebugMetrics.observe("gesture.side_delete_ms", elapsedMs(t0));
            logPerf("sideDelete ok=" + ok + " " + elapsedMs(t0) + "ms");
        }
        if (ok) host.afterChange();
        host.feedback();
    }

    private void startSideDeleteRepeat() {
        sideDeleteActive = true;
        sideDeleteCount = 0;
        sideDeleteRepeat = () -> {
            if (!sideDeleteActive || !host.isReady()) return;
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
            if (!sideDeleteCandidate || sideDeleteActive || !host.isReady()) return;
            sideDeleteCandidate = false;
            swipeTrace.clear();
            host.hapticLongPressTick();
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

    void resetTouch() {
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
        host.quickActions().reset();
        host.emojiPanel().resetTouch();
        host.clipboardPanel().resetTouch();
        host.editorPanel().resetTouch();
        host.snippetsPanel().resetTouch();
        host.themePickerPanel().resetTouch();
        punctFlickHandled = false;
        candidateFlickHandled = false;
        sideDeleteActive = false;
        sideDeleteCandidate = false;
        sideDeleteCount = 0;
        twoFingerPrimaryKey = -1;
        twoFingerSecondKey = -1;
        cancelSideDeleteRepeat();
        cancelSideDeleteHold();
        twoFinger.reset();
    }

    private void openToolbar(int index) {
        if (index < 0 || index >= TOOLBAR_ACTIONS.length) return;
        host.openAction(TOOLBAR_ACTIONS[index]);
    }

    public boolean onTouchEvent(MotionEvent event) {
        if (!host.isReady()) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                if (DebugLog.isEnabled()) logPerf("touchIgnored notReady");
            }
            return false;
        }
        float x = event.getX() - host.contentLeft();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return handleTouchDown(event, x, y);
            case MotionEvent.ACTION_MOVE:
                if (twoFinger.isActive()) {
                    if (!twoFinger.isEvaluated()) readTwoFingerPointers(event);
                    return true;
                }
                return handleTouchMove(event, x, y);
            case MotionEvent.ACTION_UP:
                if (twoFinger.isActive()) return handleTwoFingerUp(event, x, y);
                return handleTouchUp(x, y);
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!twoFinger.isActive()) {
                    cancelDeleteRepeat();
                    startTwoFinger(event);
                    host.invalidate();
                } else {
                    twoFinger.markExtraPointer();
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (twoFinger.isActive()) return handleTwoFingerPointerUp(event);
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelDeleteRepeat();
                resetTouch();
                host.invalidate();
                return true;
            default:
                return false;
        }
    }

    private float pointerX(MotionEvent event, int index) {
        return event.getX(index) - host.contentLeft();
    }

    private void startTwoFinger(MotionEvent event) {
        int actionIndex = event.getActionIndex();
        if (event.getPointerCount() < 2) {
            resetTouch();
            return;
        }
        int otherIndex = actionIndex == 0 ? 1 : 0;
        int primaryId = event.getPointerId(otherIndex);
        int secondId = event.getPointerId(actionIndex);
        float primaryX = downX;
        float primaryY = downY;
        float secondX = pointerX(event, actionIndex);
        float secondY = event.getY(actionIndex);
        int primaryKey = downKeyIndex;
        int secondKey = findKey(secondX, secondY);
        long primaryDownTime = event.getDownTime();
        long secondDownTime = event.getEventTime();
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("gesture.two_finger.start");
            if (swiping) DebugMetrics.increment("gesture.two_finger.start_while_swiping");
            logPerf("twoFingerStart pointers=" + event.getPointerCount()
                    + " downKey=" + primaryKey + "(" + keyLabel(primaryKey) + ")"
                    + " secondKey=" + secondKey + "(" + keyLabel(secondKey) + ")"
                    + " swiping=" + swiping);
        }
        resetTouch();
        twoFingerPrimaryKey = primaryKey;
        twoFingerSecondKey = secondKey;
        twoFingerPrimaryX = primaryX;
        twoFingerPrimaryY = primaryY;
        twoFingerSecondX = secondX;
        twoFingerSecondY = secondY;
        twoFinger.primaryDown(primaryId, primaryX, primaryY, primaryDownTime);
        twoFinger.startTwoFinger(secondId, secondX, secondY, secondDownTime);
    }

    private void readTwoFingerPointers(MotionEvent event) {
        for (int i = 0; i < event.getPointerCount(); i++) {
            twoFinger.updatePointer(event.getPointerId(i), pointerX(event, i), event.getY(i));
        }
    }

    private boolean handleTwoFingerPointerUp(MotionEvent event) {
        if (!twoFinger.isEvaluated()) {
            int index = event.getActionIndex();
            twoFinger.pointerUp(event.getPointerId(index), pointerX(event, index),
                    event.getY(index), event.getEventTime());
        }
        return true;
    }

    private boolean handleTwoFingerUp(MotionEvent event, float x, float y) {
        if (!twoFinger.isEvaluated()) {
            twoFinger.pointerUp(event.getPointerId(0), x, y, event.getEventTime());
            finishTwoFinger(event.getEventTime());
            twoFinger.markEvaluated();
        }
        resetTouch();
        host.invalidate();
        return true;
    }

    private void finishTwoFinger(long eventTime) {
        float tapSlop = TwoFingerGesture.tapSlop(host.touchSlop(), host.density());
        TwoFingerGesture.Action action = twoFinger.finish(eventTime,
                tapSlop,
                TwoFingerGesture.flickDistance(host.touchSlop(), host.density()));
        float dx = twoFinger.dx();
        float dy = twoFinger.dy();
        long duration = twoFinger.durationMs();
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("gesture.two_finger.action." + action.name());
            DebugMetrics.observe("gesture.two_finger.duration_ms", duration);
            logPerf("twoFinger action=" + action + " dx=" + Math.round(dx)
                    + " dy=" + Math.round(dy) + " dur=" + duration
                    + " keys=" + twoFingerPrimaryKey + "(" + keyLabel(twoFingerPrimaryKey) + ")"
                    + "/" + twoFingerSecondKey + "(" + keyLabel(twoFingerSecondKey) + ")");
        }
        if (!host.isReady()) return;
        if (action == TwoFingerGesture.Action.NONE) {
            if (twoFinger.isTapLike(tapSlop) && duration <= TwoFingerGesture.TAP_MAX_MILLIS) {
                if (twoFingerPrimaryKey >= 0) {
                    applyTapKey(twoFingerPrimaryKey, twoFingerPrimaryX, twoFingerPrimaryY);
                }
                if (twoFingerSecondKey >= 0 && twoFingerSecondKey != twoFingerPrimaryKey) {
                    applyTapKey(twoFingerSecondKey, twoFingerSecondX, twoFingerSecondY);
                }
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("gesture.two_finger.recovered");
                    logPerf("twoFinger recovered keys=" + twoFingerPrimaryKey
                            + "/" + twoFingerSecondKey);
                }
            }
            return;
        }
        long t0 = System.nanoTime();
        switch (action) {
            case TAP: {
                String mode = TwoFingerGesture.symbolsTarget(host.engine().mode());
                if (host.engine().setMode(mode)) {
                    if (DebugLog.isEnabled()) {
                        DebugMetrics.increment("gesture.two_finger.tap");
                        DebugMetrics.observe("gesture.two_finger.cmd_ms", elapsedMs(t0));
                        logPerf("twoFinger tap mode=" + mode + " " + elapsedMs(t0) + "ms");
                    }
                    host.hapticGestureTick();
                    host.feedback();
                    host.afterChange();
                }
                break;
            }
            case SHIFT: {
                String shift = host.engine().shiftActive() ? "off" : "single";
                if (host.engine().setShift(shift)) {
                    if (DebugLog.isEnabled()) logPerf("twoFinger shift=" + shift + " " + elapsedMs(t0) + "ms");
                    host.hapticGestureTick();
                    host.feedback();
                    host.afterChange();
                }
                break;
            }
            case CAPS_LOCK:
                if (host.engine().setShift("caps")) {
                    if (DebugLog.isEnabled()) logPerf("twoFinger caps=true " + elapsedMs(t0) + "ms");
                    host.hapticGestureTick();
                    host.feedback();
                    host.afterChange();
                }
                break;
            case HIDE:
                if (DebugLog.isEnabled()) logPerf("twoFinger hide " + elapsedMs(t0) + "ms");
                host.hapticGestureTick();
                host.feedback();
                host.hideKeyboard();
                break;
            case LEFT:
                host.applyOneHandedSwipe("left");
                break;
            case RIGHT:
                host.applyOneHandedSwipe("right");
                break;
            default:
                break;
        }
    }

    void openHoldPanel(int keyIdx, List<String> options) {
        if (!host.isReady() || options == null || options.isEmpty()) return;
        Engine.Key key = keyAt(keyIdx);
        if (key == null) return;
        host.hapticLongPressTick();
        accentOptions = new ArrayList<>(options);
        accentKeyIndex = keyIdx;
        accentActive = true;
        pressedAccent = -1;
        int n = accentOptions.size();
        holdPanel.compute(key, n, host.density(), host.contentWidth(), host.viewHeight(),
                host.stripHeight(), host.xScale(), host.yScale());
        accentCols = holdPanel.cols;
        accentRect.set(holdPanel.left, holdPanel.top, holdPanel.right, holdPanel.bottom);
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("gesture.hold_panel.open");
            DebugMetrics.observe("gesture.hold_panel.options", n);
            logPerf("hold panel key=" + keyIdx + " label=" + key.label + " options=" + n + " cols=" + accentCols);
        }
        host.invalidate();
    }

    int holdPanelIndex(float x, float y) {
        int n = accentOptions.size();
        if (n == 0 || !accentActive) return -1;
        return holdPanel.hit(x, y, n);
    }

    private boolean beginEmojiSearchRowKeyTouch(float x, float y) {
        downKeyIndex = findKey(x, y);
        pressedKeyIndex = downKeyIndex;
        tracking = downKeyIndex >= 0;
        if (downKeyIndex >= 0) {
            Engine.Key key = keyAt(downKeyIndex);
            if (key != null) host.feedbackFor(key);
        }
        host.invalidate();
        return true;
    }

    private boolean handleTouchDown(MotionEvent event, float x, float y) {
        if (x < 0f || x > host.contentWidth()) return false;
        downX = x;
        downY = y;
        downTime = SystemClock.uptimeMillis();
        resetTouch();
        twoFinger.primaryDown(event.getPointerId(0), x, y, event.getEventTime());
        if (y < host.toolbarHeight()) {
            return beginToolbarTouch(x, y);
        }
        if (y < host.stripHeight()) {
            if (host.panelMode() == PanelMode.LETTERS) return beginCandidateTouch(x, y);
            if (host.panelMode() == PanelMode.EMOJI) return host.emojiPanel().beginStripTouch(x, y);
            return true;
        }
        if (host.panelMode() == PanelMode.EMOJI && host.isEmojiSearchRowMode()) {
            if (y < host.stripHeight() + host.emojiRibbonHeight()) return host.emojiPanel().beginRibbonTouch(x, y);
            return beginEmojiSearchRowKeyTouch(x, y);
        }
        if (host.panelMode() != PanelMode.LETTERS && y < host.bottomRowTop()) {
            if (host.panelMode() == PanelMode.EMOJI) return host.emojiPanel().beginTouch(x, y);
            if (host.panelMode() == PanelMode.EDITOR) return host.editorPanel().beginTouch(x, y);
            if (host.panelMode() == PanelMode.SNIPPETS) return host.snippetsPanel().beginTouch(x, y);
            if (host.panelMode() == PanelMode.THEMES) return host.themePickerPanel().beginTouch(x, y);
            return host.clipboardPanel().beginTouch(x, y);
        }
        beginKeyTouch(x, y);
        host.invalidate();
        return true;
    }

    private boolean beginToolbarTouch(float x, float y) {
        int ti = toolbarAt(x, y);
        downToolbar = ti;
        pressedToolbar = ti;
        host.invalidate();
        return true;
    }

    private boolean beginCandidateTouch(float x, float y) {
        if (host.engine().hasContextFix() && host.candidateStrip().contextFixContains(x, y)) {
            contextFixPressed = true;
            host.feedback();
            if (host.touchExplorationEnabled()) {
                host.announce(host.context().getString(R.string.a11y_fix,
                        host.engine().contextFixOld(), host.engine().contextFixNew()));
            }
            host.invalidate();
            return true;
        }
        int ci = candidateAt(x, y);
        downCandidate = ci;
        downCandidateText = "";
        if (ci >= 0 && ci < host.candidateStrip().count()) {
            downCandidateText = host.candidateStrip().candidateText(ci);
            if (host.touchExplorationEnabled()) host.announce(downCandidateText);
            host.feedback();
            longPressCandidate = candidateLongPressTask;
            handler.postDelayed(longPressCandidate, 400);
        }
        host.invalidate();
        return true;
    }

    private void beginKeyTouch(float x, float y) {
        downKeyIndex = findKey(x, y);
        pressedKeyIndex = downKeyIndex;
        tracking = downKeyIndex >= 0;
        if (downKeyIndex < 0) return;
        Engine.Key k = keyHit.keyAt(downKeyIndex);
        if (k == null) {
            downKeyIndex = -1;
            pressedKeyIndex = -1;
            tracking = false;
            return;
        }
        if (host.isReady() && host.slideModifiersOn() && SlideModifier.isModifierKey(k)) {
            slideModifierCandidate = true;
        }
        host.feedbackFor(k);
        host.announceKey(k);
        if (k.kind == 1) {
            addTracePoint(hitLayoutX, hitLayoutY);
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
        if (accents == null) accents = Accents.get(host.context());
        if (k.kind == 1 && accents.hasOptions(host.langCode(), k.label, k.hint)) {
            pendingAccentKeyIndex = downKeyIndex;
            longPressAccent = accentHoldTask;
            handler.postDelayed(longPressAccent, 300);
        }
        if (k.kind == 14) {
            pendingAccentKeyIndex = downKeyIndex;
            longPressAccent = accentHoldTask;
            handler.postDelayed(longPressAccent, 300);
        }
    }

    private void scheduleMagicHold() {
        longPressMagic = () -> {
            if (DebugLog.isEnabled()) logPerf("magic hold tracking=" + tracking
                    + " swiping=" + swiping + " active=" + host.quickActions().active()
                    + " ready=" + host.isReady());
            if (tracking && !swiping && !host.quickActions().active() && host.isReady()
                    && !host.quickActions().isEmpty()) {
                if (DebugLog.isEnabled()) DebugMetrics.increment("panel.quick_actions.open");
                host.quickActions().open();
                host.hapticLongPressTick();
                host.feedback();
                host.invalidate();
            }
        };
        handler.postDelayed(longPressMagic, 300);
    }

    private void scheduleSpaceHold() {
        longPressSpace = () -> {
            if (tracking && !swiping && host.isReady() && !spaceSwipeSwitch && !spaceMenuOpened) {
                spaceMenuOpened = true;
                host.hapticLongPressTick();
                host.feedback();
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("panel.space_menu.open");
                    logPerf("space hold menu");
                }
                host.openSettingsMenu();
            }
        };
        handler.postDelayed(longPressSpace, 300);
    }

    private boolean handleTouchMove(MotionEvent event, float x, float y) {
        if (host.quickActions().active()) {
            int selected = host.quickActions().hit(x, y, host.contentWidth());
            if (selected != host.quickActions().selected()) {
                host.quickActions().setSelected(selected);
                if (selected >= 0) host.hapticLongPressTick();
                host.invalidate();
            }
            return true;
        }
        if (host.isEmojiSearchRowMode() && downKeyIndex >= 0) {
            int hit = findKey(x, y);
            int pressed = hit == downKeyIndex ? downKeyIndex : -1;
            if (pressed != pressedKeyIndex) {
                pressedKeyIndex = pressed;
                host.invalidate();
            }
            return true;
        }
        if (host.emojiPanel().hasPanelTouch()) {
            return host.emojiPanel().moveTouch(x, y);
        }
        if (host.clipboardPanel().hasPanelTouch()) {
            return host.clipboardPanel().moveTouch(x, y);
        }
        if (host.editorPanel().hasPanelTouch()) {
            return host.editorPanel().moveTouch(x, y);
        }
        if (host.snippetsPanel().hasPanelTouch()) {
            return host.snippetsPanel().moveTouch(x, y);
        }
        if (host.themePickerPanel().hasPanelTouch()) {
            return host.themePickerPanel().moveTouch(x, y);
        }
        if (spaceMenuOpened) {
            return true;
        }
        if (downToolbar >= 0) {
            pressedToolbar = toolbarAt(x, y) == downToolbar ? downToolbar : -1;
            host.invalidate();
            return true;
        }
        if (contextFixPressed) {
            if (Math.abs(x - downX) > host.touchSlop() || Math.abs(y - downY) > host.touchSlop()) {
                contextFixPressed = false;
            }
            return true;
        }
        if (downCandidate >= 0) {
            return moveCandidate(x, y);
        }
        if (accentActive) {
            pressedAccent = holdPanelIndex(x, y);
            host.invalidate();
            return true;
        }
        if (!tracking) return true;
        if (sideDeleteActive) return true;
        float dx = x - downX;
        float dy = y - downY;
        float moveSlop = Math.max(host.touchSlop(), 14f * host.density());
        float swipeStartSlop = moveSlop;
        Engine.Key startKey = keyAt(downKeyIndex);
        if (startKey != null && startKey.kind == 1) {
            swipeStartSlop = Math.max(moveSlop, startKey.w * 0.8f * host.xScale());
        }
        if (!swiping && startKey != null) {
            if (startKey.kind != 5
                    && FlickGesture.withinDuration(SystemClock.uptimeMillis() - downTime)
                    && FlickGesture.vertical(dx, dy,
                            host.verticalFlickThreshold(startKey, startKey.kind == 14 ? 12f : 14f),
                            startKey.kind == 14 ? 1f : 1.2f)) {
                cancelAccentTimer();
                cancelDeleteRepeat();
            }
        }
        boolean changed = false;
        if (!swiping && dx * dx + dy * dy > swipeStartSlop * swipeStartSlop) {
            swiping = true;
            cancelAccentTimer();
            cancelDeleteRepeat();
            changed = true;
        }
        if (!slideModifierCandidate) {
            changed |= updateSideDeleteCandidate(x, y, dx, dy, moveSlop);
        }
        changed |= updateKeyGesture(event, x, y, dx, dy, startKey);
        if (changed) host.invalidate();
        return true;
    }

    private boolean moveCandidate(float x, float y) {
        float dx = x - downX;
        float dy = y - downY;
        if (Math.abs(dy) > host.touchSlop() || Math.abs(dx) > host.touchSlop()) {
            cancelCandidateLongPress();
        }
        if (!candidateFlickHandled
                && FlickGesture.withinDuration(SystemClock.uptimeMillis() - downTime)
                && FlickGesture.vertical(dx, dy, host.candidateFlickThreshold(), 1.2f)) {
            candidateFlickHandled = true;
            cycleCandidateFromFlick(FlickGesture.delta(dy));
        }
        return true;
    }

    private String toggleFeedback(int toggle) {
        Context context = host.context();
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
        host.engine().expandCandidates();
        if (delta < 0) {
            // Candidate-row routing: revert autocorrection first, then
            // toggle the kept/user word; with other candidates visible the
            // gesture keeps cycling as before.
            int toggle = host.engine().toggleCandidateWord();
            if (toggle != 0) {
                if (DebugLog.isEnabled()) logPerf("candFlick delta=" + delta + " toggle=" + toggle
                        + " cand=" + host.engine().candidates().size()
                        + " " + elapsedMs(t0) + "ms");
                host.afterChange();
                host.showFeedback(toggleFeedback(toggle));
                host.hapticGestureTick();
                host.feedback();
                return;
            }
        }
        boolean ok = host.engine().cycle(delta);
        if (DebugLog.isEnabled()) logPerf("candFlick delta=" + delta + " ok=" + ok
                + " cand=" + host.engine().candidates().size()
                + " " + elapsedMs(t0) + "ms");
        if (ok) {
            host.afterChange();
            host.hapticGestureTick();
            host.feedback();
        }
    }

    private boolean updateSideDeleteCandidate(float x, float y, float dx, float dy, float moveSlop) {
        boolean changed = false;
        float sideDy = SideDeleteGesture.sideDy(host.density(), host.touchSlop());
        if (sideDeleteCandidate) {
            if (Math.abs(dy) > sideDy || dx > -moveSlop) {
                sideDeleteCandidate = false;
                cancelSideDeleteHold();
                changed = true;
            }
            return changed;
        }
        if (swiping && !sideDeleteActive && downKeyIndex >= 0
                && SideDeleteGesture.isLeftSwipe(dx, dy, host.density(),
                        host.contentWidth(), host.touchSlop())
                && Boolean.TRUE.equals(host.engine().settings().get("holdSwipeDelete"))) {
            Engine.Key startKey = keyAt(downKeyIndex);
            if (startKey != null && startKey.kind != 14 && startKey.kind != 5) {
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

    private boolean updateKeyGesture(MotionEvent event, float x, float y, float dx, float dy,
                                     Engine.Key startKey) {
        if (!swiping || downKeyIndex < 0) return false;
        if (slideModifierCandidate) {
            int hit = findSlideTarget(x, y);
            if (hit != pressedKeyIndex) {
                pressedKeyIndex = hit;
                return true;
            }
            return false;
        }
        if (startKey == null) return false;
        if (startKey.kind == 5) {
            float threshold = Math.max(28f * host.density(), host.contentWidth() * 0.06f);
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
                    && FlickGesture.vertical(dx, dy, host.verticalFlickThreshold(startKey, 12f), 1f)) {
                applyPunctFlick(FlickGesture.delta(dy));
                return true;
            }
            return false;
        }
        if (startKey.kind == 1) {
            boolean changed = false;
            float lx = host.toLayoutX(x);
            float ly = host.toLayoutY(y);
            if (event.getPointerCount() <= 1) {
                int hist = event.getHistorySize();
                float offset = host.contentLeft();
                for (int h = 0; h < hist; h++) {
                    addTracePoint(host.toLayoutX(event.getHistoricalX(0, h) - offset),
                            host.toLayoutY(event.getHistoricalY(0, h)));
                }
                addTracePoint(lx, ly);
                changed = true;
            }
            int hit = nearestLetterKeyAt(x, y, lx, ly);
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
        host.punctuation().cycle(delta);
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("symbol.punct_flick");
            logPerf("punctFlick delta=" + delta + " sign=" + host.punctuation().current());
        }
        host.feedback();
        host.invalidate();
    }

    private boolean handleTouchUp(float x, float y) {
        cancelDeleteRepeat();
        cancelAccentTimer();
        if (SystemClock.uptimeMillis() - downTime > 200) host.longPressHaptic();
        if (host.quickActions().active()) {
            int selected = host.quickActions().selected();
            String id = host.quickActions().idAt(selected);
            host.quickActions().reset();
            resetTouch();
            host.invalidate();
            if (id != null) handleQuickAction(id);
            return true;
        }
        if (host.isEmojiSearchRowMode() && downKeyIndex >= 0) {
            int endKey = findKey(x, y);
            int startKey = downKeyIndex;
            resetTouch();
            if (endKey == startKey && startKey >= 0 && keyAt(startKey) != null) {
                host.emojiPanel().handleSearchRowKey(startKey);
            }
            host.invalidate();
            return true;
        }
        if (host.emojiPanel().hasPanelTouch()) {
            return host.emojiPanel().finishTouch(x, y);
        }
        if (host.clipboardPanel().hasPanelTouch()) {
            return host.clipboardPanel().finishTouch(x, y);
        }
        if (host.editorPanel().hasPanelTouch()) {
            return host.editorPanel().finishTouch(x, y);
        }
        if (host.snippetsPanel().hasPanelTouch()) {
            return host.snippetsPanel().finishTouch(x, y);
        }
        if (host.themePickerPanel().hasPanelTouch()) {
            return host.themePickerPanel().finishTouch(x, y);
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
            host.feedback();
            host.toggleLanguage();
            host.invalidate();
            return true;
        }
        Engine.Key dotKey = keyAt(downKeyIndex);
        if (!punctFlickHandled && dotKey != null) {
            Engine.Key startKey = dotKey;
            if (startKey.kind == 14 && ".".equals(startKey.label)) {
                long duration = SystemClock.uptimeMillis() - downTime;
                float dxUp = x - downX;
                float dyUp = y - downY;
                if (FlickGesture.withinDuration(duration)
                        && FlickGesture.vertical(dxUp, dyUp, host.verticalFlickThreshold(startKey, 12f), 1f)) {
                    applyPunctFlick(FlickGesture.delta(dyUp));
                }
            }
        }
        if (punctFlickHandled) {
            resetTouch();
            host.invalidate();
            return true;
        }
        if (sideDeleteActive) {
            resetTouch();
            host.invalidate();
            return true;
        }
        if (sideDeleteCandidate && !sideDeleteActive) {
            cancelSideDeleteHold();
            float dxUp = x - downX;
            float dyUp = y - downY;
            boolean straightLeft = SideDeleteGesture.isLeftSwipe(dxUp, dyUp,
                    host.density(), host.contentWidth(), host.touchSlop());
            sideDeleteCandidate = false;
            if (straightLeft) {
                deleteWordOnce();
                resetTouch();
                host.invalidate();
                return true;
            }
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
                host.engine().toggleLanguage();
                host.afterChange();
            } else {
                host.feedback();
                openToolbar(chosen);
            }
        }
        host.invalidate();
        return true;
    }

    private boolean finishContextFixTouch(float x, float y) {
        boolean fire = host.candidateStrip().contextFixContains(x, y);
        resetTouch();
        if (fire && host.engine() != null && host.engine().acceptContextFix()) {
            if (DebugLog.isEnabled()) logPerf("context fix accepted");
            host.feedback();
            host.afterChange();
        }
        host.invalidate();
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
                && FlickGesture.vertical(dxUp, dyUp, host.candidateFlickThreshold(), 1.2f)) {
            flickDelta = FlickGesture.delta(dyUp);
        }
        resetTouch();
        if (flickDelta != 0) {
            cycleCandidateFromFlick(flickDelta);
        } else if (!flicked && !forgotten && c == chosen && chosen >= 0) {
            if (!chosenText.isEmpty()) host.engine().chooseText(chosenText);
            else host.engine().choose(chosen);
            host.afterChange();
        }
        host.invalidate();
        return true;
    }

    private boolean finishHoldPanelTouch() {
        int chosen = pressedAccent;
        List<String> opts = accentOptions;
        int keyIdx = accentKeyIndex;
        Engine.Key key = keyAt(keyIdx);
        boolean punct = key != null && key.kind == 14;
        String picked = chosen >= 0 && chosen < opts.size() ? opts.get(chosen) : null;
        resetTouch();
        if (chosen >= 0 && chosen < opts.size()) {
            if (punct) host.engine().tap(opts.get(chosen));
            else host.engine().insertAccent(opts.get(chosen));
        } else if (key != null) {
            host.engine().tap(key.label);
        }
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("gesture.hold_pick");
            DebugMetrics.increment(punct ? "symbol.pick" : "accent.pick");
            logPerf("hold pick key=" + keyIdx + " value=" + (picked != null ? picked : "base")
                    + " punct=" + punct);
        }
        host.afterChange();
        host.invalidate();
        return true;
    }

    private boolean finishFlick(float x, float y) {
        Engine.Key startKey = keyAt(downKeyIndex);
        if (startKey == null || startKey.kind != 1) return false;
        long duration = SystemClock.uptimeMillis() - downTime;
        float dxUp = x - downX;
        float dyUp = y - downY;
        if (!FlickGesture.withinDuration(duration)
                || !FlickGesture.vertical(dxUp, dyUp, host.verticalFlickThreshold(startKey, 14f), 1.2f)) {
            return false;
        }
        int delta = FlickGesture.delta(dyUp);
        host.engine().expandCandidates();
        long t0 = System.nanoTime();
        if (delta < 0) {
            // Swipe up reverts autocorrection first, then toggles the kept
            // typed word (learn/forget/re-learn) on later swipes.
            int toggle = host.engine().toggleCurrentWord();
            if (toggle != 0) {
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("gesture.flick.toggle");
                    DebugMetrics.observe("gesture.flick_ms", elapsedMs(t0));
                    logPerf("flick delta=" + delta + " dur=" + duration
                            + " toggle=" + toggle + " cand=" + host.engine().candidates().size()
                            + " " + elapsedMs(t0) + "ms");
                }
                host.afterChange();
                host.showFeedback(toggleFeedback(toggle));
                host.feedback();
                resetTouch();
                host.invalidate();
                return true;
            }
        }
        boolean ok = host.engine().cycle(delta);
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("gesture.flick");
            if (ok) DebugMetrics.increment("gesture.flick.ok");
            DebugMetrics.observe("gesture.flick_ms", elapsedMs(t0));
            logPerf("flick delta=" + delta + " dur=" + duration
                    + " ok=" + ok + " cand=" + host.engine().candidates().size()
                    + " " + elapsedMs(t0) + "ms");
        }
        if (ok) {
            host.afterChange();
            host.hapticGestureTick();
            host.feedback();
        }
        resetTouch();
        host.invalidate();
        return true;
    }

    private boolean finishSwipeOrTap(float x, float y) {
        boolean wasSwiping = swiping;
        int startKey = downKeyIndex;
        float dxUp = x - downX;
        float dyUp = y - downY;
        long swipeDuration = Math.max(1L, SystemClock.uptimeMillis() - downTime);
        if (wasSwiping && startKey >= 0) {
            Engine.Key key = keyAt(startKey);
            if (key != null && key.kind == 1) {
                addTracePoint(host.toLayoutX(x), host.toLayoutY(y));
                if (FlickGesture.withinDuration(swipeDuration)
                        && FlickGesture.vertical(dxUp, dyUp, host.verticalFlickThreshold(key, 14f), 1.2f)) {
                    resetTouch();
                    host.invalidate();
                    return true;
                }
            }
        }
        if (wasSwiping && swipeTrace.size() >= 3) {
            double[] xs = swipeTrace.xs();
            double[] ys = swipeTrace.ys();
            long duration = swipeDuration;
            Engine eng = host.engine();
            resetTouch();
            final long swipedAt = System.nanoTime();
            final int pointCount = xs.length;
            eng.swipeAsync(xs, ys, duration, done -> {
                long ms = elapsedMs(swipedAt);
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("gesture.swipe.trace");
                    DebugMetrics.increment(done ? "gesture.swipe.ok" : "gesture.swipe.miss");
                    DebugMetrics.observe("gesture.swipe_ms", ms);
                    DebugMetrics.observe("gesture.swipe_points", pointCount);
                    logPerf("swipe trace=" + pointCount + " dur=" + duration + " done=" + done + " " + ms + "ms");
                }
                if (!host.isReady()) return;
                if (done) {
                    host.afterChange();
                    host.hapticGestureTick();
                }
                host.invalidate();
            });
            host.invalidate();
            return true;
        }
        if (startKey >= 0 && !deleteRepeated) {
            finishTap(startKey, x, y);
        } else {
            resetTouch();
        }
        host.invalidate();
        return true;
    }

    private float slideMoveSlop() {
        return Math.max(host.touchSlop(), 14f * host.density());
    }

    private int findSlideTarget(float x, float y) {
        if (!host.isReady()) return -1;
        Engine.Key start = keyAt(downKeyIndex);
        if (start == null) return -1;
        int idx = findKey(x, y);
        if (idx < 0 || idx == downKeyIndex) return -1;
        Engine.Key target = keyAt(idx);
        return SlideModifier.isTarget(start, target) ? idx : -1;
    }

    private boolean finishSlideModifier(float x, float y) {
        int startKey = downKeyIndex;
        Engine.Key modKey = keyAt(startKey);
        boolean fromShift = modKey != null && modKey.kind == 2;
        float dx = x - downX;
        float dy = y - downY;
        boolean moved = Math.hypot(dx, dy) > slideMoveSlop();
        int targetIdx = moved ? findSlideTarget(x, y) : -1;
        Engine.Key target = targetIdx >= 0 ? keyAt(targetIdx) : null;
        String modLabel = modKey != null ? modKey.label : "?";
        int modKind = modKey != null ? modKey.kind : -1;
        String targetLabel = target != null ? target.label : "";
        resetTouch();
        long t0 = System.nanoTime();
        boolean ok = false;
        if (target != null && host.isReady()) {
            ok = host.engine().slideTap(targetLabel, fromShift);
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("gesture.slide");
                if (ok) DebugMetrics.increment("gesture.slide.ok");
                DebugMetrics.observe("gesture.slide_ms", elapsedMs(t0));
                logPerf("slide mod=" + modLabel + " kind=" + modKind + " target=" + targetLabel
                        + " shift=" + fromShift + " ok=" + ok + " " + elapsedMs(t0) + "ms");
            }
        } else {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("gesture.slide.cancel");
                logPerf("slide mod=" + modLabel + " kind=" + modKind + " target=- cancel");
            }
        }
        if (ok) {
            host.afterChange();
            host.hapticGestureTick();
        }
        host.invalidate();
        return true;
    }

    private void finishTap(int startKey, float x, float y) {
        int endKey = findKey(x, y);
        float dxUp = x - downX;
        float dyUp = y - downY;
        float tapSlop = TapRules.tapSlop(host.touchSlop(), host.density());
        Engine.Key tapped = TapRules.acceptsTap(keyAt(startKey), endKey == startKey,
                dxUp, dyUp, tapSlop, y, host.stripHeight(), host.contentWidth())
                ? keyAt(startKey) : null;
        String startLabel = keyLabel(startKey);
        String endLabel = keyLabel(endKey);
        resetTouch();
        if (tapped == null) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("tap.drop");
                logPerf("tapDrop start=" + startKey + "(" + startLabel + ")"
                        + " end=" + endKey + "(" + endLabel + ")"
                        + " dx=" + dxUp + " dy=" + dyUp + " slop=" + tapSlop);
            }
            return;
        }
        applyTap(tapped, x, y);
    }

    private void applyTapKey(int keyIdx, float x, float y) {
        if (!host.isReady()) return;
        Engine.Key key = keyAt(keyIdx);
        if (key == null) return;
        applyTap(key, x, y);
    }

    private String keyLabel(int keyIdx) {
        if (keyIdx < 0 || !host.isReady()) return "";
        Engine.Key key = keyAt(keyIdx);
        if (key == null) return "";
        String label = key.label;
        return label == null ? "" : label;
    }

    private void applyEnter() {
        if (!host.isReady()) return;
        long t0 = System.nanoTime();
        EnterKeyAction.Decision decision = host.enterDecision();
        if (decision == null) decision = EnterKeyAction.noEditorInfo();
        Engine eng = host.engine();
        boolean ok = decision.kind == EnterKeyAction.Kind.NEWLINE
                ? eng.enterNewline()
                : eng.enterAction();
        long ms = elapsedMs(t0);
        if (DebugLog.isEnabled()) {
            String kind = decision.kind == EnterKeyAction.Kind.NEWLINE ? "newline"
                    : decision.kind == EnterKeyAction.Kind.EDITOR_ACTION
                    ? "editor_action" : "key_event";
            DebugMetrics.increment("tap.enter." + kind);
            DebugMetrics.observe("tap.enter_ms", ms);
            if (ms >= 3) {
                logPerf("tap enter kind=" + kind + " reason=" + decision.reason
                        + " ok=" + ok + " " + ms + "ms text=" + eng.text().length()
                        + " lang=" + host.langCode() + " mode=" + eng.mode());
            }
        }
        if (ok) host.afterChange();
        host.dispatchEnter(decision);
    }

    private void applyTap(Engine.Key tapped, float x, float y) {
        if (tapped.kind == 3 || "⏎".equals(tapped.label)) {
            applyEnter();
        } else if (tapped.kind == 13) {
            if (DebugLog.isEnabled()) DebugMetrics.increment("tap.emoji_toggle");
            host.feedback();
            host.toggleEmojiPanel();
        } else if (tapped.kind == 14 && host.punctuation().isPeriodKey(tapped.label)) {
            String symbol = host.punctuation().takeAndReset();
            long t0 = System.nanoTime();
            boolean ok = host.engine().tap(symbol);
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("tap.symbol");
                DebugMetrics.observe("tap.ms", elapsedMs(t0));
                logPerf("tap punct=" + symbol + " ok=" + ok
                        + " " + elapsedMs(t0) + "ms");
            }
            if (ok) host.afterChange();
        } else {
            long t0 = System.nanoTime();
            double tapDx = 0.0, tapDy = 0.0;
            if (tapped.w > 0f && tapped.h > 0f) {
                tapDx = TapRules.normalizedOffset(host.toLayoutX(x), tapped.x, tapped.w);
                tapDy = TapRules.normalizedOffset(host.toLayoutY(y), tapped.y, tapped.h);
            }
            boolean ok = tapped.kind == 1
                    ? host.engine().tapAt(tapped.label, tapDx, tapDy)
                    : host.engine().tap(tapped.label);
            long ms = elapsedMs(t0);
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("tap.key");
                DebugMetrics.observe("tap.ms", ms);
                DebugMetrics.observe("tap.candidates", host.engine().candidates().size());
                if (ms >= 3) {
                    logPerf("tap=" + tapped.label + " ok=" + ok + " " + ms
                            + "ms cand=" + host.engine().candidates().size()
                            + " text=" + host.engine().text().length()
                            + " lang=" + host.langCode() + " mode=" + host.engine().mode()
                            + " dx=" + tapDx + " dy=" + tapDy);
                }
            }
            if (ok) host.afterChange();
        }
    }

    private void handleQuickAction(String id) {
        if (id == null) return;
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("action.quick");
            logPerf("quickAction=" + id);
        }
        host.feedback();
        host.openAction(id);
    }
    void cancelAllPending() {
        cancelDeleteRepeat();
        cancelAccentTimer();
        cancelSideDeleteRepeat();
        cancelCandidateLongPress();
    }
}
