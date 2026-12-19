package com.chetrao.figoobd;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Builds the list of health checks the app can track, each with a plain-English verdict. Rules of thumb, not a diagnosis. */
final class HealthBoard {
    private HealthBoard() {}

    static final class Row {
        final String title, level, verdict, about;
        Row(String title, String level, String verdict, String about) { this.title = title; this.level = level; this.verdict = verdict; this.about = about; }
        String icon() { return level.equals("ok") ? "🟢" : level.equals("watch") ? "🟡" : level.equals("bad") ? "🔴" : "⚪"; }
    }

    private static double mean(JSONObject m, String k) { JSONObject o = m == null ? null : m.optJSONObject(k); return o == null || o.optInt("n") == 0 ? Double.NaN : o.optDouble("mean"); }
    private static double sd(JSONObject m, String k) { JSONObject o = m == null ? null : m.optJSONObject(k); return o == null || o.optInt("n") < 5 ? Double.NaN : o.optDouble("sd"); }
    private static int n(JSONObject m, String k) { JSONObject o = m == null ? null : m.optJSONObject(k); return o == null ? 0 : o.optInt("n"); }
    private static String when(long t) { return t <= 0 ? "" : " (" + new SimpleDateFormat("dd MMM HH:mm", Locale.US).format(new Date(t)) + ")"; }

    static Row oxygenRow(JSONObject o2) {
        String title = "Front O2 sensor response";
        String about = "Only a switching sensor can be assessed this way. A workshop can confirm abnormal readings.";
        if (o2 == null) return new Row(title, "none", "No usable O₂ test yet.", about);
        int n = o2.optInt("n", -1), cr = o2.optInt("crossings", -1);
        double min = o2.optDouble("min", Double.NaN), max = o2.optDouble("max", Double.NaN);
        // A score needs at least one reading per second on average and valid PID 14 bounds.
        if (n < 8 || o2.optInt("secs") != 8 || cr < 0 || cr >= n ||
                !Double.isFinite(min) || !Double.isFinite(max) || min < 0 || max > 1.275 || min > max)
            return new Row(title, "none", "Inconclusive. Too few or invalid O₂ readings.", about);
        String level = max - min < 0.4 ? "bad" : cr >= 5 ? "ok" : cr >= 3 ? "watch" : "bad";
        return new Row(title, level, String.format(Locale.US,
                "%d switches in 8 s, range %.2f–%.2f V (%s)", cr, min, max, o2.optString("cond")), about);
    }

