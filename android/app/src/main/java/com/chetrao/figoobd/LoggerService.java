package com.chetrao.figoobd;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Foreground service: keeps a Bluetooth link to the ELM327, polls every supported reading,
 * records trips, runs health checks, and saves everything to app storage. Read-only towards the car.
 */
public class LoggerService extends Service {
    static final String VERSION = "carpulse-0.3";
    static final String CHANNEL = "logger";
    static volatile LoggerService instance;
    static volatile String status = "Stopped";
    static volatile String liveText = "";
    static volatile String tripText = "";
    static volatile String healthText = "No health check yet.";
    final ManualCheck manual = new ManualCheck();
    volatile boolean acCancel;
    static final java.util.concurrent.ConcurrentHashMap<String, Double> liveMap = new java.util.concurrent.ConcurrentHashMap<>();
    private static final ArrayDeque<String> LOG = new ArrayDeque<>();

    static void log(String dir, String t) {
        String line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + dir + " " + t.replace("\r", "\\r").replace("\n", "\\n");
        synchronized (LOG) { LOG.addLast(line); while (LOG.size() > 400) LOG.removeFirst(); }
    }
    static String logText() { synchronized (LOG) { return String.join("\n", LOG); } }

    private Thread worker;
    private volatile boolean stop;
    private Elm elm;
    private PowerManager.WakeLock wakeLock;
    private SharedPreferences prefs;

    // car session
    private final Set<String> supported = new TreeSet<>();
    private boolean isCan = true, carReady = false;
    private String proto = "", elmId = "";
    private final Map<String, Object> V = new HashMap<>();
    private Double volt;
    private long lastVolt = 0;
    private int slowI = 0;
    private final JSONObject carInfo = new JSONObject();

