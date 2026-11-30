package com.chetrao.figoobd;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Bluetooth Classic (SPP / RFCOMM) link to an ELM327 adapter. */
final class Elm {
    static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private BluetoothSocket sock;
    private InputStream in;
    private OutputStream out;
    interface Log { void line(String dir, String text); }
    Log log = (d, t) -> {};

    @SuppressLint("MissingPermission")
    void connect(BluetoothDevice d) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            BluetoothSocket s = null;
            try {
                if (attempt == 0) s = d.createRfcommSocketToServiceRecord(SPP);
                else if (attempt == 1) s = d.createInsecureRfcommSocketToServiceRecord(SPP);
                else {
                    Method m = d.getClass().getMethod("createRfcommSocket", int.class);
                    s = (BluetoothSocket) m.invoke(d, 1);
                }
                s.connect();
                sock = s;
                in = s.getInputStream();
                out = s.getOutputStream();
                log.line("..", "connected (method " + attempt + ")");
                return;
            } catch (Exception e) {
                last = e instanceof IOException ? (IOException) e : new IOException(e.toString());
                log.line("!!", "connect method " + attempt + " failed: " + e.getMessage());
                try { if (s != null) s.close(); } catch (IOException ignored) {}
            }
        }
        throw last != null ? last : new IOException("connect failed");
    }

    boolean isOpen() { return sock != null && sock.isConnected(); }

    /** Sends a command and returns everything up to the '>' prompt, or "TIMEOUT". */
    synchronized String send(String cmd, int timeoutMs) throws IOException {
        if (sock == null) throw new IOException("not connected");
        while (in.available() > 0) in.read();
        out.write((cmd + "\r").getBytes(StandardCharsets.US_ASCII));
        out.flush();
        log.line("->", cmd);
        StringBuilder sb = new StringBuilder();
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (in.available() > 0) {
                int b = in.read();
                if (b < 0) throw new IOException("stream closed");
                if (b == '>') { String r = sb.toString(); log.line("<-", r.trim()); return r; }
                sb.append((char) b);
            } else {
                try { Thread.sleep(4); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("interrupted"); }
            }
        }
        log.line("<-", "TIMEOUT");
        return "TIMEOUT";
    }

    void close() {
        try { if (sock != null) sock.close(); } catch (IOException ignored) {}
        sock = null; in = null; out = null;
    }
}
