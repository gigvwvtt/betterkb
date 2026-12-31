package ru.betterkb.mobile.input;

import java.util.ArrayList;
import java.util.List;

/** Layout-space swipe trace with bounded point thinning. */
public final class SwipeTrace {
    private static final int MAX_POINTS = 320;
    private final List<float[]> points = new ArrayList<>();

    public void add(float layoutX, float layoutY) {
        if (points.size() >= MAX_POINTS) {
            List<float[]> thinned = new ArrayList<>(160);
            thinned.add(points.get(0));
            for (int i = 2; i < points.size(); i += 2) {
                thinned.add(points.get(i));
            }
            points.clear();
            points.addAll(thinned);
        }
        points.add(new float[]{layoutX, layoutY});
    }

    public void clear() {
        points.clear();
    }

    public int size() {
        return points.size();
    }

    public double[] xs() {
        double[] out = new double[points.size()];
        for (int i = 0; i < points.size(); i++) out[i] = points.get(i)[0];
        return out;
    }

    public double[] ys() {
        double[] out = new double[points.size()];
        for (int i = 0; i < points.size(); i++) out[i] = points.get(i)[1];
        return out;
    }

    /** Returns the i-th layout-space point for rendering. */
    public float x(int index) {
        return points.get(index)[0];
    }

    public float y(int index) {
        return points.get(index)[1];
    }
}
