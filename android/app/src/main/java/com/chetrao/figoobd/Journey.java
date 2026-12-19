package com.chetrao.figoobd;

/** Time and sensor rules for the logger. No adapter commands. */
final class Journey {
    private long since = -1, last = -1, riseStart = -1, engagement = -30000;
    private double initial, previous, load = Double.NaN, map = Double.NaN;
    long stopped;
    int acSteps;
    boolean idleHeat;

    void pause(long now) {
        if (since < 0) since = now;
        last = -1;
    }
    boolean paused() { return since >= 0; }
    boolean expired(long now, int minutes) {
        return paused() && now - since >= Math.max(2, Math.min(30, minutes)) * 60000L;
    }
    long stopTime(long now) { return stopped + (paused() ? Math.max(0, now - since) : 0); }
    long resume(long now) {
        long delta = stopTime(now) - stopped;
        stopped += delta;
        since = -1;
        return delta;
    }
    void observe(long now, Double speed, Double temp, Double currentLoad, Double pressure) {
        if (speed == null || speed >= 2 || temp == null || temp < 80) { last = -1; return; }
        boolean continuous = last >= 0 && now - last <= 5000;
        if (!continuous || temp < previous) {
            riseStart = now;
            initial = temp;
        }
        if (now - riseStart >= 60000 && temp > 102 && temp - initial >= 3) idleHeat = true;
        if (continuous && currentLoad != null && pressure != null &&
                currentLoad - load >= 8 && currentLoad - load <= 15 &&
                pressure - map >= 2 && now - engagement >= 15000) {
            acSteps++;
            engagement = now;
        }
        previous = temp;
        load = currentLoad == null ? Double.NaN : currentLoad;
        map = pressure == null ? Double.NaN : pressure;
        last = now;
    }
}
