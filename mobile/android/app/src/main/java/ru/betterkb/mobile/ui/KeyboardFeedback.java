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
    private static final int HAPTIC_TICK_CURSOR_MS = 8;
    private static final int HAPTIC_TICK_GESTURE_MS = 12;
    private static final int HAPTIC_TICK_LONG_MS = 20;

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
        initVibrator();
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
        return engine != null && engine.flag("flag_haptic_ticks");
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
        if (hapticTicksOn()) hapticPulse(HAPTIC_TICK_CURSOR_MS);
    }

    void hapticGestureTick() {
        if (hapticTicksOn()) hapticPulse(HAPTIC_TICK_GESTURE_MS);
    }

    void hapticLongPressTick() {
        if (hapticTicksOn()) hapticPulse(HAPTIC_TICK_LONG_MS);
    }

    void feedback() {
        feedbackSound(AudioManager.FX_KEY_CLICK);
    }

    void feedbackFor(Engine.Key key) {
        int effect = AudioManager.FX_KEY_CLICK;
        if (key.kind == 5) {
            effect = AudioManager.FX_KEYPRESS_SPACEBAR;
        } else if (key.kind == 6) {
            effect = AudioManager.FX_KEYPRESS_DELETE;
        } else if (key.kind == 3) {
            effect = AudioManager.FX_KEYPRESS_RETURN;
        } else if (key.kind == 1 || key.kind == 2 || key.kind == 14 || key.kind == 15) {
            effect = AudioManager.FX_KEYPRESS_STANDARD;
        }
        feedbackSound(effect);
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
