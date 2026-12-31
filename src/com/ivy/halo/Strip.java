package com.ivy.halo;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.UUID;

/** Finds the strip, stays connected while the app is open, and sends only the newest color. Runs on the main thread. */
@SuppressLint("MissingPermission") // Main asks before it starts this.
final class Strip {
    enum State { BLUETOOTH_OFF, SEARCHING, MISSING, READY }

    interface Listener {
        void state(State s);

        /** What the strip showed when it was found; rgb is -1 if it is not one color. */
        void shows(boolean on, int rgb);
    }

    private static final long GAP = 50, SCAN = 12000;

    private final Context context;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean open, busy, leaving;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic out;
    private long scanned, sentAt;
    private Boolean wantPower, sentPower;
    private int wantColor = -1, sentColor = -1;

    Strip(Context c, Listener l) {
        context = c;
        listener = l;
    }

    private static UUID id(int n) {
        return UUID.fromString(String.format("%08x-0000-1000-8000-00805f9b34fb", n));
    }

    void start() {
        if (open && !leaving) return;
        if (gatt != null) drop();
        leaving = false;
        open = true;
        wantPower = null;
        wantColor = -1;
        search();
    }

    /** Lets go of the strip, so the PC can have it. The last color still goes out first. */
    void stop() {
        if (!open) return;
        leaving = true;
        stopScan();
        main.removeCallbacksAndMessages(null);
        if (out == null) {
            finish();
            return;
        }
        main.postDelayed(this::finish, 700);
        pump();
    }

    private void finish() {
        open = leaving = false;
        drop();
    }

    void power(boolean on) {
        wantPower = on;
        pump();
    }

    void color(int rgb) {
        wantPower = true;
        wantColor = rgb;
        pump();
    }

    /** Looks again, for example after Bluetooth was switched on or off. */
    void again() {
        if (!open || leaving) return;
        drop();
        search();
    }

    // ---- finding it

    private final ScanCallback found = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) {
            String name = r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName();
            if (scanner == null || name == null || !(name.startsWith("QHM-") || name.startsWith("Triones") || name.startsWith("LEDBLE"))) return;
            stopScan();
            main.removeCallbacksAndMessages(null);
            connect(r.getDevice());
        }

        @Override public void onScanFailed(int code) {
            stopScan();
            missing();
        }
    };

    private void search() {
        main.removeCallbacksAndMessages(null);
        BluetoothAdapter a = context.getSystemService(BluetoothManager.class).getAdapter();
        if (a == null || !a.isEnabled() || a.getBluetoothLeScanner() == null) {
            listener.state(State.BLUETOOTH_OFF);
            return;
        }
        listener.state(State.SEARCHING);
        // Android ignores an app that starts more than five searches in half a minute.
        long wait = scanned == 0 ? 0 : Math.max(0, scanned + 6500 - SystemClock.elapsedRealtime());
        main.postDelayed(() -> {
            if (!a.isEnabled() || a.getBluetoothLeScanner() == null) {
                listener.state(State.BLUETOOTH_OFF);
                return;
            }
            scanned = SystemClock.elapsedRealtime();
            scanner = a.getBluetoothLeScanner();
            scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), found);
            main.postDelayed(() -> {
                stopScan();
                missing();
            }, SCAN);
        }, wait);
    }

    private void stopScan() {
        if (scanner == null) return;
        try {
            scanner.stopScan(found);
        } catch (IllegalStateException e) {
            // Bluetooth was switched off meanwhile: nothing left to stop.
        }
        scanner = null;
    }

    private void missing() {
        main.removeCallbacksAndMessages(null);
        listener.state(State.MISSING);
        main.postDelayed(this::search, 4000);
    }

    private void lost() {
        drop();
        if (leaving) finish();
        else if (open) search();
    }

    private void drop() {
        main.removeCallbacksAndMessages(null);
        stopScan();
        if (gatt != null) {
            gatt.disconnect();
            gatt.close();
        }
        gatt = null;
        out = null;
        busy = false;
        sentPower = null;
        sentColor = -1;
    }

    // ---- talking to it

    private void connect(BluetoothDevice d) {
        gatt = d.connectGatt(context, false, talk, BluetoothDevice.TRANSPORT_LE);
        main.postDelayed(this::lost, 10000);
    }

    /** Hands an event to the main thread, unless it comes from a connection already given up. */
    private void on(BluetoothGatt g, Runnable r) {
        main.post(() -> {
            if (g == gatt) r.run();
        });
    }

    private final BluetoothGattCallback talk = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int status, int state) {
            on(g, () -> {
                if (status != BluetoothGatt.GATT_SUCCESS || state != BluetoothProfile.STATE_CONNECTED || !g.discoverServices()) lost();
            });
        }

        @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
            on(g, () -> {
                BluetoothGattService s = g.getService(id(0xFFD5)), t = g.getService(id(0xFFD0));
                out = s == null ? null : s.getCharacteristic(id(0xFFD9));
                if (out == null) {
                    lost();
                    return;
                }
                main.removeCallbacksAndMessages(null);
                listener.state(State.READY);
                // Its answers are welcome, but it works without them.
                BluetoothGattCharacteristic in = t == null ? null : t.getCharacteristic(id(0xFFD4));
                BluetoothGattDescriptor sub = in == null ? null : in.getDescriptor(id(0x2902));
                if (sub != null && g.setCharacteristicNotification(in, true)
                        && g.writeDescriptor(sub, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS) {
                    waitForAnswer();
                } else {
                    pump();
                }
            });
        }

        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            on(g, () -> {
                arrived();
                if (status == BluetoothGatt.GATT_SUCCESS && wantPower == null) send(Light.ASK);
                else pump();
            });
        }

        @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
            on(g, () -> {
                arrived();
                if (status == BluetoothGatt.GATT_SUCCESS) pump();
                else lost();
            });
        }

        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value) {
            on(g, () -> {
                Light.Answer a = Light.answer(value);
                if (a != null && wantPower == null) listener.shows(a.on, a.rgb);
            });
        }
    };

    private final Runnable silent = this::lost, next = this::pump;

    private void waitForAnswer() {
        busy = true;
        main.postDelayed(silent, 5000);
    }

    private void arrived() {
        busy = false;
        main.removeCallbacks(silent);
    }

    private void send(byte[] b) {
        if (gatt.writeCharacteristic(out, b, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == BluetoothStatusCodes.SUCCESS) waitForAnswer();
        else lost();
    }

    /** Sends the next thing that differs from what the strip was told. One at a time, so nothing queues up. */
    private void pump() {
        if (out == null || busy) return;
        main.removeCallbacks(next);
        if (wantPower != null && !wantPower.equals(sentPower)) {
            sentPower = wantPower;
            sentColor = -1;
            send(Light.power(wantPower));
        } else if (Boolean.TRUE.equals(wantPower) && wantColor >= 0 && wantColor != sentColor) {
            long wait = sentAt + GAP - SystemClock.elapsedRealtime();
            if (wait > 0) {
                main.postDelayed(next, wait);
                return;
            }
            sentAt = SystemClock.elapsedRealtime();
            sentColor = wantColor;
            send(Light.color(wantColor));
        } else if (leaving) {
            finish();
        }
    }
}
