package ru.betterkb.mobile.ui;

import android.content.Context;
import android.view.View;
import android.view.accessibility.AccessibilityManager;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;

import java.util.List;

/** Publishes keyboard summary text and key/candidate announcements. */
final class KeyboardAccessibility {
    private final View view;
    private final Context context;
    private final AccessibilityManager manager;

    KeyboardAccessibility(View view, Context context) {
        this.view = view;
        this.context = context;
        manager = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
    }

    boolean touchExplorationEnabled() {
        return manager != null && manager.isTouchExplorationEnabled();
    }

    void updateSummary(Engine engine) {
        if (engine == null || !engine.isOpen()) return;
        if (manager == null || !manager.isEnabled()) return;
        StringBuilder sb = new StringBuilder(context.getString(R.string.keyboard_content_description));
        if (engine.hasContextFix()) {
            sb.append(context.getString(R.string.a11y_summary_fix,
                    engine.contextFixOld(), engine.contextFixNew()));
        }
        List<String> cs = engine.candidates();
        if (!cs.isEmpty()) {
            StringBuilder suggestions = new StringBuilder();
            int n = Math.min(3, cs.size());
            for (int i = 0; i < n; i++) {
                if (i > 0) suggestions.append(", ");
                suggestions.append(cs.get(i));
            }
            sb.append(context.getString(R.string.a11y_summary_suggestions, suggestions));
        }
        view.setContentDescription(sb.toString());
    }

    void announceKey(Engine engine, Engine.Key key) {
        if (!touchExplorationEnabled() || key == null) return;
        if (key.kind == 5) {
            view.announceForAccessibility(context.getString(R.string.a11y_space));
        } else if (key.kind == 6) {
            view.announceForAccessibility(context.getString(R.string.a11y_delete));
        } else if (key.kind == 3) {
            view.announceForAccessibility(context.getString(R.string.a11y_enter));
        } else if (key.kind == 13) {
            view.announceForAccessibility(context.getString(R.string.a11y_emoji_actions));
        } else if (key.kind == 1) {
            String label = engine != null && engine.shiftActive()
                    ? key.labelUpper : key.labelLower;
            view.announceForAccessibility(label);
        } else if (key.kind == 14) {
            view.announceForAccessibility(key.label);
        }
    }
}
