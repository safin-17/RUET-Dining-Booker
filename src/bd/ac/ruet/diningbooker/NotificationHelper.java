package bd.ac.ruet.diningbooker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Builds and manages daily prompt and booking result notifications.
 */
public final class NotificationHelper {

    public static final String CHANNEL_REMINDER = "dining_reminder_v2";
    public static final String CHANNEL_STATUS = "booking_status";
    public static final String EXTRA_OPEN_MEAL_PROMPT = "open_meal_prompt";

    private static final int NOTIF_REMINDER_ID = 2001;
    private static final int NOTIF_STATUS_ID = 2002;
    private static final int REQ_YES_PROMPT = 3001;
    private static final int REQ_SKIP_ACTION = 3002;

    private NotificationHelper() {
    }

    public static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }

        NotificationChannel reminderChannel = new NotificationChannel(
                CHANNEL_REMINDER,
                "Daily Dining Reminder",
                NotificationManager.IMPORTANCE_HIGH
        );
        reminderChannel.setDescription("Asks daily if you want to book tomorrow's dining tokens");
        reminderChannel.setSound(null, null);
        reminderChannel.enableVibration(false);
        reminderChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(reminderChannel);

        NotificationChannel statusChannel = new NotificationChannel(
                CHANNEL_STATUS,
                "Booking Results",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        statusChannel.setDescription("Shows token booking confirmation or error status");
        nm.createNotificationChannel(statusChannel);
    }

    public static void showDailyPrompt(Context context) {
        ensureChannels(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        nm.cancel(NOTIF_REMINDER_ID);

        Intent promptIntent = new Intent(context, ReminderPromptActivity.class);
        promptIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent promptPi = PendingIntent.getActivity(
                context,
                REQ_YES_PROMPT,
                promptIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent skipIntent = new Intent(context, SkipActionReceiver.class);
        PendingIntent skipPi = PendingIntent.getBroadcast(
                context,
                REQ_SKIP_ACTION,
                skipIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_REMINDER)
                : new Notification.Builder(context);

        builder.setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("RUET Dining Reminder")
                .setContentText("Book tomorrow's dining meal token(s)?")
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(promptPi)
                .setFullScreenIntent(promptPi, true)
                .addAction(new Notification.Action.Builder(0, "Yes, Pick Meal", promptPi).build())
                .addAction(new Notification.Action.Builder(0, "Skip Today", skipPi).build());

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setPriority(Notification.PRIORITY_HIGH);
            builder.setDefaults(Notification.DEFAULT_ALL);
        }

        nm.notify(NOTIF_REMINDER_ID, builder.build());
    }

    public static void cancelDailyPrompt(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIF_REMINDER_ID);
        }
    }

    public static void showBookingResult(Context context, String title, String message) {
        ensureChannels(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(
                context,
                3003,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_STATUS)
                : new Notification.Builder(context);

        builder.setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setContentIntent(contentPi);

        nm.notify(NOTIF_STATUS_ID, builder.build());
    }
}
