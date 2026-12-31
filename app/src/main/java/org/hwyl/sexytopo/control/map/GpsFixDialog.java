package org.hwyl.sexytopo.control.map;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Locale;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.activity.SexyTopoActivity;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;

/**
 * Reads the position of the tablet from its GPS and shows it on the Swiss grid with how precise it
 * is, until the person takes it. The position keeps on following the GPS, so that it can be waited
 * for to settle.
 */
public final class GpsFixDialog {

    /** What to do with the position that was taken. */
    public interface Listener {
        void onTaken(double east, double north);
    }

    private GpsFixDialog() {}

    /** Asks for the permission if need be, then shows the position as the GPS gets it. */
    public static void show(SexyTopoActivity activity, Listener listener) {
        activity.requestLocation(
                () -> open(activity, listener),
                () -> activity.showSimpleToast(R.string.gps_permission_refused));
    }

    @SuppressLint("MissingPermission")
    private static void open(SexyTopoActivity activity, Listener listener) {
        LocationManager manager =
                (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        if (manager == null || !manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            activity.showSimpleToast(R.string.gps_disabled);
            return;
        }

        float density = activity.getResources().getDisplayMetrics().density;
        int padding = Math.round(24 * density);
        TextView message = new TextView(activity);
        message.setTextSize(18);
        message.setPadding(padding, padding, padding, 0);
        message.setText(R.string.gps_waiting);

        double[] position = new double[2];
        boolean[] usable = new boolean[1];
        AlertDialog dialog =
                new MaterialAlertDialogBuilder(activity)
                        .setTitle(R.string.gps_title)
                        .setView(message)
                        .setPositiveButton(R.string.gps_use, null)
                        .setNegativeButton(R.string.cancel, null)
                        .create();

        LocationListener locationListener =
                new LocationListener() {
                    @Override
                    public void onLocationChanged(Location location) {
                        double east =
                                SwissGrid.toEast(location.getLatitude(), location.getLongitude());
                        double north =
                                SwissGrid.toNorth(location.getLatitude(), location.getLongitude());
                        usable[0] = new CaveCoordinates(east, north, null).isOnTheSwissGrid();
                        if (!usable[0]) {
                            message.setText(R.string.gps_outside_switzerland);
                        } else {
                            position[0] = east;
                            position[1] = north;
                            String precision =
                                    location.hasAccuracy()
                                            ? String.format(
                                                    Locale.ROOT, "%.0f", location.getAccuracy())
                                            : "?";
                            message.setText(
                                    activity.getString(
                                            R.string.gps_position,
                                            String.format(Locale.ROOT, "%.1f", east),
                                            String.format(Locale.ROOT, "%.1f", north),
                                            precision));
                        }
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(usable[0]);
                    }

                    @Override
                    public void onStatusChanged(String provider, int status, Bundle extras) {}

                    @Override
                    public void onProviderEnabled(String provider) {}

                    @Override
                    public void onProviderDisabled(String provider) {}
                };

        dialog.setOnDismissListener(shown -> manager.removeUpdates(locationListener));
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                        button -> {
                            dialog.dismiss();
                            listener.onTaken(position[0], position[1]);
                        });

        try {
            manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000,
                    0,
                    locationListener,
                    Looper.getMainLooper());
        } catch (SecurityException exception) {
            dialog.dismiss();
            activity.showSimpleToast(R.string.gps_permission_refused);
        }
    }
}
