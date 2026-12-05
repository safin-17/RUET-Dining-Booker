package bd.ac.ruet.diningbooker;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * SharedPreferences wrapper for reminder settings, synced portal options, and activity logs.
 */
public final class Prefs {

    private static final String PREF_NAME = "ruet_dining_booker_prefs";
    private static final String KEY_REMINDER_ENABLED = "reminder_enabled";
    private static final String KEY_REMINDER_HOUR = "reminder_hour";
    private static final String KEY_REMINDER_MINUTE = "reminder_minute";
    private static final String KEY_SYNCED_OPTIONS_JSON = "synced_options_json";
    private static final String KEY_LAST_BALANCE = "last_balance";
    private static final String KEY_LAST_MEAL_DATE = "last_meal_date";
    private static final String KEY_LAST_BOOKING_LOG = "last_booking_log";
    private static final String KEY_LOGGED_IN = "logged_in";
    private static final String KEY_SOUND_KEY = "sound_key";
    private static final String KEY_SOUND_NAME = "sound_name";

    public static final String SOUND_CHIME = "builtin:chime";
    public static final String SOUND_BELL = "builtin:bell";
    public static final String SOUND_ALARM = "builtin:alarm";
    public static final String SOUND_MARIMBA = "builtin:marimba";
    public static final String SOUND_SYS_ALARM = "system:alarm";
    public static final String SOUND_SYS_RINGTONE = "system:ringtone";

    private Prefs() {
    }

    public static final class MealOption {
        public final String value;
        public final String label;
        public final String keyword;

        public MealOption(String value, String label, String keyword) {
            this.value = value;
            this.label = label;
            this.keyword = keyword;
        }
    }

    private static SharedPreferences get(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isReminderEnabled(Context context) {
        return get(context).getBoolean(KEY_REMINDER_ENABLED, false);
    }

    public static void setReminderEnabled(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply();
    }

    public static int getReminderHour(Context context) {
        return get(context).getInt(KEY_REMINDER_HOUR, 20);
    }

    public static int getReminderMinute(Context context) {
        return get(context).getInt(KEY_REMINDER_MINUTE, 0);
    }

    public static void setReminderTime(Context context, int hour, int minute) {
        get(context).edit()
                .putInt(KEY_REMINDER_HOUR, hour)
                .putInt(KEY_REMINDER_MINUTE, minute)
                .apply();
    }

    public static String getSyncedOptionsJson(Context context) {
        return get(context).getString(KEY_SYNCED_OPTIONS_JSON, "");
    }

    public static void setSyncedOptionsJson(Context context, String json) {
        get(context).edit().putString(KEY_SYNCED_OPTIONS_JSON, json != null ? json : "").apply();
    }

    public static String getLastBalance(Context context) {
        return get(context).getString(KEY_LAST_BALANCE, "");
    }

    public static void setLastBalance(Context context, String balance) {
        get(context).edit().putString(KEY_LAST_BALANCE, balance != null ? balance : "").apply();
    }

    public static String getLastMealDate(Context context) {
        return get(context).getString(KEY_LAST_MEAL_DATE, "");
    }

    public static void setLastMealDate(Context context, String mealDate) {
        get(context).edit().putString(KEY_LAST_MEAL_DATE, mealDate != null ? mealDate : "").apply();
    }

    public static String getLastBookingLog(Context context) {
        return get(context).getString(KEY_LAST_BOOKING_LOG, "No activity yet.");
    }

    public static void setLastBookingLog(Context context, String log) {
        get(context).edit().putString(KEY_LAST_BOOKING_LOG, log != null ? log : "").apply();
    }

    public static void recordTimestampedLog(Context context, String message) {
        String stamp = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(new Date());
        setLastBookingLog(context, stamp + " — " + message);
    }

    public static boolean isLoggedIn(Context context) {
        return get(context).getBoolean(KEY_LOGGED_IN, false);
    }

    public static void setLoggedIn(Context context, boolean loggedIn) {
        get(context).edit().putBoolean(KEY_LOGGED_IN, loggedIn).apply();
    }

    public static String getSoundKey(Context context) {
        return get(context).getString(KEY_SOUND_KEY, SOUND_CHIME);
    }

    public static String getSoundName(Context context) {
        return get(context).getString(KEY_SOUND_NAME, "Warm Chime");
    }

    public static void setSound(Context context, String key, String displayName) {
        get(context).edit()
                .putString(KEY_SOUND_KEY, !TextUtils.isEmpty(key) ? key : SOUND_CHIME)
                .putString(KEY_SOUND_NAME, !TextUtils.isEmpty(displayName) ? displayName : "Warm Chime")
                .apply();
    }

    public static List<MealOption> getAvailableMealOptions(Context context) {
        List<MealOption> list = new ArrayList<>();
        String json = getSyncedOptionsJson(context);
        if (!TextUtils.isEmpty(json)) {
            try {
                JSONArray arr = new JSONArray(json);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj == null) {
                        continue;
                    }
                    String value = obj.optString("value", "").trim();
                    String label = obj.optString("label", "").replaceAll("\\s+", " ").trim();
                    if (!TextUtils.isEmpty(label)) {
                        list.add(new MealOption(value, label, deriveKeyword(label)));
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (list.isEmpty()) {
            list.add(new MealOption("", "Lunch", "lunch"));
            list.add(new MealOption("", "Dinner", "dinner"));
            list.add(new MealOption("", "Lunch & Dinner", "both"));
        }
        return list;
    }

    private static String deriveKeyword(String label) {
        String lower = label.toLowerCase(Locale.US);
        if ((lower.contains("lunch") && lower.contains("dinner")) || lower.contains("both")) {
            return "both";
        }
        if (lower.contains("lunch")) {
            return "lunch";
        }
        if (lower.contains("dinner")) {
            return "dinner";
        }
        if (lower.contains("breakfast")) {
            return "breakfast";
        }
        return lower;
    }
}
