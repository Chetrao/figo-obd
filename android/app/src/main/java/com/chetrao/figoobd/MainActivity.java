package com.chetrao.figoobd;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private TextView status, live, tripT, health, trips, logT, acT;
    private LinearLayout board;
    private Spinner spinner;
    private final List<String> addrs = new ArrayList<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private int tick = 0;
    private static final int ACCENT = Color.rgb(15, 139, 141);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("s", MODE_PRIVATE);
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        root.setPadding(p, p, p, p * 3);
        sv.addView(root);
        setContentView(sv);

        root.addView(text("Figo Health Logger", 24, true));
        root.addView(text("Read-only: never clears codes or writes to the car. Logs in the background, even with the screen off.", 13, false));
        status = text("", 18, true);
        status.setTextColor(ACCENT);
        status.setPadding(0, dp(12), 0, dp(4));
        root.addView(status);

        root.addView(heading("1. Your scanner"));
        spinner = new Spinner(this);
        root.addView(spinner);
        root.addView(button("Refresh list of paired devices", v -> loadDevices()));

        root.addView(heading("2. Start / stop"));
        LinearLayout row = new LinearLayout(this);
        row.addView(button("Start logging", v -> startLogging()), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(button("Stop", v -> { stopService(new Intent(this, LoggerService.class)); toast("Logging stopped"); }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(row);
        root.addView(text("Leave logging on: it keeps looking for the scanner and records every drive by itself. Stop it if you want to save battery while not driving.", 13, false));
        root.addView(button("Allow running in background (battery setting)", v -> askBattery()));

        tripT = text("", 15, false);
        root.addView(tripT);
        root.addView(heading("Live readings"));
        live = text("", 15, false);
        live.setTypeface(Typeface.MONOSPACE);
        root.addView(live);

        root.addView(heading("3. Tests you can run"));
        root.addView(button("Run full health check now", v -> {
            if (LoggerService.instance == null) { toast("Start logging first"); return; }
            LoggerService.snapshotRequested = true; toast("Health check requested");
        }));
        root.addView(button("O2 sensor test (engine warm, 8 seconds)", v -> {
            if (LoggerService.instance == null) { toast("Start logging first"); return; }
            LoggerService.o2Requested = true; toast("O2 test requested. Hold about 2,000 rpm for a stronger result.");
        }));
        LinearLayout acRow = new LinearLayout(this);
        acRow.addView(button("A/C test (7 min, parked)", v -> {
            if (LoggerService.instance == null) { toast("Start logging first"); return; }
            LoggerService.acCancel = false; LoggerService.acRequested = true; toast("A/C test starting. Follow the steps shown here; you'll hear a beep at each step.");
        }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2));
        acRow.addView(button("Cancel", v -> LoggerService.acCancel = true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(acRow);
        acT = text("", 17, true);
        acT.setTextColor(Color.rgb(176, 96, 0));
        root.addView(acT);

        root.addView(heading("4. Health checks you can track"));
        root.addView(text("Updated from your latest drive and tests. 🟢 healthy · 🟡 keep an eye on · 🔴 needs attention · ⚪ not measured yet. A guide, not a mechanic's diagnosis.", 13, false));
        board = new LinearLayout(this);
        board.setOrientation(LinearLayout.VERTICAL);
        root.addView(board);
        health = text(Store.lastHealth(this), 13, false);

        root.addView(heading("5. Trips and export"));
        root.addView(button("Export all trips to Downloads (for Claude)", v -> {
            try { toast("Saved " + Store.exportAll(this) + " in Downloads"); } catch (Exception e) { toast("Export failed: " + e.getMessage()); }
        }));
        trips = text("", 14, false);
        root.addView(trips);

        root.addView(heading("Settings"));
        root.addView(field("Petrol price (₹ per litre)", "price", "103"));
        root.addView(field("Odometer now (km)", "odo", ""));
        root.addView(field("Engine size (litres)", "disp", "1.2"));
        root.addView(field("Fuel calibration factor", "cal", "1.0"));

        root.addView(heading("Scanner log"));
        root.addView(button("Save scanner log to Downloads", v -> {
            try { toast("Saved " + Store.exportLog(this)); } catch (Exception e) { toast("Failed: " + e.getMessage()); }
        }));
        logT = text("", 11, false);
        logT.setTypeface(Typeface.MONOSPACE);
        root.addView(logT);

        askPermissions();
        loadDevices();
        refresh();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private TextView heading(String s) {
        TextView t = text(s, 18, true);
        t.setPadding(0, dp(20), 0, dp(6));
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private View field(String label, String key, String def) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(text(label, 13, false));
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(prefs.getString(key, def));
        e.setOnFocusChangeListener((v, has) -> { if (!has) prefs.edit().putString(key, e.getText().toString().trim()).apply(); });
        e.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) { prefs.edit().putString(key, s.toString().trim()).apply(); }
        });
        l.addView(e);
        return l;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void askPermissions() {
        List<String> need = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.BLUETOOTH_CONNECT);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        loadDevices();
    }

    private boolean btAllowed() {
        return Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void loadDevices() {
        List<String> names = new ArrayList<>();
        addrs.clear();
        BluetoothAdapter ad = getSystemService(BluetoothManager.class).getAdapter();
        if (!btAllowed()) names.add("Allow 'Nearby devices' to list your scanner");
        else if (ad == null || !ad.isEnabled()) names.add("Turn on Bluetooth, then tap Refresh");
        else {
            String saved = prefs.getString("addr", null);
            int sel = -1, best = -1;
            for (BluetoothDevice d : ad.getBondedDevices()) {
                String n = d.getName() == null ? d.getAddress() : d.getName();
                names.add(n + "  (" + d.getAddress() + ")");
                addrs.add(d.getAddress());
                if (d.getAddress().equals(saved)) sel = addrs.size() - 1;
                String u = n.toUpperCase();
                if (best < 0 && (u.contains("OBD") || u.contains("ELM") || u.contains("V-LINK") || u.contains("VLINK"))) best = addrs.size() - 1;
            }
            if (names.isEmpty()) names.add("No paired devices: pair the scanner in Bluetooth settings");
            ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names);
            spinner.setAdapter(a);
            int pick = sel >= 0 ? sel : best;
            if (pick >= 0) { spinner.setSelection(pick); prefs.edit().putString("addr", addrs.get(pick)).apply(); }
            spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) { if (pos < addrs.size()) prefs.edit().putString("addr", addrs.get(pos)).apply(); }
                public void onNothingSelected(AdapterView<?> parent) {}
            });
            return;
        }
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
    }

    private void startLogging() {
        if (!btAllowed()) { askPermissions(); toast("Allow Nearby devices first"); return; }
        if (prefs.getString("addr", null) == null) { toast("Pick your scanner first"); return; }
        startForegroundService(new Intent(this, LoggerService.class));
        toast("Logging started. You can leave the app now.");
    }

    private void askBattery() {
        PowerManager pm = getSystemService(PowerManager.class);
        try {
            if (!pm.isIgnoringBatteryOptimizations(getPackageName())) {
                @SuppressLint("BatteryLife") Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } else {
                toast("Already allowed. On OnePlus also check App info → Battery → Unrestricted.");
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }
    }

    private void refresh() {
        status.setText("Status: " + (LoggerService.instance == null ? "Not logging" : LoggerService.status));
        live.setText(LoggerService.instance == null ? "" : LoggerService.liveText);
        tripT.setText(LoggerService.tripText);
        acT.setText(LoggerService.acText);
        if (tick % 3 == 0) renderBoard();
        if (tick % 5 == 0) trips.setText(Store.tripsSummary(this));
        String lg = LoggerService.logText();
        int cut = Math.max(0, lg.length() - 3000);
        logT.setText(lg.substring(cut));
        tick++;
        h.postDelayed(this::refresh, 1000);
    }

    private void renderBoard() {
        board.removeAllViews();
        for (HealthBoard.Row r : HealthBoard.build(this)) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(dp(10));
            bg.setColor(Color.argb(18, 0, 0, 0));
            card.setBackground(bg);
            TextView t = text(r.icon() + "  " + r.title, 16, true);
            TextView v = text(r.verdict, 14, false);
            TextView a = text(r.about, 12, false);
            a.setAlpha(0.7f);
            card.addView(t); card.addView(v); card.addView(a);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(6), 0, dp(6));
            board.addView(card, lp);
        }
    }

    @Override
    protected void onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy(); }
}
