package com.ivy.halo;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.util.Random;

/** Tells IVY Toolbox on the PC to let go of the strip, or to take it back, by calling out a few bytes over Bluetooth. */
@SuppressLint("MissingPermission") // Main asks before it uses this.
final class Signal {
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private BluetoothLeAdvertiser caller;
    private AdvertiseCallback call;

    Signal(Context c) {
        context = c;
    }

    /** Calls until `quiet`, which is when the strip is connected. */
    void take() {
        say(true);
    }

    void give() {
        say(false);
        main.postDelayed(this::quiet, 8000);
    }

    void quiet() {
        main.removeCallbacksAndMessages(null);
        if (caller != null) {
            try {
                caller.stopAdvertising(call);
            } catch (IllegalStateException e) {
                // Bluetooth was switched off meanwhile: it is quiet already.
            }
        }
        caller = null;
        call = null;
    }

    private void say(boolean phone) {
        quiet();
        BluetoothAdapter a = context.getSystemService(BluetoothManager.class).getAdapter();
        if (a == null || !a.isEnabled() || a.getBluetoothLeAdvertiser() == null) return;
        caller = a.getBluetoothLeAdvertiser();
        call = new AdvertiseCallback() {};
        AdvertiseSettings how = new AdvertiseSettings.Builder().setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH).setConnectable(false).setTimeout(0).build();
        // FFFF stands for "no company".
        AdvertiseData what = new AdvertiseData.Builder().addManufacturerData(0xFFFF, Light.signal(phone, new Random().nextInt(0x10000))).build();
        caller.startAdvertising(how, what, call);
    }
}
