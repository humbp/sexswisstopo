package org.hwyl.sexytopo.comms.distox;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import org.hwyl.sexytopo.SexyTopoConstants;
import org.hwyl.sexytopo.comms.BluetoothEventLogger;
import org.hwyl.sexytopo.control.DebugFileLog;
import org.hwyl.sexytopo.control.Log;

public class DistoXSocket {

    private static final String SOURCE = "distox-socket";

    private final BluetoothDevice bluetoothDevice;
    private final BluetoothSocket bluetoothSocket;
    private final InputStream inputStream;
    private final OutputStream outputStream;

    public DistoXSocket(BluetoothDevice device) throws Exception {
        bluetoothDevice = device;
        bluetoothSocket = connect();
        inputStream = bluetoothSocket.getInputStream();
        outputStream = bluetoothSocket.getOutputStream();
    }

    private BluetoothSocket connect() throws Exception {
        long startedAt = SystemClock.elapsedRealtime();
        DebugFileLog.write(
                SOURCE,
                "Connecting to "
                        + BluetoothEventLogger.describe(bluetoothDevice)
                        + ", "
                        + BluetoothEventLogger.describeBondState(bluetoothDevice));
        try {
            Log.device("Connecting...");
            BluetoothSocket bluetoothSocket =
                    bluetoothDevice.createInsecureRfcommSocketToServiceRecord(
                            SexyTopoConstants.DISTO_X_UUID);
            bluetoothSocket
                    .connect(); // blocks until connection is complete or fails with an exception
            DebugFileLog.write(SOURCE, "Connected after " + elapsedSince(startedAt) + " ms");
            return bluetoothSocket;
        } catch (Exception exception) {
            DebugFileLog.writeException(
                    SOURCE, "Connect failed after " + elapsedSince(startedAt) + " ms", exception);
            String message = exception.getMessage();
            if (message != null && message.contains("socket might closed or timeout")) {
                Log.device("Unable to create classic socket, trying fallback...");
                DebugFileLog.write(SOURCE, "Trying fallback socket on channel 1");
                try {
                    BluetoothSocket bluetoothSocket = createFallbackSocket();
                    bluetoothSocket.connect();
                    DebugFileLog.write(
                            SOURCE, "Fallback connected after " + elapsedSince(startedAt) + " ms");
                    return bluetoothSocket;
                } catch (Exception fallbackException) {
                    DebugFileLog.writeException(
                            SOURCE,
                            "Fallback failed after " + elapsedSince(startedAt) + " ms",
                            fallbackException);
                    throw fallbackException;
                }
            } else {
                throw (exception);
            }
        }
    }

    private static long elapsedSince(long startedAt) {
        return SystemClock.elapsedRealtime() - startedAt;
    }

    @SuppressWarnings("UnnecessaryLocalVariable")
    private BluetoothSocket createFallbackSocket() throws Exception {
        BluetoothSocket socket =
                (BluetoothSocket)
                        bluetoothDevice
                                .getClass()
                                .getMethod("createRfcommSocket", new Class[] {int.class})
                                .invoke(bluetoothDevice, 1);
        return socket;
    }

    public boolean isConnected() {
        return ((bluetoothSocket != null) && bluetoothSocket.isConnected());
    }

    public InputStream getInputStream() {
        return inputStream;
    }

    public OutputStream getOutputStream() {
        return outputStream;
    }

    public void close() throws IOException {
        DebugFileLog.write(SOURCE, "Closing socket");
        bluetoothSocket.close();
    }
}
