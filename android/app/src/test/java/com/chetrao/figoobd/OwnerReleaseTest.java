package com.chetrao.figoobd;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.time.LocalDate;
import java.util.List;
import kotlin.Unit;
import kotlin.collections.CollectionsKt;
import static org.junit.Assert.*;

public class OwnerReleaseTest {
    @Test public void stoppedTimeAndReconnectBoundary() {
        Journey j = new Journey();
        j.pause(0);
        j.pause(10000);
        assertFalse(j.expired(180000, 10));
        assertEquals(180000, j.resume(180000));
        assertEquals(180000, j.stopTime(200000));
        j.pause(300000);
        assertTrue(j.expired(900000, 10));
        assertFalse(j.expired(899999, 10));
    }

    @Test public void idleRiseNeedsContinuousStationaryReadings() {
        Journey j = new Journey();
        for (int i = 0; i <= 60; i++) j.observe(i * 1000L, 0.0, 98.0 + i / 10, 25.0, 30.0);
        assertTrue(j.idleHeat);
        Journey moving = new Journey();
        for (int i = 0; i <= 60; i++) moving.observe(i * 1000L, 30.0, 98.0 + i / 10, 25.0, 30.0);
        assertFalse(moving.idleHeat);
    }

    @Test public void loadStepNeedsPressureAndWarmIdle() {
        Journey j = new Journey();
        j.observe(0, 0.0, 91.0, 20.0, 30.0);
        j.observe(1000, 0.0, 91.0, 30.0, 30.0);
        assertEquals(0, j.acSteps);
        j.observe(2000, 0.0, 91.0, 40.0, 33.0);
        assertEquals(1, j.acSteps);
        j.pause(2100);
        j.resume(2300);
        j.observe(3000, 0.0, 91.0, 50.0, 36.0);
        assertEquals(1, j.acSteps);
    }

    @Test public void responseUsesExplicitInputAndNoStorage() throws Exception {
        AnalysisClient client = AnalysisClient.INSTANCE;
        JSONObject req = client.request(ReviewMode.Standard, "owner question");
        assertFalse(req.getBoolean("store"));
        assertTrue(req.getBoolean("stream"));
        assertEquals("owner question", req.getString("input"));
        assertFalse(client.valid("short"));
        assertFalse(client.valid("sk-" + "a".repeat(30) + "\n"));
        assertTrue(client.estimate(ReviewMode.Deep, "q") > client.estimate(ReviewMode.Standard, "q"));
        assertTrue(client.statusError(429).contains("credits"));
    }

    @Test public void streamOnlyAcceptsCompleteResults() {
        List<String> lines = List.of("event: response.output_text.delta",
            "data: {\"type\":\"response.output_text.delta\",\"delta\":\"Hello\"}",
            "data: {\"type\":\"response.completed\",\"response\":{\"usage\":{\"input_tokens\":32,\"output_tokens\":1}}}");
        int[] counts = {0};
        assertEquals("Hello", AnalysisClient.INSTANCE.readStream(CollectionsKt.asSequence(lines),
            s -> Unit.INSTANCE, (i,o) -> { counts[0] = i + o; return Unit.INSTANCE; }));
        assertEquals(33, counts[0]);
        assertThrows(AiError.class, () -> AnalysisClient.INSTANCE.readStream(
            CollectionsKt.asSequence(lines.subList(0, 2)), s -> Unit.INSTANCE, (i,o) -> Unit.INSTANCE));
    }

    @Test public void demoRetrievesCoolingOnlyWhenApplicable() throws Exception {
        JSONObject before = WorkspacesKt.demoSummary(false), after = WorkspacesKt.demoSummary(true);
        assertEquals(2, before.getInt("watchTrips"));
        assertEquals(0, after.getInt("watchTrips"));
        assertTrue(Evidence.INSTANCE.input(before, "", null).contains("CP-01"));
        assertFalse(Evidence.INSTANCE.input(after, "", null).contains("CP-01"));
        assertTrue(Evidence.INSTANCE.input(after, "battery", null).contains("CP-04"));
    }

    @Test public void mergesPreserveTotalsAndOriginalFiles() throws Exception {
        JSONObject first = new JSONObject().put("carId", "a").put("start", 1).put("dist", 6).put("fuel", 1);
        JSONObject last = new JSONObject().put("carId", "a").put("start", 10).put("dist", 20).put("fuel", 2);
        JSONObject combined = JourneyEditorKt.joinedReport(List.of(last, first));
        assertEquals(26, combined.getInt("dist"));
        assertEquals(3, combined.getInt("fuel"));
        assertEquals(1, combined.getInt("start"));
        assertEquals(20, last.getInt("dist"));
    }

