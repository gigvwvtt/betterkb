package ru.betterkb.mobile;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

/** Detaches the reused IME input view from a stale parent before framework attach. */
final class ImeInputViewAttachment {
    static final String PARENT_NONE = "none";
    static final String STATE_NONE = "none";
    static final String STATE_REMOVED = "removed";
    static final String STATE_FAILED = "failed";

    static final class Result {
        final String parentType;
        final boolean hadParent;
        final boolean detached;
        final String state;

        Result(String parentType, boolean hadParent, boolean detached) {
            this.parentType = parentType;
            this.hadParent = hadParent;
            this.detached = detached;
            this.state = !hadParent ? STATE_NONE : detached ? STATE_REMOVED : STATE_FAILED;
        }
    }

    private ImeInputViewAttachment() {}

    static Result detach(View view) {
        if (view == null) return new Result(PARENT_NONE, false, false);
        ViewParent parent = view.getParent();
        if (parent == null) return new Result(PARENT_NONE, false, false);
        String parentType = parentType(parent);
        boolean detached = false;
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(view);
            detached = view.getParent() == null;
        }
        return new Result(parentType, true, detached);
    }

    static String parentType(ViewParent parent) {
        if (parent == null) return PARENT_NONE;
        Class<?> type = parent.getClass();
        String name = type.getSimpleName();
        if (name == null || name.isEmpty()) {
            name = type.getName();
            int dot = name.lastIndexOf('.');
            if (dot >= 0) name = name.substring(dot + 1);
        }
        if (name.isEmpty()) return "unknown";
        return name.length() > 32 ? name.substring(0, 32) : name;
    }
}
