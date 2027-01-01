package ru.betterkb.mobile.settings.variant;

/** Pure numeric helpers shared by the precision tuning screen. */
public final class VariantFinalTuningModel {
    private VariantFinalTuningModel() {
    }

    public static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    public static double snapToStep(double value, double min, double max, double step) {
        if (!(step > 0.0) || Double.isNaN(step)) return clamp(value, min, max);
        double snapped = min + Math.rint((value - min) / step) * step;
        if (snapped < min) snapped = min;
        if (snapped > max) snapped = max;
        return snapped;
    }

    public static boolean differs(double current, double reference, double step) {
        double tolerance = Math.max(1e-9, Math.abs(step) * 0.25);
        return Math.abs(current - reference) > tolerance;
    }
}
