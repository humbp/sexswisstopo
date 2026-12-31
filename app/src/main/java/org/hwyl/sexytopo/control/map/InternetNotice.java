package org.hwyl.sexytopo.control.map;

import android.app.Activity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.hwyl.sexytopo.R;

/** Says that something needs the internet before it is used, so that it is not used for nothing. */
public final class InternetNotice {

    private InternetNotice() {}

    /** Asks whether to go on; onYes runs if so, and onNo if not. */
    public static void ask(Activity activity, int messageId, Runnable onYes, Runnable onNo) {
        if (activity.isFinishing()) {
            return;
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.internet_notice_title)
                .setMessage(messageId)
                .setCancelable(false)
                .setPositiveButton(R.string.internet_use, (dialog, which) -> onYes.run())
                .setNegativeButton(R.string.cancel, (dialog, which) -> onNo.run())
                .show();
    }
}
