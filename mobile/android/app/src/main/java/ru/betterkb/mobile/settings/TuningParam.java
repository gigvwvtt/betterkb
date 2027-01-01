package ru.betterkb.mobile.settings;

/** Typed tuning parameter metadata for a future Settings redesign. */
public final class TuningParam {
    public static final String KIND_INT = "int";
    public static final String KIND_FLOAT = "float";
    public static final String KIND_BOOL = "bool";

    public final String key;
    public final String kind;
    public final String group;
    public final String subgroup;
    public final String lang;
    public final String bucket;
    public final String unit;
    public final double defaultValue;
    public final double minValue;
    public final double maxValue;
    public final double step;
    public final String label;
    public final String description;

    public TuningParam(String key, String kind, String group, String subgroup,
            String lang, String bucket, String unit, double defaultValue,
            double minValue, double maxValue, double step, String label,
            String description) {
        this.key = key;
        this.kind = kind;
        this.group = group;
        this.subgroup = subgroup;
        this.lang = lang;
        this.bucket = bucket;
        this.unit = unit;
        this.defaultValue = defaultValue;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.step = step;
        this.label = label;
        this.description = description;
    }

    public boolean isInt() {
        return KIND_INT.equals(kind);
    }

    public boolean isFloat() {
        return KIND_FLOAT.equals(kind);
    }

    public double clamp(double value) {
        if (Double.isNaN(value)) return defaultValue;
        if (value < minValue) return minValue;
        if (value > maxValue) return maxValue;
        if (isInt()) return Math.rint(value);
        return value;
    }
}
