package org.hwyl.sexytopo.control.sync;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;

/** What this tablet has been set to do in a two-tablet survey, and who it is linked to. */
public final class SyncPreferences {

    public static final String ROLE_KEY = "pref_sync_role";
    public static final String MASTER_KEY = "pref_sync_master";
    public static final String STATUS_KEY = "pref_sync_status";

    private static final String MASTER_ADDRESS_KEY = "pref_sync_master_address";
    private static final String MASTER_NAME_KEY = "pref_sync_master_name";
    private static final String LINKED_KEY = "pref_sync_linked";

    public enum Role {
        OFF,
        AUTO,
        MASTER,
        SLAVE;

        public static Role fromPreferenceValue(String value) {
            for (Role role : values()) {
                if (role.name().equalsIgnoreCase(value)) {
                    return role;
                }
            }
            return OFF;
        }
    }

    private SyncPreferences() {}

    private static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static Role getRole(Context context) {
        return Role.fromPreferenceValue(prefs(context).getString(ROLE_KEY, "off"));
    }

    public static String getMasterAddress(Context context) {
        return prefs(context).getString(MASTER_ADDRESS_KEY, "");
    }

    public static String getMasterName(Context context) {
        return prefs(context).getString(MASTER_NAME_KEY, "");
    }

    public static void setMaster(Context context, String address, String name) {
        prefs(context)
                .edit()
                .putString(MASTER_ADDRESS_KEY, address)
                .putString(MASTER_NAME_KEY, name)
                .apply();
    }

    /** Which survey on the master this tablet's survey has taken the place of; empty if none. */
    public static String getLinkedKey(Context context) {
        return prefs(context).getString(LINKED_KEY, "");
    }

    public static void setLinkedKey(Context context, String key) {
        prefs(context).edit().putString(LINKED_KEY, key).apply();
    }
}
