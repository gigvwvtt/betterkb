package ru.betterkb.mobile;

import java.nio.charset.StandardCharsets;

/** Direct JNI binding to the Blood engine (libbetterkb_core.so). */
public final class NativeEngine {
    static {
        System.loadLibrary("betterkb_core");
        System.loadLibrary("betterkb_jni");
    }

    private long handle;

    public NativeEngine(String dataDir, String language) {
        handle = nativeOpen(bytes(dataDir), bytes(language));
    }

    public boolean isOpen() {
        return handle != 0;
    }

    public void close() {
        if (handle != 0) {
            nativeClose(handle);
            handle = 0;
        }
    }

    public String stateJson() {
        return string(nativeState(handle));
    }

    public String layoutJson() {
        return string(nativeLayout(handle));
    }

    public String exportState() {
        return string(nativeExportState(handle));
    }

    public boolean importState(String text) {
        return handle != 0 && nativeImportState(handle, bytes(text)) != 0;
    }

    public String themesJson() {
        return string(nativeThemes(handle));
    }

    public String emojiSearch(String query, int limit) {
        return string(nativeEmojiSearch(handle, bytes(query), limit));
    }

    public boolean tap(String label) {
        return nativeTap(handle, bytes(label)) != 0;
    }

    public boolean swipe(double[] xs, double[] ys, long durationMs) {
        return nativeSwipe(handle, xs, ys, durationMs) != 0;
    }

    public boolean setDefer(boolean on) {
        return nativeSetDefer(handle, on ? 1 : 0) != 0;
    }

    public boolean refreshCandidates() {
        return nativeRefreshCandidates(handle) != 0;
    }

    public boolean choose(long index) {
        return nativeChoose(handle, index) != 0;
    }

    public boolean cycle(int delta) {
        return nativeCycle(handle, delta) != 0;
    }

    public boolean revert() {
        return nativeRevert(handle) != 0;
    }

    public boolean setLanguage(String code) {
        return nativeSetLang(handle, bytes(code)) != 0;
    }

    public boolean toggleLanguage() {
        return nativeToggleLang(handle) != 0;
    }

    public boolean setText(String text) {
        return nativeSetText(handle, bytes(text == null ? "" : text)) != 0;
    }

    public boolean setTheme(String name) {
        return nativeSetTheme(handle, bytes(name)) != 0;
    }

    public boolean undo() {
        return nativeUndo(handle) != 0;
    }

    public boolean redo() {
        return nativeRedo(handle) != 0;
    }

    public boolean copy() {
        return nativeCopy(handle) != 0;
    }

    public boolean cut() {
        return nativeCut(handle) != 0;
    }

    public boolean paste() {
        return nativePaste(handle) != 0;
    }

    public boolean insertText(String text) {
        return nativeInsertText(handle, bytes(text == null ? "" : text)) != 0;
    }

    public boolean selectAll() {
        return nativeSelectAll(handle) != 0;
    }

    public boolean trackpadToggle() {
        return nativeTrackpadToggle(handle) != 0;
    }

    public boolean trackpadMove(int delta) {
        return nativeTrackpadMove(handle, delta) != 0;
    }

    public boolean cursor(String action) {
        return nativeCursor(handle, bytes(action)) != 0;
    }

    public boolean setMode(String mode) {
        return nativeSetMode(handle, bytes(mode)) != 0;
    }

    public boolean setVariant(String variant) {
        return nativeSetVariant(handle, bytes(variant)) != 0;
    }

    public boolean setInput(int inputType, int capsMode) {
        return nativeSetInput(handle, inputType, capsMode) != 0;
    }

    public boolean setSetting(String key, boolean on) {
        return nativeSetSetting(handle, bytes(key), on ? 1 : 0) != 0;
    }

    public boolean setPhonetic(boolean on) {
        return nativeSetPhonetic(handle, on ? 1 : 0) != 0;
    }

    public boolean addWord(String word) {
        return nativeAddWord(handle, bytes(word)) != 0;
    }

    public boolean removeWord(String word) {
        return nativeRemoveWord(handle, bytes(word)) != 0;
    }

