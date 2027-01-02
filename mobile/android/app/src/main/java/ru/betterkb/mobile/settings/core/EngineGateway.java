package ru.betterkb.mobile.settings.core;

import java.util.List;
import java.util.Map;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;

/** Narrow boundary the settings frontend uses to read/update the live engine. */
public interface EngineGateway {
    boolean isOpen();

    void flushState();

    String text();

    String lang();

    String layoutKey();

    boolean phonetic();

    List<String> userWords();

    List<String> blockedWords();

    List<String> learnedWords();

    Map<String, Boolean> settings();

    boolean incognito();

    Engine.Theme theme();

    List<Engine.Theme> themes();

    boolean setTheme(String name);

    boolean setSetting(String key, boolean on);

    boolean setIncognito(boolean on);

    boolean setLanguage(String code);

    boolean setPhonetic(boolean on);

    boolean addWord(String word);

    boolean removeWord(String word);

    boolean removeLearnedWord(String word);

    boolean clearLearnedWords();

    boolean blockWord(String word);

    boolean unblockWord(String word);

    List<Engine.ClipboardEntry> clipboardEntries();

    String tuningPreset();

    TunerStatus tunerStatus();

    List<TuningParam> tuningCatalog();

    TuningParam tuningParam(String key);

    Double tuningValue(String key);

    boolean setTuningValue(String key, double value);

    TuningSettings.ApplyResult applyTuningPreset(String id);

    TuningSettings.ApplyResult resetTuning();

    boolean setTunerEnabled(boolean on);

    boolean applyTuner();

    boolean resetTuner();

    String autocorrectFeatureProfile();

    boolean autocorrectFeatureEnabled(String key);

    boolean applyAutocorrectProfile(String profile);

    boolean setAutocorrectFeature(String key, boolean on);

    String autocorrectScoringMode();

    String autocorrectScoringVariant();

    String autocorrectGuard();

    boolean setAutocorrectScoringMode(String mode);

    boolean setAutocorrectScoringVariant(String variant);

    boolean setAutocorrectGuard(String guard);

    boolean reloadData();

    String metricsSnapshot();
}
