package bd.ac.ruet.diningbooker;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.TextUtils;

/**
 * Plays looping alarm reminder sounds and vibration for a configured duration,
 * and supports short previews inside the sound picker.
 */
public final class AlarmSoundPlayer {

    public static final long DEFAULT_RING_DURATION_MS = 30000L;
    private static final long PREVIEW_DURATION_MS = 5000L;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static MediaPlayer mediaPlayer;
    private static Vibrator vibrator;
    private static boolean activeAlarmRinging = false;

    private static final Runnable AUTO_STOP_RUNNABLE = new Runnable() {
        @Override
        public void run() {
            stop();
        }
    };

    private AlarmSoundPlayer() {
    }

    public static synchronized boolean isRinging() {
        return activeAlarmRinging;
    }

    public static synchronized void startRinging(Context context, long durationMs) {
        String key = Prefs.getSoundKey(context);
        playInternal(context.getApplicationContext(), key, durationMs > 0 ? durationMs : DEFAULT_RING_DURATION_MS, true, true);
    }

    public static synchronized void previewSound(Context context, String soundKey) {
        playInternal(context.getApplicationContext(), soundKey, PREVIEW_DURATION_MS, false, false);
    }

    public static synchronized void stop() {
        HANDLER.removeCallbacks(AUTO_STOP_RUNNABLE);
        activeAlarmRinging = false;
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
            } catch (Exception ignored) {
            }
            try {
                mediaPlayer.release();
            } catch (Exception ignored) {
            }
            mediaPlayer = null;
        }
        if (vibrator != null) {
            try {
                vibrator.cancel();
            } catch (Exception ignored) {
            }
            vibrator = null;
        }
    }

    private static void playInternal(
            Context appCtx,
            String soundKey,
            long durationMs,
            boolean withVibration,
            boolean markAsAlarmRinging
    ) {
        stop();
        activeAlarmRinging = markAsAlarmRinging;

        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());

            if (!configureDataSource(appCtx, mp, soundKey)) {
                configureRawSource(appCtx, mp, R.raw.sound_chime);
            }

            mp.setLooping(true);
            mp.prepare();
            mp.start();
            mediaPlayer = mp;
        } catch (Exception e) {
            try {
                mp.reset();
                configureRawSource(appCtx, mp, R.raw.sound_chime);
                mp.setLooping(true);
                mp.prepare();
                mp.start();
                mediaPlayer = mp;
            } catch (Exception ignored) {
                try {
                    mp.release();
                } catch (Exception ignored2) {
                }
            }
        }

        if (withVibration) {
            startVibration(appCtx);
        }

        HANDLER.postDelayed(AUTO_STOP_RUNNABLE, durationMs);
    }

    private static boolean configureDataSource(Context ctx, MediaPlayer mp, String soundKey) {
        if (TextUtils.isEmpty(soundKey) || Prefs.SOUND_CHIME.equals(soundKey)) {
            return configureRawSource(ctx, mp, R.raw.sound_chime);
        }
        if (Prefs.SOUND_BELL.equals(soundKey)) {
            return configureRawSource(ctx, mp, R.raw.sound_dining_bell);
        }
        if (Prefs.SOUND_ALARM.equals(soundKey)) {
            return configureRawSource(ctx, mp, R.raw.sound_digital_alarm);
        }
        if (Prefs.SOUND_MARIMBA.equals(soundKey)) {
            return configureRawSource(ctx, mp, R.raw.sound_marimba);
        }
        if (Prefs.SOUND_SYS_ALARM.equals(soundKey)) {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) {
                uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            }
            return configureUriSource(ctx, mp, uri);
        }
        if (Prefs.SOUND_SYS_RINGTONE.equals(soundKey)) {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            if (uri == null) {
                uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }
            return configureUriSource(ctx, mp, uri);
        }
        if (soundKey.startsWith("uri:")) {
            String rawUri = soundKey.substring(4);
            if (!TextUtils.isEmpty(rawUri)) {
                return configureUriSource(ctx, mp, Uri.parse(rawUri));
            }
        }
        return false;
    }

    private static boolean configureRawSource(Context ctx, MediaPlayer mp, int rawResId) {
        AssetFileDescriptor afd = null;
        try {
            afd = ctx.getResources().openRawResourceFd(rawResId);
            if (afd == null) {
                return false;
            }
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (afd != null) {
                try {
                    afd.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static boolean configureUriSource(Context ctx, MediaPlayer mp, Uri uri) {
        if (uri == null) {
            return false;
        }
        try {
            mp.setDataSource(ctx, uri);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void startVibration(Context ctx) {
        try {
            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) {
                return;
            }
            vibrator = v;
            long[] pattern = new long[]{0, 450, 750};
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, 0));
            } else {
                v.vibrate(pattern, 0);
            }
        } catch (Exception ignored) {
        }
    }
}
