package ru.betterkb.mobile.settings.language;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.List;
import java.util.Locale;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.EngineGateway;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Recycler adapter for the two-row language selector with palette-tinted radios. */
final class LanguageAdapter extends RecyclerView.Adapter<LanguageAdapter.Holder> {
    interface Listener {
        void onSelect(String code);
    }

    private final List<LanguageOption> options;
    private final SettingsUiKit ui;
    private final SettingsPalette palette;
    private final EngineGateway engine;
    private final Listener listener;

    LanguageAdapter(List<LanguageOption> options, SettingsUiKit ui, SettingsPalette palette,
            EngineGateway engine, Listener listener) {
        this.options = options;
        this.ui = ui;
        this.palette = palette;
        this.engine = engine;
        this.listener = listener;
    }

    private int dp(float value) {
        return ui.dp(value);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LinearLayout wrapper = ui.column();
        wrapper.setLayoutParams(new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(68f));
        row.setPadding(dp(16f), dp(12f), dp(10f), dp(12f));
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = ui.heading("", 15.5f, palette.ink);
        TextView sub = ui.body("", 12f, palette.muted);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        texts.addView(title);
        texts.addView(sub, subLp);
        row.addView(texts);
        FrameLayout radioBox = new FrameLayout(ui.context);
        MaterialRadioButton radio = new MaterialRadioButton(ui.context);
        radio.setClickable(false);
        radio.setFocusable(false);
        radio.setGravity(Gravity.CENTER);
        radio.setButtonTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{palette.accent, palette.lineStrong}));
        radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        radioBox.addView(radio, new FrameLayout.LayoutParams(dp(48f), dp(48f), Gravity.CENTER));
        row.addView(radioBox, new LinearLayout.LayoutParams(dp(48f), dp(48f)));
        wrapper.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View divider = ui.divider();
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
        divLp.leftMargin = dp(16f);
        wrapper.addView(divider, divLp);
        return new Holder(wrapper, row, title, sub, radio, divider);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final LanguageOption option = options.get(position);
        holder.title.setText(option.title);
        holder.sub.setText(option.subtitle);
        String current = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        holder.radio.setChecked(option.code.equals(current));
        holder.row.setContentDescription(option.title + ", " + option.subtitle);
        holder.row.setOnClickListener(v -> listener.onSelect(option.code));
        holder.divider.setVisibility(position < options.size() - 1
                ? View.VISIBLE : View.GONE);
    }

    @Override
    public int getItemCount() {
        return options.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final TextView title;
        final TextView sub;
        final MaterialRadioButton radio;
        final View divider;

        Holder(LinearLayout wrapper, LinearLayout row, TextView title, TextView sub,
                MaterialRadioButton radio, View divider) {
            super(wrapper);
            this.row = row;
            this.title = title;
            this.sub = sub;
            this.radio = radio;
            this.divider = divider;
        }
    }
}
