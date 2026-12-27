package org.hwyl.sexytopo.comms.ble;

import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import java.util.Map;
import no.nordicsemi.android.ble.BleManager;
import org.hwyl.sexytopo.control.DebugFileLog;

/**
 * See https://github.com/NordicSemiconductor/Android-BLE-Library for documentation for the library
 * we're using
 */
public abstract class SexyTopoBleManager extends BleManager {

    public SexyTopoBleManager(Context context) {
        super(context);
    }

    public abstract Map<Integer, Integer> getCustomCommands();

    public abstract boolean handleCustomCommand(Integer id);

    /** The library is quiet by default; for diagnosing connections we want all of it. */
    @Override
    public int getMinLogPriority() {
        return Log.VERBOSE;
    }

    @Override
    public void log(int priority, @NonNull String message) {
        DebugFileLog.write(describePriority(priority), "ble", message);
    }

    private static String describePriority(int priority) {
        switch (priority) {
            case Log.ERROR:
                return "E";
            case Log.WARN:
                return "W";
            case Log.INFO:
                return "I";
            case Log.DEBUG:
                return "D";
            default:
                return "V";
        }
    }
}
