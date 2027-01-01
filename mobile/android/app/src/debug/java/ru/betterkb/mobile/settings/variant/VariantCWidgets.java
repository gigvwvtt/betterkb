package ru.betterkb.mobile.settings.variant;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.switchmaterial.SwitchMaterial;

/** Reusable native view builders for variant C screens. */
public final class VariantCWidgets {
    private final Activity activity;
    private final Context context;

    public VariantCWidgets(Activity activity) {
        this.activity = activity;
        this.context = activity;
    }

    public Context context() {
        return context;
    }

    public int dp(float value) {
        return VariantCPalette.dp(context, value);
    }

    public LinearLayout column() {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    public LinearLayout row() {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        return box;
    }

    public LinearLayout.LayoutParams matchWrap(int top, int bottom, int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return lp;
    }

    public LinearLayout.LayoutParams wrapWrap(int top, int bottom, int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return lp;
    }

    public LinearLayout.LayoutParams weightWrap(float weight, int top, int bottom,
            int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return lp;
    }

    public TextView text(String value, float sizeSp, int color, int style) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setTypeface(VariantCPalette.typeface(context, style));
        view.setLineSpacing(0f, 1.12f);
        return view;
    }

    public TextView body(String value) {
        return text(value, 13f, VariantCPalette.MUTED, 0);
    }

    public TextView kicker(String value, int color) {
        TextView view = text(value, 10.5f, color, 2);
        view.setLetterSpacing(0.08f);
        return view;
    }

    public TextView sectionLabel(String value) {
        TextView view = kicker(value, VariantCPalette.MUTED);
        view.setPadding(dp(2f), dp(6f), 0, dp(6f));
        return view;
    }

