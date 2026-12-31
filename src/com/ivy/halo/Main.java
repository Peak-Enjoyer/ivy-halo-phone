package com.ivy.halo;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** The whole app: who has the strip, on or off, one color, its brightness. */
public final class Main extends Activity implements Strip.Listener {
    private static final int TEXT = 0xFFF4F4F2, SOFT = 0xFFA9ABB0, PANEL = 0xFF24262A;
    private static final String[] NEEDS = {Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE};

    private SharedPreferences kept;
    private Strip strip;
    private Signal signal;
    private Strip.State state = Strip.State.SEARCHING;
    private TextView status, tip, brightText;
    private Button power, help;
    private Wheel wheel;
    private SeekBar bright;
    private Switch own;
    private LinearLayout pure;
    /** the strip belongs to this phone; stays so when the app is closed */
    private boolean mine;
    private boolean on, asked, started;
    private int rgb;
    private float dp;

    private final BroadcastReceiver bluetooth = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0);
            if (s != BluetoothAdapter.STATE_ON && s != BluetoothAdapter.STATE_OFF) return;
            if (mine && started && allowed()) signal.take();
            strip.again();
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        kept = getSharedPreferences("halo", MODE_PRIVATE);
        rgb = kept.getInt("rgb", 0xFF7A1E) & 0xFFFFFF;
        mine = kept.getBoolean("mine", false);
        strip = new Strip(getApplicationContext(), this);
        signal = new Signal(getApplicationContext());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = text("IVY Halo", 26, TEXT);
        status = text("", 16, TEXT);
        tip = text("", 14, SOFT);
        help = button("", v -> help());
        own = new Switch(this);
        own.setText("Control the strip from this phone");
        own.setTextSize(16);
        own.setTextColor(TEXT);
        own.setChecked(mine);
        own.setOnCheckedChangeListener((v, yes) -> {
            mine = yes;
            kept.edit().putBoolean("mine", yes).apply();
            if (yes) {
                begin();
            } else {
                strip.stop();
                if (allowed()) signal.give();
            }
            draw();
        });
        pure = new LinearLayout(this);
        addPure("Red", 0xFF0000, TEXT);
        addPure("Green", 0x00FF00, 0xFF141517);
        addPure("Blue", 0x0000FF, TEXT);
        wheel = new Wheel(this, c -> {
            rgb = c;
            changed();
        });
        brightText = text("", 14, SOFT);
        bright = new SeekBar(this);
        bright.setMin(1);
        bright.setMax(100);
        bright.setProgress(Math.max(1, Math.min(100, kept.getInt("bright", 80))));
        bright.setThumbTintList(ColorStateList.valueOf(TEXT));
        bright.setProgressTintList(ColorStateList.valueOf(TEXT));
        bright.setContentDescription("Brightness");
        bright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean byHand) {
                if (byHand) changed();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        power = button("", v -> {
            on = !on;
            if (on) strip.color(Light.dim(rgb, bright.getProgress()));
            else strip.power(false);
            draw();
        });
        power.setTextSize(18);

        add(box, title, 0);
        add(box, status, 6);
        add(box, tip, 6);
        add(box, help, 10);
        add(box, own, 18);
        add(box, wheel, 18);
        add(box, pure, 14);
        add(box, brightText, 14);
        add(box, bright, 6);
        add(box, power, 24);
        power.getLayoutParams().height = Math.round(64 * dp);
        ScrollView all = new ScrollView(this);
        all.setFillViewport(true);
        all.addView(box);
        all.setOnApplyWindowInsetsListener((v, w) -> {
            Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int p = Math.round(24 * dp);
            box.setPadding(p + i.left, p + i.top, p + i.right, p + i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(all);
        registerReceiver(bluetooth, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), RECEIVER_NOT_EXPORTED);
        draw();
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        if (allowed()) {
            begin();
        } else if (!asked) {
            asked = true;
            requestPermissions(NEEDS, 1);
        }
        draw();
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        begin();
        draw();
    }

    /** Asks the PC for the strip and connects, if it is to be this phone's. */
    private void begin() {
        if (!mine || !allowed()) return;
        signal.take();
        strip.start();
    }

    @Override protected void onStop() {
        super.onStop();
        started = false;
        // "You can have it back" may finish; asking for the strip makes no sense any more.
        if (mine) signal.quiet();
        kept.edit().putInt("rgb", rgb).putInt("bright", bright.getProgress()).apply();
        strip.stop();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(bluetooth);
    }

    @Override public void state(Strip.State s) {
        state = s;
        if (s == Strip.State.READY) signal.quiet();
        draw();
    }

    @Override public void shows(boolean lit, int now) {
        on = lit;
        if (now > 0) {
            rgb = Light.full(now);
            bright.setProgress(Light.bright(now));
        }
        draw();
    }

    private boolean allowed() {
        for (String n : NEEDS) if (checkSelfPermission(n) != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    private void addPure(String name, int color, int words) {
        Button b = button(name, v -> {
            rgb = color;
            bright.setProgress(100);
            changed();
        });
        b.setTextColor(words);
        b.setBackground(round(0xFF000000 | color));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Math.round(52 * dp), 1);
        if (pure.getChildCount() > 0) p.leftMargin = Math.round(10 * dp);
        pure.addView(b, p);
    }

    private void changed() {
        on = true;
        if (state == Strip.State.READY) strip.color(Light.dim(rgb, bright.getProgress()));
        draw();
    }

    private void help() {
        if (!allowed()) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
        else if (state == Strip.State.BLUETOOTH_OFF) startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
    }

    private void draw() {
        boolean may = allowed(), ready = may && mine && state == Strip.State.READY;
        status.setText(!may ? "Not allowed yet" : !mine ? "Left to your PC" : ready ? "Connected" : state == Strip.State.BLUETOOTH_OFF ? "Bluetooth is off" : state == Strip.State.MISSING ? "Strip not found" : "Looking for your strip…");
        String more = !may ? "IVY Halo needs the permission “Nearby devices” to reach the strip."
                : !mine ? "The strip listens to one device at a time. Switch this on, and the PC lets go of it."
                : state == Strip.State.MISSING ? "Check that the strip has power. If the PC still has it: open IVY Halo in IVY Toolbox and switch off “Control the strip from this PC”. This app keeps looking by itself." : "";
        tip.setText(more);
        tip.setVisibility(more.isEmpty() ? View.GONE : View.VISIBLE);
        help.setText(may ? "Switch Bluetooth on" : "Open the app settings");
        help.setVisibility(!may || mine && state == Strip.State.BLUETOOTH_OFF ? View.VISIBLE : View.GONE);
        wheel.show(rgb);
        brightText.setText("Brightness " + bright.getProgress() + "%");
        for (int i = 0; i < pure.getChildCount(); i++) pure.getChildAt(i).setEnabled(ready);
        for (View v : new View[] {wheel, pure, bright, power}) {
            v.setEnabled(ready);
            v.setAlpha(ready ? 1 : 0.35f);
        }
        power.setText(on ? "Turn off" : "Turn on");
        power.setTextColor(on ? TEXT : 0xFF141517);
        power.setBackground(round(on ? PANEL : TEXT));
    }

    private GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(16 * dp);
        return g;
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        return t;
    }

    private Button button(String s, View.OnClickListener run) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(16);
        b.setBackground(round(PANEL));
        b.setOnClickListener(run);
        return b;
    }

    private void add(LinearLayout box, View v, int above) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = Math.round(above * dp);
        box.addView(v, p);
    }
}