    public boolean blockWord(String word) {
        return nativeBlockWord(handle, bytes(word)) != 0;
    }

    public boolean unblockWord(String word) {
        return nativeUnblockWord(handle, bytes(word)) != 0;
    }

    public boolean rememberClip(String text, long time) {
        return nativeRememberClip(handle, bytes(text == null ? "" : text), time) != 0;
    }

    public boolean setClipboardText(String text) {
        return nativeSetClipboardText(handle, bytes(text == null ? "" : text)) != 0;
    }

    public boolean clipboardDelete(String text) {
        return nativeClipboardDelete(handle, bytes(text)) != 0;
    }

    public boolean clipboardClear() {
        return nativeClipboardClear(handle) != 0;
    }

    public boolean launcherAdd(String component, String label, boolean floating) {
        return nativeLauncherAdd(handle, bytes(component), bytes(label), floating ? 1 : 0) != 0;
    }

    public boolean launcherRemove(String component) {
        return nativeLauncherRemove(handle, bytes(component)) != 0;
    }

    public boolean toggleExtension(String key, boolean on) {
        return nativeToggleExtension(handle, bytes(key), on ? 1 : 0) != 0;
    }

    public String transferExport(boolean asJson) {
        return string(nativeTransferExport(handle, asJson ? 1 : 0));
    }

    public boolean transferImport(String text) {
        return handle != 0 && nativeTransferImport(handle, bytes(text)) != 0;
    }

    public int transferImportCount(String text) {
        return handle == 0 ? 0 : (int) nativeTransferImport(handle, bytes(text));
    }

    private static byte[] bytes(String s) {
        return s == null ? new byte[0] : s.getBytes(StandardCharsets.UTF_8);
    }

    private static String string(byte[] b) {
        return b == null ? "" : new String(b, StandardCharsets.UTF_8);
    }

    private static native long nativeOpen(byte[] dataDir, byte[] lang);

    private static native void nativeClose(long handle);

    private static native byte[] nativeState(long handle);

    private static native byte[] nativeLayout(long handle);

    private static native byte[] nativeExportState(long handle);

    private static native int nativeImportState(long handle, byte[] text);

    private static native byte[] nativeThemes(long handle);

    private static native byte[] nativeEmojiSearch(long handle, byte[] query, long limit);

    private static native int nativeTap(long handle, byte[] label);

    private static native int nativeSwipe(long handle, double[] xs, double[] ys, long durationMs);

    private static native int nativeSetDefer(long handle, int on);

    private static native int nativeRefreshCandidates(long handle);

    private static native int nativeChoose(long handle, long index);

    private static native int nativeCycle(long handle, int delta);

    private static native int nativeRevert(long handle);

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

    private static native int nativeSelectAll(long handle);

    private static native int nativeTrackpadToggle(long handle);

    private static native int nativeTrackpadMove(long handle, int delta);

    private static native int nativeCursor(long handle, byte[] action);

    private static native int nativeSetMode(long handle, byte[] mode);

    private static native int nativeSetVariant(long handle, byte[] variant);

    private static native int nativeSetInput(long handle, int inputType, int capsMode);

    private static native int nativeSetSetting(long handle, byte[] key, int on);

    private static native int nativeSetPhonetic(long handle, int on);

    private static native int nativeAddWord(long handle, byte[] word);

    private static native int nativeRemoveWord(long handle, byte[] word);

    private static native int nativeBlockWord(long handle, byte[] word);

    private static native int nativeUnblockWord(long handle, byte[] word);

    private static native int nativeRememberClip(long handle, byte[] text, long time);

    private static native int nativeSetClipboardText(long handle, byte[] text);

    private static native int nativeClipboardDelete(long handle, byte[] text);

    private static native int nativeClipboardClear(long handle);

    private static native int nativeLauncherAdd(long handle, byte[] component, byte[] label, int floating);

    private static native int nativeLauncherRemove(long handle, byte[] component);

    private static native int nativeToggleExtension(long handle, byte[] key, int on);

    private static native byte[] nativeTransferExport(long handle, int asJson);

    private static native int nativeTransferImport(long handle, byte[] text);
}
