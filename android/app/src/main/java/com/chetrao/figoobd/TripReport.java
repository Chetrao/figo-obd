package com.chetrao.figoobd;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map;

/** Accepts newest-first trip files. Never serializes the source JSON, names or identifiers. */
final class TripReport {
    private final String carId;
    private final long from, until;
    private final int days;
    private int watchTrips, count, distanceCount, fuelCount, coolantCount, lampTrips, lampChecked, scanned;
    private double km, litres, peak = -Double.MAX_VALUE;
    private final JSONArray recent = new JSONArray();
    private final Map<String,Integer> codes = new TreeMap<>();

    TripReport(String carId, int days, long now) {
        if (carId == null || carId.trim().isEmpty() || (days != 0 && days != 1 && days != 7))
            throw new IllegalArgumentException();
        this.carId = carId;
        this.days = days;
        until = now;
        from = days == 0 ? 1 : now - days * 86400000L;
    }

    private static double value(JSONObject t, String key, double min, double max) {
        double v = t.optDouble(key, Double.NaN);
        return v >= min && v <= max ? v : Double.NaN;
    }

    void add(JSONObject t) throws JSONException {
        if (t == null || !carId.equals(t.optString("carId", ""))) return;
        long start = t.optLong("start", 0);
        if (start < from || start > until || !t.optBoolean("ended", true)) return;
        double d = value(t, "dist", 0, 100000);
        double f = value(t, "fuel", 0, 10000);
        double c = value(t, "maxCoolant", -40, 215);
        JSONObject row = new JSONObject();
        if (t.optBoolean("idleHeat")) { watchTrips++; row.put("risingAtIdle", true); }
        if (Double.isFinite(d)) { km += d; distanceCount++; row.put("km", round(d)); }
        if (Double.isFinite(f)) { litres += f; fuelCount++; row.put("litres", round(f)); }
        if (Double.isFinite(c)) { peak = Math.max(c, peak); coolantCount++; row.put("peakC", c); }
        int steps = t.optInt("acSteps", -1);
        if (steps >= 0 && steps <= 100000) row.put("inferredLoadSteps", steps);
        JSONObject metrics = t.optJSONObject("metrics");
        for (String name : new String[]{"voltRun","idleTrim","cruiseTrim","idleRpm"}) {
            JSONObject m = metrics == null ? null : metrics.optJSONObject(name);
            if (m == null || m.optInt("n") <= 0) continue;
            double mean = value(m, "mean", -100, 10000);
            if (Double.isFinite(mean)) row.put(name + "Mean", round(mean));
        }
        JSONArray checks = t.optJSONArray("snapshots");
        boolean lamp = false, measured = false, readCodes = false;
        Set<String> distinct = new HashSet<>();
        for (int j = 0; checks != null && j < checks.length(); j++) {
            JSONObject s = checks.optJSONObject(j);
            if (s == null) continue;
            JSONObject status = s.optJSONObject("status");
            if (status != null && status.opt("mil") instanceof Boolean) {
                measured = true; lamp |= status.optBoolean("mil");
            }
            for (String kind : new String[]{"stored","pending","permanent"}) {
                JSONArray arr = s.optJSONArray(kind);
                if (arr == null) continue;
                readCodes = true;
                for (int k = 0; k < arr.length(); k++) {
                    String code = arr.optString(k,"");
                    if (code.matches("[PCBU][0-3][0-9A-F]{3}")) distinct.add(kind + "_" + code);
                }
            }
        }
        if (readCodes) scanned++;
        if (measured) { lampChecked++; if (lamp) lampTrips++; row.put("checkEngineSeen", lamp); }
        for (String key : distinct) codes.put(key, codes.getOrDefault(key,0) + 1);
        count++;
        if (recent.length() < 8) recent.put(row);
    }

    private static double round(double x) { return Math.round(x * 100) / 100.0; }

    JSONObject result() throws JSONException {
        JSONObject result = new JSONObject().put("watchTrips", watchTrips).put("days", days).put("trips",count)
            .put("tripsWithDistance",distanceCount).put("tripsWithFuel",fuelCount)
            .put("tripsWithCoolant",coolantCount).put("lampChecked",lampChecked)
            .put("lampOnTrips",lampTrips).put("codeScans",scanned);
        if (distanceCount > 0) result.put("km", round(km));
        if (fuelCount > 0) result.put("estimatedLitres", round(litres));
        if (coolantCount > 0) result.put("peakC", peak);
        JSONObject counts = new JSONObject();
        for (Map.Entry<String,Integer> e : codes.entrySet()) {
            if (counts.length() == 24) break;
            counts.put(e.getKey(),e.getValue());
        }
        return result.put("codeTripCounts",counts).put("omittedCodes",codes.size()-counts.length())
            .put("recentNewestFirst",recent);
    }
}
