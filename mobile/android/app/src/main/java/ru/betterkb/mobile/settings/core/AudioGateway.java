package ru.betterkb.mobile.settings.core;

/** Audio and vibration feedback boundary for the sound test panel. */
public interface AudioGateway {
    int streamVolume();

    boolean playPcmBeep(int volume);

    boolean playToneFallback(int volume);

    boolean vibrate(int ms);

    void release();
}
