package org.hwyl.sexytopo.control.activity;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.ArrayList;
import java.util.List;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.hwyl.sexytopo.control.stats.UsageStats;
import org.hwyl.sexytopo.control.survey.amalgamation.LegAmalgamationAlgorithm;
import org.hwyl.sexytopo.control.sync.SyncManager;
import org.hwyl.sexytopo.control.sync.SyncPreferences;
import org.hwyl.sexytopo.model.survey.Licence;

public class SettingsActivity extends SexyTopoActivity
        implements PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    private SharedPreferences.OnSharedPreferenceChangeListener prefListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        setupMaterialToolbar();
        applyEdgeToEdgeInsets(R.id.rootLayout, true, true);

        // Always start fresh at the main settings page when activity is created
        // Clear any saved fragment state and back stack
        getSupportFragmentManager()
                .popBackStackImmediate(
                        null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.settingsFragment, new MainSettingsFragment())
                .commitNow();

        getSupportFragmentManager()
                .addOnBackStackChangedListener(
                        () -> {
                            boolean isAtRoot =
                                    getSupportFragmentManager().getBackStackEntryCount() == 0;
                            if (isAtRoot) {
                                setTitle(R.string.title_activity_settings);
                            }
                            if (getSupportActionBar() != null) {
                                getSupportActionBar().setDisplayHomeAsUpEnabled(!isAtRoot);
                            }
                        });

        prefListener =
                (prefs, key) -> {
                    if ("pref_theme".equals(key)) {
                        setTheme();
                    }
                };
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
                getSupportFragmentManager().popBackStack();
                return true;
            }
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onResume() {
        super.onResume();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        prefs.registerOnSharedPreferenceChangeListener(prefListener);
    }

    @Override
    protected void onPause() {
        super.onPause();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener);
    }

    @Override
    public boolean onPreferenceStartFragment(
            @NonNull PreferenceFragmentCompat caller, @NonNull Preference pref) {
        String fragmentClassName = pref.getFragment();
        if (fragmentClassName == null) {
            return false;
        }

        Fragment fragment =
                getSupportFragmentManager()
                        .getFragmentFactory()
                        .instantiate(getClassLoader(), fragmentClassName);
        fragment.setArguments(pref.getExtras());

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.settingsFragment, fragment)
                .addToBackStack(null)
                .commit();

        setTitle(pref.getTitle());
        return true;
    }

    public static class MainSettingsFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_main, rootKey);
        }
    }

    public static class GeneralFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_general, rootKey);
        }
    }

    public static class SketchingFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_sketching, rootKey);
        }
    }

    public static class ExportFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_export, rootKey);
        }
    }

    public static class ExportSvgFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_export_svg, rootKey);
        }
    }

    public static class ExportTherionFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_export_therion, rootKey);
        }
    }

    public static class ManualDataEntryFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_manual_data_entry, rootKey);
        }
    }

    public static class TeamFragment extends Fragment {
        @Nullable
        @Override
        public View onCreateView(
                @NonNull LayoutInflater inflater,
                @Nullable ViewGroup container,
                @Nullable Bundle savedInstanceState) {
            return inflater.inflate(R.layout.fragment_settings_team, container, false);
        }

        @Override
        public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
            super.onViewCreated(view, savedInstanceState);
            refreshList(view);

            view.findViewById(R.id.add_caver_button)
                    .setOnClickListener(
                            v -> {
                                TextInputEditText field = view.findViewById(R.id.new_caver_field);
                                TextInputLayout layout = view.findViewById(R.id.new_caver_layout);
                                String name = field.getText().toString().trim();
                                if (name.isEmpty()) {
                                    layout.setError(getString(R.string.trip_dialog_name_required));
                                    return;
                                }
                                layout.setError(null);
                                GeneralPreferences.addKnownCaver(name);
                                field.setText("");
                                refreshList(view);
                            });
        }

        private void refreshList(View root) {
            LinearLayout list = root.findViewById(R.id.cavers_list);
            list.removeAllViews();
            LayoutInflater inflater = LayoutInflater.from(requireContext());
            for (String name : GeneralPreferences.getKnownCavers()) {
                View row = inflater.inflate(R.layout.trip_team_member_item, list, false);
                ((TextView) row.findViewById(R.id.name_field)).setText(name);
                row.findViewById(R.id.role_field).setVisibility(View.GONE);
                row.findViewById(R.id.icon).setVisibility(View.GONE);
                row.setOnClickListener(v -> showEditDialog(root, name));
                row.findViewById(R.id.delete_button)
                        .setOnClickListener(
                                v -> {
                                    GeneralPreferences.removeKnownCaver(name);
                                    refreshList(root);
                                });
                list.addView(row);
            }
        }

        private void showEditDialog(View root, String currentName) {
            View dialogView =
                    LayoutInflater.from(requireContext())
                            .inflate(R.layout.dialog_edit_caver_name, null);
            TextInputLayout layout = dialogView.findViewById(R.id.name_input_layout);
            TextInputEditText field = dialogView.findViewById(R.id.name_field);
            field.setText(currentName);
            field.selectAll();

            AlertDialog dialog =
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle(R.string.edit)
                            .setView(dialogView)
                            .setPositiveButton(R.string.save, null)
                            .setNegativeButton(R.string.cancel, null)
                            .show();

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(
                            v -> {
                                String newName = field.getText().toString().trim();
                                if (newName.isEmpty()) {
                                    layout.setError(getString(R.string.trip_dialog_name_required));
                                    return;
                                }
                                GeneralPreferences.removeKnownCaver(currentName);
                                GeneralPreferences.addKnownCaver(newName);
                                dialog.dismiss();
                                refreshList(root);
                            });
        }
    }

    public static class CopyrightFragment extends Fragment {
        @Nullable
        @Override
        public View onCreateView(
                @NonNull LayoutInflater inflater,
                @Nullable ViewGroup container,
                @Nullable Bundle savedInstanceState) {
            return inflater.inflate(R.layout.fragment_settings_copyright, container, false);
        }

        @Override
        public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
            super.onViewCreated(view, savedInstanceState);
            refreshList(view);

            view.findViewById(R.id.add_licence_button)
                    .setOnClickListener(
                            v -> {
                                TextInputEditText field = view.findViewById(R.id.new_licence_field);
                                TextInputLayout layout = view.findViewById(R.id.new_licence_layout);
                                String name = getTrimmedText(field);
                                if (name.isEmpty()) {
                                    layout.setError(
                                            getString(R.string.settings_licence_name_required));
                                    return;
                                }
                                layout.setError(null);
                                GeneralPreferences.addUsedLicence(name);
                                field.setText("");
                                refreshList(view);
                            });
        }

        /**
         * Lists the licences on offer: the built-in defaults first, shown greyed out since they
         * can't be edited or removed, then the user's own, which can.
         */
        private void refreshList(View root) {
            LinearLayout list = root.findViewById(R.id.licences_list);
            list.removeAllViews();
            LayoutInflater inflater = LayoutInflater.from(requireContext());

            for (String name : Licence.getDefaultNames()) {
                View row = inflater.inflate(R.layout.licence_option_item, list, false);
                TextView nameField = row.findViewById(R.id.licence_name_field);
                nameField.setText(
                        name.equals(Licence.RECOMMENDED.getName())
                                ? getString(R.string.trip_licence_recommended_suffix, name)
                                : name);
                nameField.setEnabled(false);
                row.findViewById(R.id.delete_licence_button).setVisibility(View.GONE);
                list.addView(row);
            }

            for (String name : GeneralPreferences.getUsedLicences()) {
                View row = inflater.inflate(R.layout.licence_option_item, list, false);
                ((TextView) row.findViewById(R.id.licence_name_field)).setText(name);
                row.setOnClickListener(v -> showEditDialog(root, name));
                row.findViewById(R.id.delete_licence_button)
                        .setOnClickListener(
                                v -> {
                                    GeneralPreferences.removeUsedLicence(name);
                                    refreshList(root);
                                });
                list.addView(row);
            }
        }

        private void showEditDialog(View root, String currentName) {
            View dialogView =
                    LayoutInflater.from(requireContext())
                            .inflate(R.layout.dialog_edit_licence_name, null);
            TextInputLayout layout = dialogView.findViewById(R.id.licence_name_input_layout);
            TextInputEditText field = dialogView.findViewById(R.id.licence_name_field);
            field.setText(currentName);
            field.selectAll();

            AlertDialog dialog =
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle(R.string.edit)
                            .setView(dialogView)
                            .setPositiveButton(R.string.save, null)
                            .setNegativeButton(R.string.cancel, null)
                            .show();

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(
                            v -> {
                                String newName = getTrimmedText(field);
                                if (newName.isEmpty()) {
                                    layout.setError(
                                            getString(R.string.settings_licence_name_required));
                                    return;
                                }
                                GeneralPreferences.removeUsedLicence(currentName);
                                GeneralPreferences.addUsedLicence(newName);
                                dialog.dismiss();
                                refreshList(root);
                            });
        }

        /**
         * Returns the field's text, trimmed, or "" if the field has no text at all. {@link
         * TextInputEditText#getText()} is nullable, even though in practice it won't be null for an
         * already-inflated field; this keeps the null-check in one place.
         */
        private static String getTrimmedText(TextInputEditText field) {
            Editable text = field.getText();
            return text == null ? "" : text.toString().trim();
        }
    }

    public static class InstrumentsFragment extends PreferenceFragmentCompat {
        private static final String LEG_AMALGAMATION_KEY = "pref_leg_amalgamation_algorithm";

        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_instruments, rootKey);

            ListPreference algorithm = findPreference(LEG_AMALGAMATION_KEY);
            if (algorithm == null) {
                return;
            }
            showTolerancesFor(algorithm.getValue());
            algorithm.setOnPreferenceChangeListener(
                    (preference, newValue) -> {
                        showTolerancesFor((String) newValue);
                        return true;
                    });
        }

        @Override
        public void onDisplayPreferenceDialog(@NonNull Preference preference) {
            if (preference instanceof ListPreference
                    && LEG_AMALGAMATION_KEY.equals(preference.getKey())) {
                showLegAmalgamationDialog((ListPreference) preference);
            } else {
                super.onDisplayPreferenceDialog(preference);
            }
        }

        /**
         * Shows the leg agreement methods with a description under each name, which the standard
         * list preference dialog has no room for.
         */
        private void showLegAmalgamationDialog(ListPreference preference) {
            LegAmalgamationAlgorithm[] algorithms = LegAmalgamationAlgorithm.values();
            LegAmalgamationAlgorithm selected =
                    LegAmalgamationAlgorithm.fromPreferenceValue(preference.getValue());

            ArrayAdapter<LegAmalgamationAlgorithm> adapter =
                    new ArrayAdapter<>(
                            requireContext(),
                            R.layout.leg_amalgamation_algorithm_item,
                            algorithms) {
                        @NonNull
                        @Override
                        public View getView(
                                int position,
                                @Nullable View convertView,
                                @NonNull ViewGroup parent) {
                            View row =
                                    convertView != null
                                            ? convertView
                                            : getLayoutInflater()
                                                    .inflate(
                                                            R.layout
                                                                    .leg_amalgamation_algorithm_item,
                                                            parent,
                                                            false);
                            LegAmalgamationAlgorithm algorithm = algorithms[position];
                            RadioButton radio = row.findViewById(R.id.leg_amalgamation_radio);
                            TextView name = row.findViewById(R.id.leg_amalgamation_name);
                            TextView description =
                                    row.findViewById(R.id.leg_amalgamation_description);
                            radio.setChecked(algorithm == selected);
                            name.setText(algorithm.getNameId());
                            description.setText(algorithm.getDescriptionId());
                            return row;
                        }
                    };

            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(preference.getTitle())
                    .setAdapter(
                            adapter,
                            (dialog, which) -> {
                                String value = algorithms[which].toPreferenceValue();
                                if (preference.callChangeListener(value)) {
                                    preference.setValue(value);
                                }
                            })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        }

        /** Shows only the tolerance settings used by the given leg agreement method. */
        private void showTolerancesFor(String algorithmValue) {
            LegAmalgamationAlgorithm algorithm =
                    LegAmalgamationAlgorithm.fromPreferenceValue(algorithmValue);
            boolean usesAngleDeltas =
                    algorithm == LegAmalgamationAlgorithm.ANGULAR
                            || algorithm == LegAmalgamationAlgorithm.SLOPE_CORRECTED;
            setVisible("pref_max_distance_delta", usesAngleDeltas);
            setVisible("pref_max_angle_delta", usesAngleDeltas);
            setVisible("pref_max_endpoint_delta", algorithm == LegAmalgamationAlgorithm.CARTESIAN);
            setVisible("pref_max_pairwise_error", algorithm == LegAmalgamationAlgorithm.PAIRWISE);
        }

        private void setVisible(String key, boolean visible) {
            Preference preference = findPreference(key);
            if (preference != null) {
                preference.setVisible(visible);
            }
        }
    }

    public static class SyncFragment extends PreferenceFragmentCompat
            implements SyncManager.Listener {

        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_sync, rootKey);
            Context appContext = requireContext().getApplicationContext();

            ListPreference role = findPreference(SyncPreferences.ROLE_KEY);
            if (role != null) {
                role.setOnPreferenceChangeListener(
                        (preference, newValue) -> {
                            // the new value is saved once this returns, so start afterwards
                            new Handler(Looper.getMainLooper())
                                    .post(() -> SyncManager.getInstance(appContext).start());
                            return true;
                        });
            }

            Preference master = findPreference(SyncPreferences.MASTER_KEY);
            if (master != null) {
                master.setOnPreferenceClickListener(
                        preference -> {
                            chooseMaster();
                            return true;
                        });
            }

            Preference status = findPreference(SyncPreferences.STATUS_KEY);
            if (status != null) {
                status.setOnPreferenceClickListener(
                        preference -> {
                            SyncManager.getInstance(appContext).start();
                            return true;
                        });
            }

            showMaster();
        }

        @Override
        public void onStart() {
            super.onStart();
            SyncManager manager = SyncManager.getInstance(requireContext());
            manager.addListener(this);
            onSyncStateChanged(manager.getState(), manager.getDetail());
        }

        @Override
        public void onStop() {
            super.onStop();
            SyncManager.getInstance(requireContext()).removeListener(this);
        }

        @Override
        public void onSyncStateChanged(SyncManager.State state, String detail) {
            Preference status = findPreference(SyncPreferences.STATUS_KEY);
            if (status == null) {
                return;
            }
            int stateName;
            switch (state) {
                case WAITING:
                    stateName = R.string.sync_state_waiting;
                    break;
                case CONNECTING:
                    stateName = R.string.sync_state_connecting;
                    break;
                case LINKED:
                    stateName = R.string.sync_state_linked;
                    break;
                case PROBLEM:
                    stateName = R.string.sync_state_problem;
                    break;
                default:
                    stateName = R.string.sync_state_off;
                    break;
            }
            String text = getString(stateName);
            SyncPreferences.Role active = SyncManager.getInstance(requireContext()).getActiveRole();
            if (active == SyncPreferences.Role.MASTER) {
                text = getString(R.string.sync_resolved_master) + " - " + text;
            } else if (active == SyncPreferences.Role.SLAVE) {
                text = getString(R.string.sync_resolved_slave) + " - " + text;
            }
            if (detail != null && !detail.isEmpty()) {
                text += ": " + detail;
            }
            status.setSummary(text);
        }

        private void showMaster() {
            Preference master = findPreference(SyncPreferences.MASTER_KEY);
            if (master == null) {
                return;
            }
            String name = SyncPreferences.getMasterName(requireContext());
            master.setSummary(
                    name.isEmpty() ? getString(R.string.settings_sync_master_none) : name);
        }

        @SuppressLint("MissingPermission")
        private void chooseMaster() {
            Context appContext = requireContext().getApplicationContext();
            List<BluetoothDevice> devices = new ArrayList<>();
            List<String> names = new ArrayList<>();
            try {
                BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                if (adapter != null) {
                    for (BluetoothDevice device : adapter.getBondedDevices()) {
                        devices.add(device);
                        String name = device.getName();
                        names.add(name == null ? device.getAddress() : name);
                    }
                }
            } catch (SecurityException e) {
                devices.clear(); // permission not given yet
            }
            if (devices.isEmpty()) {
                Toast.makeText(appContext, R.string.sync_no_paired, Toast.LENGTH_LONG).show();
                return;
            }
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.sync_choose_master)
                    .setItems(
                            names.toArray(new String[0]),
                            (dialog, which) -> {
                                BluetoothDevice device = devices.get(which);
                                SyncPreferences.setMaster(
                                        appContext, device.getAddress(), names.get(which));
                                showMaster();
                                SyncManager.getInstance(appContext).start();
                            })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        }
    }

    public static class DeveloperFragment extends PreferenceFragmentCompat {
        private static final int MAX_STATS_LINES = 60;

        @Override
        public void onCreatePreferences(final Bundle savedInstanceState, final String rootKey) {
            setPreferencesFromResource(R.xml.preferences_developer, rootKey);

            Preference show = findPreference("pref_usage_stats_show");
            if (show != null) {
                show.setOnPreferenceClickListener(
                        preference -> {
                            showUsageStats();
                            return true;
                        });
            }
        }

        private void showUsageStats() {
            UsageStats stats = UsageStats.get();
            if (stats == null || stats.getEntries().isEmpty()) {
                Toast.makeText(requireContext(), R.string.usage_stats_empty, Toast.LENGTH_SHORT)
                        .show();
                return;
            }
            StringBuilder text = new StringBuilder();
            int shown = 0;
            for (UsageStats.Entry entry : stats.getEntries()) {
                if (shown++ == MAX_STATS_LINES) {
                    break;
                }
                text.append(entry.getCount()).append("  ").append(entry.getKey());
                if (entry.getMillis() > 0) {
                    text.append("  (").append(entry.getMillis() / 1000).append(" s)");
                }
                text.append('\n');
            }
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.usage_stats_title)
                    .setMessage(text.toString())
                    .setPositiveButton(
                            R.string.usage_stats_share,
                            (dialog, which) -> {
                                Intent send = new Intent(Intent.ACTION_SEND);
                                send.setType("text/plain");
                                send.putExtra(Intent.EXTRA_TEXT, stats.toCsv());
                                startActivity(
                                        Intent.createChooser(
                                                send, getString(R.string.usage_stats_share_title)));
                            })
                    .setNegativeButton(
                            R.string.usage_stats_reset,
                            (dialog, which) -> {
                                stats.reset();
                                Toast.makeText(
                                                requireContext(),
                                                R.string.usage_stats_reset_done,
                                                Toast.LENGTH_SHORT)
                                        .show();
                            })
                    .setNeutralButton(R.string.ok, null)
                    .show();
        }
    }
}
