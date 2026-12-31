package org.hwyl.sexytopo.control.map;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gets the image of a map from the swisstopo map service, or from the copy kept on the device from
 * an earlier time, so that a cave that has been shown once can be shown again underground. The work
 * is done off the main thread.
 */
public class MapLoader {

    /** Told, on the loading thread, how a request came out. */
    public interface Listener {
        void onLoaded(MapExtent extent, Bitmap bitmap);

        /** There is no copy on the device, and the internet was not to be used. */
        void onMissing(MapExtent extent);

        void onFailed(MapExtent extent, String reason);
    }

    private static final int TIMEOUT_MILLIS = 20_000;

    private final File cacheDirectory;
    private final ExecutorService executor;

    public MapLoader(File cacheDirectory) {
        this(cacheDirectory, 1);
    }

    public MapLoader(File cacheDirectory, int threads) {
        this.cacheDirectory = cacheDirectory;
        this.executor = Executors.newFixedThreadPool(threads);
    }

    /**
     * Gets the map of an extent. The internet is used only if allowed, which is for the person to
     * say, as it costs data and may not be there underground.
     */
    public void load(MapExtent extent, boolean mayUseInternet, Listener listener) {
        load(extent, 0, mayUseInternet, listener);
    }

    /** As above, for an image with a fixed number of pixels along its sides, such as a tile. */
    public void load(MapExtent extent, int pixels, boolean mayUseInternet, Listener listener) {
        executor.execute(() -> run(extent, pixels, mayUseInternet, listener));
    }

    private void run(MapExtent extent, int pixels, boolean mayUseInternet, Listener listener) {
        File file =
                new File(cacheDirectory, extent.key() + (pixels > 0 ? "_" + pixels : "") + ".png");
        if (file.exists()) {
            Bitmap cached = decode(file);
            if (cached != null) {
                listener.onLoaded(extent, cached);
                return;
            }
            file.delete();
        }

        if (!mayUseInternet) {
            listener.onMissing(extent);
            return;
        }

        String reason = "";
        for (String layer : SwissMapService.LAYERS) {
            try {
                download(SwissMapService.imageUrl(layer, extent, pixels), file);
                Bitmap downloaded = decode(file);
                if (downloaded != null) {
                    listener.onLoaded(extent, downloaded);
                    return;
                }
                reason = layer + ": not an image";
            } catch (IOException exception) {
                reason = layer + ": " + exception.getMessage();
            }
            file.delete();
        }
        listener.onFailed(extent, reason);
    }

    private void download(String address, File file) throws IOException {
        if (!cacheDirectory.isDirectory() && !cacheDirectory.mkdirs()) {
            throw new IOException("no place to keep the map");
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            int status = connection.getResponseCode();
            if (status < 200 || status > 299) {
                throw new IOException("HTTP " + status);
            }
            String type = connection.getContentType();
            if (type == null || !type.startsWith("image/")) {
                throw new IOException("answer was " + type);
            }
            try (InputStream in = connection.getInputStream();
                    FileOutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[16 * 1024];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                }
            }
        } finally {
            connection.disconnect();
        }
    }

    private Bitmap decode(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }
}