    public MaterialCardView card(int bg, int radiusDp) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(bg);
        card.setRadius(dp(radiusDp));
        card.setCardElevation(0f);
        card.setStrokeWidth(0);
        card.setUseCompatPadding(false);
        card.setClickable(false);
        card.setFocusable(false);
        return card;
    }

    public MaterialCardView outlinedCard(int bg, int stroke, int radiusDp) {
        MaterialCardView card = card(bg, radiusDp);
        card.setStrokeColor(stroke);
        card.setStrokeWidth(dp(1f));
        return card;
    }

    public MaterialButton button(String value, int bg, int fg) {
        MaterialButton button = new MaterialButton(context);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(14f);
        button.setTextColor(fg);
        button.setTypeface(VariantCPalette.typeface(context, 2));
        button.setBackgroundTintList(VariantCPalette.color(bg));
        button.setCornerRadius(dp(14f));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setInsetLeft(0);
        button.setInsetRight(0);
        button.setRippleColor(VariantCPalette.color(0x33FFFFFF));
        button.setPadding(dp(16f), dp(10f), dp(16f), dp(10f));
        button.setMinimumHeight(dp(48f));
        button.setMinimumWidth(0);
        button.setSingleLine(true);
        button.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return button;
    }

    public MaterialButton primaryButton(String value) {
        return button(value, VariantCPalette.CORAL, VariantCPalette.WHITE);
    }

    public MaterialButton secondaryButton(String value) {
        MaterialButton b = button(value, VariantCPalette.SOFT_BG, VariantCPalette.INK);
        b.setStrokeColor(VariantCPalette.color(VariantCPalette.LINE));
        b.setStrokeWidth(dp(1f));
        return b;
    }

    public ImageView icon(int res, int tint, int sizeDp) {
        ImageView view = new ImageView(context);
        view.setImageResource(res);
        view.setImageTintList(VariantCPalette.color(tint));
        view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        view.setLayoutParams(new FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.CENTER));
        return view;
    }

    public FrameLayout iconButton(int res, int tint, int bg, String description,
            View.OnClickListener click) {
        FrameLayout touch = new FrameLayout(context);
        touch.setLayoutParams(new LinearLayout.LayoutParams(dp(48f), dp(48f)));
        touch.setContentDescription(description);
        touch.setClickable(true);
        touch.setFocusable(true);
        touch.setBackground(VariantCPalette.ripple(context,
                VariantCPalette.circle(context, bg), 0x33FFFFFF));
        ImageView image = icon(res, tint, 22f);
        touch.addView(image);
        touch.setOnClickListener(click);
        return touch;
    }

    public EditText field(String hint, String contentDescription) {
        EditText edit = new EditText(context);
        edit.setHint(hint);
        edit.setContentDescription(contentDescription);
        edit.setTextSize(15f);
        edit.setTextColor(VariantCPalette.INK);
        edit.setHintTextColor(VariantCPalette.MUTED);
        edit.setTypeface(VariantCPalette.typeface(context, 0));
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT);
        edit.setBackground(VariantCPalette.roundStroke(context,
                VariantCPalette.WHITE, VariantCPalette.LINE, 1f, 14f));
        edit.setPadding(dp(14f), dp(12f), dp(14f), dp(12f));
        edit.setMinimumHeight(dp(48f));
        edit.setSelectAllOnFocus(false);
        return edit;
    }

    public TextView tag(String value) {
        TextView tag = text(value, 11.5f, VariantCPalette.CORAL_DARK, 1);
        tag.setBackground(VariantCPalette.round(context, VariantCPalette.CORAL_SOFT, 10f));
        tag.setPadding(dp(9f), dp(3f), dp(9f), dp(3f));
        return tag;
    }

    public TextView pill(String value, boolean selected) {
        TextView pill = text(value, 12f, selected ? VariantCPalette.INK : VariantCPalette.MUTED,
                selected ? 1 : 0);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setPadding(dp(12f), dp(6f), dp(12f), dp(6f));
        pill.setBackground(VariantCPalette.round(context,
                selected ? VariantCPalette.CREAM : VariantCPalette.SOFT_BG, 12f));
        if (selected) {
            ((GradientDrawable) pill.getBackground()).setStroke(
                    dp(1f), VariantCPalette.CORAL);
        }
        return pill;
    }

    public View divider() {
        View line = new View(context);
        line.setBackgroundColor(VariantCPalette.LINE);
        line.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)));
        return line;
    }

    public View spacer(int heightDp) {
        View space = new View(context);
        space.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
        return space;
    }

    public LinearLayout toggleRow(String title, String description, boolean checked,
            boolean showDivider, java.util.function.Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(58f));
        row.setPadding(0, dp(6f), 0, dp(6f));
        row.setClickable(true);
        row.setFocusable(false);
        row.setBackground(VariantCPalette.ripple(context,
                new GradientDrawable(), 0x1F1F1B16));

        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView titleView = text(title, 14.5f, VariantCPalette.INK, 1);
        labels.addView(titleView);
        if (description != null && !description.isEmpty()) {
            TextView desc = text(description, 12f, VariantCPalette.MUTED, 0);
            desc.setPadding(0, dp(2f), dp(8f), 0);
            labels.addView(desc);
        }
        row.addView(labels);

        SwitchMaterial toggle = new SwitchMaterial(context);
        toggle.setChecked(checked);
        toggle.setContentDescription(title);
        toggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (onChange != null) onChange.accept(isChecked);
        });
        row.addView(toggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> toggle.toggle());

        if (showDivider) {
            LinearLayout wrap = new LinearLayout(context);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.addView(row);
            wrap.addView(divider());
            return wrap;
        }
        return row;
    }

    public View inset(LinearLayout content, int left, int top, int right, int bottom) {
        content.setPadding(dp(left), dp(top), dp(right), dp(bottom));
        return content;
    }

    public static int contrastText(int background) {
        double lum = luminance(background);
        return lum > 0.55 ? VariantCPalette.INK : VariantCPalette.WHITE;
    }

    private static double luminance(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }
}
