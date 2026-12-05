package bd.ac.ruet.diningbooker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Dismisses today's reminder notification when the user taps "Skip Today".
 */
public class SkipActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AlarmSoundPlayer.stop();
        NotificationHelper.cancelDailyPrompt(context);
        Prefs.recordTimestampedLog(context, "Skipped today's dining booking.");
    }
}
