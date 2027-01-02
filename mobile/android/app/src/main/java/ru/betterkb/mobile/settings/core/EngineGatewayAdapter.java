package ru.betterkb.mobile.settings.core;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;

/** Mutable adapter over the current {@link Engine}; all calls are null-safe while loading. */
public final class EngineGatewayAdapter implements EngineGateway {
    private volatile Engine engine;

    public void bind(Engine next) {
        this.engine = next;
    }

    public Engine raw() {
        return engine;
    }

    @Override
    public boolean isOpen() {
        Engine e = engine;
        return e != null && e.isOpen();
    }

    @Override
    public void flushState() {
        Engine e = engine;
        if (e != null) e.flushState();
    }

    @Override
    public String text() {
        Engine e = engine;
        return e == null ? "" : e.text();
    }

    @Override
    public String lang() {
        Engine e = engine;
        return e == null ? "ru" : e.lang();
    }

    @Override
    public String layoutKey() {
        Engine e = engine;
        return e == null ? "" : e.layoutKey();
    }

    @Override
    public boolean phonetic() {
        Engine e = engine;
        return e != null && e.phonetic();
    }

    @Override
    public List<String> userWords() {
        Engine e = engine;
        if (e == null || e.userWords() == null) return Collections.emptyList();
        return e.userWords();
    }

    @Override
    public List<String> blockedWords() {
        Engine e = engine;
        if (e == null || e.blockedWords() == null) return Collections.emptyList();
        return e.blockedWords();
    }

    @Override
    public List<String> learnedWords() {
        Engine e = engine;
        if (e == null || e.learnedWords() == null) return Collections.emptyList();
        return e.learnedWords();
    }

    @Override
    public Map<String, Boolean> settings() {
        Engine e = engine;
        if (e == null || e.settings() == null) return Collections.emptyMap();
        return e.settings();
    }

    @Override
    public boolean incognito() {
        Engine e = engine;
        return e != null && e.incognito();
    }

    @Override
    public Engine.Theme theme() {
        Engine e = engine;
        return e == null ? null : e.theme();
    }

    @Override
    public List<Engine.Theme> themes() {
        Engine e = engine;
        if (e == null || e.themes() == null) return Collections.emptyList();
        return e.themes();
    }

    @Override
    public boolean setTheme(String name) {
        Engine e = engine;
        return e != null && e.setTheme(name);
    }

    @Override
    public boolean setSetting(String key, boolean on) {
        Engine e = engine;
        return e != null && e.setSetting(key, on);
    }

    @Override
    public boolean setIncognito(boolean on) {
        Engine e = engine;
        return e != null && e.setIncognito(on);
    }

    @Override
    public boolean setLanguage(String code) {
        Engine e = engine;
        return e != null && e.setLanguage(code);
    }

    @Override
    public boolean setPhonetic(boolean on) {
        Engine e = engine;
        return e != null && e.setPhonetic(on);
    }

    @Override
    public boolean addWord(String word) {
        Engine e = engine;
        return e != null && e.addWord(word);
    }

    @Override
    public boolean removeWord(String word) {
        Engine e = engine;
        return e != null && e.removeWord(word);
    }

    @Override
    public boolean removeLearnedWord(String word) {
        Engine e = engine;
        return e != null && e.removeLearnedWord(word);
    }

    @Override
    public boolean clearLearnedWords() {
        Engine e = engine;
        return e != null && e.clearLearnedWords();
    }

    @Override
    public boolean blockWord(String word) {
        Engine e = engine;
        return e != null && e.blockWord(word);
    }

    @Override
    public boolean unblockWord(String word) {
        Engine e = engine;
        return e != null && e.unblockWord(word);
    }

    @Override
    public List<Engine.ClipboardEntry> clipboardEntries() {
        Engine e = engine;
        if (e == null || e.clipboardEntries() == null) return Collections.emptyList();
        return e.clipboardEntries();
    }

    @Override
    public String tuningPreset() {
        Engine e = engine;
        return e == null ? null : e.tuningPreset();
    }

    @Override
    public TunerStatus tunerStatus() {
        Engine e = engine;
        return e == null ? null : e.tunerStatus();
    }

    @Override
    public List<TuningParam> tuningCatalog() {
        Engine e = engine;
        if (e == null || e.tuningCatalog() == null) return Collections.emptyList();
        return e.tuningCatalog();
    }

    @Override
    public TuningParam tuningParam(String key) {
        Engine e = engine;
        return e == null ? null : e.tuningParam(key);
    }

    @Override
    public Double tuningValue(String key) {
        Engine e = engine;
        return e == null ? null : e.tuningValue(key);
    }

    @Override
    public boolean setTuningValue(String key, double value) {
        Engine e = engine;
        return e != null && e.setTuningValue(key, value);
    }

    @Override
    public TuningSettings.ApplyResult applyTuningPreset(String id) {
        Engine e = engine;
        if (e == null) return TuningSettings.applyPreset(id, null);
        return e.applyTuningPreset(id);
    }

    @Override
    public TuningSettings.ApplyResult resetTuning() {
        Engine e = engine;
        if (e == null) return TuningSettings.reset(null);
        return e.resetTuning();
    }

    @Override
    public boolean setTunerEnabled(boolean on) {
        Engine e = engine;
        return e != null && e.setTunerEnabled(on);
    }

    @Override
    public boolean applyTuner() {
        Engine e = engine;
        return e != null && e.applyTuner();
    }

    @Override
    public boolean resetTuner() {
        Engine e = engine;
        return e != null && e.resetTuner();
    }

    @Override
    public String autocorrectFeatureProfile() {
        Engine e = engine;
        return e == null ? null : e.autocorrectFeatureProfile();
    }

    @Override
    public boolean autocorrectFeatureEnabled(String key) {
        Engine e = engine;
        return e != null && e.autocorrectFeatureEnabled(key);
    }

    @Override
    public boolean applyAutocorrectProfile(String profile) {
        Engine e = engine;
        return e != null && e.applyAutocorrectProfile(profile);
    }

    @Override
    public boolean setAutocorrectFeature(String key, boolean on) {
        Engine e = engine;
        return e != null && e.setAutocorrectFeature(key, on);
    }

    @Override
    public String autocorrectScoringMode() {
        Engine e = engine;
        return e == null ? "legacy" : e.autocorrectScoringMode();
    }

    @Override
    public String autocorrectScoringVariant() {
        Engine e = engine;
        return e == null ? "default" : e.autocorrectScoringVariant();
    }

    @Override
    public String autocorrectGuard() {
        Engine e = engine;
        return e == null ? "off" : e.autocorrectGuard();
    }

    @Override
    public boolean setAutocorrectScoringMode(String mode) {
        Engine e = engine;
        return e != null && e.setAutocorrectScoringMode(mode);
    }

    @Override
    public boolean setAutocorrectScoringVariant(String variant) {
        Engine e = engine;
        return e != null && e.setAutocorrectScoringVariant(variant);
    }

    @Override
    public boolean setAutocorrectGuard(String guard) {
        Engine e = engine;
        return e != null && e.setAutocorrectGuard(guard);
    }

    @Override
    public boolean reloadData() {
        Engine e = engine;
        return e != null && e.reloadData();
    }

    @Override
    public String metricsSnapshot() {
        Engine e = engine;
        return e == null ? "" : e.metricsSnapshot();
    }
}
