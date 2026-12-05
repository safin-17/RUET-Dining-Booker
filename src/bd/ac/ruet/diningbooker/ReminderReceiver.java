package bd.ac.ruet.diningbooker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

/**
 * Fires at the user's scheduled daily reminder time, posts the full-screen alarm notification,
 * and opens ReminderPromptActivity directly when permitted.
 */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        boolean isTest = intent != null && intent.getBooleanExtra("is_test", false);
        if (!isTest && Prefs.isReminderEnabled(context)) {
            ReminderScheduler.scheduleNext(context);
        }

        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wl = pm != null
                ? pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RuetDiningBooker:ReminderWake")
                : null;
        if (wl != null) {
            wl.acquire(5000L);
        }
        try {
            AlarmSoundPlayer.startRinging(context.getApplicationContext(), AlarmSoundPlayer.DEFAULT_RING_DURATION_MS);
            NotificationHelper.showDailyPrompt(context);
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)) {
                try {
                    Intent promptIntent = new Intent(context, ReminderPromptActivity.class);
                    promptIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    context.startActivity(promptIntent);
                } catch (Exception ignored) {
                }
            }
        } finally {
            if (wl != null && wl.isHeld()) {
                wl.release();
            }
        }
    }
}
