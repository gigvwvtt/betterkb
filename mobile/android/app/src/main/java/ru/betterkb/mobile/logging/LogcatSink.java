package ru.betterkb.mobile.logging;

import android.util.Log;

/** Live channel: keeps the existing logcat tags used by host tooling. */
public final class LogcatSink implements LogSink {
    @Override
    public void write(LogEvent event) {
        switch (event.level) {
            case INFO:
                Log.i(event.tag, event.message);
                break;
            case WARN:
                Log.w(event.tag, event.message);
                break;
            case ERROR:
                Log.e(event.tag, event.message);
                break;
            case DEBUG:
            default:
                Log.d(event.tag, event.message);
                break;
        }
    }
}
