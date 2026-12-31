package org.hwyl.sexytopo.control.map;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gets the answer of the height service, or the copy kept on the device from an earlier time. The
 * work is done off the main thread, and the internet is used only if allowed.
 */
public class TerrainLoader {

    /** Told, on the loading thread, how a request came out. */
    public interface Listener {
        void onLoaded(String address, String answer);

        void onMissing(String address);

        void onFailed(String address, String reason);
    }

    private static final int TIMEOUT_MILLIS = 20_000;

    private final File cacheDirectory;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public TerrainLoader(File cacheDirectory) {
        this.cacheDirectory = cacheDirectory;
    }

    public void load(String address, boolean mayUseInternet, Listener listener) {
        executor.execute(() -> run(address, mayUseInternet, listener));
    }

    private void run(String address, boolean mayUseInternet, Listener listener) {
        File file = new File(cacheDirectory, Integer.toHexString(address.hashCode()) + ".json");
        try {
            if (file.exists()) {
                listener.onLoaded(address, read(file));
                return;
            }
            if (!mayUseInternet) {
                listener.onMissing(address);
                return;
            }
            String answer = download(address);
            if (cacheDirectory.isDirectory() || cacheDirectory.mkdirs()) {
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(answer.getBytes(StandardCharsets.UTF_8));
                }
            }
            listener.onLoaded(address, answer);
        } catch (IOException exception) {
            listener.onFailed(address, String.valueOf(exception.getMessage()));
        }
    }

    private String download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + status);
            }
            try (InputStream in = connection.getInputStream()) {
                return readAll(in);
            }
        } finally {
            connection.disconnect();
        }
    }

    private String read(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            return readAll(in);
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        int count;
        while ((count = in.read(buffer)) != -1) {
            out.write(buffer, 0, count);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
