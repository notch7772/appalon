package com.apollon.mobile;

/** Three presses, each within GAP ms of the previous one. */
public final class TripleTap {
    private static final long GAP = 400;
    private long last = Long.MIN_VALUE / 2;
    private int count;

    public boolean press(long time) {
        count = time - last <= GAP ? count + 1 : 1;
        last = time;
        if (count < 3) return false;
        count = 0;
        return true;
    }
}
