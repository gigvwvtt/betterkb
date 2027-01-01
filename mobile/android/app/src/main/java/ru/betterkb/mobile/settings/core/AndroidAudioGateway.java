package ru.betterkb.mobile.settings.core;

import android.app.Activity;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/** Owns temporary AudioTrack/ToneGenerator test resources and haptic pulses. */
public final class AndroidAudioGateway implements AudioGateway {
    private static final int SAMPLE_RATE = 44100;
    private static final int DURATION_MS = 140;
    private static short[] pcmCache;

    private final Activity activity;
    private final SettingsTelemetry telemetry;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private AudioTrack activeBeep;
    private ToneGenerator activeTone;
    private Runnable beepCleanup;
    private Runnable toneCleanup;

    public AndroidAudioGateway(Activity activity, SettingsTelemetry telemetry) {
        this.activity = activity;
        this.telemetry = telemetry;
    }

    @Override
    public int streamVolume() {
        AudioManager audio = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        return audio == null ? -1 : audio.getStreamVolume(AudioManager.STREAM_MUSIC);
    }

    @Override
    public boolean playPcmBeep(int volume) {
        release();
        short[] pcm = pcmTone();
        AudioTrack track = null;
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                telemetry.event("sound.test.audio_track", "reason=not_initialized");
                track.release();
                return false;
            }
            int written = track.write(pcm, 0, pcm.length);
            if (written <= 0) {
                telemetry.event("sound.test.audio_track",
                        "reason=write_failed written=" + written);
                track.release();
                return false;
            }
            track.setVolume(Math.max(0.08f, Math.min(1f, volume / 100f)));
            track.play();
            final AudioTrack active = track;
            activeBeep = active;
            beepCleanup = () -> {
                if (activeBeep == active) {
                    activeBeep = null;
                    beepCleanup = null;
                    try {
                        active.stop();
                    } catch (Throwable ignored) {
                    }
                    try {
                        active.release();
                    } catch (Throwable ignored) {
                    }
                }
            };
            mainHandler.postDelayed(beepCleanup, DURATION_MS + 180L);
            telemetry.event("sound.test.audio_track", "ok=true volume=" + volume);
            return true;
        } catch (Throwable ex) {
            telemetry.event("sound.test.audio_track", "reason=exception");
            if (track != null) {
                try {
                    track.release();
                } catch (Throwable ignored) {
                }
            }
            return false;
        }
    }

    private static short[] pcmTone() {
        short[] cached = pcmCache;
        if (cached != null) return cached;
        int count = SAMPLE_RATE * DURATION_MS / 1000;
        short[] pcm = new short[count];
        double amplitude = 0.58;
        int fadeIn = 180;
        int fadeOut = 1200;
        for (int i = 0; i < count; i++) {
            double envelope = Math.min(1.0, Math.min(i / (double) fadeIn,
                    (count - 1 - i) / (double) fadeOut));
            double wave = Math.sin(2.0 * Math.PI * 880.0 * i / SAMPLE_RATE);
            pcm[i] = (short) (wave * amplitude * envelope * Short.MAX_VALUE);
        }
        pcmCache = pcm;
        return pcm;
    }

    @Override
    public boolean playToneFallback(int volume) {
        ToneGenerator tone = null;
        try {
            tone = new ToneGenerator(AudioManager.STREAM_MUSIC,
                    Math.max(20, Math.min(100, volume)));
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, DURATION_MS);
            final ToneGenerator active = tone;
            activeTone = active;
            toneCleanup = () -> {
                if (activeTone == active) {
                    activeTone = null;
                    toneCleanup = null;
                    try {
                        active.release();
                    } catch (Throwable ignored) {
                    }
                }
            };
            mainHandler.postDelayed(toneCleanup, 320L);
            telemetry.event("sound.test.tone", "ok=true volume=" + volume);
            return true;
        } catch (Throwable ex) {
            telemetry.event("sound.test.tone", "reason=exception");
            if (tone != null) {
                try {
                    tone.release();
                } catch (Throwable ignored) {
                }
            }
            return false;
        }
    }

    @Override
    public boolean vibrate(int ms) {
        try {
            Vibrator vibrator = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager manager = (VibratorManager) activity.getSystemService(
                        Context.VIBRATOR_MANAGER_SERVICE);
                if (manager != null) vibrator = manager.getDefaultVibrator();
            } else {
                vibrator = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(Math.max(1, ms),
                        VibrationEffect.DEFAULT_AMPLITUDE));
                return true;
            }
            telemetry.event("sound.test.vibrate", "reason=no_vibrator");
        } catch (Exception ex) {
            telemetry.event("sound.test.vibrate", "reason=exception");
        }
        return false;
    }

    @Override
    public void release() {
        if (beepCleanup != null) {
            mainHandler.removeCallbacks(beepCleanup);
            beepCleanup = null;
        }
        if (toneCleanup != null) {
            mainHandler.removeCallbacks(toneCleanup);
            toneCleanup = null;
        }
        AudioTrack track = activeBeep;
        boolean hadTrack = track != null;
        boolean hadTone = activeTone != null;
        if (hadTrack || hadTone) {
            telemetry.event("sound.release", "track=" + hadTrack + " tone=" + hadTone);
        }
        activeBeep = null;
        if (track != null) {
            try {
                if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) track.stop();
            } catch (Throwable ignored) {
            }
            try {
                track.release();
            } catch (Throwable ignored) {
            }
        }
        ToneGenerator tone = activeTone;
        activeTone = null;
        if (tone != null) {
            try {
                tone.release();
            } catch (Throwable ignored) {
            }
        }
    }
}
