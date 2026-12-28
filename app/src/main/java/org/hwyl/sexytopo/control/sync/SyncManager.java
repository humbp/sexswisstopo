package org.hwyl.sexytopo.control.sync;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import androidx.core.content.ContextCompat;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.hwyl.sexytopo.BuildConfig;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.comms.InstrumentType;
import org.hwyl.sexytopo.control.Log;
import org.hwyl.sexytopo.control.SexyTopo;
import org.hwyl.sexytopo.control.SurveyManager;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.hwyl.sexytopo.control.sketch.CustomSymbolLibrary;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Keeps this tablet linked over Bluetooth to the other tablet of a two-tablet survey, and sends it
 * the survey whenever it has changed. The master waits for the slave to call; the slave keeps
 * trying to call the master it was set to. Messages are whole snapshots of the survey (see
 * SurveySnapshot), so a link that drops loses nothing: the next one catches up.
 */
public final class SyncManager {

    public static final UUID SERVICE_UUID = UUID.fromString("5c0f3f1e-6c0a-4b0e-9b8e-7a2b1f6d4e11");

    private static final String SERVICE_NAME = "SexyTopoSync";
    private static final long SEND_DELAY_MS = 1500;
    private static final long CHECK_INTERVAL_MS = 15000;
    private static final long RETRY_DELAY_MS = 5000;

    public enum State {
        OFF,
        WAITING,
        CONNECTING,
        LINKED,
        PROBLEM
    }

    public interface Listener {
        void onSyncStateChanged(State state, String detail);
    }

    private static SyncManager instance;

    private final Context context;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private volatile SyncPreferences.Role role = SyncPreferences.Role.OFF;
    private volatile boolean running = false;
    private Thread worker;
    private volatile Closeable waiting;
    private volatile BluetoothSocket link;
    private volatile OutputStream out;
    private volatile State state = State.OFF;
    private volatile String detail = "";

    // main thread only
    private String lastSent = null;
    private boolean applyingReceived = false;

    private final Runnable sendRunnable = this::sendIfChanged;
    private final Runnable checkRunnable =
            new Runnable() {
                @Override
                public void run() {
                    if (state == State.LINKED) {
                        sendIfChanged();
                        mainHandler.postDelayed(this, CHECK_INTERVAL_MS);
                    }
                }
            };

    private SyncManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public static synchronized SyncManager getInstance(Context context) {
        if (instance == null) {
            instance = new SyncManager(context);
        }
        return instance;
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public State getState() {
        return state;
    }

    public String getDetail() {
        return detail;
    }

    /** Begin as set in the preferences, ending whatever was going before. */
    @SuppressLint("MissingPermission")
    public synchronized void start() {
        stop();
        SyncPreferences.Role setting = SyncPreferences.getRole(context);
        if (setting == SyncPreferences.Role.OFF) {
            role = setting;
            setState(State.OFF, "");
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            setState(State.PROBLEM, context.getString(R.string.sync_problem_bluetooth_off));
            return;
        }
        if (!hasBluetoothPermission()) {
            setState(State.PROBLEM, context.getString(R.string.sync_problem_permission));
            return;
        }
        role = setting;
        if (setting == SyncPreferences.Role.AUTO) {
            // the tablet with the instrument takes the readings, so it is the master
            role =
                    hasInstrument(adapter)
                            ? SyncPreferences.Role.MASTER
                            : SyncPreferences.Role.SLAVE;
        }
        running = true;
        lastSent = null;
        worker =
                new Thread(
                        () -> {
                            if (role == SyncPreferences.Role.MASTER) {
                                runMaster(adapter);
                            } else {
                                runSlave(adapter);
                            }
                        },
                        "sexytopo-sync");
        worker.setDaemon(true);
        worker.start();
    }

    public synchronized void stop() {
        running = false;
        mainHandler.removeCallbacks(sendRunnable);
        mainHandler.removeCallbacks(checkRunnable);
        close(waiting);
        close(link);
        worker = null;
        setState(State.OFF, "");
    }

    /** To be called whenever the survey or its sketches may have changed here. */
    public void notifyLocalChange() {
        if (!running) {
            return;
        }
        mainHandler.post(
                () -> {
                    if (!applyingReceived && state == State.LINKED) {
                        mainHandler.removeCallbacks(sendRunnable);
                        mainHandler.postDelayed(sendRunnable, SEND_DELAY_MS);
                    }
                });
    }

    /** The role in use: the one chosen, or for automatic the one it came to. */
    public SyncPreferences.Role getActiveRole() {
        return role;
    }

    /** Whether this tablet has been paired with a survey instrument. */
    @SuppressLint("MissingPermission")
    private boolean hasInstrument(BluetoothAdapter adapter) {
        String remembered = GeneralPreferences.getRememberedDeviceAddress();
        if (remembered != null && !remembered.isEmpty()) {
            return true;
        }
        try {
            for (BluetoothDevice device : adapter.getBondedDevices()) {
                InstrumentType type = InstrumentType.byDevice(device);
                if (type != InstrumentType.OTHER && type != InstrumentType.NONE) {
                    return true;
                }
            }
        } catch (SecurityException e) {
            return false;
        }
        return false;
    }

    private boolean hasBluetoothPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void runMaster(BluetoothAdapter adapter) {
        while (running) {
            BluetoothServerSocket server = null;
            try {
                setState(State.WAITING, "");
                server = adapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID);
                waiting = server;
                BluetoothSocket accepted = server.accept();
                close(server);
                waiting = null;
                talk(accepted);
            } catch (IOException | SecurityException e) {
                if (running) {
                    setState(State.WAITING, String.valueOf(e.getMessage()));
                    pause();
                }
            } finally {
                close(server);
                waiting = null;
            }
        }
    }

