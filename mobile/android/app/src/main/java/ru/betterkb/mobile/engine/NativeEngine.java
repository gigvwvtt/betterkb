package ru.betterkb.mobile.engine;

import java.nio.charset.StandardCharsets;

/** Direct JNI binding to the Blood engine (libbetterkb_core.so). */
public final class NativeEngine {
    private static final long LOAD_NS;

    static {
        long t0 = System.nanoTime();
        System.loadLibrary("betterkb_core");
        System.loadLibrary("betterkb_jni");
        LOAD_NS = System.nanoTime() - t0;
    }

    /** Triggers class initialization and native library loading. */
    public static void prepare() {
        // Static initializer above loads betterkb_core and betterkb_jni.
    }

    /** Time spent in the static System.loadLibrary initializer. */
    public static long loadMs() {
        return LOAD_NS / 1_000_000L;
    }

    private volatile long handle;

    public NativeEngine(String dataDir, String language) {
        handle = nativeOpen(bytes(dataDir), bytes(language));
    }

    public boolean isOpen() {
        return handle != 0;
    }

    public synchronized void close() {
        if (handle != 0) {
            nativeClose(handle);
            handle = 0;
        }
    }

    public synchronized void trimMemory() {
        if (handle != 0) nativeTrimMemory(handle);
    }

    public synchronized boolean ensureQ6() {
        return handle != 0 && nativeEnsureQ6(handle) != 0;
    }

    public synchronized boolean setLog(String level, long capacity) {
        return handle != 0 && nativeSetLog(handle, bytes(level == null ? "" : level), capacity) != 0;
    }

    public synchronized long logPending() {
        return handle != 0 ? nativeLogPending(handle) : 0L;
    }

