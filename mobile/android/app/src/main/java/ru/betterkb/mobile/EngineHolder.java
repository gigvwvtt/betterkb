package ru.betterkb.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

/** Process-wide shared Blood engine so IME, activity and settings load data once. */
public final class EngineHolder {
    private static Engine engine;

    private EngineHolder() {}

    public static synchronized Engine get(Context context) {
        if (engine != null && engine.isOpen()) return engine;
        Context app = context.getApplicationContext();
        SharedPreferences prefs = app.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        long t0 = System.nanoTime();
        engine = new Engine(EngineData.ensure(app), prefs.getString("language", "ru"));
        String savedTheme = prefs.getString("theme", "");
        if (!savedTheme.isEmpty()) engine.setTheme(savedTheme);
        String savedLang = prefs.getString("language", "");
        if (!savedLang.isEmpty()) engine.setLanguage(savedLang);
        Log.d("betterkb.perf", "EngineHolder open " + ((System.nanoTime() - t0) / 1_000_000L) + "ms");
        return engine;
    }
}
