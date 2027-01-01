package ru.betterkb.mobile.customization;

/** Pure index model for the customization option pager (wrap-around browsing). */
public final class CustomizationPager {
    private final int count;
    private int index;

    public CustomizationPager(int count) {
        this(count, 0);
    }

    public CustomizationPager(int count, int index) {
        this.count = Math.max(0, count);
        this.index = this.count == 0 ? 0 : normalize(index);
    }

    public int count() {
        return count;
    }

    public int index() {
        return index;
    }

    public boolean isEmpty() {
        return count == 0;
    }

    public int select(int next) {
        if (count == 0) return 0;
        index = normalize(next);
        return index;
    }

    public int next() {
        return step(1);
    }

    public int previous() {
        return step(-1);
    }

    public int step(int delta) {
        if (count == 0) return 0;
        index = normalize(index + delta);
        return index;
    }

    public int findByPosition(int position) {
        if (count == 0) return 0;
        index = normalize(position);
        return index;
    }

    private int normalize(int value) {
        int m = value % count;
        return m < 0 ? m + count : m;
    }
}
