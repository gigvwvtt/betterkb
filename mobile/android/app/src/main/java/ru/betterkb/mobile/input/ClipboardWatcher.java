package ru.betterkb.mobile.input;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;

/** Listens to the system clipboard and delivers non-empty entries off the main thread. */
public final class ClipboardWatcher {
    public interface Listener {
        boolean canRecord();
        void onClipboardText(String text);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context appContext;
    private final ClipboardManager clipboardManager;
    private final ExecutorService executor;
    private final Listener listener;
    private ClipboardManager.OnPrimaryClipChangedListener clipListener;

    public ClipboardWatcher(Context context, Listener listener) {
        appContext = context.getApplicationContext();
        this.listener = listener;
        clipboardManager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "betterkb-clip");
            t.setDaemon(true);
            return t;
        });
        if (clipboardManager != null) {
            clipListener = () -> {
                if (!listener.canRecord()) return;
                if (executor.isShutdown()) return;
                executor.execute(() -> {
                    try {
                        if (!clipboardManager.hasPrimaryClip()) return;
                        ClipData clip = clipboardManager.getPrimaryClip();
                        if (clip == null || clip.getItemCount() == 0) return;
                        CharSequence cs = clip.getItemAt(0).coerceToText(appContext);
                        if (cs == null) return;
                        final String text = cs.toString();
                        if (text.trim().isEmpty()) return;
                        main.post(() -> {
                            if (listener.canRecord()) listener.onClipboardText(text);
                        });
                    } catch (RuntimeException ex) {
                        if (DebugLog.isEnabled()) {
                            DebugMetrics.increment("exception.clipboard_read");
                            DebugLog.w("betterkb.input", "ev=exception.clipboard_read", ex);
                        }
                    }
                });
            };
            clipboardManager.addPrimaryClipChangedListener(clipListener);
        }
    }

    public void stop() {
        if (clipboardManager != null && clipListener != null) {
            try {
                clipboardManager.removePrimaryClipChangedListener(clipListener);
            } catch (Exception ex) {
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("exception.clipboard_listener");
                    DebugLog.w("betterkb.input", "ev=exception.clipboard_listener", ex);
                }
            }
        }
        clipListener = null;
        executor.shutdownNow();
    }
}
