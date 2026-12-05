package bd.ac.ruet.diningbooker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Re-schedules the daily reminder after device reboot, app update, or clock/timezone changes.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Prefs.isReminderEnabled(context)) {
            ReminderScheduler.scheduleNext(context);
        }
    }
}
