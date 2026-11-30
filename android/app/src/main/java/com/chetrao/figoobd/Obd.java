package com.chetrao.figoobd;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** OBD-II / ELM327 response parsing and the PID table. Pure Java, no Android types. */
final class Obd {
    private Obd() {}

    interface Dec { double f(int[] b); }

    static final class Pid {
        final String name, unit; final int bytes; final Dec dec;
        Pid(String name, String unit, int bytes, Dec dec) { this.name = name; this.unit = unit; this.bytes = bytes; this.dec = dec; }
    }

    static int u16(int[] b) { return 256 * b[0] + (b.length > 1 ? b[1] : 0); }

    static final Map<String, Pid> PIDS = new LinkedHashMap<>();
    static {
        PIDS.put("03", new Pid("Fuel system status", "", 2, b -> b[0]));
        PIDS.put("04", new Pid("Engine load", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("05", new Pid("Coolant temp", "C", 1, b -> b[0] - 40));
        PIDS.put("06", new Pid("Short-term fuel trim", "%", 1, b -> (b[0] - 128) * 100.0 / 128));
        PIDS.put("07", new Pid("Long-term fuel trim", "%", 1, b -> (b[0] - 128) * 100.0 / 128));
        PIDS.put("08", new Pid("Short-term trim bank 2", "%", 1, b -> (b[0] - 128) * 100.0 / 128));
        PIDS.put("09", new Pid("Long-term trim bank 2", "%", 1, b -> (b[0] - 128) * 100.0 / 128));
        PIDS.put("0A", new Pid("Fuel pressure", "kPa", 1, b -> b[0] * 3));
        PIDS.put("0B", new Pid("Intake pressure", "kPa", 1, b -> b[0]));
        PIDS.put("0C", new Pid("Engine speed", "rpm", 2, b -> u16(b) / 4.0));
        PIDS.put("0D", new Pid("Road speed", "km/h", 1, b -> b[0]));
        PIDS.put("0E", new Pid("Spark advance", "deg", 1, b -> b[0] / 2.0 - 64));
        PIDS.put("0F", new Pid("Intake air temp", "C", 1, b -> b[0] - 40));
        PIDS.put("10", new Pid("Airflow", "g/s", 2, b -> u16(b) / 100.0));
        PIDS.put("11", new Pid("Throttle", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("14", new Pid("Front O2 sensor", "V", 2, b -> b[0] / 200.0));
        PIDS.put("15", new Pid("Rear O2 sensor", "V", 2, b -> b[0] / 200.0));
        PIDS.put("16", new Pid("O2 sensor B1S3", "V", 2, b -> b[0] / 200.0));
        PIDS.put("17", new Pid("O2 sensor B1S4", "V", 2, b -> b[0] / 200.0));
        PIDS.put("1F", new Pid("Time since start", "s", 2, Obd::u16));
        PIDS.put("22", new Pid("Fuel rail pressure", "kPa", 2, b -> u16(b) * 0.079));
        PIDS.put("23", new Pid("Fuel rail pressure gauge", "kPa", 2, b -> u16(b) * 10.0));
        PIDS.put("24", new Pid("Wideband O2 lambda", "lambda", 4, b -> u16(b) * 2.0 / 65536));
        PIDS.put("2C", new Pid("Commanded EGR", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("2D", new Pid("EGR error", "%", 1, b -> (b[0] - 128) * 100.0 / 128));
        PIDS.put("2E", new Pid("Evap purge", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("2F", new Pid("Fuel level", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("32", new Pid("Evap vapour pressure", "Pa", 2, b -> { int v = u16(b); return (v > 32767 ? v - 65536 : v) / 4.0; }));
        PIDS.put("33", new Pid("Air pressure", "kPa", 1, b -> b[0]));
        PIDS.put("3C", new Pid("Catalyst temp", "C", 2, b -> u16(b) / 10.0 - 40));
        PIDS.put("42", new Pid("ECU voltage", "V", 2, b -> u16(b) / 1000.0));
        PIDS.put("43", new Pid("Absolute load", "%", 2, b -> u16(b) * 100.0 / 255));
        PIDS.put("44", new Pid("Commanded lambda", "lambda", 2, b -> u16(b) * 2.0 / 65536));
        PIDS.put("45", new Pid("Relative throttle", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("46", new Pid("Outside air temp", "C", 1, b -> b[0] - 40));
        PIDS.put("47", new Pid("Throttle position B", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("49", new Pid("Accelerator pedal D", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("4A", new Pid("Accelerator pedal E", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("4C", new Pid("Commanded throttle", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("52", new Pid("Ethanol", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("5A", new Pid("Relative pedal", "%", 1, b -> b[0] * 100.0 / 255));
        PIDS.put("5C", new Pid("Oil temp", "C", 1, b -> b[0] - 40));
        PIDS.put("5E", new Pid("Fuel rate", "L/h", 2, b -> u16(b) / 20.0));
    }

    /** PIDs read only during health checks, never polled every second. */
    static final Set<String> ONCE = Set.of("01", "02", "12", "13", "1C", "1D", "1E", "21", "30", "31", "41", "4D", "4E", "4F", "50", "51", "65", "66", "67", "68", "69");
    static final Set<String> BITMAPS = Set.of("00", "20", "40", "60", "80", "A0", "C0", "E0");
    static final String[] FAST = {"0C", "0D", "11", "04", "0B", "10", "06", "5E"};

    static String hex2(int n) { return String.format(Locale.US, "%02X", n & 0xFF); }

    static List<String> lines(String r) {
        List<String> out = new ArrayList<>();
        if (r == null) return out;
        for (String s : r.replace('\r', '\n').split("\n")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            String u = s.toUpperCase(Locale.US);
            if (u.startsWith("SEARCHING") || u.startsWith("BUS INIT")) continue;
            out.add(s);
        }
        return out;
    }

    static String joinHex(String r) {
        StringBuilder sb = new StringBuilder();
        for (String l : lines(r)) {
            String c = l.replaceAll("\\s", "");
            if (c.matches("(?i)[0-9A-F]{3}")) continue;          // ISO-TP length line
            c = l.replaceFirst("^(?i)[0-9A-F]\\s*:", "").replaceAll("\\s", ""); // frame index "0:"
            sb.append(c);
        }
        return sb.toString().toUpperCase(Locale.US);
    }

    static boolean bad(String r) {
        if (r == null) return true;
        String u = r.toUpperCase(Locale.US);
        return u.contains("NO DATA") || u.contains("UNABLE") || u.contains("ERROR") || u.contains("STOPPED")
                || u.contains("TIMEOUT") || u.contains("?") || u.contains("BUFFER FULL");
    }

    static int[] bytesFor(String r, String prefix, int n) {
        String h = joinHex(r);
        int i = h.indexOf(prefix);
        if (i < 0) return null;
        List<Integer> out = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            int s = i + prefix.length() + k * 2;
            if (s + 2 > h.length()) break;
            try { out.add(Integer.parseInt(h.substring(s, s + 2), 16)); } catch (NumberFormatException e) { break; }
        }
        if (out.isEmpty()) return null;
        int[] a = new int[n];
        for (int k = 0; k < out.size(); k++) a[k] = out.get(k);
        return a;
    }

    static String rawAfter(String r, String prefix) {
        String h = joinHex(r);
        int i = h.indexOf(prefix);
        return i < 0 ? null : h.substring(i + prefix.length());
    }

    static String asciiAfter(String r, String prefix) {
        String h = joinHex(r);
        int i = h.indexOf(prefix);
        if (i < 0) return null;
        StringBuilder s = new StringBuilder();
        for (int k = i + prefix.length() + 2; k + 2 <= h.length(); k += 2) {
            try {
                int c = Integer.parseInt(h.substring(k, k + 2), 16);
                if (c >= 32 && c < 127) s.append((char) c);
            } catch (NumberFormatException ignored) {}
        }
        String t = s.toString().trim();
        return t.isEmpty() ? null : t;
    }

    static String decodeDtc(String h4) {
        int n = Integer.parseInt(h4.substring(0, 1), 16);
        return "PCBU".charAt(n >> 2) + String.valueOf(n & 3) + h4.substring(1, 4);
    }

    /** Returns null when the car did not answer, empty list for "no codes". */
    static List<String> parseDtcs(String r, String mode, boolean isCan) {
        String h = joinHex(r);
        if (r != null && r.toUpperCase(Locale.US).contains("NO DATA") && !h.contains(mode)) return new ArrayList<>();
        if (bad(r) && !h.contains(mode)) return null;
        Set<String> out = new LinkedHashSet<>();
        if (isCan) {
            int i = h.indexOf(mode);
            while (i >= 0 && i + 4 <= h.length()) {
                int n;
                try { n = Integer.parseInt(h.substring(i + 2, i + 4), 16); } catch (Exception e) { break; }
                int end = Math.min(h.length(), i + 4 + n * 4);
                String body = h.substring(i + 4, end);
                for (int k = 0; k + 4 <= body.length(); k += 4) {
                    String c = body.substring(k, k + 4);
                    if (!c.equals("0000")) out.add(decodeDtc(c));
                }
                if (n == 0) break;
                i = h.indexOf(mode, end);
            }
        } else {
            for (String l : lines(r)) {
                String x = l.replaceAll("\\s", "").toUpperCase(Locale.US);
                if (!x.startsWith(mode)) continue;
                for (int k = 2; k + 4 <= x.length(); k += 4) {
                    String c = x.substring(k, k + 4);
                    if (!c.equals("0000")) out.add(decodeDtc(c));
                }
            }
        }
        return new ArrayList<>(out);
    }

    static String midName(String m) {
        int n = Integer.parseInt(m, 16);
        String[] s = {"B1S1", "B1S2", "B1S3", "B1S4", "B2S1", "B2S2", "B2S3", "B2S4"};
        if (n >= 1 && n <= 0x10) return "O2 sensor " + s[(n - 1) % 8];
        if (n >= 0x21 && n <= 0x24) return "Catalyst bank " + (n - 0x20);
        if (n >= 0x31 && n <= 0x34) return "EGR/VVT " + (n - 0x30);
        if (n >= 0x35 && n <= 0x38) return "VVT bank " + (n - 0x34);
        if (n >= 0x39 && n <= 0x3D) return "Evap system";
        if (n >= 0x41 && n <= 0x50) return "O2 heater " + s[(n - 0x41) % 8];
        if (n >= 0x61 && n <= 0x64) return "Heated catalyst";
        if (n >= 0x71 && n <= 0x74) return "Secondary air";
        if (n == 0x81 || n == 0x82) return "Fuel system bank " + (n - 0x80);
        if (n == 0xA1) return "Misfire all cylinders";
        if (n >= 0xA2 && n <= 0xAD) return "Misfire cylinder " + (n - 0xA1);
        return "Monitor " + m;
    }
}
