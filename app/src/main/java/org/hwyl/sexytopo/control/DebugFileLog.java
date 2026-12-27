package org.hwyl.sexytopo.control;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.hwyl.sexytopo.BuildConfig;

/**
 * A plain text log kept on the device for diagnosing problems, in particular Bluetooth connections
 * that drop or never start. Unlike the in-app logs it is never trimmed to a few hundred messages,
 * survives the app being closed or crashing, and records the detail the user doesn't need to see
 * (exception types, stack traces, raw packets, Bluetooth system events).
 *
 * <p>Two files are kept, the current one and the one before it, so the log never grows beyond about
 * twice the size limit. It can be shared as a zip from the System Log screen.
 *
 * <p>Writing never throws and never blocks the caller: lines are queued to a single background
 * thread. This class must not use the other loggers, as they write here.
 */
public final class DebugFileLog {

    private static final String DIRECTORY_NAME = "debuglog";
    private static final String CURRENT_FILE_NAME = "sexytopo-debug.log";
    private static final String PREVIOUS_FILE_NAME = "sexytopo-debug.1.log";
    private static final String SHARE_DIRECTORY_NAME = "share";
    private static final String SHARE_FILE_NAME = "sexytopo-debug-log.zip";
    private static final String FILE_PROVIDER_AUTHORITY =
            BuildConfig.APPLICATION_ID + ".fileprovider";
    private static final long DEFAULT_MAX_FILE_BYTES = 1_000_000;
    private static final long FLUSH_WAIT_SECONDS = 3;

    private static final ExecutorService EXECUTOR =
            Executors.newSingleThreadExecutor(
                    runnable -> {
                        Thread thread = new Thread(runnable, "debug-file-log");
                        thread.setDaemon(true);
                        return thread;
                    });