    public synchronized String drainLog() {
        if (handle == 0) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            byte[] chunk = nativeLogDrain(handle);
            if (chunk == null || chunk.length == 0) break;
            out.append(string(chunk));
            if (chunk.length < 65536) break;
        }
        return out.toString();
    }

    public synchronized boolean metricsEnable(long capacity) {
        return handle != 0 && nativeMetricsEnable(handle, capacity) != 0;
    }

    public synchronized boolean metricsClear() {
        return handle != 0 && nativeMetricsClear(handle) != 0;
    }

    public synchronized String metricsSnapshot() {
        if (handle == 0) return "";
        String text = string(nativeMetricsSnapshot(handle));
        return text == null ? "" : text;
    }

    public synchronized String tuningCatalog() {
        if (handle == 0) return "";
        String text = string(nativeTuningCatalog(handle));
        return text == null ? "" : text;
    }

    public synchronized String tuningStatus() {
        if (handle == 0) return "";
        String text = string(nativeTuningStatus(handle));
        return text == null ? "" : text;
    }

    public synchronized String tunerStatus() {
        if (handle == 0) return "";
        String text = string(nativeTunerStatus(handle));
        return text == null ? "" : text;
    }

    public synchronized boolean setTuningValue(String key, double value) {
        return handle != 0 && nativeSetTuning(handle, bytes(key), value) != 0;
    }

    public synchronized boolean setAutocorrectFeature(String key, boolean on) {
        return handle != 0 && nativeSetAutocorrectFeature(handle, bytes(key), on ? 1 : 0) != 0;
    }

    public synchronized boolean applyAutocorrectProfile(String id) {
        return handle != 0 && nativeApplyAutocorrectProfile(handle, bytes(id)) != 0;
    }

    public synchronized boolean setAutocorrectScoringMode(String mode) {
        return handle != 0 && nativeSetAutocorrectScoringMode(handle, bytes(mode)) != 0;
    }

    public synchronized boolean setAutocorrectScoringVariant(String variant) {
        return handle != 0 && nativeSetAutocorrectScoringVariant(handle, bytes(variant)) != 0;
    }

    public synchronized boolean setAutocorrectGuard(String guard) {
        return handle != 0 && nativeSetAutocorrectGuard(handle, bytes(guard)) != 0;
    }

    public synchronized boolean resetAutocorrectRuntime() {
        return handle != 0 && nativeResetAutocorrectRuntime(handle) != 0;
    }

    public synchronized boolean applyTuningPreset(String id) {
        return handle != 0 && nativeApplyTuningPreset(handle, bytes(id)) != 0;
    }

    public synchronized boolean resetTuning() {
        return handle != 0 && nativeResetTuning(handle) != 0;
    }

    public synchronized boolean setTunerEnabled(boolean on) {
        return handle != 0 && nativeSetTunerEnabled(handle, on ? 1 : 0) != 0;
    }

    public synchronized boolean tunerApply() {
        return handle != 0 && nativeTunerApply(handle) != 0;
    }

    public synchronized boolean resetTuner() {
        return handle != 0 && nativeResetTuner(handle) != 0;
    }

    public synchronized String stateJson() {
        return string(nativeState(handle));
    }

    public synchronized String fastStateJson() {
        return string(nativeFastState(handle));
    }

    public synchronized String fastStateDeltaJson() {
        return string(nativeFastDeltaState(handle));
    }

    public synchronized String layoutJson() {
        return string(nativeLayout(handle));
    }

    public synchronized String exportState() {
        return string(nativeExportState(handle));
    }

    public synchronized boolean importState(String text) {
        return importState(text, System.currentTimeMillis());
    }

    public synchronized boolean importState(String text, long nowMs) {
        return handle != 0 && nativeImportStateAt(handle, bytes(text), nowMs) != 0;
    }

    public synchronized String themesJson() {
        return string(nativeThemes(handle));
    }

    public synchronized String emojiSearch(String query, int limit) {
        return string(nativeEmojiSearch(handle, bytes(query), limit));
    }

    public synchronized boolean tap(String label) {
        return nativeTapUtf8(handle, label) != 0;
    }

    public synchronized boolean slideTap(String label, boolean fromShift) {
        return nativeSlideTapUtf8(handle, label, fromShift ? 1 : 0) != 0;
    }

    public synchronized boolean tapAt(String label, double dx, double dy) {
        return nativeTapAt(handle, bytes(label), dx, dy) != 0;
    }

    public synchronized boolean tapDeferred(String label, double dx, double dy) {
        return nativeTapDeferredUtf8(handle, label, dx, dy) != 0;
    }

    public synchronized boolean enterNewline() {
        return nativeEnterNewline(handle) != 0;
    }

    public synchronized boolean enterAction() {
        return nativeEnterAction(handle) != 0;
    }

    public synchronized boolean deleteWord() {
        return nativeDeleteWord(handle) != 0;
    }

    public synchronized boolean sideFlick(boolean left) {
        return nativeSideFlick(handle, left ? 1 : 0) != 0;
    }

    public synchronized boolean swipe(double[] xs, double[] ys, long durationMs) {
        return nativeSwipe(handle, xs, ys, durationMs) != 0;
    }

    public synchronized boolean setDefer(boolean on) {
        return nativeSetDefer(handle, on ? 1 : 0) != 0;
    }

    public synchronized boolean refreshCandidates() {
        return nativeRefreshCandidates(handle) != 0;
    }

    public synchronized boolean expandCandidates() {
        return handle != 0 && nativeExpandCandidates(handle) != 0;
    }

    public synchronized boolean choose(long index) {
        return nativeChoose(handle, index) != 0;
    }

    public synchronized boolean chooseText(String text) {
        return nativeChooseText(handle, bytes(text == null ? "" : text)) != 0;
    }

    public synchronized boolean cycle(int delta) {
        return nativeCycle(handle, delta) != 0;
    }

    public synchronized int toggleWord(String word) {
        return nativeToggleWord(handle, bytes(word == null ? "" : word));
    }

    public synchronized int toggleCurrentWord() {
        return nativeToggleCurrentWord(handle);
    }

    public synchronized int toggleCandidateWord() {
        return nativeToggleCandidateWord(handle);
    }

    public synchronized boolean acceptContextFix() {
        return handle != 0 && nativeAcceptContextFix(handle) != 0;
    }

    public synchronized boolean revert() {
        return nativeRevert(handle) != 0;
    }

    public synchronized boolean setLanguage(String code) {
        return nativeSetLang(handle, bytes(code)) != 0;
    }

    public synchronized boolean toggleLanguage() {
        return nativeToggleLang(handle) != 0;
    }

    public synchronized boolean setText(String text) {
        return nativeSetText(handle, bytes(text == null ? "" : text)) != 0;
    }

    public synchronized boolean setTextDeferred(String text) {
        return nativeSetTextDeferredUtf8(handle, text == null ? "" : text) != 0;
    }

    public synchronized boolean setTheme(String name) {
        return nativeSetTheme(handle, bytes(name)) != 0;
    }

    public synchronized boolean undo() {
        return nativeUndo(handle) != 0;
    }

    public synchronized boolean redo() {
        return nativeRedo(handle) != 0;
    }

    public synchronized boolean copy() {
        return nativeCopy(handle) != 0;
    }

    public synchronized boolean cut() {
        return nativeCut(handle) != 0;
    }

    public synchronized boolean paste() {
        return nativePaste(handle) != 0;
    }

    public synchronized boolean insertText(String text) {
        return nativeInsertText(handle, bytes(text == null ? "" : text)) != 0;
    }

    public synchronized boolean insertAccent(String text) {
        return nativeInsertAccent(handle, bytes(text == null ? "" : text)) != 0;
    }

    public synchronized boolean selectAll() {
        return nativeSelectAll(handle) != 0;
    }

    public synchronized boolean trackpadToggle() {
        return nativeTrackpadToggle(handle) != 0;
    }

    public synchronized boolean trackpadMove(int delta) {
        return nativeTrackpadMove(handle, delta) != 0;
    }

    public synchronized boolean cursor(String action) {
        return nativeCursor(handle, bytes(action)) != 0;
    }

    public synchronized boolean setMode(String mode) {
        return nativeSetMode(handle, bytes(mode)) != 0;
    }

    public synchronized boolean setShift(String shift) {
        return nativeSetShift(handle, bytes(shift)) != 0;
    }

    public synchronized boolean setVariant(String variant) {
        return nativeSetVariant(handle, bytes(variant)) != 0;
    }

    public synchronized boolean setInput(int inputType, int capsMode, int imeOptions) {
        return nativeSetInput(handle, inputType, capsMode, imeOptions) != 0;
    }

    public synchronized boolean setInputForField(int inputType, int capsMode, int imeOptions,
                                                 int newField) {
        return nativeSetInputForField(handle, inputType, capsMode, imeOptions, newField) != 0;
    }

    public synchronized boolean setSetting(String key, boolean on) {
        return nativeSetSetting(handle, bytes(key), on ? 1 : 0) != 0;
    }

    public synchronized boolean setPhonetic(boolean on) {
        return nativeSetPhonetic(handle, on ? 1 : 0) != 0;
    }

    public synchronized boolean setIncognito(boolean on) {
        return nativeSetIncognito(handle, on ? 1 : 0) != 0;
    }

    public synchronized boolean addWord(String word) {
        return nativeAddWord(handle, bytes(word)) != 0;
    }

    public synchronized boolean removeWord(String word) {
        return nativeRemoveWord(handle, bytes(word)) != 0;
    }

    public synchronized boolean removeLearnedWord(String word) {
        return nativeRemoveLearnedWord(handle, bytes(word)) != 0;
    }

    public synchronized boolean clearLearnedWords() {
        return nativeClearLearnedWords(handle) != 0;
    }

    public synchronized boolean blockWord(String word) {
        return nativeBlockWord(handle, bytes(word)) != 0;
    }

    public synchronized boolean unblockWord(String word) {
        return nativeUnblockWord(handle, bytes(word)) != 0;
    }

    public synchronized boolean rememberClip(String text, long time) {
        return nativeRememberClip(handle, bytes(text == null ? "" : text), time) != 0;
    }

    public synchronized boolean setClipboardText(String text) {
        return nativeSetClipboardText(handle, bytes(text == null ? "" : text)) != 0;
    }

    public synchronized boolean clipboardDelete(String text) {
        return nativeClipboardDelete(handle, bytes(text)) != 0;
    }

    public synchronized boolean clipboardClear() {
        return nativeClipboardClear(handle) != 0;
    }

    public synchronized boolean clipboardClearUnpinned() {
        return nativeClipboardClearUnpinned(handle) != 0;
    }

    public synchronized boolean clipboardSetPinned(String text, boolean pinned) {
        return nativeClipboardSetPinned(handle, bytes(text), pinned ? 1 : 0) != 0;
    }

    public synchronized boolean launcherAdd(String component, String label, boolean floating) {
        return nativeLauncherAdd(handle, bytes(component), bytes(label), floating ? 1 : 0) != 0;
    }

    public synchronized boolean launcherRemove(String component) {
        return nativeLauncherRemove(handle, bytes(component)) != 0;
    }

    public synchronized boolean toggleExtension(String key, boolean on) {
        return nativeToggleExtension(handle, bytes(key), on ? 1 : 0) != 0;
    }

    public synchronized String transferExport(boolean asJson) {
        return string(nativeTransferExport(handle, asJson ? 1 : 0));
    }

    public synchronized boolean transferImport(String text) {
        return handle != 0 && nativeTransferImport(handle, bytes(text)) != 0;
    }

    public synchronized int transferImportCount(String text) {
        return handle == 0 ? 0 : (int) nativeTransferImport(handle, bytes(text));
    }

    private static byte[] bytes(String s) {
        return s == null ? new byte[0] : s.getBytes(StandardCharsets.UTF_8);
    }

    private static String string(byte[] b) {
        return b == null ? "" : new String(b, StandardCharsets.UTF_8);
    }

    private static native long nativeOpen(byte[] dataDir, byte[] lang);

    private static native int nativeEnsureQ6(long handle);

    private static native void nativeClose(long handle);
    private static native void nativeTrimMemory(long handle);

    private static native byte[] nativeState(long handle);

    private static native byte[] nativeFastState(long handle);

    private static native byte[] nativeFastDeltaState(long handle);

    private static native byte[] nativeLayout(long handle);

    private static native byte[] nativeExportState(long handle);

    private static native int nativeImportState(long handle, byte[] text);

    private static native int nativeImportStateAt(long handle, byte[] text, long nowMs);

    private static native byte[] nativeThemes(long handle);

    private static native byte[] nativeEmojiSearch(long handle, byte[] query, long limit);

    private static native int nativeTap(long handle, byte[] label);

    private static native int nativeSlideTap(long handle, byte[] label, int fromShift);

    private static native int nativeTapAt(long handle, byte[] label, double dx, double dy);

    private static native int nativeTapDeferred(long handle, byte[] label, double dx, double dy);

    private static native int nativeEnterNewline(long handle);

    private static native int nativeEnterAction(long handle);

    private static native int nativeDeleteWord(long handle);

    private static native int nativeSideFlick(long handle, int left);

    private static native int nativeSetTextDeferred(long handle, byte[] text);

    private static native int nativeSwipe(long handle, double[] xs, double[] ys, long durationMs);

    private static native int nativeSetDefer(long handle, int on);

    private static native int nativeRefreshCandidates(long handle);

    private static native int nativeExpandCandidates(long handle);

    private static native int nativeChoose(long handle, long index);

    private static native int nativeChooseText(long handle, byte[] text);

    private static native int nativeCycle(long handle, int delta);

    private static native int nativeToggleWord(long handle, byte[] word);

    private static native int nativeToggleCurrentWord(long handle);

    private static native int nativeToggleCandidateWord(long handle);

    private static native int nativeRevert(long handle);
    private static native int nativeAcceptContextFix(long handle);

    private static native int nativeSetLang(long handle, byte[] lang);

    private static native int nativeToggleLang(long handle);

    private static native int nativeSetText(long handle, byte[] text);

    private static native int nativeSetTheme(long handle, byte[] name);

    private static native int nativeUndo(long handle);

    private static native int nativeRedo(long handle);

    private static native int nativeCopy(long handle);

    private static native int nativeCut(long handle);

    private static native int nativePaste(long handle);

    private static native int nativeInsertText(long handle, byte[] text);

    private static native int nativeInsertAccent(long handle, byte[] text);

    private static native int nativeSelectAll(long handle);

    private static native int nativeTrackpadToggle(long handle);

    private static native int nativeTrackpadMove(long handle, int delta);

    private static native int nativeCursor(long handle, byte[] action);

    private static native int nativeSetMode(long handle, byte[] mode);

    private static native int nativeSetShift(long handle, byte[] shift);

    private static native int nativeSetVariant(long handle, byte[] variant);

    private static native int nativeSetInput(long handle, int inputType, int capsMode, int imeOptions);

    private static native int nativeSetInputForField(long handle, int inputType, int capsMode,
                                                     int imeOptions, int newField);

    private static native int nativeSetSetting(long handle, byte[] key, int on);

    private static native int nativeSetPhonetic(long handle, int on);

    private static native int nativeSetIncognito(long handle, int on);

    private static native int nativeAddWord(long handle, byte[] word);

    private static native int nativeRemoveWord(long handle, byte[] word);

    private static native int nativeRemoveLearnedWord(long handle, byte[] word);

    private static native int nativeClearLearnedWords(long handle);

    private static native int nativeBlockWord(long handle, byte[] word);

    private static native int nativeUnblockWord(long handle, byte[] word);

    private static native int nativeRememberClip(long handle, byte[] text, long time);

    private static native int nativeSetClipboardText(long handle, byte[] text);

    private static native int nativeClipboardDelete(long handle, byte[] text);

    private static native int nativeClipboardClear(long handle);

    private static native int nativeClipboardClearUnpinned(long handle);

    private static native int nativeClipboardSetPinned(long handle, byte[] text, int pinned);

    private static native int nativeLauncherAdd(long handle, byte[] component, byte[] label, int floating);

    private static native int nativeLauncherRemove(long handle, byte[] component);

    private static native int nativeToggleExtension(long handle, byte[] key, int on);

    private static native byte[] nativeTransferExport(long handle, int asJson);

    private static native int nativeTransferImport(long handle, byte[] text);

    private static native int nativeSetLog(long handle, byte[] level, long capacity);

    private static native long nativeLogPending(long handle);

    private static native byte[] nativeLogDrain(long handle);

    private static native int nativeMetricsEnable(long handle, long capacity);

    private static native int nativeMetricsClear(long handle);

    private static native byte[] nativeMetricsSnapshot(long handle);

    private static native byte[] nativeTuningCatalog(long handle);

    private static native byte[] nativeTuningStatus(long handle);

    private static native byte[] nativeTunerStatus(long handle);

    private static native int nativeSetTuning(long handle, byte[] key, double value);

    private static native int nativeSetAutocorrectFeature(long handle, byte[] key, int on);

    private static native int nativeApplyAutocorrectProfile(long handle, byte[] id);

    private static native int nativeSetAutocorrectScoringMode(long handle, byte[] mode);

    private static native int nativeSetAutocorrectScoringVariant(long handle, byte[] variant);

    private static native int nativeSetAutocorrectGuard(long handle, byte[] guard);

    private static native int nativeResetAutocorrectRuntime(long handle);

    private static native int nativeApplyTuningPreset(long handle, byte[] id);

    private static native int nativeResetTuning(long handle);

    private static native int nativeSetTunerEnabled(long handle, int on);

    private static native int nativeTunerApply(long handle);

    private static native int nativeResetTuner(long handle);

    private static native int nativeTapUtf8(long handle, String label);
    private static native int nativeSlideTapUtf8(long handle, String label, int fromShift);
    private static native int nativeTapDeferredUtf8(long handle, String label, double dx, double dy);
    private static native int nativeSetTextDeferredUtf8(long handle, String text);
}
