package org.hwyl.sexytopo.control.activity;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.SexyTopoConstants;
import org.hwyl.sexytopo.control.DebugFileLog;
import org.hwyl.sexytopo.control.Log;
import org.hwyl.sexytopo.control.SexyTopo;
import org.hwyl.sexytopo.control.util.LogUpdateReceiver;

public class SystemLogActivity extends SexyTopoActivity {

    private SystemLogUpdateReceiver logUpdateReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_debug_log);
        setupMaterialToolbar();

        applyEdgeToEdgeInsets(R.id.rootLayout, true, true);

        logUpdateReceiver = new SystemLogUpdateReceiver();

        findViewById(R.id.shareDebugLogButton).setOnClickListener(view -> shareDebugLog());
    }

    private void shareDebugLog() {
        Context applicationContext = getApplicationContext();
        new Thread(
                        () -> {
                            try {
                                Uri uri = DebugFileLog.buildShareUri(applicationContext);
                                runOnUiThread(() -> startDebugLogShare(uri));
                            } catch (Exception exception) {
                                DebugFileLog.writeException(
                                        "system-log", "Could not share debug log", exception);
                                runOnUiThread(
                                        () -> SexyTopo.showToast(R.string.log_share_debug_error));
                            }
                        })
                .start();
    }

    private void startDebugLogShare(Uri uri) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.log_share_debug_subject));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, getString(R.string.log_share_debug_file)));
    }

    @Override
    protected void onResume() {

        super.onResume();

        LocalBroadcastManager broadcastManager = LocalBroadcastManager.getInstance(this);
        IntentFilter logFilter = new IntentFilter();
        logFilter.addAction(SexyTopoConstants.SYSTEM_LOG_UPDATED_EVENT);
        broadcastManager.registerReceiver(logUpdateReceiver, logFilter);
        logUpdateReceiver.update();
    }

    @Override
    protected void onPause() {
        super.onPause();
        LocalBroadcastManager broadcastManager = LocalBroadcastManager.getInstance(this);
        broadcastManager.unregisterReceiver(logUpdateReceiver);
    }

    private class SystemLogUpdateReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            update();
        }

        public void update() {
            TextView logView = findViewById(R.id.logText);
            LogUpdateReceiver.update(Log.LogType.SYSTEM, null, logView);
        }
    }
}
