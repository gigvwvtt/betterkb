package ru.betterkb.mobile;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Debug-only e2e playground: inline keyboard and test text field. */
public class DebugActivity extends Activity {
    private KeyboardView keyboardView;
    private EditText editText;
    private TextView statusView;
    private TextView themeButton;
    private boolean syncingText = false;
    private ClipboardManager clipboardManager;
    private ClipboardManager.OnPrimaryClipChangedListener clipListener;

    private float density;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EngineHolder.prewarm(this);
        density = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(4));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0B1220, 0xFF101B30});
        root.setBackground(bg);
        setContentView(root);
        applySystemBarInsets(root);

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(26f);
        title.setLineSpacing(0f, 1f);
        title.setIncludeFontPadding(false);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.debug_subtitle);
        subtitle.setTextColor(0xFF94A3B8);
        subtitle.setTextSize(12.5f);
        subtitle.setIncludeFontPadding(false);
        root.addView(subtitle, lpMatchWrap(dp(4)));

        statusView = new TextView(this);
        statusView.setTextSize(12f);
        statusView.setTypeface(Typeface.DEFAULT_BOLD);
        statusView.setPadding(dp(10), dp(5), dp(10), dp(5));
        LinearLayout.LayoutParams statusLp = lpWrapWrap(dp(8));
        statusLp.gravity = Gravity.START;
        root.addView(statusView, statusLp);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = dp(8);
        root.addView(buttons, buttonsLp);

        TextView enableButton = styledButton(getString(R.string.debug_enable_keyboard),
                0xFF60A5FA, 0xFF081120);
        enableButton.setOnClickListener(v -> openSettings());
        buttons.addView(enableButton, weightLp(dp(8)));

        TextView pickButton = styledButton(getString(R.string.debug_pick_keyboard),
                0xFF1E293B, 0xFFE2E8F0);
        pickButton.setOnClickListener(v -> showPicker());
        buttons.addView(pickButton, weightLp(dp(8)));

        TextView settingsButton = styledButton(getString(R.string.debug_settings),
                0xFF1E293B, 0xFFE2E8F0);
        settingsButton.setTextSize(12f);
        settingsButton.setOnClickListener(v -> startActivity(new Intent(DebugActivity.this, SettingsActivity.class)));
        buttons.addView(settingsButton, weightLp(dp(8)));

        editText = new EditText(this);
        editText.setHint(R.string.debug_test_hint);
        editText.setHintTextColor(0xFF64748B);
        editText.setTextColor(Color.WHITE);
        editText.setTextSize(17f);
        editText.setGravity(Gravity.TOP | Gravity.START);
        editText.setPadding(dp(12), dp(10), dp(12), dp(10));
        editText.setMinLines(2);
        editText.setMaxLines(4);
        editText.setBackground(rounded(0xFF16233B, dp(14), 0x33FFFFFF));
        editText.setShowSoftInputOnFocus(false);
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        editLp.topMargin = dp(8);
        root.addView(editText, editLp);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams toolbarLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        toolbarLp.topMargin = dp(6);
        toolbarLp.bottomMargin = dp(2);
        root.addView(toolbar, toolbarLp);

        TextView hint = new TextView(this);
        hint.setText(R.string.debug_hint);
        hint.setTextColor(0xFF64748B);
        hint.setTextSize(10.5f);
        hint.setMaxLines(1);
        toolbar.addView(hint, weightLp(0));

        themeButton = styledButton(getString(R.string.debug_themes), 0xFF1E293B, 0xFFE2E8F0);
        themeButton.setTextSize(12f);
        themeButton.setPadding(dp(10), dp(6), dp(10), dp(6));
        themeButton.setOnClickListener(v -> {
            if (keyboardView != null) UiDialogs.showThemes(this, keyboardView);
        });
        themeButton.setOnLongClickListener(v -> {
            if (keyboardView != null) {
                String name = keyboardView.cycleTheme();
                themeButton.setText(getString(R.string.debug_theme_label, name));
            }
            return true;
        });
        toolbar.addView(themeButton, lpWrapWrap(0));

        keyboardView = new KeyboardView(this);
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                if (syncingText) return;
                syncingText = true;
                editText.setText(text);
                editText.setSelection(text.length());
                syncingText = false;
            }

            @Override
            public void onOpenSettings() {
                startActivity(new Intent(DebugActivity.this, SettingsActivity.class));
            }

            @Override
            public void onOpenEmoji() {
                UiDialogs.showEmoji(DebugActivity.this, keyboardView);
            }

            @Override
            public void onOpenClipboard() {
                UiDialogs.showClipboard(DebugActivity.this, keyboardView);
            }

            @Override
            public void onOpenEditor() {
                UiDialogs.showEditor(DebugActivity.this, keyboardView);
            }

            @Override
            public void onOpenLauncher() {
                UiDialogs.showLauncher(DebugActivity.this, keyboardView);
            }

            @Override
            public void onOpenThemes() {
                UiDialogs.showThemes(DebugActivity.this, keyboardView);
            }

            @Override
            public void onThemeChanged(Engine.Theme theme) {
                if (themeButton != null && theme != null) {
                    themeButton.setText(getString(R.string.debug_theme_label, theme.name));
                }
            }

            @Override
            public void onSelectionChanged(int start, int end) {
                if (editText == null || keyboardView == null || keyboardView.engine() == null) return;
                if (editText.getText().toString().equals(keyboardView.engine().text())) {
                    try {
                        editText.setSelection(Math.max(0, Math.min(start, editText.length())),
                                Math.max(0, Math.min(end, editText.length())));
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        });
        LinearLayout.LayoutParams kbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        root.addView(keyboardView, kbLp);

        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (syncingText || keyboardView == null) return;
                keyboardView.resetText(s == null ? "" : s.toString());
            }
        });

        keyboardView.start(EngineData.ensure(this));
        String themeName = keyboardView.themeName();
        if (!themeName.isEmpty()) {
            themeButton.setText(getString(R.string.debug_theme_label, themeName));
        }
        clipboardManager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboardManager != null) {
            clipListener = () -> {
                try {
                    if (keyboardView == null || !keyboardView.isReady()) return;
                    if (!clipboardManager.hasPrimaryClip()) return;
                    ClipData clip = clipboardManager.getPrimaryClip();
                    if (clip == null || clip.getItemCount() == 0) return;
                    CharSequence cs = clip.getItemAt(0).coerceToText(this);
                    if (cs != null && !cs.toString().trim().isEmpty()) {
                        keyboardView.rememberClip(cs.toString());
                    }
                } catch (RuntimeException ignored) {
                }
            };
            clipboardManager.addPrimaryClipChangedListener(clipListener);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (keyboardView != null && keyboardView.isReady()) keyboardView.reloadFromState();
        updateStatus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (keyboardView != null && keyboardView.engine() != null) {
            keyboardView.engine().flushState();
        }
    }

    @Override
    protected void onDestroy() {
        if (clipboardManager != null && clipListener != null) {
            try {
                clipboardManager.removePrimaryClipChangedListener(clipListener);
            } catch (Exception ignored) {
            }
        }
        if (keyboardView != null) {
            keyboardView.release();
        }
        super.onDestroy();
    }

    private void updateStatus() {
        boolean enabled = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            List<InputMethodInfo> list = imm.getEnabledInputMethodList();
            for (InputMethodInfo info : list) {
                if (getPackageName().equals(info.getPackageName())) {
                    enabled = true;
                    break;
                }
            }
        }
        if (enabled) {
            statusView.setText(R.string.debug_status_enabled);
            statusView.setTextColor(0xFF34D399);
            statusView.setBackground(rounded(0x1F34D399, dp(20), 0x5534D399));
        } else {
            statusView.setText(R.string.debug_status_disabled);
            statusView.setTextColor(0xFFFBBF24);
            statusView.setBackground(rounded(0x1FFBBF24, dp(20), 0x55FBBF24));
        }
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        } catch (Exception ignored) {
            showPicker();
        }
    }

    private void showPicker() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    private TextView styledButton(String label, int bg, int fg) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextColor(fg);
        v.setTextSize(13.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(14), dp(11), dp(14), dp(11));
        v.setBackground(rounded(bg, dp(12), 0));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    /**
     * Android 15+ draws the activity edge-to-edge; reserve the system bar and
     * cutout areas so the title and inline keyboard stay on screen.
     */
    private void applySystemBarInsets(View root) {
        EdgeToEdge.apply(this, root);
    }

    private GradientDrawable rounded(int color, float radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        if (strokeColor != 0) d.setStroke(Math.max(1, (int) dp(1)), strokeColor);
        return d;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private LinearLayout.LayoutParams lpMatchWrap(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = top;
        return p;
    }

    private LinearLayout.LayoutParams lpWrapWrap(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = top;
        return p;
    }

    private LinearLayout.LayoutParams weightLp(int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(margin, 0, margin, 0);
        return p;
    }
}
