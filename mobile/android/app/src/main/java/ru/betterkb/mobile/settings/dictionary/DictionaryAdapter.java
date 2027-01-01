package ru.betterkb.mobile.settings.dictionary;

import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Recycler adapter for dictionary rows with per-tab action labels. */
final class DictionaryAdapter extends RecyclerView.Adapter<DictionaryAdapter.Holder> {
    interface Host {
        List<String> visibleItems();

        int tab();

        CharSequence highlight(String word, String query, int baseColor, int accentColor);

        void onBlock(String word);

        void onUnblock(String word);

        void onForget(String word);
    }

    private final SettingsUiKit ui;
    private final SettingsPalette palette;
    private final Host host;
    private final String subBlocked;
    private final String subLearned;
    private final String subOwn;
    private final String blockLabel;
    private final String unblockLabel;
    private final String forgetLabel;
    private String query = "";

    DictionaryAdapter(SettingsUiKit ui, SettingsPalette palette, Host host) {
        this.ui = ui;
        this.palette = palette;
        this.host = host;
        this.subBlocked = ui.context.getString(R.string.variant_final_dict_row_blocked);
        this.subLearned = ui.context.getString(R.string.variant_final_dict_row_learned);
        this.subOwn = ui.context.getString(R.string.variant_final_dict_row_own);
        this.blockLabel = ui.context.getString(R.string.variant_final_dict_action_block);
        this.unblockLabel = ui.context.getString(R.string.variant_final_dict_action_unblock);
        this.forgetLabel = ui.context.getString(R.string.variant_final_dict_action_forget);
    }

    void setQuery(String value) {
        query = value == null ? "" : value;
    }

    private int dp(float value) {
        return ui.dp(value);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LinearLayout wrapper = ui.column();
        wrapper.setLayoutParams(new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(65f)));
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12f), dp(6f), dp(8f), dp(6f));
        row.setBackground(ui.rowRipple());
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = ui.heading("", 14.5f, palette.ink);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        TextView sub = ui.body("", 11.5f, palette.muted);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(1f);
        texts.addView(title);
        texts.addView(sub, subLp);
        row.addView(texts);
        TextView block = action(blockLabel, palette.ink);
        row.addView(block);
        TextView forget = action(forgetLabel, palette.warn);
        row.addView(forget);
        wrapper.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
        View divider = ui.divider();
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
        divLp.leftMargin = dp(12f);
        wrapper.addView(divider, divLp);
        Holder holder = new Holder(wrapper, row, title, sub, block, forget, divider);
        block.setOnClickListener(v -> {
            String word = holder.word;
            if (word == null || word.isEmpty()) return;
            if (host.tab() == 1) host.onUnblock(word);
            else host.onBlock(word);
        });
        forget.setOnClickListener(v -> {
            String word = holder.word;
            if (word == null || word.isEmpty()) return;
            host.onForget(word);
        });
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final String word = host.visibleItems().get(position);
        holder.word = word;
        holder.title.setText(query.isEmpty() ? word
                : host.highlight(word, query, palette.ink, palette.accentText));
        int tab = host.tab();
        String subText = tab == 1 ? subBlocked : (tab == 2 ? subLearned : subOwn);
        holder.sub.setText(subText);
        if (tab == 1) {
            holder.block.setVisibility(View.VISIBLE);
            holder.block.setText(unblockLabel);
            holder.block.setContentDescription(unblockLabel + " " + word);
            holder.forget.setVisibility(View.GONE);
        } else {
            holder.block.setVisibility(View.VISIBLE);
            holder.block.setText(blockLabel);
            holder.block.setContentDescription(blockLabel + " " + word);
            holder.forget.setVisibility(View.VISIBLE);
            holder.forget.setContentDescription(forgetLabel + " " + word);
        }
        holder.divider.setVisibility(position < getItemCount() - 1
                ? View.VISIBLE : View.GONE);
        holder.row.setContentDescription(word + ", " + subText);
    }

    @Override
    public int getItemCount() {
        return host.visibleItems().size();
    }

    private TextView action(String label, int color) {
        TextView action = ui.text(label, 11.5f, color, ui.semibold());
        action.setGravity(Gravity.CENTER);
        action.setSingleLine(true);
        action.setMinHeight(dp(40f));
        action.setMinWidth(dp(52f));
        action.setPadding(dp(8f), dp(6f), dp(8f), dp(6f));
        action.setBackground(ui.ripple(ui.roundedStroke(palette.cardSoft, palette.line,
                1f, 10f), palette.withAlpha(palette.ink, 0x16)));
        action.setClickable(true);
        action.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40f));
        lp.leftMargin = dp(4f);
        action.setLayoutParams(lp);
        return action;
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final TextView title;
        final TextView sub;
        final TextView block;
        final TextView forget;
        final View divider;
        String word = "";

        Holder(LinearLayout wrapper, LinearLayout row, TextView title, TextView sub,
                TextView block, TextView forget, View divider) {
            super(wrapper);
            this.row = row;
            this.title = title;
            this.sub = sub;
            this.block = block;
            this.forget = forget;
            this.divider = divider;
        }
    }
}