    static List<Row> build(Context c) {
        List<Row> rows = new ArrayList<>();
        JSONObject h = Store.readJson(c, "last-health.json");
        JSONObject m = Store.readJson(c, "last-metrics.json");
        JSONObject o2 = Store.readJson(c, "last-o2.json");
        JSONObject ac = Store.readJson(c, "last-ac.json");

        // 1. Fault codes
        if (h == null) rows.add(new Row("Fault codes & check-engine light", "none", "Not checked yet. Runs at the start of every trip.", "Codes the engine computer has stored or is watching."));
        else {
            JSONObject st = h.optJSONObject("status");
            int stored = h.optJSONArray("stored") == null ? 0 : h.optJSONArray("stored").length();
            int pend = h.optJSONArray("pending") == null ? 0 : h.optJSONArray("pending").length();
            boolean mil = st != null && st.optBoolean("mil");
            String lvl = mil || stored > 0 ? "bad" : pend > 0 ? "watch" : "ok";
            String v = mil || stored > 0 ? "Codes stored: " + Store.list(h, "stored") + (mil ? " (light ON)" : "") : pend > 0 ? "Developing codes: " + Store.list(h, "pending") : "No codes, light off.";
            rows.add(new Row("Fault codes & check-engine light", lvl, v + "  " + h.optString("time").replace('T', ' ').substring(0, Math.min(16, h.optString("time").length())), "Codes the engine computer has stored or is watching."));
        }
        // 2. Self-tests
        JSONArray mon = h == null ? null : h.optJSONArray("monitors");
        if (mon == null || mon.length() == 0) rows.add(new Row("Self-tests (readiness)", "none", "Not checked yet.", "Tests the car runs on itself while driving: misfire, fuel system, catalyst, O2 sensors, evap."));
        else {
            StringBuilder nd = new StringBuilder(); int done = 0;
            for (int i = 0; i < mon.length(); i++) { JSONObject x = mon.optJSONObject(i); if (x.optBoolean("done")) done++; else nd.append(nd.length() > 0 ? ", " : "").append(x.optString("test")); }
            rows.add(new Row("Self-tests (readiness)", nd.length() == 0 ? "ok" : "watch", done + " of " + mon.length() + " passed" + (nd.length() > 0 ? "; not finished: " + nd : ""), "Tests the car runs on itself while driving."));
        }
        // 3. Engine computer lab tests
        JSONObject m6 = h == null ? null : h.optJSONObject("mode06");
        JSONArray tests = m6 == null ? null : m6.optJSONArray("tests");
        if (tests == null || tests.length() == 0) rows.add(new Row("Catalyst & O2 sensor lab tests", "none", "Not available yet.", "The engine computer's own measured results against the manufacturer's limits."));
        else {
            int fail = 0; StringBuilder b = new StringBuilder();
            for (int i = 0; i < tests.length(); i++) {
                JSONObject t = tests.optJSONObject(i);
                if (!t.optBoolean("pass", true)) fail++;
                if (t.has("val")) b.append(b.length() > 0 ? "; " : "").append(t.optString("name")).append(String.format(Locale.US, " %d (limit %d–%d)", t.optInt("val"), t.optInt("min"), t.optInt("max")));
            }
            rows.add(new Row("Catalyst & O2 sensor lab tests", fail == 0 ? "ok" : "bad", (fail == 0 ? "All within limits. " : fail + " outside limits. ") + b, "The engine computer's own measured results against the manufacturer's limits. Not every car reports misfire counts per cylinder."));
        }
        // 4. Fuel trim idle / cruise
        double it = mean(m, "idleTrim"), ct = mean(m, "cruiseTrim");
        if (Double.isNaN(it)) rows.add(new Row("Fuel mixture (fuel trim)", "none", "Needs a few minutes of warm idling.", "How much extra or less fuel the engine adds to keep the mixture right. Within ±10% is healthy."));
        else {
            String lvl = Math.abs(it) <= 10 && (Double.isNaN(ct) || Math.abs(ct) <= 10) ? "ok" : Math.abs(it) <= 20 && (Double.isNaN(ct) || Math.abs(ct) <= 20) ? "watch" : "bad";
            String v = String.format(Locale.US, "Warm idle %+.1f%%", it) + (Double.isNaN(ct) ? "; cruise not measured yet (drive 40+ km/h when warm)" : String.format(Locale.US, "; cruise %+.1f%%", ct));
            if (!Double.isNaN(ct) && it > 10) v += it - ct > 8 ? ". Lean mainly at idle: points to a vacuum leak." : ". Lean at idle and cruise: points to fuel delivery (pump, filter, injectors).";
            else if (it > 10) v += ". Running lean.";
            rows.add(new Row("Fuel mixture (fuel trim)", lvl, v, "How much extra fuel the engine adds to keep the mixture right. Within ±10% is healthy; positive = lean."));
        }
        // 5. Idle quality
        double ir = mean(m, "idleRpm"), irs = sd(m, "idleRpm"), map = mean(m, "idleMap");
        if (Double.isNaN(ir)) rows.add(new Row("Idle quality & engine vacuum", "none", "Needs a few minutes of warm idling.", "A steady idle and good vacuum mean a healthy engine and no big air leaks."));
        else {
            String lvl = (irs < 40 && map >= 22 && map <= 42) ? "ok" : (irs < 70 && map <= 48) ? "watch" : "bad";
            rows.add(new Row("Idle quality & engine vacuum", lvl, String.format(Locale.US, "Idle %.0f rpm, wobble ±%.0f rpm, manifold %.0f kPa", ir, Double.isNaN(irs) ? 0 : irs, map), "Steady idle (wobble under ±40 rpm) and 25–40 kPa manifold pressure are healthy."));
        }
        // 6. Front O2 sensor speed
        rows.add(oxygenRow(o2));
        // 7. Thermostat
        if (m == null || m.isNull("maxCoolant")) rows.add(new Row("Thermostat & cooling", "none", "Needs a drive from a cold start.", "Engine should reach 85–100 °C within ~10 minutes of driving and stay there."));
        else {
            double mc = m.optDouble("maxCoolant"); Object wa = m.opt("warmAt"); double mins = m.optDouble("tripMins", 0);
            String lvl = mc > 104 ? "bad" : (mc >= 85 ? "ok" : mins > 20 ? "bad" : "watch");
            String v = String.format(Locale.US, "Peak %.0f °C", mc) + (wa instanceof Number ? String.format(Locale.US, "; reached 80 °C after %.1f min", ((Number) wa).doubleValue() / 60) : "; did not reach 80 °C");
            if (mc < 85 && mins > 20) v += ". Too cool after a long drive: thermostat may be stuck open.";
            if (m.optBoolean("idleHeat")) {
                lvl = "watch";
                v += ". Rising at idle. Ask a workshop to check cooling and fan operation.";
            } else if (mc > 104) v += ". Compare with the vehicle manual and ask a workshop.";
            if (m.optInt("acSteps") > 0) v += " Possible A/C load changes at idle (inferred): " + m.optInt("acSteps") + ".";
            rows.add(new Row("Thermostat & cooling", lvl, v, "Engine should reach 85–100 °C within ~10 minutes of driving and stay there."));
        }
        // 8. Battery & charging
        double vr = mean(m, "voltRun"); double vo = m == null ? Double.NaN : m.optDouble("voltOff", Double.NaN);
        if (Double.isNaN(vr) && Double.isNaN(vo)) rows.add(new Row("Battery & charging", "none", "Not measured yet.", "Engine off: 12.4–12.7 V is a healthy battery. Running: 13.5–14.7 V means the alternator is charging well."));
        else {
            String lvl = (!Double.isNaN(vr) && vr < 13.0) || (!Double.isNaN(vo) && vo < 12.1) ? "bad" : (!Double.isNaN(vr) && vr < 13.5) || (!Double.isNaN(vo) && vo < 12.4) ? "watch" : "ok";
            String v = (Double.isNaN(vr) ? "" : String.format(Locale.US, "Running %.1f V", vr)) + (Double.isNaN(vo) ? "" : String.format(Locale.US, "%sEngine off %.1f V", Double.isNaN(vr) ? "" : "; ", vo));
            if (!Double.isNaN(vr) && vr < 13.5) v += ". Charging on the low side: ask for an alternator and battery test.";
            rows.add(new Row("Battery & charging", lvl, v, "Engine off: 12.4–12.7 V healthy. Running: 13.5–14.7 V means the alternator is charging well."));
        }
        // 9. A/C
        if (ac == null) rows.add(new Row("A/C compressor", "none", "Tap 'A/C test' with the engine warm and idling (7 minutes).", "Checks the compressor engages and whether it short-cycles (a sign of low refrigerant). Can't measure gas pressure or vent temperature."));
        else rows.add(new Row("A/C compressor", ac.optString("level", "none"), ac.optString("verdict") + String.format(Locale.US, " (load %.0f%% off → %.0f%% on)", ac.optDouble("loadOff"), ac.optDouble("loadOn")) + when(ac.optLong("time")), "Checks the compressor engages and whether it short-cycles. Can't measure gas pressure or vent temperature."));
        // 10. Fuel economy
        if (m == null || m.optDouble("fuel", 0) < 0.2 || m.optDouble("dist", 0) < 2) rows.add(new Row("Fuel economy", "none", "Needs a trip of a few km.", "Estimated from engine data; calibrate in Settings after a tank-to-tank fill."));
        else rows.add(new Row("Fuel economy", "info", String.format(Locale.US, "Last trip %.1f km/L over %.1f km", m.optDouble("dist") / m.optDouble("fuel"), m.optDouble("dist")), "Estimated from engine data; calibrate in Settings after a tank-to-tank fill."));
        return rows;
    }
}
