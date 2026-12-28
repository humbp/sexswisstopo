package org.hwyl.sexytopo.control.stats;

import android.content.res.Resources;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A private tally of which buttons, tools and screens are used and for how long, kept on this
 * tablet only, to show where the app could be made quicker to use. Nothing about the survey or the
 * drawing is recorded, and nothing leaves the tablet unless the user shares the export.
 */
public final class UsageStats {

    /** What has been recorded for one key. */
    public static final class Entry {
        private final String key;
        private long count;
        private long millis;
        private long lastUsed;

        Entry(String key) {
            this.key = key;
        }

        public String getKey() {
            return key;
        }

        public long getCount() {
            return count;
        }

        public long getMillis() {
            return millis;
        }

        public long getLastUsed() {
            return lastUsed;
        }
    }

    private static final String FILE_NAME = "usage_stats.json";
    private static final String COUNT_TAG = "count";
    private static final String MILLIS_TAG = "millis";
    private static final String LAST_USED_TAG = "last";
    private static final long REPEAT_WINDOW_MS = 100;

    private static UsageStats instance;

    private final File file;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private String lastMenuKey = "";
    private long lastMenuTime = 0;

    public UsageStats(File file) {
        this.file = file;
        load();
    }

    public static synchronized void initialise(File directory) {
        instance = new UsageStats(new File(directory, FILE_NAME));
    }

    /** The tally in use, or null before the app has started. */
    public static synchronized UsageStats get() {
        return instance;
    }

    /** Count one use of something, unless the user has switched the statistics off. */
    public static void record(String key) {
        UsageStats stats = get();
        if (stats != null && GeneralPreferences.isUsageStatsEnabled()) {
            stats.add(key, 1, 0, System.currentTimeMillis());
        }
    }

    /** Add time spent on something, unless the user has switched the statistics off. */
    public static void recordTime(String key, long millis) {
        UsageStats stats = get();
        if (stats != null && millis > 0 && GeneralPreferences.isUsageStatsEnabled()) {
            stats.add(key, 0, millis, System.currentTimeMillis());
        }
    }

    /** Count a use of a button or menu item, named as it is in the layout files. */
    public static void recordControl(String prefix, Resources resources, int id) {
        String name = nameOf(resources, id);
        if (name != null) {
            record(prefix + ":" + name);
        }
    }

    /**
     * As above for a menu item, which can come to more than one handler as it is passed up, so the
     * same item twice in a moment counts once.
     */
    public static void recordMenu(Resources resources, int id) {
        UsageStats stats = get();
        String name = nameOf(resources, id);
        if (stats == null || name == null) {
            return;
        }
        long now = System.currentTimeMillis();
        synchronized (stats) {
            boolean repeat =
                    name.equals(stats.lastMenuKey) && now - stats.lastMenuTime < REPEAT_WINDOW_MS;
            stats.lastMenuKey = name;
            stats.lastMenuTime = now;
            if (repeat) {
                return;
            }
        }
        record("menu:" + name);
    }

    private static String nameOf(Resources resources, int id) {
        try {
            return resources.getResourceEntryName(id);
        } catch (Resources.NotFoundException e) {
            return null;
        }
    }

    synchronized void add(String key, long count, long millis, long now) {
        Entry entry = entries.get(key);
        if (entry == null) {
            entry = new Entry(key);
            entries.put(key, entry);
        }
        entry.count += count;
        entry.millis += millis;
        entry.lastUsed = now;
    }

    /** The entries, the most used first. */
    public synchronized List<Entry> getEntries() {
        List<Entry> sorted = new ArrayList<>(entries.values());
        Collections.sort(sorted, Comparator.comparingLong(Entry::getCount).reversed());
        return sorted;
    }

    public synchronized void reset() {
        entries.clear();
        flush();
    }

    /** The tally as a table to open in a spreadsheet: key, uses, seconds and last use. */
    public synchronized String toCsv() {
        StringBuilder builder = new StringBuilder("key,uses,seconds,last_used\n");
        for (Entry entry : getEntries()) {
            builder.append(entry.key)
                    .append(',')
                    .append(entry.count)
                    .append(',')
                    .append(String.format(Locale.ROOT, "%.1f", entry.millis / 1000.0))
                    .append(',')
                    .append(entry.lastUsed)
                    .append('\n');
        }
        return builder.toString();
    }

    public synchronized void flush() {
        try {
            JSONObject json = new JSONObject();
            for (Entry entry : entries.values()) {
                JSONObject object = new JSONObject();
                object.put(COUNT_TAG, entry.count);
                object.put(MILLIS_TAG, entry.millis);
                object.put(LAST_USED_TAG, entry.lastUsed);
                json.put(entry.key, object);
            }
            Files.write(file.toPath(), json.toString().getBytes(StandardCharsets.UTF_8));
        } catch (JSONException | IOException e) {
            // the tally is a convenience; losing a save does no harm
        }
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        try {
            String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            JSONObject json = new JSONObject(text);
            Iterator<String> keys = json.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                JSONObject object = json.getJSONObject(key);
                Entry entry = new Entry(key);
                entry.count = object.optLong(COUNT_TAG, 0);
                entry.millis = object.optLong(MILLIS_TAG, 0);
                entry.lastUsed = object.optLong(LAST_USED_TAG, 0);
                entries.put(key, entry);
            }
        } catch (JSONException | IOException e) {
            entries.clear(); // an unreadable tally is started afresh
        }
    }
}
