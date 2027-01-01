package ru.betterkb.mobile.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.HapticSettings;

/** Sound, vibration and haptic tick feedback for keyboard interactions. */
final class KeyboardFeedback {
    private static final long HAPTIC_THROTTLE_MS = 30L;

    private final View view;
    private final Context context;
    private final AudioManager audio;
    private Vibrator vibrator;
    private Engine engine;
    private boolean soundEnabled = true;
    private boolean vibrateEnabled = true;
    private float soundVolume = 0.6f;
    private int hapticDurationMs = HapticSettings.DEFAULT_DURATION_MS;
    private long lastHapticPulseAt = 0L;

    KeyboardFeedback(View view, Context context) {
        this.view = view;
        this.context = context;
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        reload(context);
    }

    void setEngine(Engine engine) {
        this.engine = engine;
    }

    void reload(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        soundEnabled = prefs.getBoolean("sound", true);
        vibrateEnabled = prefs.getBoolean("vibrate", true);
        soundVolume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60))) / 100f;
        hapticDurationMs = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        if (vibrator == null) initVibrator();
    }

    void setFeedback(Context context, boolean sound, boolean vibrate) {
        soundEnabled = sound;
        vibrateEnabled = vibrate;
        context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .edit().putBoolean("sound", sound).putBoolean("vibrate", vibrate).apply();
    }

    boolean soundEnabled() {
        return soundEnabled;
    }

    boolean vibrateEnabled() {
        return vibrateEnabled;
    }

    private void initVibrator() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager manager = (VibratorManager) context
                        .getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                vibrator = manager != null ? manager.getDefaultVibrator() : null;
            } else {
                vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            }
        } catch (Exception ignored) {
            vibrator = null;
        }
    }

    boolean hapticTicksOn() {
        return engine != null && Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"));
    }

    private boolean hapticsAllowedBySystem() {
        if (!vibrateEnabled) return false;
        try {
            if (audio != null && audio.getRingerMode() == AudioManager.RINGER_MODE_SILENT) {
                return false;
            }
        } catch (Exception ignored) {
        }
        try {
            if (Settings.System.getInt(context.getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) {
                return false;
            }
        } catch (Exception ignored) {
        }
        return true;
    }

    private void hapticPulse(int durationMs) {
        if (!hapticsAllowedBySystem()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastHapticPulseAt < HAPTIC_THROTTLE_MS) return;
        lastHapticPulseAt = now;
        try {
            Vibrator v = vibrator;
            if (v == null || !v.hasVibrator()) return;
            int ms = Math.max(1, Math.min(HapticSettings.MAX_DURATION_MS, durationMs));
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {
        }
    }

    void hapticCursorTick() {
        if (hapticTicksOn()) {
            hapticPulse(HapticSettings.tickDuration(
                    hapticDurationMs, HapticSettings.TICK_CURSOR_NOMINAL_MS));
        }
    }

    void hapticGestureTick() {
        if (hapticTicksOn()) {
            hapticPulse(HapticSettings.tickDuration(
                    hapticDurationMs, HapticSettings.TICK_GESTURE_NOMINAL_MS));
        }
    }

    void hapticLongPressTick() {
        if (hapticTicksOn()) {
            hapticPulse(HapticSettings.tickDuration(
                    hapticDurationMs, HapticSettings.TICK_LONG_NOMINAL_MS));
        }
    }

    private static int effectFor(KeyFeedback.Sound sound) {
        switch (sound) {
            case SPACE:
                return AudioManager.FX_KEYPRESS_SPACEBAR;
            case DELETE:
                return AudioManager.FX_KEYPRESS_DELETE;
            case RETURN:
                return AudioManager.FX_KEYPRESS_RETURN;
            case STANDARD:
                return AudioManager.FX_KEYPRESS_STANDARD;
            case CLICK:
            default:
                return AudioManager.FX_KEY_CLICK;
        }
    }

    void feedback() {
        feedbackSound(effectFor(KeyFeedback.Sound.CLICK));
    }

    void feedbackFor(Engine.Key key) {
        feedbackSound(effectFor(KeyFeedback.soundForKind(key.kind)));
    }

    private void feedbackSound(int effect) {
        if (vibrateEnabled) {
            if (hapticTicksOn()) {
                hapticPulse(hapticDurationMs);
            } else {
                try {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                } catch (Exception ignored) {
                }
            }
        }
        if (soundEnabled && audio != null) {
            try {
                audio.playSoundEffect(effect, soundVolume);
            } catch (Exception ignored) {
            }
        }
    }
}
