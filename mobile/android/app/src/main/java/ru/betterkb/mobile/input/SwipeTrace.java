package ru.betterkb.mobile.input;

/** Layout-space swipe trace with bounded point thinning. */
public final class SwipeTrace {
    private static final int MAX_POINTS = 320;
    private float[] xs = new float[16];
    private float[] ys = new float[16];
    private int size = 0;

    public void add(float layoutX, float layoutY) {
        if (size >= MAX_POINTS) {
            int write = 1;
            for (int i = 2; i < size; i += 2) {
                xs[write] = xs[i];
                ys[write] = ys[i];
                write++;
            }
            size = write;
        }
        if (size == xs.length) grow();
        xs[size] = layoutX;
        ys[size] = layoutY;
        size++;
    }

    private void grow() {
        int next = Math.min(MAX_POINTS, xs.length * 2);
        if (next <= xs.length) next = xs.length + 1;
        float[] nx = new float[next];
        float[] ny = new float[next];
        System.arraycopy(xs, 0, nx, 0, size);
        System.arraycopy(ys, 0, ny, 0, size);
        xs = nx;
        ys = ny;
    }

    public void clear() {
        size = 0;
    }

    public int size() {
        return size;
    }

    public double[] xs() {
        double[] out = new double[size];
        for (int i = 0; i < size; i++) out[i] = xs[i];
        return out;
    }

    public double[] ys() {
        double[] out = new double[size];
        for (int i = 0; i < size; i++) out[i] = ys[i];
        return out;
    }

    /** Returns the i-th layout-space point for rendering. */
    public float x(int index) {
        return xs[index];
    }

    public float y(int index) {
        return ys[index];
    }
}
