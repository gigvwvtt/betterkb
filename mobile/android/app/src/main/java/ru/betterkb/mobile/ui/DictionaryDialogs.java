package ru.betterkb.mobile.ui;

import static ru.betterkb.mobile.ui.DialogChrome.*;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.KeyboardView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Dictionary management, export/import and learned-word manager dialogs. */
final class DictionaryDialogs {
    private DictionaryDialogs() {}

    public static void showDictionary(Context c, KeyboardView kv) {
        final Engine e = resolveDictionaryEngine(c, kv);
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        Dialog dialog = new Dialog(c);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 14), (int) dp(c, 12), (int) dp(c, 14), (int) dp(c, 12));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);
        TextView title = new TextView(c);
        title.setText(R.string.dictionary_title);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        TextView info = new TextView(c);
        info.setTextColor(fg & 0xCCFFFFFF);
        info.setTextSize(12.5f);
        updateDictionaryInfo(c, info, e);
        info.setPadding(0, (int) dp(c, 6), 0, (int) dp(c, 6));
        root.addView(info);

        final TextView learnedInfo = new TextView(c);
        final Runnable refreshLearned = () -> {
            if (e.flag("flag_incognito")) {
                learnedInfo.setText(c.getString(R.string.learned_words_count, e.learnedWords().size()));
            }
        };
        if (e.flag("flag_incognito")) {
            learnedInfo.setTextColor(fg & 0xCCFFFFFF);
            learnedInfo.setTextSize(12.5f);
            refreshLearned.run();
            root.addView(learnedInfo);
            TextView learnedBtn = button(c, c.getString(R.string.learned_words_button),
                    t.buttonBg, readable(t.buttonBg, fg));
            learnedBtn.setOnClickListener(v -> showLearnedWords(c, kv, () -> {
                updateDictionaryInfo(c, info, e);
                refreshLearned.run();
                if (kv != null) kv.invalidate();
            }));
            root.addView(learnedBtn, wrapParams(c, 6));
        }

        EditText input = new EditText(c);
        input.setHint(R.string.dictionary_input_hint);
        input.setTextColor(fg);
        input.setHintTextColor(fg & 0x80FFFFFF);
        input.setSingleLine(true);
        root.addView(input);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[][] actions = {
                {c.getString(R.string.dictionary_button_add), "add"},
                {c.getString(R.string.dictionary_button_remove), "remove"},
                {c.getString(R.string.dictionary_button_block), "block"},
                {c.getString(R.string.dictionary_button_unblock), "unblock"}
        };
        for (String[] a : actions) {
            TextView b = button(c, a[0], ac, readable(ac, 0xFFFFFFFF));
            b.setTextSize(12f);
            b.setOnClickListener(v -> {
                String w = input.getText().toString().trim();
                if (w.isEmpty()) return;
                switch (a[1]) {
                    case "add": e.addWord(w); break;
                    case "remove": e.removeWord(w); break;
                    case "block": e.blockWord(w); break;
                    case "unblock": e.unblockWord(w); break;
                }
                input.setText("");
                updateDictionaryInfo(c, info, e);
                if (kv != null) kv.invalidate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.topMargin = (int) dp(c, 6);
            lp.rightMargin = (int) dp(c, 3);
            row.addView(b, lp);
        }
        root.addView(row);

        File dir = c.getExternalFilesDir(null);
        if (dir == null) dir = c.getFilesDir();
        final File dirF = dir;
        LinearLayout row2 = new LinearLayout(c);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        TextView expJson = button(c, c.getString(R.string.dictionary_export_json),
                t.buttonBg, readable(t.buttonBg, fg));
        expJson.setOnClickListener(v -> {
            File out = new File(dirF, "Fleksy-dictionary.json");
            writeFile(out, e.transferExport(true));
            toast(c, c.getString(R.string.dictionary_saved, out));
        });
        row2.addView(expJson, wrapParams(c, 4));
        TextView expTxt = button(c, c.getString(R.string.dictionary_export_txt),
                t.buttonBg, readable(t.buttonBg, fg));
        expTxt.setOnClickListener(v -> {
            File out = new File(dirF, "Fleksy-dictionary.txt");
            writeFile(out, e.transferExport(false));
            toast(c, c.getString(R.string.dictionary_saved, out));
        });
        row2.addView(expTxt, wrapParams(c, 4));
        TextView imp = button(c, c.getString(R.string.dictionary_import),
                t.buttonBg, readable(t.buttonBg, fg));
        imp.setOnClickListener(v -> {
            File jf = new File(dirF, "Fleksy-dictionary.json");
            File tf = new File(dirF, "Fleksy-dictionary.txt");
            File src = jf.isFile() ? jf : (tf.isFile() ? tf : null);
            if (src == null) {
                toast(c, c.getString(R.string.dictionary_file_missing, dirF));
                return;
            }
            String content = readFile(src);
            int n = e.transferImport(content);
            e.flushState();
            toast(c, c.getString(R.string.dictionary_imported, n));
            updateDictionaryInfo(c, info, e);
            if (kv != null) kv.syncFromEngine();
        });
        row2.addView(imp, wrapParams(c, 4));
        root.addView(row2);

        TextView pathInfo = new TextView(c);
        pathInfo.setText(c.getString(R.string.dictionary_files, dirF.getAbsolutePath()));
        pathInfo.setTextColor(fg & 0x80FFFFFF);
        pathInfo.setTextSize(10.5f);
        root.addView(pathInfo);
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, wrapParams(c, 10));
        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    public static void showLearnedWords(Context c, KeyboardView kv) {
        showLearnedWords(c, kv, null);
    }

    private static void showLearnedWords(Context c, KeyboardView kv, Runnable onChanged) {
        final Engine e = resolveDictionaryEngine(c, kv);
        if (e == null || !e.isOpen()) return;
        Engine.Theme t = e.theme();
        int bg = bgColor(t), fg = fgColor(t), ac = accent(t);
        Dialog dialog = new Dialog(c);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) dp(c, 14), (int) dp(c, 12), (int) dp(c, 14), (int) dp(c, 12));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(bg);
        bgd.setCornerRadius(dp(c, 16));
        root.setBackground(bgd);

        TextView title = new TextView(c);
        title.setTextColor(fg);
        title.setTextSize(18f);
        root.addView(title);

        LinearLayout listBox = new LinearLayout(c);
        listBox.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(c);
        scroll.addView(listBox);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(c, 300));
        scroll.setLayoutParams(scrollLp);
        root.addView(scroll);

        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            List<String> words = new ArrayList<>(e.learnedWords());
            title.setText(c.getString(R.string.learned_words_title, words.size()));
            listBox.removeAllViews();
            if (words.isEmpty()) {
                TextView empty = new TextView(c);
                empty.setText(R.string.learned_words_empty);
                empty.setTextColor(fg & 0xCCFFFFFF);
                empty.setTextSize(13f);
                listBox.addView(empty);
            }
            for (String w : words) {
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                TextView label = new TextView(c);
                label.setText(w);
                label.setTextColor(fg);
                label.setTextSize(14f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.topMargin = (int) dp(c, 4);
                row.addView(label, lp);
                TextView del = button(c, c.getString(R.string.learned_words_delete),
                        t.buttonBg, readable(t.buttonBg, fg));
                del.setTextSize(12f);
                del.setOnClickListener(v -> {
                    e.removeLearnedWord(w);
                    if (kv != null) kv.invalidate();
                    if (onChanged != null) onChanged.run();
                    refresh[0].run();
                });
                row.addView(del, wrapParams(c, 4));
                listBox.addView(row);
            }
        };
        refresh[0].run();

        TextView clear = button(c, c.getString(R.string.learned_words_clear_all),
                ac, readable(ac, 0xFFFFFFFF));
        clear.setOnClickListener(v -> {
            e.clearLearnedWords();
            if (kv != null) kv.invalidate();
            if (onChanged != null) onChanged.run();
            refresh[0].run();
        });
        root.addView(clear, wrapParams(c, 10));
        TextView close = button(c, c.getString(R.string.dialog_close), t.buttonBg,
                readable(t.buttonBg, fg));
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close, wrapParams(c, 4));

        dialog.setContentView(root);
        styleDialog(dialog, t);
        showDialog(dialog, c, kv);
    }

    private static Engine resolveDictionaryEngine(Context c, KeyboardView kv) {
        Engine engine = kv != null ? kv.engine() : null;
        if (engine == null || !engine.isOpen()) {
            engine = c instanceof Activity ? EngineHolder.get(c) : null;
        }
        return engine;
    }

    private static void updateDictionaryInfo(Context c, TextView info, Engine e) {
        info.setText(c.getString(R.string.dictionary_info_full,
                e.userWords().size(), joinLimited(e.userWords(), 60),
                e.blockedWords().size(), joinLimited(e.blockedWords(), 40)));
    }

    private static String joinLimited(List<String> list, int limit) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size() && i < limit; i++) {
            if (i > 0) sb.append(", ");
            sb.append(list.get(i));
        }
        if (list.size() > limit) sb.append(" …");
        return sb.toString();
    }

    private static void writeFile(File f, String content) {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static String readFile(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 4 * 1024 * 1024)];
            int off = 0;
            while (off < b.length) {
                int n = in.read(b, off, b.length - off);
                if (n < 0) break;
                off += n;
            }
            return new String(b, 0, off, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }
}
