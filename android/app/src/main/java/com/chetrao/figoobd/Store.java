package com.chetrao.figoobd;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Trip files in app storage, and exports to the phone's Downloads folder. */
final class Store {
    private Store() {}

    static File dir(Context c) { File d = new File(c.getFilesDir(), "trips"); d.mkdirs(); return d; }

    static synchronized void saveTrip(Context c, JSONObject t) {
        try {
            File tmp = new File(dir(c), t.optString("id") + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(t.toString().getBytes(StandardCharsets.UTF_8)); }
            File dest = new File(dir(c), t.optString("id") + ".json");
            if (!tmp.renameTo(dest)) { dest.delete(); tmp.renameTo(dest); }
        } catch (Exception e) { LoggerService.log("!!", "save failed: " + e); }
    }

    static synchronized void deleteTrip(Context c, String id) { new File(dir(c), id + ".json").delete(); }

    static List<File> tripFiles(Context c) {
        File[] fs = dir(c).listFiles((d, n) -> n.endsWith(".json"));
        List<File> l = fs == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(fs));
        l.sort((a, b) -> b.getName().compareTo(a.getName()));
        return l;
    }

    static JSONObject read(File f) {
        try { return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)); } catch (Exception e) { return null; }
    }

    static String tripsSummary(Context c) {
        StringBuilder sb = new StringBuilder();
        SimpleDateFormat df = new SimpleDateFormat("dd MMM, HH:mm", Locale.US);
        int n = 0;
        for (File f : tripFiles(c)) {
            JSONObject t = read(f);
            if (t == null) continue;
            long mins = (t.optLong("end") - t.optLong("start")) / 60000;
            JSONArray s = t.optJSONArray("samples");
            sb.append(df.format(new Date(t.optLong("start")))).append(" · ").append(mins).append(" min · ")
              .append(String.format(Locale.US, "%.1f km", t.optDouble("dist", 0))).append(" · ")
              .append(s == null ? 0 : s.length()).append(" samples · ")
              .append(t.optJSONArray("snapshots") == null ? 0 : t.optJSONArray("snapshots").length()).append(" checks\n");
            if (++n >= 15) { sb.append("…\n"); break; }
        }
        return n == 0 ? "No trips yet." : sb.toString();
    }

    static Uri writeDownload(Context c, String name, String mime, String content) throws Exception {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, name);
        v.put(MediaStore.Downloads.MIME_TYPE, mime);
        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        ContentResolver r = c.getContentResolver();
        Uri u = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new Exception("could not create file in Downloads");
        try (OutputStream o = r.openOutputStream(u)) { o.write(content.getBytes(StandardCharsets.UTF_8)); }
        return u;
    }

    static String stamp() { return new SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(new Date()); }

    /** Same shape as the web page's export, so one analysis works for both. */
    static String exportAll(Context c) throws Exception {
        JSONObject e = buildExport(c, 0);
        String name = "carpulse-export-" + stamp() + ".json";
        writeDownload(c, name, "application/json", e.toString());
        return name + " (" + e.getJSONArray("trips").length() + " trips)";
    }

    /** Full export spans every vehicle. The AI flow uses TripReport separately. */
    static JSONObject buildExport(Context c, long sinceMs) throws Exception {
        JSONObject e = new JSONObject();
        e.put("format", "carpulse-export");
        e.put("version", LoggerService.VERSION);
        e.put("exported", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(new Date()));
        e.put("car", p0(c).getString("carName", "My car"));
        android.content.SharedPreferences p = p0(c);
        e.put("cars", readArr(c, "cars.json"));
        JSONObject fills = new JSONObject();
        File[] fs = c.getFilesDir().listFiles((d, n) -> n.startsWith("fills_") && n.endsWith(".json"));
        if (fs != null) for (File f : fs) fills.put(f.getName().substring(6, f.getName().length() - 5), readArr(c, f.getName()));
        e.put("fills", fills);
        e.put("odometer_km", p.getString("odo", ""));
        JSONObject s = new JSONObject();
        s.put("price", p.getString("price", "103")); s.put("disp", p.getString("disp", "1.2")); s.put("cal", p.getString("cal", "1.0"));
        e.put("settings", s);
        JSONObject names = new JSONObject();
        for (Map.Entry<String, Obd.Pid> en : Obd.PIDS.entrySet()) names.put(en.getKey(), en.getValue().name + (en.getValue().unit.isEmpty() ? "" : " (" + en.getValue().unit + ")"));
        e.put("pid_names", names);
        JSONArray trips = new JSONArray();
        String carId = p.getString("carId", "");
        for (File f : tripFiles(c)) {
            JSONObject t = read(f);
            if (t == null) throw new java.io.IOException("Unreadable trip");
            if (t.optLong("start") < sinceMs) continue;
            String tc = t.optString("carId", "");
            if (sinceMs > 0 && !tc.equals(carId)) continue;
            trips.put(t);
        }
        e.put("trips", trips);
        JSONObject latest = new JSONObject();
        for (String n : new String[]{"last-health.json", "last-metrics.json", "last-o2.json", "last-ac.json"}) { JSONObject o = readJson(c, n); if (o != null) latest.put(n.replace(".json", ""), o); }
        e.put("latest", latest);
        e.put("active", carId);
        JSONObject byCar = new JSONObject(), records = new JSONObject(), groups = new JSONObject();
        JSONArray cars = e.getJSONArray("cars");
        for (int i = 0; i < cars.length(); i++) {
            String id = cars.getJSONObject(i).getString("id");
            JSONObject values = new JSONObject();
            for (String n : HEALTH_FILES) {
                JSONObject data = read(healthFile(c, id, n));
                if (data != null) values.put(n, data);
            }
            byCar.put(id, values);
            records.put(id, readArr(c, "records_" + id + ".json"));
            groups.put(id, new JSONObject(p.getString("links_" + id, "{}")));
        }
        e.put("healthByCar", byCar).put("records", records).put("links", groups);
        e.put("gap", p.getInt("gap", 10));
        return e;
    }

    static android.content.SharedPreferences p0(Context c) { return c.getSharedPreferences("s", Context.MODE_PRIVATE); }

    static JSONArray readArr(Context c, String name) {
        try { return new JSONArray(new String(Files.readAllBytes(new File(c.getFilesDir(), name).toPath()), StandardCharsets.UTF_8)); } catch (Exception e) { return new JSONArray(); }
    }

    static String exportLog(Context c) throws Exception {
        String name = "carpulse-scanner-log-" + stamp() + ".txt";
        writeDownload(c, name, "text/plain", LoggerService.logText());
        return name;
    }

    static final String[] HEALTH_FILES = {"last-health.json", "last-metrics.json", "last-o2.json", "last-ac.json"};

    static File healthFile(Context c, String id, String name) {
        if (!id.matches("[a-zA-Z0-9_-]{1,64}") || !Arrays.asList(HEALTH_FILES).contains(name))
            throw new IllegalArgumentException();
        return new File(c.getFilesDir(), id + "_" + name);
    }

    static void saveJson(Context c, String name, JSONObject o) {
        String id = p0(c).getString("carId", "");
        if (id.isEmpty()) return;
        try { PrivateFilesKt.atomicWrite(healthFile(c, id, name), o.toString().getBytes(StandardCharsets.UTF_8)); }
        catch (Exception e) { LoggerService.log("!!", "Health write failed"); }
    }

    static JSONObject readJson(Context c, String name) {
        String id = p0(c).getString("carId", "");
        return id.isEmpty() ? null : read(healthFile(c, id, name));
    }

    static void saveLastHealth(Context c, JSONObject s) { saveJson(c, "last-health.json", s); }

    static String list(JSONObject s, String k) {
        if (s.isNull(k)) return "car did not answer";
        JSONArray a = s.optJSONArray(k);
        if (a == null || a.length() == 0) return "none";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length(); i++) b.append(i > 0 ? ", " : "").append(a.optString(i));
        return b.toString();
    }

    static String healthSummary(JSONObject s) {
        StringBuilder b = new StringBuilder();
        b.append(s.optString("label")).append(" · ").append(s.optString("time")).append("\n");
        JSONObject st = s.optJSONObject("status");
        b.append("Check-engine light: ").append(st == null ? "unknown" : st.optBoolean("mil") ? "ON" : "off").append("\n");
        b.append("Confirmed codes: ").append(list(s, "stored")).append("\n");
        b.append("Pending codes: ").append(list(s, "pending")).append("\n");
        b.append("Permanent codes: ").append(list(s, "permanent")).append("\n");
        JSONObject f = s.optJSONObject("freeze");
        if (f != null) b.append("Freeze frame for ").append(f.optString("dtc")).append("\n");
        JSONArray m = s.optJSONArray("monitors");
        if (m != null && m.length() > 0) {
            int done = 0; StringBuilder nd = new StringBuilder();
            for (int i = 0; i < m.length(); i++) { JSONObject o = m.optJSONObject(i); if (o.optBoolean("done")) done++; else nd.append(nd.length() > 0 ? ", " : "").append(o.optString("test")); }
            b.append("Self-tests passed: ").append(done).append("/").append(m.length()).append(nd.length() > 0 ? " (not finished: " + nd + ")" : "").append("\n");
        }
        JSONObject m6 = s.optJSONObject("mode06");
        JSONArray tests = m6 == null ? null : m6.optJSONArray("tests");
        if (tests != null && tests.length() > 0) {
            int fail = 0; StringBuilder mis = new StringBuilder();
            for (int i = 0; i < tests.length(); i++) {
                JSONObject t = tests.optJSONObject(i);
                if (t.has("pass") && !t.optBoolean("pass")) fail++;
                String mid = t.optString("mid");
                if (mid.compareTo("A2") >= 0 && mid.compareTo("AD") <= 0 && "0B".equals(t.optString("tid")))
                    mis.append(mis.length() > 0 ? ", " : "").append("cyl ").append(Integer.parseInt(mid, 16) - 0xA1).append(": ").append(t.optInt("val"));
            }
            b.append("Engine computer tests: ").append(tests.length()).append(" results, ").append(fail == 0 ? "all within limits" : fail + " outside limits").append("\n");
            if (mis.length() > 0) b.append("Misfires: ").append(mis).append("\n");
        }
        JSONObject c = s.optJSONObject("counters");
        if (c != null) for (java.util.Iterator<String> it = c.keys(); it.hasNext(); ) { String k = it.next(); b.append(k).append(": ").append(c.opt(k)).append("\n"); }
        JSONObject car = s.optJSONObject("car");
        if (car != null && car.has("vin")) b.append("VIN: ").append(car.optString("vin")).append("\n");
        return b.toString();
    }
}
