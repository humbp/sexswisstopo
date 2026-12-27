package org.hwyl.sexytopo.comms;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;
import android.os.PowerManager;
import androidx.core.content.ContextCompat;
import androidx.core.content.IntentCompat;
import java.util.Set;
import org.hwyl.sexytopo.control.DebugFileLog;

/**
 * Records what the Android Bluetooth stack is doing, as seen from outside any one connection: the
 * adapter being switched on and off, links coming up and going down, pairing changes. Many
 * connection problems start here (Bluetooth switched off, battery saver, a bond lost) and leave no
 * trace in the instrument's own logging. All output goes to the debug file log.
 */
public final class BluetoothEventLogger {

    private static final String SOURCE = "bluetooth";

    /** Not a public constant on older platforms, but the system sends it with ACL disconnects. */
    private static final String EXTRA_REASON = "android.bluetooth.device.extra.REASON";

    private static boolean registered = false;

    private static final BroadcastReceiver RECEIVER =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    try {
                        DebugFileLog.write(SOURCE, describeEvent(intent));
                    } catch (Exception exception) {
                        DebugFileLog.writeException(SOURCE, "Error describing event", exception);
                    }
                }
            };

    private BluetoothEventLogger() {}

    /** Call once as the app starts. Later calls do nothing. */
    public static synchronized void register(Context context) {
        if (registered) {
            return;
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECT_REQUESTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        try {
            ContextCompat.registerReceiver(
                    context.getApplicationContext(),
                    RECEIVER,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED);
            registered = true;
        } catch (Exception exception) {
            DebugFileLog.writeException(SOURCE, "Could not register for events", exception);
        }
    }

    /**
     * Writes the things most likely to explain a failed connection: adapter state, permissions,
     * power saving, and which devices are paired. Call when a connection is about to be attempted.
     */
    public static void logSnapshot(Context context, String reason) {
        try {
            StringBuilder builder = new StringBuilder("Snapshot (" + reason + ")");
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                builder.append("\n  no Bluetooth adapter");
            } else {
                builder.append("\n  adapter: ").append(describeAdapterState(adapter.getState()));
            }
            builder.append("\n  permissions: ").append(describePermissions(context));
            builder.append("\n  location services: ").append(describeLocationServices(context));
            builder.append("\n  power: ").append(describePower(context));
            builder.append("\n  paired devices: ").append(describePairedDevices(adapter));
            DebugFileLog.write(SOURCE, builder.toString());
        } catch (Exception exception) {
            DebugFileLog.writeException(SOURCE, "Could not take snapshot", exception);
        }
    }

    /** Name and address of a device, without ever throwing if we lack permission to ask. */
    public static String describe(BluetoothDevice device) {
        if (device == null) {
            return "null device";
        }
        String name;
        try {
            name = device.getName();
        } catch (SecurityException exception) {
            name = "name unavailable (no permission)";
        }
        return name + " [" + device.getAddress() + "]";
    }

    private static String bondStateName(int bondState) {
        switch (bondState) {
            case BluetoothDevice.BOND_NONE:
                return "not paired";
            case BluetoothDevice.BOND_BONDING:
                return "pairing";
            case BluetoothDevice.BOND_BONDED:
                return "paired";
            default:
                return "bond state " + bondState;
        }
    }

    public static String describeBondState(BluetoothDevice device) {
        try {
            return bondStateName(device.getBondState());
        } catch (SecurityException exception) {
            return "bond state unavailable (no permission)";
        }
    }

    private static String describeEvent(Intent intent) {
        String action = String.valueOf(intent.getAction());
        BluetoothDevice device =
                IntentCompat.getParcelableExtra(
                        intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);

        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
            int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
            int previous = intent.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_STATE, -1);
            return "Adapter "
                    + describeAdapterState(previous)
                    + " -> "
                    + describeAdapterState(state);

        } else if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action)) {
            int state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1);
            int previous = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, -1);
            return describe(device)
                    + ": "
                    + bondStateName(previous)
                    + " -> "
                    + bondStateName(state);

        } else if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)) {
            return describe(device) + ": link connected";

        } else if (BluetoothDevice.ACTION_ACL_DISCONNECT_REQUESTED.equals(action)) {
            return describe(device) + ": link disconnect requested";

        } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
            int reason = intent.getIntExtra(EXTRA_REASON, -1);
            String reasonText = reason == -1 ? "" : " (reason code " + reason + ")";
            return describe(device) + ": link disconnected" + reasonText;
        }
        return action;
    }

    private static String describeAdapterState(int state) {
        switch (state) {
            case BluetoothAdapter.STATE_OFF:
                return "off";
            case BluetoothAdapter.STATE_TURNING_ON:
                return "turning on";
            case BluetoothAdapter.STATE_ON:
                return "on";
            case BluetoothAdapter.STATE_TURNING_OFF:
                return "turning off";
            default:
                return "state " + state;
        }
    }

    private static String describePermissions(Context context) {
        StringBuilder builder = new StringBuilder();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.append(describePermission(context, Manifest.permission.BLUETOOTH_CONNECT));
            builder.append(", ");
            builder.append(describePermission(context, Manifest.permission.BLUETOOTH_SCAN));
            builder.append(", ");
        }
        builder.append(describePermission(context, Manifest.permission.ACCESS_FINE_LOCATION));
        return builder.toString();
    }

    private static String describePermission(Context context, String permission) {
        boolean granted =
                ContextCompat.checkSelfPermission(context, permission)
                        == PackageManager.PERMISSION_GRANTED;
        return permission.substring(permission.lastIndexOf('.') + 1)
                + (granted ? " granted" : " DENIED");
    }

    private static String describeLocationServices(Context context) {
        LocationManager locationManager =
                (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) {
            return "unknown";
        }
        boolean enabled =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                        ? locationManager.isLocationEnabled()
                        : locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        return enabled ? "on" : "OFF";
    }

    private static String describePower(Context context) {
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (powerManager == null) {
            return "unknown";
        }
        boolean ignoringOptimisations =
                powerManager.isIgnoringBatteryOptimizations(context.getPackageName());
        return "battery saver "
                + (powerManager.isPowerSaveMode() ? "ON" : "off")
                + ", app battery optimisation "
                + (ignoringOptimisations ? "off" : "ON");
    }

    private static String describePairedDevices(BluetoothAdapter adapter) {
        if (adapter == null) {
            return "none";
        }
        try {
            Set<BluetoothDevice> paired = adapter.getBondedDevices();
            if (paired == null || paired.isEmpty()) {
                return "none";
            }
            StringBuilder builder = new StringBuilder();
            for (BluetoothDevice device : paired) {
                builder.append("\n    ")
                        .append(describe(device))
                        .append(", type ")
                        .append(device.getType());
            }
            return builder.toString();
        } catch (SecurityException exception) {
            return "unavailable (no permission)";
        }
    }
}
