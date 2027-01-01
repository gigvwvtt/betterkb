package ru.betterkb.mobile.settings.core;

import android.content.SharedPreferences;

/** Adapter over the platform {@link SharedPreferences} implementation. */
public final class SharedPrefsGateway implements PrefsGateway {
    private final SharedPreferences prefs;

    public SharedPrefsGateway(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    @Override
    public boolean getBoolean(String key, boolean defValue) {
        return prefs.getBoolean(key, defValue);
    }

    @Override
    public int getInt(String key, int defValue) {
        return prefs.getInt(key, defValue);
    }

    @Override
    public String getString(String key, String defValue) {
        return prefs.getString(key, defValue);
    }

    @Override
    public Editor edit() {
        return new EditorAdapter(prefs.edit());
    }

    private static final class EditorAdapter implements Editor {
        private final SharedPreferences.Editor editor;

        EditorAdapter(SharedPreferences.Editor editor) {
            this.editor = editor;
        }

        @Override
        public Editor putBoolean(String key, boolean value) {
            editor.putBoolean(key, value);
            return this;
        }

        @Override
        public Editor putInt(String key, int value) {
            editor.putInt(key, value);
            return this;
        }

        @Override
        public Editor putString(String key, String value) {
            editor.putString(key, value);
            return this;
        }

        @Override
        public void apply() {
            editor.apply();
        }

        @Override
        public boolean commit() {
            return editor.commit();
        }
    }
}
