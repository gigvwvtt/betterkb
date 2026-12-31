package ru.betterkb.mobile.ui;

/** Fleksy keyboard size presets (KeyboardSize + KeyboardDimensions row levels). */
public final class KeyboardSize {
    public static final String[] KEYS = {"XXS", "XS", "S", "M", "M+", "L", "XL", "XXL"};
    private static final float[] FACTORS = {
            0.529f, 0.647f, 0.765f, 1.0f, 1.118f, 1.235f, 1.353f, 1.471f
    };

    private KeyboardSize() {}

    public static int index(String key) {
        if (key != null) {
            String k = key.trim();
            if ("Small".equalsIgnoreCase(k)) k = "S";
            if ("Medium".equalsIgnoreCase(k)) k = "M";
            if ("MediumBig".equalsIgnoreCase(k)) k = "M+";
            if ("Big".equalsIgnoreCase(k) || "BIG".equals(k)) k = "L";
            for (int i = 0; i < KEYS.length; i++) {
                if (KEYS[i].equalsIgnoreCase(k)) return i;
            }
        }
        return 3;
    }

    public static String normalize(String key) {
        return KEYS[index(key)];
    }

    public static float factor(String key) {
        return FACTORS[index(key)];
    }
}
