package ru.betterkb.mobile.settings.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Bounded map of active expand/collapse animators for one page controller. */
final class VisibilityAnimator {
    private final SettingsFeature f;
    private final Map<View, ValueAnimator> active = new HashMap<>();

    VisibilityAnimator(SettingsFeature feature) {
        this.f = feature;
    }
    void animate(final View view, final boolean show,
            boolean animate, long duration) {
        if (view == null) return;
        ValueAnimator previous = active.remove(view);
        if (previous != null) previous.cancel();
        if (!animate) {
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp != null) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                view.setLayoutParams(lp);
            }
            view.setAlpha(show ? 1f : 0f);
            view.setTranslationY(0f);
            view.setVisibility(show ? View.VISIBLE : View.GONE);
            return;
        }
        View parentView = view.getParent() instanceof View
                ? (View) view.getParent() : null;
        int width = parentView != null && parentView.getWidth() > 0
                ? parentView.getWidth() : f.root.getWidth();
        if (width <= 0) width = f.getResources().getDisplayMetrics().widthPixels - f.dp(32f);
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int targetHeight = Math.max(view.getMeasuredHeight(), f.dp(1f));
        final int startHeight;
        if (show) {
            startHeight = 0;
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            lp.height = 0;
            view.setLayoutParams(lp);
            view.setVisibility(View.VISIBLE);
            view.setAlpha(0f);
        } else {
            startHeight = view.getHeight() > 0 ? view.getHeight() : targetHeight;
        }
        final ValueAnimator animator = ValueAnimator.ofInt(startHeight,
                show ? targetHeight : 0);
        active.put(view, animator);
        animator.setDuration(duration);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            if (active.get(view) != animator) return;
            int h = (Integer) a.getAnimatedValue();
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            lp.height = h;
            view.setLayoutParams(lp);
            float fraction = targetHeight <= 0 ? 1f : h / (float) targetHeight;
            view.setAlpha(show ? Math.max(0.15f, fraction) : Math.max(0f, fraction));
            float shift = (1f - fraction) * f.dp(8f);
            view.setTranslationY(show ? shift : -shift);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (active.get(view) != animator) return;
                active.remove(view);
                ViewGroup.LayoutParams lp = view.getLayoutParams();
                lp.height = show ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
                view.setLayoutParams(lp);
                view.setVisibility(show ? View.VISIBLE : View.GONE);
                view.setAlpha(show ? 1f : 0f);
                if (show) view.setTranslationY(0f);
            }
        });
        animator.start();
    }

    void cancelAll() {
        if (active.isEmpty()) return;
        for (ValueAnimator animator : new ArrayList<>(active.values())) {
            if (animator != null) animator.cancel();
        }
        active.clear();
    }

}