    @SuppressLint("MissingPermission")
    private void runSlave(BluetoothAdapter adapter) {
        while (running) {
            String address = SyncPreferences.getMasterAddress(context);
            if (address.isEmpty()) {
                setState(State.PROBLEM, context.getString(R.string.sync_problem_no_master));
                pause();
                continue;
            }
            BluetoothSocket client = null;
            try {
                setState(State.CONNECTING, SyncPreferences.getMasterName(context));
                BluetoothDevice device = adapter.getRemoteDevice(address);
                adapter.cancelDiscovery();
                client = device.createRfcommSocketToServiceRecord(SERVICE_UUID);
                waiting = client;
                client.connect();
                waiting = null;
                talk(client);
            } catch (IOException | IllegalArgumentException | SecurityException e) {
                if (running) {
                    setState(State.CONNECTING, String.valueOf(e.getMessage()));
                }
            } finally {
                close(client);
                waiting = null;
            }
            if (running) {
                pause();
            }
        }
    }

    private void talk(BluetoothSocket socket) throws IOException {
        InputStream in = socket.getInputStream();
        OutputStream stream = socket.getOutputStream();
        link = socket;
        out = stream;
        lastSent = null;
        setState(State.LINKED, nameOf(socket));
        mainHandler.post(this::sendIfChanged);
        mainHandler.postDelayed(checkRunnable, CHECK_INTERVAL_MS);
        try {
            String message;
            while (running && (message = SyncFraming.read(in)) != null) {
                final String received = message;
                mainHandler.post(() -> receive(received));
            }
        } finally {
            out = null;
            link = null;
            close(socket);
            mainHandler.removeCallbacks(checkRunnable);
        }
    }

    @SuppressLint("MissingPermission")
    private String nameOf(BluetoothSocket socket) {
        try {
            String name = socket.getRemoteDevice().getName();
            return name == null ? "" : name;
        } catch (SecurityException e) {
            return "";
        }
    }

    private void pause() {
        try {
            Thread.sleep(RETRY_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void close(Closeable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (IOException ignored) {
            // nothing more can be done with it
        }
    }

    private void setState(State newState, String newDetail) {
        boolean wasLinked = state == State.LINKED;
        state = newState;
        detail = newDetail;
        mainHandler.post(
                () -> {
                    for (Listener listener : listeners) {
                        listener.onSyncStateChanged(newState, newDetail);
                    }
                    if (newState == State.LINKED && !wasLinked) {
                        SexyTopo.showToast(R.string.sync_toast_linked, newDetail);
                    } else if (newState != State.LINKED && wasLinked && running) {
                        SexyTopo.showToast(R.string.sync_toast_lost);
                    }
                });
    }

    /** Send the survey to the other tablet, unless it is what was sent last. Main thread. */
    private void sendIfChanged() {
        final OutputStream stream = out;
        if (stream == null) {
            return;
        }
        try {
            Survey survey = SurveyManager.getCurrentSurvey();
            String message =
                    SurveySnapshot.assemble(
                            survey,
                            role == SyncPreferences.Role.MASTER,
                            CustomSymbolLibrary.load(),
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE);
            if (message.equals(lastSent)) {
                return;
            }
            lastSent = message;
            writer.execute(
                    () -> {
                        try {
                            synchronized (stream) {
                                SyncFraming.write(stream, message);
                            }
                        } catch (IOException e) {
                            close(link);
                        }
                    });
        } catch (Exception e) {
            Log.e(e);
        }
    }

    /** Take in a message from the other tablet. Main thread. */
    private void receive(String message) {
        Survey local = SurveyManager.getCurrentSurvey();
        try {
            if (SurveySnapshot.getFormat(message) != SurveySnapshot.FORMAT) {
                setState(State.PROBLEM, context.getString(R.string.sync_problem_version));
                return;
            }
            boolean fromMaster = SurveySnapshot.isFromMaster(message);
            if (fromMaster == (role == SyncPreferences.Role.MASTER)) {
                setState(State.PROBLEM, context.getString(R.string.sync_problem_roles));
                return;
            }

            boolean adopt = false;
            if (role == SyncPreferences.Role.SLAVE) {
                String key = local.getName() + "|" + SurveySnapshot.getSurveyName(message);
                if (!key.equals(SyncPreferences.getLinkedKey(context))) {
                    if (!isBlank(local)) {
                        setState(State.PROBLEM, context.getString(R.string.sync_problem_not_empty));
                        return;
                    }
                    adopt = true;
                    SyncPreferences.setLinkedKey(context, key);
                }
            }

            applyingReceived = true;
            boolean changed = SurveySnapshot.apply(local, message, adopt);
            CustomSymbolLibrary.mergeIn(SurveySnapshot.getSymbols(message));
            if (changed) {
                SurveyManager manager = SurveyManager.getInstance(context);
                manager.broadcastSurveyUpdated();
                manager.autosave();
            }
        } catch (Exception e) {
            Log.e(e);
        } finally {
            applyingReceived = false;
        }
        // what was merged in may be something the other tablet has not got
        mainHandler.removeCallbacks(sendRunnable);
        mainHandler.postDelayed(sendRunnable, SEND_DELAY_MS);
    }

    private static boolean isBlank(Survey survey) {
        return survey.getAllStations().size() <= 1
                && isBlank(survey.getPlanSketch())
                && isBlank(survey.getElevationSketch());
    }

    private static boolean isBlank(Sketch sketch) {
        return sketch.getLineDetails().isEmpty()
                && sketch.getAreaDetails().isEmpty()
                && sketch.getSymbolDetails().isEmpty()
                && sketch.getTextDetails().isEmpty()
                && sketch.getCrossSectionDetails().isEmpty();
    }
}