    @Test public void restoreRejectsInvalidPathsAndUnrelatedCars() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> RestoreKt.safeId("../bad"));
        JSONObject backup = new JSONObject().put("format", "carpulse-export")
            .put("cars", new JSONArray("[{\"id\":\"a\"}]")).put("trips", new JSONArray());
        assertSame(backup, RestoreKt.validatedBackup(backup));
        backup.getJSONArray("trips").put(new JSONObject().put("id", "t10").put("carId","b").put("start",10).put("end",20));
        assertThrows(IllegalArgumentException.class, () -> RestoreKt.validatedBackup(backup));
    }

    @Test public void earlierOfTimeAndDistance() throws Exception {
        LocalDate today = LocalDate.of(2026, 12, 1);
        JSONObject row = new JSONObject().put("due", "2026-12-08").put("nextKm", 123);
        assertTrue(RecordsKt.due(row, 120, today).contains("week"));
        assertTrue(RecordsKt.due(row, 123, today).contains("distance"));
    }

    @Test public void quotedServiceRowHasRepeatableId() throws Exception {
        String csv = "Date,Odometer,Cost,Description\n2025-10-02,54321,700,\"Oil, filter\"";
        JSONObject a = FileScreenKt.serviceCsv(csv).get(0);
        assertEquals("Oil, filter", a.getString("title"));
        assertEquals(a.getString("id"), FileScreenKt.serviceCsv(csv).get(0).getString("id"));
    }

    @Test public void idleEstimateExcludesFirstMinuteAndMissingReadings() {
        Coach coach = new Coach();
        for (int i = 0; i < 180; i++) coach.sample(1, 840, 0, 0.9);
        assertEquals(0.03, coach.getLitres(), 0.00001);
        assertEquals(120, coach.getSeconds(), 0.01);
        coach.sample(7, 840, 0, 0.9);
        coach.sample(1, 840, 0, 0.9);
        coach.sample(1, 840, 15, 0.9);
        coach.sample(1, 0, 0, 0.9);
        coach.sample(Double.NaN, 800, 0, 1);
        assertEquals(1, coach.getWaits());
        assertEquals(120, coach.getSeconds(), 0.01);
    }

    @Test public void paymentRequiresOneUnambiguousAmount() {
        assertEquals(1250.0, OwnerToolsKt.paymentAmount("Rs. 1,250.00 debited at fuel pump. Avl bal INR 15000"), 0.001);
        assertEquals(900.0, OwnerToolsKt.paymentAmount("Paid ₹900"), 0.001);
        assertNull(OwnerToolsKt.paymentAmount("Refund of INR 900"));
        assertNull(OwnerToolsKt.paymentAmount("OTP for payment ₹900"));
        assertNull(OwnerToolsKt.paymentAmount("Paid Rs 400 and Rs 600"));
    }

    @Test public void calendarWinsForLowMileageCars() throws Exception {
        JSONObject plan = MaintenanceKt.planItem("Gear oil", LocalDate.of(2023, 1, 31), 9000L, 36, 50000L);
        assertEquals("2026-01-31", plan.getString("due"));
        assertEquals(59000L, plan.getLong("nextKm"));
        assertTrue(RecordsKt.due(plan, 12000.0, LocalDate.of(2026, 2, 1)).contains("Overdue"));
    }

    @Test public void sellerReportExcludesPrivateDetailsAndDocuments() throws Exception {
        Car car = Car.Companion.from(new JSONObject().put("name","PRIVATE").put("make","Ford").put("model","Figo"));
        JSONObject row = new JSONObject().put("kind","service").put("title","Tyre rotation").put("notes","PRIVATE")
            .put("workshop","PRIVATE").put("cost",8888);
        String text = OwnerToolsKt.sellerReport(car, 12000, List.of(row,
            new JSONObject().put("kind","document").put("title","PRIVATE")));
        assertTrue(text.contains("Tyre rotation"));
        assertFalse(text.contains("PRIVATE"));
        assertFalse(text.contains("8888"));
    }

    @Test public void receiptDoesNotInferMissingServiceDates() throws Exception {
        Bill bill = ReadBillKt.billDraft(new JSONObject().put("items","Tyres").put("date","2025-07-20")
            .put("due","unclear").put("cost",JSONObject.NULL).put("odo",12000));
        assertEquals("Tyres", bill.getItems());
        assertEquals("", bill.getDue());
        assertEquals("", bill.getCost());
        assertEquals("12000", bill.getOdo());
    }

    @Test public void forumSearchIsOptInAndKeepsSourceLinks() throws Exception {
        AnalysisClient client = AnalysisClient.INSTANCE;
        JSONObject request = client.request(ReviewMode.Standard, "headlight");
        assertFalse(request.has("tools"));
        assertEquals(1, client.forumRequest(request).getInt("max_tool_calls"));
        List<String> events = List.of(
            "data: {\"type\":\"response.output_text.delta\",\"delta\":\"An owner reported this.\"}",
            "data: {\"type\":\"response.output_text.annotation.added\",\"annotation\":{\"url\":\"https://example.org/thread\"}}",
            "data: {\"type\":\"response.completed\",\"response\":{}}");
        assertTrue(client.readStream(CollectionsKt.asSequence(events), s -> Unit.INSTANCE,
            (i,o) -> Unit.INSTANCE).endsWith("https://example.org/thread"));
    }
}