    // Everything below is only touched from the executor thread, apart from the initialise
    // methods, which hand over to it.
    private static final SimpleDateFormat TIMESTAMP_FORMAT =
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);

    private static File directory = null;
    private static File currentFile = null;
    private static File previousFile = null;
    private static OutputStream currentStream = null;
    private static long currentSize = 0;
    private static long maxFileBytes = DEFAULT_MAX_FILE_BYTES;
    private static String sessionHeader = "";

    private DebugFileLog() {}

    /** Call once as the app starts. Later calls do nothing. */
    public static void initialise(Context context) {
        File logDirectory = new File(context.getApplicationContext().getFilesDir(), DIRECTORY_NAME);
        initialise(logDirectory, DEFAULT_MAX_FILE_BYTES, describeApp());
    }

    static void initialise(File logDirectory, long maxBytesPerFile, String header) {
        EXECUTOR.execute(
                () -> {
                    if (directory != null) {
                        return;
                    }
                    directory = logDirectory;
                    maxFileBytes = maxBytesPerFile;
                    sessionHeader = header;
                    directory.mkdirs();
                    currentFile = new File(directory, CURRENT_FILE_NAME);
                    previousFile = new File(directory, PREVIOUS_FILE_NAME);
                    currentSize = currentFile.length();
                    appendNow("\n=== New session ===\n" + sessionHeader);
                });
    }

    /** Writes one line. Level is a single letter: V, D, I, W or E. */
    public static void write(String level, String source, String message) {
        final long now = System.currentTimeMillis();
        final String threadName = Thread.currentThread().getName();
        try {
            EXECUTOR.execute(
                    () ->
                            appendNow(
                                    formatLine(
                                                    now,
                                                    level,
                                                    threadName,
                                                    source,
                                                    String.valueOf(message))
                                            + "\n"));
        } catch (Exception ignored) {
            // the log must never be the cause of a problem
        }
    }

    public static void write(String source, String message) {
        write("I", source, message);
    }

    public static void writeException(String source, String message, Throwable throwable) {
        StringWriter stackTrace = new StringWriter();
        if (throwable != null) {
            throwable.printStackTrace(new PrintWriter(stackTrace));
        }
        write("E", source, message + " - " + throwable + "\n" + stackTrace);
    }

    /** Lower-case hex, space separated, for dumping raw packets. */
    public static String hex(byte[] bytes) {
        if (bytes == null) {
            return "null";
        }
        StringBuilder builder = new StringBuilder(bytes.length * 3);
        for (int i = 0; i < bytes.length; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(String.format(Locale.US, "%02x", bytes[i] & 0xff));
        }
        return builder.toString();
    }

    /**
     * Builds a zip of the log files in the cache and returns a URI that other apps can be given.
     * Waits briefly for queued lines to reach the files first. Don't call from the main thread.
     */
    public static Uri buildShareUri(Context context) throws Exception {
        flush();

        File shareDirectory = new File(context.getCacheDir(), SHARE_DIRECTORY_NAME);
        shareDirectory.mkdirs();
        File zipFile = new File(shareDirectory, SHARE_FILE_NAME);

        File logDirectory = new File(context.getFilesDir(), DIRECTORY_NAME);
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(zipFile))) {
            addToZip(zip, new File(logDirectory, PREVIOUS_FILE_NAME));
            addToZip(zip, new File(logDirectory, CURRENT_FILE_NAME));
        }
        return FileProvider.getUriForFile(context, FILE_PROVIDER_AUTHORITY, zipFile);
    }

    /** Waits briefly for lines already queued to reach the files. */
    static void flush() throws Exception {
        EXECUTOR.submit(() -> {}).get(FLUSH_WAIT_SECONDS, TimeUnit.SECONDS);
    }

    /** Lets a test start again with a different directory. */
    static void resetForTesting() throws Exception {
        EXECUTOR.submit(
                        () -> {
                            closeQuietly();
                            directory = null;
                        })
                .get(FLUSH_WAIT_SECONDS, TimeUnit.SECONDS);
    }

    private static void addToZip(ZipOutputStream zip, File file) throws IOException {
        if (!file.exists()) {
            return;
        }
        zip.putNextEntry(new ZipEntry(file.getName()));
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) > 0) {
                zip.write(buffer, 0, count);
            }
        }
        zip.closeEntry();
    }

    static String formatLine(
            long timestamp, String level, String threadName, String source, String message) {
        return TIMESTAMP_FORMAT.format(new Date(timestamp))
                + " "
                + level
                + " ["
                + threadName
                + "] "
                + source
                + ": "
                + message;
    }

    private static String describeApp() {
        return "SexyTopo "
                + BuildConfig.VERSION_NAME
                + " (code "
                + BuildConfig.VERSION_CODE
                + ")\n"
                + "Android "
                + Build.VERSION.RELEASE
                + " (API "
                + Build.VERSION.SDK_INT
                + "), "
                + Build.MANUFACTURER
                + " "
                + Build.MODEL
                + " ("
                + Build.DEVICE
                + ")\n";
    }

    private static void appendNow(String text) {
        if (directory == null) {
            return;
        }
        try {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            if (currentStream != null && currentSize + bytes.length > maxFileBytes) {
                rotate();
            }
            if (currentStream == null) {
                currentStream = new FileOutputStream(currentFile, true);
            }
            currentStream.write(bytes);
            currentStream.flush();
            currentSize += bytes.length;
        } catch (Exception exception) {
            closeQuietly();
        }
    }

    private static void rotate() throws IOException {
        closeQuietly();
        previousFile.delete();
        currentFile.renameTo(previousFile);
        currentSize = 0;
        currentStream = new FileOutputStream(currentFile, false);
        byte[] header =
                ("=== Log continued ===\n" + sessionHeader).getBytes(StandardCharsets.UTF_8);
        currentStream.write(header);
        currentSize += header.length;
    }

    private static void closeQuietly() {
        try {
            if (currentStream != null) {
                currentStream.close();
            }
        } catch (IOException ignored) {
            // nothing useful to do
        }
        currentStream = null;
    }
}
