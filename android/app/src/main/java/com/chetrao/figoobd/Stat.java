package com.chetrao.figoobd;

import org.json.JSONObject;

/** Running mean / standard deviation / min / max. */
final class Stat {
    int n; double mean, m2, min = Double.NaN, max = Double.NaN;

    void add(Double x) {
        if (x == null || x.isNaN()) return;
        n++;
        double d = x - mean;
        mean += d / n;
        m2 += d * (x - mean);
        min = Double.isNaN(min) ? x : Math.min(min, x);
        max = Double.isNaN(max) ? x : Math.max(max, x);
    }

    double sd() { return n > 1 ? Math.sqrt(m2 / (n - 1)) : 0; }

    JSONObject json() {
        JSONObject o = new JSONObject();
        try {
            o.put("n", n);
            if (n > 0) {
                o.put("mean", r(mean)); o.put("sd", r(sd())); o.put("min", r(min)); o.put("max", r(max));
            }
        } catch (Exception ignored) {}
        return o;
    }

    static double r(double v) { return Math.round(v * 100) / 100.0; }
}