    // trip
    private Journey journey = new Journey();
    private JSONObject trip;
    private JSONArray samples, events, snapshots, o2tests;
    private List<String> cols;
    private long tripStart, lastTick, lastSample, lastEvt, lastSave, lastO2;
    private double dist, fuel, idle, idleFuel, moving, maxSpd, maxRpm;
    private Double maxCoolant;
    private Integer warmAt;
    private int hardAcc, hardBrk;
    private boolean startSnapDone, warmSnapDone;
    private final ArrayList<Long> timeouts = new ArrayList<>();
    // health metrics for the current trip
    private Stat idleRpm, idleMap, idleTrim, idleLtft, idleLoad, cruiseTrim, cruiseLtft, voltRun;
    private Double voltOff;
    private long voltAddedAt;
    // A/C test
    private int acPhase = 0;
    private long acPhaseStart;
    private Stat[] acLoad, acRpm, acVolt;
    private Double[] acCoolStart;
    private JSONArray acSamples;
    private final ArrayList<double[]> acOnLoad = new ArrayList<>();
    private static final int[] AC_SECS = {0, 120, 180, 120};

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        prefs = getSharedPreferences("s", MODE_PRIVATE);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Logging", NotificationManager.IMPORTANCE_LOW));
    }

    private Notification note(String text) {
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("CarPulse")
                .setContentText(text)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
    }

    private String lastNote = "";
    private void setStatus(String s) {
        status = s;
        if (!s.equals(lastNote)) {
            lastNote = s;
            try { getSystemService(NotificationManager.class).notify(1, note(s)); } catch (Exception ignored) {}
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            startForeground(1, note("Starting…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } catch (Exception e) {
            log("!!", "could not start foreground: " + e);
            status = "Could not start: " + e.getMessage();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "carpulse:logger");
            wakeLock.acquire();
        }
        if (worker == null || !worker.isAlive()) {
            stop = false;
            worker = new Thread(this::runLoop, "obd");
            worker.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        stop = true;
        if (worker != null) worker.interrupt();
        if (elm != null) elm.close();
        endTrip("logging stopped");
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        manual.finish("Test interrupted. Logging stopped.");
        status = "Stopped";
        liveMap.clear();
        instance = null;
        super.onDestroy();
    }

    // ---------------------------------------------------------------- main loop
    @SuppressLint("MissingPermission")
    private void runLoop() {
        while (!stop) {
            try {
                if (elm == null || !elm.isOpen()) {
                    interruptManual();
                    carReady = false;
                    String addr = prefs.getString("addr", null);
                    if (addr == null || addr.isEmpty()) { setStatus("Pick your adapter in Garage"); sleep(5000); continue; }
                    BluetoothAdapter ad = getSystemService(BluetoothManager.class).getAdapter();
                    if (ad == null || !ad.isEnabled()) { setStatus("Bluetooth is off"); checkLost(); sleep(10000); continue; }
                    BluetoothDevice d = ad.getRemoteDevice(addr);
                    setStatus("Connecting to scanner…");
                    elm = new Elm();
                    elm.log = LoggerService::log;
                    try {
                        try { ad.cancelDiscovery(); } catch (SecurityException ignored) { /* needs BLUETOOTH_SCAN, not required to connect */ }
                        elm.connect(d);
                    } catch (IOException e) {
                        elm.close(); elm = null;
                        setStatus("Scanner not in range, retrying");
                        checkLost();
                        sleep(15000);
                        continue;
                    }
                }
                if (!carReady) {
                    if (initElm()) {
                        carReady = true;
                        setStatus("Logging");
                    } else {
                        setStatus("Scanner connected, car not answering (engine off?)");
                        tickEngineOff();
                        sleep(10000);
                        continue;
                    }
                }
                pollCycle();
            } catch (IOException e) {
                log("!!", "link lost: " + e.getMessage());
                if (elm != null) elm.close();
                elm = null;
                carReady = false;
                checkLost();
                setStatus("Scanner lost, retrying");
                sleep(3000);
            } catch (Exception e) {
                interruptManual();
                log("!!", "error: " + e);
                sleep(2000);
            }
        }
    }

    private void interruptManual() {
        acPhase = 0;
        manual.finish("Test interrupted. Check the connection and retry while parked.");
    }

    private void checkLost() {
        interruptManual();
        liveMap.clear();
        V.clear();
        volt = null;
        pauseJourney();
    }

    private void pauseJourney() {
        if (acPhase > 0) {
            acPhase = 0;
            manual.finish("A/C test interrupted. Engine reading lost.");
            setStatus("Logging");
        }
        if (trip == null) return;
        long now = System.currentTimeMillis();
        if (!journey.paused()) evt("pause", "engine off or signal lost");
        journey.pause(now);
        lastTick = 0;
        if (journey.expired(now, prefs.getInt("gap", 10))) endTrip("pause expired");
        else saveTripMaybe();
    }

    private void tickEngineOff() {
        try { java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+\\.\\d)\\s*V").matcher(cmd("ATRV", 2000)); if (m.find()) { voltOff = Double.parseDouble(m.group(1)); saveMetrics(); } } catch (Exception ignored) {}
        checkLost();
    }

    private static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) {} }

    private String cmd(String c, int timeout) throws IOException {
        String r = elm.send(c, timeout);
        String u = r.toUpperCase(Locale.US);
        if (u.contains("TIMEOUT") || u.contains("STOPPED") || u.contains("CAN ERROR") || u.contains("BUFFER FULL")) {
            evt("scanner", c + " -> " + r.trim().replace("\r", " "));
            long now = System.currentTimeMillis();
            timeouts.add(now);
            timeouts.removeIf(t -> now - t > 20000);
            if (timeouts.size() >= 6) { timeouts.clear(); throw new IOException("too many timeouts"); }
        }
        return r;
    }
    private String cmd(String c) throws IOException { return cmd(c, 4000); }

    private boolean initElm() throws IOException {
        cmd("ATZ", 5000);
        sleep(500);
        for (String c : new String[]{"ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0"}) cmd(c, 2000);
        String r = cmd("0100", 15000);
        int[] b = Obd.bytesFor(r, "4100", 4);
        if (b == null) return false;
        supported.clear();
        addSup(b, 0);
        for (int base : new int[]{0x20, 0x40, 0x60, 0x80, 0xA0, 0xC0}) {
            if (!supported.contains(Obd.hex2(base))) break;
            int[] bb = Obd.bytesFor(cmd("01" + Obd.hex2(base)), "41" + Obd.hex2(base), 4);
            if (bb == null) break;
            addSup(bb, base);
        }
        String dp = cmd("ATDPN", 2000).replaceAll("[^0-9A-Ca-c]", "");
        String last = dp.isEmpty() ? "" : dp.substring(dp.length() - 1).toUpperCase(Locale.US);
        isCan = "6789ABC".contains(last) && !last.isEmpty();
        proto = String.join(" ", Obd.lines(cmd("ATDP", 2000)));
        elmId = String.join(" ", Obd.lines(cmd("ATI", 2000)));
        log("..", "supported: " + supported + " can=" + isCan);
        return true;
    }

    private void addSup(int[] b, int base) {
        for (int i = 0; i < 32; i++) if ((b[i >> 3] & (0x80 >> (i & 7))) != 0) supported.add(Obd.hex2(base + i + 1));
    }

    private List<String> pollable() {
        List<String> l = new ArrayList<>();
        for (String p : supported) if (!Obd.ONCE.contains(p) && !Obd.BITMAPS.contains(p)) l.add(p);
        return l;
    }

    private Object readPid(String p) throws IOException {
        String r = cmd("01" + p, 2500);
        Obd.Pid d = Obd.PIDS.get(p);
        if (d == null) {
            String h = Obd.rawAfter(r, "41" + p);
            return h == null ? null : h.substring(0, Math.min(16, h.length()));
        }
        int[] b = Obd.bytesFor(r, "41" + p, d.bytes);
        if (b == null) return null;
        try { return d.dec.f(b); } catch (Exception e) { return null; }
    }

    private Double num(String k) { Object o = V.get(k); return o instanceof Double ? (Double) o : null; }
    private double numOr(String k, double def) { Double d = num(k); return d == null ? def : d; }

    private void pollCycle() throws IOException {
        long t0 = System.currentTimeMillis();
        List<String> poll = pollable();
        List<String> fast = new ArrayList<>();
        for (String p : Obd.FAST) if (poll.contains(p) && !(p.equals("0B") && poll.contains("10"))) fast.add(p);
        List<String> slow = new ArrayList<>();
        for (String p : poll) if (!fast.contains(p)) slow.add(p);
        for (String p : fast) { V.put(p, readPid(p)); if (stop) return; }
        for (int k = 0; k < 2 && !slow.isEmpty(); k++) { String p = slow.get(slowI++ % slow.size()); V.put(p, readPid(p)); }
        if (System.currentTimeMillis() - lastVolt > 10000) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+\\.\\d)\\s*V").matcher(cmd("ATRV", 2000));
            if (m.find()) volt = Double.parseDouble(m.group(1));
            lastVolt = System.currentTimeMillis();
        }
        double lph = fuelRate();
        tripTick(lph);
        acTick();
        renderLive(lph);
        autoTasks();
        long el = System.currentTimeMillis() - t0;
        if (el < 300) sleep(300 - el);
    }

    private double fuelRate() {
        double rpm = numOr("0C", 0);
        if (rpm < 300) return 0;
        double cal = prefD("cal", 1.0), disp = prefD("disp", 1.2);
        Double fr = num("5E");
        if (fr != null) return fr * cal;
        Double maf = num("10");
        if (maf == null && num("0B") != null) {
            double iat = numOr("0F", 30) + 273.15;
            maf = (rpm / 120) * (num("0B") * disp * 0.85 / (8.314 * iat)) * 28.97;
        }
        if (maf == null) return 0;
        if (numOr("0D", 0) > 15 && numOr("11", 20) < 12 && rpm > 1400 && numOr("0B", 50) < 25) return 0.05;
        String ft = prefs.getString("fuel", "Petrol");
        double afr = "Diesel".equals(ft) ? 14.5 : 14.7, dens = "Diesel".equals(ft) ? 832 : 745;
        return maf * 3600 / (afr * dens) * cal;
    }

    private double prefD(String k, double def) {
        try { return Double.parseDouble(prefs.getString(k, String.valueOf(def))); } catch (Exception e) { return def; }
    }

    // ---------------------------------------------------------------- trips
    private void evt(String type, String msg) {
        log("**", type + ": " + msg);
        if (trip == null || events.length() > 1500) return;
        JSONArray e = new JSONArray();
        e.put((System.currentTimeMillis() - tripStart) / 1000);
        e.put(type);
        e.put(msg);
        events.put(e);
    }

    private void newTrip() {
        tripStart = System.currentTimeMillis();
        trip = new JSONObject();
        samples = new JSONArray(); events = new JSONArray(); snapshots = new JSONArray(); o2tests = new JSONArray();
        cols = new ArrayList<>();
        cols.add("t"); cols.add("volt"); cols.add("lph");
        cols.addAll(pollable());
        dist = fuel = idle = idleFuel = moving = maxSpd = maxRpm = 0;
        maxCoolant = null; warmAt = null; hardAcc = hardBrk = 0;
        lastTick = lastSample = lastEvt = lastSave = 0;
        journey = new Journey();
        startSnapDone = warmSnapDone = false;
        idleRpm = new Stat(); idleMap = new Stat(); idleTrim = new Stat(); idleLtft = new Stat(); idleLoad = new Stat();
        cruiseTrim = new Stat(); cruiseLtft = new Stat(); voltRun = new Stat();
        try {
            trip.put("id", "t" + tripStart);
            trip.put("v", VERSION);
            trip.put("source", "android-app");
            trip.put("start", tripStart);
            trip.put("car", prefs.getString("carName", "My car"));
            trip.put("carId", prefs.getString("carId", ""));
            trip.put("fuelType", prefs.getString("fuel", "Petrol"));
            trip.put("odo", prefs.getString("odo", ""));
            trip.put("price", prefD("price", 103));
            trip.put("proto", proto);
            trip.put("elm", elmId);
            trip.put("supported", new JSONArray(supported));
            trip.put("cols", new JSONArray(cols));
        } catch (Exception ignored) {}
        evt("trip", "started");
    }

    private void tripTick(double lph) {
        long now = System.currentTimeMillis();
        double rpm = numOr("0C", 0), spd = numOr("0D", 0);
        if (rpm <= 300) { pauseJourney(); return; }
        if (trip != null && journey.expired(now, prefs.getInt("gap", 10))) endTrip("pause expired");
        if (trip == null) newTrip();
        if (journey.paused()) evt("resume", "stopped " + journey.resume(now) / 1000 + " s");
        journey.observe(now, num("0D"), num("05"), num("04"), num("0B"));
        double dt = lastTick == 0 ? 0 : Math.min(15, (now - lastTick) / 1000.0);
        lastTick = now;
        {
            dist += spd * dt / 3600;
            fuel += lph * dt / 3600;
            if (spd < 2) { idle += dt; idleFuel += lph * dt / 3600; } else moving += dt;
            maxSpd = Math.max(maxSpd, spd);
            maxRpm = Math.max(maxRpm, rpm);
        }
        Double ct = num("05");
        if (ct != null) {
            maxCoolant = maxCoolant == null ? ct : Math.max(maxCoolant, ct);
            if (warmAt == null && ct >= 80) warmAt = (int) ((now - tripStart) / 1000);
        }
        if (rpm > 300) {
            boolean warm = ct != null && ct >= 80;
            Double st = num("06"), lt = num("07");
            Double tot = (st != null && lt != null) ? st + lt : null;
            if (warm && spd < 2) { idleRpm.add(rpm); idleMap.add(num("0B")); idleTrim.add(tot); idleLtft.add(lt); idleLoad.add(num("04")); }
            if (warm && spd >= 40) { cruiseTrim.add(tot); cruiseLtft.add(lt); }
            if (volt != null && lastVolt != voltAddedAt) { voltAddedAt = lastVolt; voltRun.add(volt); }
        }
        if (now - lastSample >= 1000) {
            int ts = (int) ((now - tripStart) / 1000);
            JSONArray row = new JSONArray();
            for (String c : cols) {
                Object v;
                if (c.equals("t")) v = ts;
                else if (c.equals("volt")) v = volt;
                else if (c.equals("lph")) v = lph;
                else v = V.get(c);
                if (v instanceof Double) {
                    double dv = (Double) v;
                    int dp = (c.equals("14") || c.equals("15") || c.equals("volt")) ? 3 : 2;
                    double f = Math.pow(10, dp);
                    row.put((Object) Double.valueOf(Math.round(dv * f) / f));
                } else row.put(v == null ? JSONObject.NULL : v);
            }
            int ip = cols.indexOf("0D");
            if (samples.length() > 0 && ip >= 0) {
                JSONArray prev = samples.optJSONArray(samples.length() - 1);
                double pv = prev.optDouble(ip, spd);
                double dvdt = (spd - pv) / Math.max(1, ts - prev.optInt(0, ts - 1));
                if (now - lastEvt > 4000) {
                    if (dvdt >= 9) { hardAcc++; lastEvt = now; }
                    else if (dvdt <= -11) { hardBrk++; lastEvt = now; }
                }
            }
            samples.put(row);
            lastSample = now;
        }
        saveTripMaybe();
    }

    private JSONObject metricsJson() {
        JSONObject m = new JSONObject();
        try {
            m.put("time", System.currentTimeMillis());
            m.put("idleHeat", journey.idleHeat);
            m.put("acSteps", journey.acSteps);
            m.put("tripMins", (moving + idle) / 60);
            if (idleRpm != null) {
                m.put("idleRpm", idleRpm.json()); m.put("idleMap", idleMap.json()); m.put("idleTrim", idleTrim.json());
                m.put("idleLtft", idleLtft.json()); m.put("idleLoad", idleLoad.json());
                m.put("cruiseTrim", cruiseTrim.json()); m.put("cruiseLtft", cruiseLtft.json()); m.put("voltRun", voltRun.json());
            }
            m.put("voltOff", voltOff == null ? JSONObject.NULL : voltOff);
            m.put("warmAt", warmAt == null ? JSONObject.NULL : warmAt);
            m.put("maxCoolant", maxCoolant == null ? JSONObject.NULL : maxCoolant);
            m.put("dist", dist); m.put("fuel", fuel);
        } catch (Exception ignored) {}
        return m;
    }

    private void saveMetrics() {
        JSONObject m = metricsJson();
        if (trip == null && idleRpm == null && voltOff == null) return;

        Store.saveJson(this, "last-metrics.json", m);
    }

    private void saveTripMaybe() {
        long now = System.currentTimeMillis();
        if (trip != null && now - lastSave > 15000) { lastSave = now; Store.saveTrip(this, fillTrip(false)); saveMetrics(); }
    }

    private JSONObject fillTrip(boolean ended) {
        try {
            trip.put("end", System.currentTimeMillis());
            trip.put("ended", ended);
            trip.put("pausedSeconds", journey.stopTime(System.currentTimeMillis()) / 1000.0);
            trip.put("idleHeat", journey.idleHeat);
            trip.put("acSteps", journey.acSteps);
            trip.put("dist", dist); trip.put("fuel", fuel); trip.put("idle", idle); trip.put("idleFuel", idleFuel);
            trip.put("moving", moving); trip.put("maxSpd", maxSpd); trip.put("maxRpm", maxRpm);
            trip.put("maxCoolant", maxCoolant == null ? JSONObject.NULL : maxCoolant);
            trip.put("warmAt", warmAt == null ? JSONObject.NULL : warmAt);
            trip.put("hardAcc", hardAcc); trip.put("hardBrk", hardBrk);
            trip.put("metrics", metricsJson());
            trip.put("samples", samples); trip.put("events", events); trip.put("snapshots", snapshots); trip.put("o2tests", o2tests);
        } catch (Exception ignored) {}
        return trip;
    }

    private synchronized void endTrip(String why) {
        if (trip == null) return;
        evt("trip", "ended: " + why);
        JSONObject t = fillTrip(true);
        saveMetrics();
        trip = null;

        if (dist > 0.05 || samples.length() > 30 || snapshots.length() > 0) Store.saveTrip(this, t);
        else Store.deleteTrip(this, t.optString("id"));
        tripText = "Last trip saved: " + String.format(Locale.US, "%.2f km, %d samples", dist, samples.length());
    }

    // ---------------------------------------------------------------- automatic checks
    private void autoTasks() throws IOException {
        if (stop || acPhase > 0) return;
        ManualCheck.Kind kind = manual.begin(android.os.SystemClock.elapsedRealtime());
        if (kind != null) {
            if (numOr("0C", 0) <= 300 || numOr("0D", -1) != 0)
                manual.finish("Test blocked. Need a running engine and a stationary speed reading.");
            else if (kind == ManualCheck.Kind.AC) startAcTest();
            else if (kind == ManualCheck.Kind.O2) {
                if (!supported.contains("14")) manual.finish("O₂ switching test unavailable on this vehicle.");
                else if (numOr("05", 0) < 80 || numOr("03", 0) != 2)
                    manual.finish("O₂ test blocked. Need a warm engine and closed-loop fuel readings.");
                else {
                    lastO2 = System.currentTimeMillis();
                    manual.finish(o2Test("on request"));
                }
            } else {
                boolean complete = takeSnapshot("manual");
                manual.finish(complete ? "Health check finished. Review the readings in Health."
                        : "Health check incomplete. Some readings were unavailable.");
            }
            return;
        }
        if (trip == null) return;
        if (!startSnapDone) { startSnapDone = true; takeSnapshot("start of trip"); return; }
        long now = System.currentTimeMillis();
        double warmFor = warmAt == null ? 0 : (now - tripStart) / 1000.0 - warmAt;
        if (!warmSnapDone && numOr("05", 0) >= 85 && warmFor > 300) { warmSnapDone = true; takeSnapshot("engine warm"); return; }
        if (supported.contains("14") && numOr("05", 0) >= 80 && now - lastO2 > 300000) {
            Double fs = num("03");
            double spd = numOr("0D", 0);
            if (spd < 5 && fs != null && fs == 2) { lastO2 = now; o2Test("idle"); }
            else if (spd >= 40) { lastO2 = now; o2Test("cruise"); }
        }
    }

    private String o2Test(String cond) throws IOException {
        evt("test", "O2 switching test (" + cond + ")");
        List<double[]> pts = new ArrayList<>();
        long t0 = android.os.SystemClock.elapsedRealtime();
        while (android.os.SystemClock.elapsedRealtime() - t0 < 8000 && !stop) {
            int[] b = Obd.bytesFor(cmd("0114", 1500), "4114", 2);
            long elapsed = android.os.SystemClock.elapsedRealtime() - t0;
            if (b != null) pts.add(new double[]{elapsed, b[0] / 200.0});
            if ("on request".equals(cond))
                manual.update("O₂ test running. Stay parked. " + Math.min(8, elapsed / 1000) +
                        " of 8 seconds · " + pts.size() + " readings");
        }
        if (stop) return "O₂ test interrupted.";
        if (pts.size() > 1 && pts.get(pts.size() - 1)[0] - pts.get(0)[0] < 6000)
            return "O₂ test inconclusive. Readings covered too little of the test.";
        int cross = 0; double mn = 9, mx = -1;
        for (int i = 0; i < pts.size(); i++) {
            double v = pts.get(i)[1];
            mn = Math.min(mn, v); mx = Math.max(mx, v);
            if (i > 0 && (pts.get(i - 1)[1] - 0.45) * (v - 0.45) < 0) cross++;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("at", (System.currentTimeMillis() - tripStart) / 1000);
            o.put("cond", cond); o.put("n", pts.size()); o.put("secs", 8); o.put("crossings", cross);
            o.put("min", pts.isEmpty() ? JSONObject.NULL : mn); o.put("max", pts.isEmpty() ? JSONObject.NULL : mx);
            o.put("rpm", V.get("0C") == null ? JSONObject.NULL : V.get("0C"));
            o.put("coolant", V.get("05") == null ? JSONObject.NULL : V.get("05"));
            try { Double fs = num("03"); o.put("closedLoop", fs != null && fs == 2); } catch (Exception ignored) {}
            HealthBoard.Row result = HealthBoard.oxygenRow(o);
            if (result.level.equals("none")) return result.verdict + " Previous readings are unchanged.";
            if (trip != null) o2tests.put(o);
            Store.saveJson(this, "last-o2.json", o);
            return "O₂ test finished. " + result.verdict;
        } catch (Exception ignored) { return "O₂ test inconclusive. Could not process the readings."; }
    }

    private JSONArray monitors(int[] st) {
        JSONArray out = new JSONArray();
        if (st == null) return out;
        int B = st[1], C = st[2], D = st[3];
        Object[][] m = {{"Misfire", B & 1, B & 16}, {"Fuel system", B & 2, B & 32}, {"Sensors & components", B & 4, B & 64}};
        List<Object[]> list = new ArrayList<>(List.of(m));
        if ((B & 8) == 0) {
            String[] n = {"Catalytic converter", "Heated catalyst", "Evaporative system", "Secondary air", "A/C refrigerant", "Oxygen sensors", "Oxygen sensor heaters", "EGR / VVT"};
            for (int i = 0; i < 8; i++) list.add(new Object[]{n[i], C & (1 << i), D & (1 << i)});
        }
        for (Object[] x : list) {
            if ((Integer) x[1] == 0) continue;
            try { JSONObject o = new JSONObject(); o.put("test", x[0]); o.put("done", (Integer) x[2] == 0); out.put(o); } catch (Exception ignored) {}
        }
        return out;
    }

    private JSONObject readMode06() throws IOException {
        JSONObject res = new JSONObject();
        JSONArray tests = new JSONArray();
        try {
            if (!isCan) { res.put("note", "not a CAN car"); return res; }
            Set<String> mids = new TreeSet<>();
            for (int base : new int[]{0, 0x20, 0x40, 0x60, 0x80, 0xA0, 0xC0, 0xE0}) {
                if (base != 0 && !mids.contains(Obd.hex2(base))) break;
                int[] b = Obd.bytesFor(cmd("06" + Obd.hex2(base)), "46" + Obd.hex2(base), 4);
                if (b == null) break;
                for (int i = 0; i < 32; i++) if ((b[i >> 3] & (0x80 >> (i & 7))) != 0) mids.add(Obd.hex2(base + i + 1));
            }
            for (String m : mids) {
                if (Obd.BITMAPS.contains(m)) continue;
                String r = cmd("06" + m);
                String h = Obd.rawAfter(r, "46" + m);
                if (h == null) { JSONObject o = new JSONObject(); o.put("mid", m); o.put("name", Obd.midName(m)); o.put("raw", Obd.joinHex(r)); tests.put(o); continue; }
                String body = m + h;
                for (int k = 0; k + 18 <= body.length(); k += 18) {
                    String rec = body.substring(k, k + 18);
                    if (!rec.startsWith(m)) break;
                    int val = Integer.parseInt(rec.substring(6, 10), 16), min = Integer.parseInt(rec.substring(10, 14), 16), max = Integer.parseInt(rec.substring(14, 18), 16);
                    JSONObject o = new JSONObject();
                    o.put("mid", m); o.put("name", Obd.midName(m)); o.put("tid", rec.substring(2, 4)); o.put("uas", rec.substring(4, 6));
                    o.put("val", val); o.put("min", min); o.put("max", max); o.put("pass", val >= min && val <= max);
                    tests.put(o);
                }
            }
            res.put("tests", tests);
        } catch (IOException e) { throw e; } catch (Exception e) { try { res.put("error", e.toString()); } catch (Exception ignored) {} }
        return res;
    }

    private JSONArray toJson(List<String> l) { return l == null ? null : new JSONArray(l); }

    private boolean takeSnapshot(String label) throws IOException {
        evt("snapshot", label);
        setStatus("Running health check (" + label + ")");
        JSONObject s = new JSONObject();
        try {
            s.put("label", label);
            s.put("at", trip == null ? JSONObject.NULL : (System.currentTimeMillis() - tripStart) / 1000);
            s.put("time", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(new Date()));
            JSONObject live = new JSONObject();
            live.put("rpm", V.get("0C")); live.put("coolant", V.get("05")); live.put("speed", V.get("0D"));
            live.put("ltft", V.get("07")); live.put("stft", V.get("06")); live.put("volt", volt);
            s.put("live", live);
            int[] st = Obd.bytesFor(cmd("0101"), "4101", 4);
            if (st != null) { JSONObject o = new JSONObject(); o.put("mil", (st[0] & 0x80) != 0); o.put("count", st[0] & 0x7F); s.put("status", o); }
            s.put("monitors", monitors(st));
            if (supported.contains("41")) { int[] c = Obd.bytesFor(cmd("0141"), "4141", 4); if (c != null) s.put("thisCycle", monitors(c)); }
            List<String> stored = Obd.parseDtcs(cmd("03", 5000), "43", isCan);
            List<String> pending = Obd.parseDtcs(cmd("07", 5000), "47", isCan);
            List<String> perm = Obd.parseDtcs(cmd("0A", 5000), "4A", isCan);
            s.put("stored", stored == null ? JSONObject.NULL : toJson(stored));
            s.put("pending", pending == null ? JSONObject.NULL : toJson(pending));
            s.put("permanent", perm == null ? JSONObject.NULL : toJson(perm));
            int[] ff = Obd.bytesFor(cmd("020200"), "420200", 2);
            if (ff != null && (ff[0] != 0 || ff[1] != 0)) {
                JSONObject f = new JSONObject();
                f.put("dtc", Obd.decodeDtc(Obd.hex2(ff[0]) + Obd.hex2(ff[1])));
                for (String p : new String[]{"04", "05", "06", "07", "0B", "0C", "0D", "0E", "0F", "11", "03"}) {
                    Obd.Pid d = Obd.PIDS.get(p);
                    int[] b = Obd.bytesFor(cmd("02" + p + "00"), "42" + p + "00", d.bytes);
                    if (b != null) f.put(p, d.dec.f(b));
                }
                s.put("freeze", f);
            }
            JSONObject counters = new JSONObject();
            String[][] cs = {{"21", "km with check-engine light on"}, {"31", "km since codes cleared"}, {"30", "warm-ups since codes cleared"}, {"4D", "minutes with light on"}, {"4E", "minutes since codes cleared"}, {"1F", "seconds since engine start"}};
            for (String[] c : cs) {
                if (!supported.contains(c[0])) continue;
                int[] b = Obd.bytesFor(cmd("01" + c[0]), "41" + c[0], c[0].equals("30") ? 1 : 2);
                if (b != null) counters.put(c[1], c[0].equals("30") ? b[0] : Obd.u16(b));
            }
            s.put("counters", counters);
            for (String p : new String[]{"13", "1C", "12", "1D", "1E", "51"}) {
                if (!supported.contains(p)) continue;
                int[] b = Obd.bytesFor(cmd("01" + p), "41" + p, 1);
                if (b != null) s.put("pid" + p, b[0]);
            }
            s.put("mode06", readMode06());
            if (!carInfo.has("vin") || label.equals("manual")) {
                carInfo.put("vin", Obd.asciiAfter(cmd("0902", 5000), "4902"));
                carInfo.put("cal", Obd.asciiAfter(cmd("0904", 5000), "4904"));
                carInfo.put("cvn", Obd.rawAfter(cmd("0906", 5000), "4906"));
                carInfo.put("ecu", Obd.asciiAfter(cmd("090A", 5000), "490A"));
                carInfo.put("iupr", Obd.rawAfter(cmd("0908", 5000), "4908"));
                carInfo.put("proto", proto); carInfo.put("elm", elmId);
            }
            s.put("car", new JSONObject(carInfo.toString()));
        } catch (IOException e) { throw e; } catch (Exception e) { try { s.put("error", e.toString()); } catch (Exception ignored) {} }
        if (trip != null) { snapshots.put(s); Store.saveTrip(this, fillTrip(false)); }
        Store.saveLastHealth(this, s);
        healthText = Store.healthSummary(s);
        setStatus("Logging");
        return !s.has("error") && s.has("status") && !s.isNull("stored") && !s.isNull("pending");
    }

    // ---------------------------------------------------------------- A/C test
    private void beep() {
        try { new android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 100).startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 500); } catch (Exception ignored) {}
    }

    private static final String[] AC_SAY = {"", "Keep the A/C OFF (fan can stay off)", "Turn the A/C ON: coldest setting, fan on medium", "Turn the A/C OFF again"};

    private void startAcTest() {
        if (num("04") == null || numOr("05", 0) < 80) {
            manual.finish("A/C test blocked. Need engine load and warm coolant readings.");
            return;
        }
        acLoad = new Stat[]{null, new Stat(), new Stat(), new Stat()};
        acRpm = new Stat[]{null, new Stat(), new Stat(), new Stat()};
        acVolt = new Stat[]{null, new Stat(), new Stat(), new Stat()};
        acCoolStart = new Double[4];
        acSamples = new JSONArray();
        acOnLoad.clear();
        acCancel = false;
        setAcPhase(1);
    }

    private void setAcPhase(int ph) {
        acPhase = ph; acPhaseStart = System.currentTimeMillis();
        manual.update("Step " + ph + " of 3: " + AC_SAY[ph] + ". Stay parked.");
        if (ph >= 1 && ph <= 3) { acCoolStart[ph] = num("05"); evt("ac_test", "phase " + ph + ": " + AC_SAY[ph]); beep(); setStatus("A/C test: " + AC_SAY[ph]); }
    }

    private void acTick() {
        if (acPhase == 0) return;
        if (acCancel || numOr("0D", -1) != 0 || num("04") == null) {
            acPhase = 0;
            manual.finish(acCancel ? "A/C test cancelled." : "A/C test stopped. Lost stationary or load reading.");
            evt("ac_test", "cancelled");
            setStatus("Logging");
            return;
        }
        long now = System.currentTimeMillis();
        double el = (now - acPhaseStart) / 1000.0;
        Double load = num("04"), rpm = num("0C");
        acLoad[acPhase].add(load); acRpm[acPhase].add(rpm);
        if (volt != null) acVolt[acPhase].add(volt);
        if (acPhase == 2 && load != null) acOnLoad.add(new double[]{el, load});
        try { JSONArray r = new JSONArray(); r.put((Object) Double.valueOf(Stat.r(el + (acPhase == 1 ? 0 : acPhase == 2 ? 120 : 300)))); r.put(acPhase); r.put(load == null ? JSONObject.NULL : (Object) Double.valueOf(Stat.r(load))); r.put(rpm == null ? JSONObject.NULL : (Object) rpm); r.put(volt == null ? JSONObject.NULL : (Object) volt); acSamples.put(r); } catch (Exception ignored) {}
        int left = (int) Math.max(0, AC_SECS[acPhase] - el);
        manual.update("Step " + acPhase + " of 3: " + AC_SAY[acPhase] + "\n" + left / 60 + ":" + String.format(Locale.US, "%02d", left % 60) + " left. Stay parked, engine idling, foot off the pedal.");
        if (el >= AC_SECS[acPhase]) {
            if (acPhase < 3) setAcPhase(acPhase + 1);
            else finishAcTest();
        }
    }

    private void finishAcTest() {
        acPhase = 0;
        beep();
        JSONObject res = new JSONObject();
        try {
            double off = (acLoad[1].mean * acLoad[1].n + acLoad[3].mean * acLoad[3].n) / Math.max(1, acLoad[1].n + acLoad[3].n);
            double on = acLoad[2].mean;
            List<Double> vals = new ArrayList<>();
            for (double[] x : acOnLoad) vals.add(x[1]);
            java.util.Collections.sort(vals);
            double p90 = vals.isEmpty() ? on : vals.get((int) Math.min(vals.size() - 1, Math.floor(vals.size() * 0.9)));
            double thr = off + Math.max(4, (p90 - off) / 2);
            int engagements = 0, above = 0; boolean was = false;
            for (double[] x : acOnLoad) { boolean a = x[1] > thr; if (a) above++; if (a && !was) engagements++; was = a; }
            double frac = acOnLoad.isEmpty() ? 0 : above / (double) acOnLoad.size();
            double perMin = engagements / (AC_SECS[2] / 60.0);
            double delta = on - off;
            double rpmDelta = acRpm[2].mean - (acRpm[1].mean + acRpm[3].mean) / 2;
            Double coolRise = (acCoolStart[1] != null && num("05") != null) ? num("05") - acCoolStart[1] : null;
            res.put("time", System.currentTimeMillis());
            res.put("loadOff", Stat.r(off)); res.put("loadOn", Stat.r(on)); res.put("loadDelta", Stat.r(delta));
            res.put("rpmOff1", Stat.r(acRpm[1].mean)); res.put("rpmOn", Stat.r(acRpm[2].mean)); res.put("rpmOff2", Stat.r(acRpm[3].mean)); res.put("rpmDelta", Stat.r(rpmDelta));
            res.put("voltOff", acVolt[1].n > 0 ? Stat.r(acVolt[1].mean) : JSONObject.NULL); res.put("voltOnMin", acVolt[2].n > 0 ? Stat.r(acVolt[2].min) : JSONObject.NULL);
            res.put("engagements", engagements); res.put("engagedFraction", Stat.r(frac)); res.put("cyclesPerMin", Stat.r(perMin));
            res.put("coolantRise", coolRise == null ? JSONObject.NULL : Stat.r(coolRise));
            res.put("samples", acSamples);
            String verdict, level;
            if (delta < 3) { level = "bad"; verdict = "Engine load barely changed with the A/C on: the compressor may not be engaging (clutch, relay, fuse or pressure switch / low gas)."; }
            else if (frac > 0.85) { level = "ok"; verdict = "Compressor engaged and stayed on: normal on a warm day."; }
            else if (perMin > 6) { level = "watch"; verdict = String.format(Locale.US, "Compressor short-cycling (%.0f times a minute): often a sign of low refrigerant. Ask for a pressure check.", perMin); }
            else { level = "ok"; verdict = String.format(Locale.US, "Compressor engaging and cycling normally (about %.0f times a minute).", perMin); }
            if (acVolt[2].n > 0 && acVolt[2].min < 13.0) { verdict += String.format(Locale.US, " Voltage dipped to %.1f V with the A/C on: get the alternator/battery checked.", acVolt[2].min); if (level.equals("ok")) level = "watch"; }
            res.put("level", level); res.put("verdict", verdict);
            if (trip != null) trip.put("acTest", res);
            Store.saveJson(this, "last-ac.json", res);
            manual.finish("A/C test finished. " + verdict);
            evt("ac_test", "finished: " + level);
        } catch (Exception e) { manual.finish("A/C test failed: " + e.getMessage()); }
        setStatus("Logging");
    }

    // ---------------------------------------------------------------- UI text
    private void renderLive(double lph) {
        for (Map.Entry<String, Object> e : V.entrySet()) { if (e.getValue() instanceof Double) liveMap.put(e.getKey(), (Double) e.getValue()); else liveMap.remove(e.getKey()); }
        if (volt != null) liveMap.put("volt", volt);
        liveMap.put("lph", lph);
        if (trip != null) { liveMap.put("tripKm", dist); liveMap.put("tripL", fuel); liveMap.put("tripS", moving + idle); liveMap.put("tripIdleS", idle); } else { liveMap.remove("tripKm"); liveMap.remove("tripS"); liveMap.remove("tripL"); liveMap.remove("tripIdleS"); }
        StringBuilder sb = new StringBuilder();
        String[] order = {"0C", "0D", "05", "07", "06", "0B", "10", "11", "04", "0F", "0E", "14", "15", "03"};
        for (String p : order) {
            if (!V.containsKey(p)) continue;
            Obd.Pid d = Obd.PIDS.get(p);
            Object v = V.get(p);
            String val = v instanceof Double ? String.format(Locale.US, p.equals("14") || p.equals("15") ? "%.2f" : "%.1f", (Double) v) : "–";
            sb.append(d.name).append(": ").append(val).append(" ").append(d.unit).append("\n");
        }
        if (volt != null) sb.append("Battery: ").append(volt).append(" V\n");
        sb.append(String.format(Locale.US, "Fuel flow: %.2f L/h\n", lph));
        liveText = sb.toString();
        if (trip != null) {
            long secs = (System.currentTimeMillis() - tripStart) / 1000;
            tripText = String.format(Locale.US, "Trip: %d min %02d s · %.2f km · %d samples · %d health checks · %d O2 tests · mileage %s",
                    secs / 60, secs % 60, dist, samples.length(), snapshots.length(), o2tests.length(),
                    fuel > 0.01 ? String.format(Locale.US, "%.1f km/L", dist / fuel) : "–");
        }
    }
}
