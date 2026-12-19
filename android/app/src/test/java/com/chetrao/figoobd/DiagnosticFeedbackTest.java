package com.chetrao.figoobd;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class DiagnosticFeedbackTest {
    private static JSONObject capture(int samples, int crossings, Object min, Object max) throws Exception {
        return new JSONObject().put("secs", 8).put("n", samples).put("crossings", crossings)
                .put("min", min).put("max", max).put("cond", "on request");
    }

    @Test public void emptyCaptureCannotLowerHealthScore() throws Exception {
        assertEquals("none", HealthBoard.oxygenRow(null).level);
        HealthBoard.Row empty = HealthBoard.oxygenRow(capture(0, 0, JSONObject.NULL, JSONObject.NULL));
        assertEquals("none", empty.level);
        assertTrue(empty.verdict.contains("Inconclusive"));
    }

    @Test public void sparseIncompleteAndMalformedCaptureStayUnscored() throws Exception {
        assertEquals("none", HealthBoard.oxygenRow(capture(2, 1, 0.1, 0.8)).level);
        assertEquals("none", HealthBoard.oxygenRow(capture(24, 6, 0.1, 0.8).put("secs", 3)).level);
        assertEquals("none", HealthBoard.oxygenRow(capture(24, 6, JSONObject.NULL, 0.8)).level);
        assertEquals("none", HealthBoard.oxygenRow(capture(24, 6, 0.9, 0.8)).level);
        assertEquals("none", HealthBoard.oxygenRow(capture(24, 24, 0.1, 0.8)).level);
    }

    @Test public void validZeroCrossingsDifferFromMissingData() throws Exception {
        assertEquals("bad", HealthBoard.oxygenRow(capture(24, 0, 0.1, 0.2)).level);
        assertEquals("ok", HealthBoard.oxygenRow(capture(24, 6, 0.1, 0.85)).level);
    }

    @Test public void onlyPollingLoopConfirmsAndBusyRequestsCannotStartLater() {
        ManualCheck test = new ManualCheck();
        for (ManualCheck.Kind kind : ManualCheck.Kind.values()) {
            test.request(kind, 0);
            assertTrue(test.text(1).contains("requested"));
            assertFalse(test.acRunning());
            test.request(ManualCheck.Kind.FULL, 2);
            assertEquals(kind, test.begin(3));
            assertTrue(test.text(4).contains("running"));
            assertEquals(kind == ManualCheck.Kind.AC, test.acRunning());
            test.request(ManualCheck.Kind.O2, 5);
            assertNull(test.begin(6));
            test.finish("Done");
            assertEquals("Done", test.text(7));
            assertFalse(test.acRunning());
            assertNull(test.begin(8));
        }
    }

    @Test public void timeoutAndDisconnectPreventDelayedStarts() {
        ManualCheck test = new ManualCheck();
        test.request(ManualCheck.Kind.O2, 0);
        assertNull(test.begin(15000));
        assertTrue(test.text(15001).contains("did not start"));
        test.request(ManualCheck.Kind.AC, 20000);
        test.finish("Disconnected");
        assertNull(test.begin(20001));
        assertEquals("Disconnected", test.text(20002));
    }
}
