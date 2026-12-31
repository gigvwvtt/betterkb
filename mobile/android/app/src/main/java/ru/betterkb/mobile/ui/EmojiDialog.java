package ru.betterkb.mobile.ui;

import static ru.betterkb.mobile.ui.DialogChrome.*;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.KeyboardView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Legacy emoji dialog. The keyboard now uses the in-place emoji panel; kept for API compatibility. */
final class EmojiDialog {
    private EmojiDialog() {}

    private static String readAsset(Context c, String path) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open(path), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static void showEmoji(Context c, KeyboardView kv) {
        Engine e = kv.engine();
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        Map<String, List<String>> categories = new LinkedHashMap<>();
        String[] catKeys = {"face", "flower", "cake", "car", "ball", "crown", "triangle", "flag"};
        String[] catNames = {
                c.getString(R.string.emoji_category_face),
                c.getString(R.string.emoji_category_flower),
                c.getString(R.string.emoji_category_cake),
                c.getString(R.string.emoji_category_car),
                c.getString(R.string.emoji_category_ball),
                c.getString(R.string.emoji_category_crown),
                c.getString(R.string.emoji_category_triangle),
                c.getString(R.string.emoji_category_flag)
        };
        try {
            JSONObject o = new JSONObject(readAsset(c, "data/emojis.json"));
            for (String key : catKeys) {
                List<String> list = new ArrayList<>();
                JSONArray arr = o.optJSONArray(key);
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) list.add(arr.optString(i));
                }
                if (!list.isEmpty()) categories.put(key, list);
            }
        } catch (Exception ignored) {
        }
        if (categories.isEmpty()) {
            toast(c, c.getString(R.string.emoji_catalog_missing));
            return;
        }
        Dialog dialog = new Dialog(c);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 10), (int) dp(c, 10), (int) dp(c, 10), (int) dp(c, 10));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);

        EditText search = new EditText(c);
        search.setHint(R.string.emoji_search_hint);
        search.setTextColor(fg);
        search.setHintTextColor(fg & 0x80FFFFFF);
        search.setSingleLine(true);
        root.addView(search);

        HorizontalScrollView hs = new HorizontalScrollView(c);
        LinearLayout tabs = new LinearLayout(c);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(tabs);
        root.addView(hs);

        final List<String> items = new ArrayList<>();
        GridView grid = new GridView(c);
        grid.setNumColumns(6);
        grid.setVerticalSpacing((int) dp(c, 4));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 300));
        grid.setLayoutParams(glp);
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return items.size(); }
            @Override public Object getItem(int position) { return items.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = convertView instanceof TextView ? (TextView) convertView : new TextView(c);
                tv.setText(items.get(position));
                tv.setTextSize(26f);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(0, (int) dp(c, 4), 0, (int) dp(c, 4));
                tv.setTextColor(fg);
                return tv;
            }
        };
        grid.setAdapter(adapter);
        root.addView(grid);

        final String[] activeKey = {categories.keySet().iterator().next()};
        Runnable refresh = () -> {
            items.clear();
            String q = search.getText().toString().trim();
            if (!q.isEmpty()) {
                items.addAll(e.emojiSearch(q, 120));
            } else {
                List<String> list = categories.get(activeKey[0]);
                if (list != null) items.addAll(list);
            }
            adapter.notifyDataSetChanged();
        };
        for (int i = 0; i < catKeys.length; i++) {
            final String key = catKeys[i];
            List<String> list = categories.get(key);
            if (list == null || list.isEmpty()) continue;
            String first = list.get(0);
            TextView tab = button(c, first + " " + catNames[i], t.buttonBg, readable(t.buttonBg, fg));
            tab.setTextSize(15f);
            tab.setOnClickListener(v -> {
                activeKey[0] = key;
                search.setText("");
                refresh.run();
            });
            tabs.addView(tab, wrapParams(c, 2));
        }
        grid.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < items.size()) {
                kv.insertText(items.get(position));
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { refresh.run(); }
        });
        LinearLayout bottom = new LinearLayout(c);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        TextView close = button(c, c.getString(R.string.dialog_close), ac,
                readable(ac, 0xFFFFFFFF));
        close.setOnClickListener(v -> dialog.dismiss());
        bottom.addView(close, wrapParams(c, 4));
        root.addView(bottom);
        refresh.run();
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }
}
