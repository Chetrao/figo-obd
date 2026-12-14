package com.chetrao.figoobd;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class TripReportTest {
    private static final long DAY = 86400000L, NOW = 28 * DAY;

    private JSONObject trip(String car, long start) throws Exception {
        return new JSONObject().put("carId", car).put("start", start)
            .put("dist", 20).put("fuel", 1.25).put("maxCoolant", 97);
    }

    @Test public void isolatesVehicleAndPeriod() throws Exception {
        TripReport r = new TripReport("a", 7, NOW);
        r.add(trip("a", NOW - 7 * DAY));
        r.add(trip("a", NOW - 7 * DAY - 1));
        r.add(trip("a", NOW + 1));
        r.add(trip("b", NOW));
        r.add(trip("", NOW));
        r.add(trip("a", NOW).put("ended", false));
        assertEquals(1, r.result().getInt("trips"));
    }

    @Test public void dayIsRollingAndMissingIsUnknown() throws Exception {
        TripReport r = new TripReport("a", 1, NOW);
        r.add(trip("a", NOW - DAY - 1));
        assertEquals(0, r.result().getInt("trips"));
        r.add(new JSONObject().put("carId","a").put("start",NOW - DAY));
        assertFalse(r.result().has("peakC"));
        assertFalse(r.result().has("estimatedLitres"));
        assertEquals(0, r.result().getInt("lampChecked"));
    }

    @Test public void limitsDetailsButTotalsIncludeAllTrips() throws Exception {
        TripReport r = new TripReport("a", 0, NOW);
        for (int i = 0; i < 12; i++) r.add(trip("a", NOW - i * DAY));
        assertEquals(8, r.result().getJSONArray("recentNewestFirst").length());
        assertEquals(240.0, r.result().getDouble("km"), 0.001);
        assertEquals(15.0, r.result().getDouble("estimatedLitres"), 0.001);
    }

    @Test public void omitsRawDataAndCountsCodesOncePerTrip() throws Exception {
        TripReport r = new TripReport("PRIVATE", 0, NOW);
        JSONObject t = trip("PRIVATE", NOW).put("vin","PRIVATE").put("samples","PRIVATE");
        t.put("snapshots",new org.json.JSONArray("[{\"stored\":[\"P0123\",\"PRIVATE\"],\"status\":{\"mil\":true}},{\"stored\":[\"P0123\"]}]"));
        r.add(t);
        assertFalse(r.result().toString().contains("PRIVATE"));
        assertEquals(1, r.result().getJSONObject("codeTripCounts").getInt("stored_P0123"));
        assertEquals(1, r.result().getInt("lampOnTrips"));
    }
}
