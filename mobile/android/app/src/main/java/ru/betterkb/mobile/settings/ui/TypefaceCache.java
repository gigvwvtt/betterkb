package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.graphics.Typeface;

import java.util.HashMap;

/** Process-wide cache for bundled settings typefaces. */
public final class TypefaceCache {
    private static final HashMap<String, Typeface> TYPEFACES = new HashMap<>();

    private TypefaceCache() {
    }

    public static Typeface assetTypeface(Context context, String assetPath, Typeface fallback) {
        Typeface cached = TYPEFACES.get(assetPath);
        if (cached != null) return cached;
        try {
            Typeface loaded = Typeface.createFromAsset(context.getAssets(), assetPath);
            TYPEFACES.put(assetPath, loaded);
            return loaded;
        } catch (RuntimeException ex) {
            return fallback;
        }
    }
}
