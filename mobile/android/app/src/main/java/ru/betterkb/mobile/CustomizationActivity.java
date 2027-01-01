package ru.betterkb.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.EdgeToEdge;
import ru.betterkb.mobile.ui.IconStyle;
import ru.betterkb.mobile.ui.KeyHints;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardFonts;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardTextSize;
import ru.betterkb.mobile.ui.KeyboardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Native customization screen with a live, interactive keyboard preview.
 * Theme, font, icon style and size changes apply and persist immediately, and
 * the screen chrome follows the active theme palette.
 */
public class CustomizationActivity extends AppCompatActivity {
    private SharedPreferences prefs;
    private View root;
    private MaterialToolbar toolbar;
    private KeyboardView keyboardView;
    private TextView previewText;
    private TextView themeLabel;
    private TextView themeCounter;
    private TextView swipeHint;
    private TextView fontTitle;
    private TextView textSizeTitle;
    private TextView keyOptionsTitle;
    private TextView iconTitle;
    private TextView sizeTitle;
    private TextView sizeValue;
    private RecyclerView themePager;
    private LinearLayoutManager themeLayout;
    private PagerSnapHelper snapHelper;
    private ThemeAdapter themeAdapter;
    private ChipGroup fontGroup;
    private ChipGroup textSizeGroup;
    private ChipGroup keyOptionsGroup;
    private MaterialButtonToggleGroup iconGroup;
    private MaterialButton iconOutline;
    private MaterialButton iconFilled;
    private Slider sizeSlider;

    private final List<Engine.Theme> themes = new ArrayList<>();
    private Engine.Theme chromeTheme = new Engine.Theme();
    private int chromeSurface;
    private int chromeKeyFg;
    private int chromeSecondary;
    private int chromeAccent;
    private int chromeActionFg;
    private int chromeButtonBg;
    private int chromeButtonFg;
    private int currentThemePos = 0;
    private boolean restoring = true;
    private float previewDownX;
    private float previewDownY;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);
        setContentView(R.layout.activity_customization);
        root = findViewById(R.id.customization_root);
        EdgeToEdge.apply(this, root);

        toolbar = findViewById(R.id.customization_toolbar);
        toolbar.setNavigationContentDescription(R.string.customization_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.customization_menu);
        toolbar.setOnMenuItemClickListener(this::onToolbarMenu);

        previewText = findViewById(R.id.customization_preview_text);
        themeLabel = findViewById(R.id.customization_theme_label);
        themeCounter = findViewById(R.id.customization_theme_counter);
        swipeHint = findViewById(R.id.customization_swipe_hint);
        fontTitle = findViewById(R.id.customization_font_title);
        textSizeTitle = findViewById(R.id.customization_text_size_title);
        keyOptionsTitle = findViewById(R.id.customization_key_options_title);
        iconTitle = findViewById(R.id.customization_icon_title);
        sizeTitle = findViewById(R.id.customization_size_title);
        sizeValue = findViewById(R.id.customization_size_value);
        themePager = findViewById(R.id.customization_theme_pager);
        fontGroup = findViewById(R.id.customization_font_group);
        textSizeGroup = findViewById(R.id.customization_text_size_group);
        keyOptionsGroup = findViewById(R.id.customization_key_options_group);
        iconGroup = findViewById(R.id.customization_icon_group);
        sizeSlider = findViewById(R.id.customization_size_slider);
        keyboardView = findViewById(R.id.customization_keyboard);

        previewText.setContentDescription(getString(R.string.customization_preview_hint));
        previewText.setOnTouchListener(this::onPreviewTouch);

        themeLayout = new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false);
        themePager.setLayoutManager(themeLayout);
        snapHelper = new PagerSnapHelper();
        snapHelper.attachToRecyclerView(themePager);
        themeAdapter = new ThemeAdapter(themes, pos -> selectThemeFromUser(pos));
        themePager.setAdapter(themeAdapter);
        themePager.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    syncThemeFromSnap();
                }
            }
        });

        buildIconButtons();
        sizeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser || restoring) return;
            int index = Math.max(0, Math.min(KeyboardSize.KEYS.length - 1,
                    Math.round(value)));
            applySize(KeyboardSize.KEYS[index]);
        });

        keyboardView.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                updatePreviewText(text);
            }

            @Override
            public void onThemeChanged(Engine.Theme theme) {
                updateThemeCounter();
                applyChrome(theme);
            }
        });

        applyChrome(chromeTheme);
        EngineHolder.prewarm(this);
        keyboardView.start();
        EngineHolder.whenReady(this, engine -> {
            if (isFinishing() || isDestroyed() || engine == null || !engine.isOpen()) return;
            bindEngine(engine);
        });
    }

    private boolean onToolbarMenu(MenuItem item) {
        if (item.getItemId() == R.id.action_done) {
            finish();
            return true;
        }
        return false;
    }

    private void buildIconButtons() {
        iconOutline = new MaterialButton(this);
        iconOutline.setId(View.generateViewId());
        iconOutline.setText(R.string.customization_icon_outline);
        iconOutline.setCheckable(true);
        iconFilled = new MaterialButton(this);
        iconFilled.setId(View.generateViewId());
        iconFilled.setText(R.string.customization_icon_filled);
        iconFilled.setCheckable(true);
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(14f * density);
        int padV = Math.round(8f * density);
        iconOutline.setPadding(padH, padV, padH, padV);
        iconFilled.setPadding(padH, padV, padH, padV);
        iconOutline.setMinWidth(Math.round(88f * density));
        iconFilled.setMinWidth(Math.round(88f * density));
        iconOutline.setInsetTop(0);
        iconOutline.setInsetBottom(0);
        iconFilled.setInsetTop(0);
        iconFilled.setInsetBottom(0);
        iconGroup.addView(iconOutline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        iconGroup.addView(iconFilled, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        iconGroup.setSingleSelection(true);
        iconGroup.setSelectionRequired(true);
        iconGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked || restoring) return;
            if (checkedId == iconOutline.getId()) applyIconStyle(IconStyle.OUTLINE);
            else if (checkedId == iconFilled.getId()) applyIconStyle(IconStyle.FILLED);
        });
    }

    private boolean isNightMode() {
        return ThemeResolver.isNightMode(getResources().getConfiguration().uiMode);
    }

    private Engine.Theme resolveSystemPreview() {
        String key = ThemeResolver.resolveSystemKey(isNightMode());
        for (Engine.Theme theme : themes) {
            if (theme.key.equals(key)) return theme;
        }
        if (keyboardView != null && keyboardView.isReady()) {
            return keyboardView.engine().theme();
        }
        return chromeTheme;
    }

    private void bindEngine(Engine engine) {
        restoring = true;
        themes.clear();
        themes.addAll(engine.themes());
        themeAdapter.setSystemTheme(resolveSystemPreview());
        themeAdapter.notifyDataSetChanged();
        themeCounter.setVisibility(themes.isEmpty() ? View.GONE : View.VISIBLE);
        String pref = prefs.getString("theme", "");
        String selectedKey = ThemeResolver.isSystem(pref)
                ? ThemeResolver.SYSTEM_KEY : engine.theme().key;
        currentThemePos = 0;
        boolean matched = false;
        for (int i = 0; i < themes.size(); i++) {
            if (themes.get(i).key.equals(selectedKey)) {
                currentThemePos = i;
                matched = true;
                break;
            }
        }
        if (!matched) {
            for (int i = 0; i < themes.size(); i++) {
                if (themes.get(i).key.equals(engine.theme().key)) {
                    currentThemePos = i;
                    break;
                }
            }
        }
        themeAdapter.setSelected(currentThemePos);
        if (!themes.isEmpty()) {
            final int scrollPos = currentThemePos;
            themePager.post(() -> themePager.scrollToPosition(scrollPos));
        }
        buildFontChips();
        buildTextSizeChips();
        buildKeyOptionChips();
        String style = IconStyle.normalize(prefs.getString(IconStyle.PREFS_KEY, IconStyle.OUTLINE));
        prefs.edit().putString(IconStyle.PREFS_KEY, style).apply();
        iconGroup.check(IconStyle.FILLED.equals(style) ? iconFilled.getId() : iconOutline.getId());
        String size = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        int sizeIndex = KeyboardSize.index(size);
        sizeSlider.setValue(sizeIndex);
        sizeValue.setText(size);
        keyboardView.reloadFromState();
        selectKeyOptionChips();
        applyChrome(keyboardView.engine().theme());
        updatePreviewText(engine.text());
        updateThemeCounter();
        restoring = false;
    }

    private void buildFontChips() {
        fontGroup.removeAllViews();
        String current = KeyboardFonts.normalize(
                prefs.getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE));
        prefs.edit().putString(KeyboardFonts.PREFS_KEY, current).apply();
        for (KeyboardFonts.Entry entry : KeyboardFonts.selectable()) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(entry.name);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(true);
            chip.setTag(entry.file);
            chip.setContentDescription(entry.name);
            chip.setChecked(entry.file.equals(current));
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (!checked || restoring) return;
                applyFont(entry.file);
            });
            fontGroup.addView(chip);
        }
        styleFontChips(chromeTheme);
    }

    private void buildTextSizeChips() {
        textSizeGroup.removeAllViews();
        String current = KeyboardTextSize.normalize(
                prefs.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        prefs.edit().putString(KeyboardTextSize.PREFS_KEY, current).apply();
        for (String key : KeyboardTextSize.KEYS) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            String label = textSizeLabel(key);
            chip.setText(label);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(true);
            chip.setTag(key);
            chip.setContentDescription(label);
            chip.setChecked(key.equals(current));
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (!checked || restoring) return;
                applyKeyTextSize(key);
            });
            textSizeGroup.addView(chip);
        }
        styleFontChips(chromeTheme);
    }

    private void buildKeyOptionChips() {
        keyOptionsGroup.removeAllViews();
        boolean transparent = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        boolean hints = KeyHints.normalize(prefs.getBoolean(
                KeyHints.PREFS_KEY, KeyHints.DEFAULT));
        addKeyOptionChip("transparent", getString(R.string.transparent_keys_title), transparent);
        addKeyOptionChip("key_hints", getString(R.string.key_hints_title), hints);
        styleChipGroup(keyOptionsGroup, chromeTheme);
    }

    private void addKeyOptionChip(String tag, String label, boolean checked) {
        Chip chip = new Chip(this);
        chip.setId(View.generateViewId());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(true);
        chip.setTag(tag);
        chip.setContentDescription(label);
        chip.setChecked(checked);
        chip.setOnCheckedChangeListener((button, isChecked) -> {
            if (restoring) return;
            if ("transparent".equals(tag)) applyTransparentKeys(isChecked);
            else if ("key_hints".equals(tag)) applyKeyHints(isChecked);
        });
        keyOptionsGroup.addView(chip);
    }

    private void selectKeyOptionChips() {
        if (keyOptionsGroup == null) return;
        boolean transparent = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        boolean hints = KeyHints.normalize(prefs.getBoolean(
                KeyHints.PREFS_KEY, KeyHints.DEFAULT));
        boolean wasRestoring = restoring;
        restoring = true;
        for (int i = 0; i < keyOptionsGroup.getChildCount(); i++) {
            View child = keyOptionsGroup.getChildAt(i);
            if (!(child instanceof Chip)) continue;
            Chip chip = (Chip) child;
            String tag = String.valueOf(chip.getTag());
            if ("transparent".equals(tag)) chip.setChecked(transparent);
            else if ("key_hints".equals(tag)) chip.setChecked(hints);
        }
        restoring = wasRestoring;
    }

    private void applyTransparentKeys(boolean enabled) {
        keyboardView.setTransparentKeys(enabled);
        selectKeyOptionChips();
        BetterKbService.notifySettingsChanged();
    }

    private void applyKeyHints(boolean enabled) {
        keyboardView.setKeyHintsEnabled(enabled);
        selectKeyOptionChips();
        BetterKbService.notifySettingsChanged();
    }

    private String textSizeLabel(String key) {
        if (KeyboardTextSize.SMALL.equals(key)) return getString(R.string.key_text_size_small);
        if (KeyboardTextSize.LARGE.equals(key)) return getString(R.string.key_text_size_large);
        if (KeyboardTextSize.XLARGE.equals(key)) return getString(R.string.key_text_size_xlarge);
        return getString(R.string.key_text_size_adaptive);
    }

    private void applyKeyTextSize(String key) {
        String normalized = KeyboardTextSize.normalize(key);
        keyboardView.setKeyTextSize(normalized);
        selectTextSizeChip(normalized);
        BetterKbService.notifySettingsChanged();
    }

    private void selectTextSizeChip(String key) {
        if (textSizeGroup == null) return;
        boolean wasRestoring = restoring;
        restoring = true;
        for (int i = 0; i < textSizeGroup.getChildCount(); i++) {
            View child = textSizeGroup.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                chip.setChecked(key.equals(chip.getTag()));
            }
        }
        restoring = wasRestoring;
    }

    private void selectThemeFromUser(int position) {
        if (themes.isEmpty()) return;
        int wrapped = ((position % themes.size()) + themes.size()) % themes.size();
        applyTheme(wrapped);
        themePager.smoothScrollToPosition(wrapped);
    }

    private void syncThemeFromSnap() {
        if (themes.isEmpty() || !keyboardView.isReady()) return;
        View snapped = snapHelper.findSnapView(themeLayout);
        if (snapped == null) return;
        int pos = themeLayout.getPosition(snapped);
        if (pos < 0 || pos >= themes.size()) return;
        if (pos != currentThemePos) applyTheme(pos);
    }

    private void applyTheme(int position) {
        if (themes.isEmpty() || !keyboardView.isReady()) return;
        Engine.Theme theme = themes.get(position);
        if (!keyboardView.setTheme(theme.key)) return;
        currentThemePos = position;
        themeAdapter.setSelected(position);
        themeAdapter.setSystemTheme(resolveSystemPreview());
        themeAdapter.notifyDataSetChanged();
        applyChrome(keyboardView.engine().theme());
        updateThemeCounter();
        BetterKbService.notifySettingsChanged();
    }

    private void stepTheme(int delta) {
        if (themes.isEmpty() || !keyboardView.isReady()) return;
        selectThemeFromUser(currentThemePos + delta);
    }

    private void applyFont(String file) {
        String normalized = KeyboardFonts.normalize(file);
        prefs.edit().putString(KeyboardFonts.PREFS_KEY, normalized).apply();
        keyboardView.reloadAppearance();
        selectFontChip(normalized);
        BetterKbService.notifySettingsChanged();
    }

    private void selectFontChip(String file) {
        boolean wasRestoring = restoring;
        restoring = true;
        for (int i = 0; i < fontGroup.getChildCount(); i++) {
            View child = fontGroup.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                chip.setChecked(file.equals(chip.getTag()));
            }
        }
        restoring = wasRestoring;
    }

    private void applyIconStyle(String style) {
        String normalized = IconStyle.normalize(style);
        prefs.edit().putString(IconStyle.PREFS_KEY, normalized).apply();
        keyboardView.reloadAppearance();
        boolean wasRestoring = restoring;
        restoring = true;
        iconGroup.check(IconStyle.FILLED.equals(normalized)
                ? iconFilled.getId() : iconOutline.getId());
        restoring = wasRestoring;
        BetterKbService.notifySettingsChanged();
    }

    private void applySize(String key) {
        String normalized = KeyboardSize.normalize(key);
        keyboardView.setKeyboardSize(normalized);
        sizeValue.setText(normalized);
        int index = KeyboardSize.index(normalized);
        if (Math.round(sizeSlider.getValue()) != index) sizeSlider.setValue(index);
        keyboardView.requestLayout();
        if (root != null) root.requestLayout();
        BetterKbService.notifySettingsChanged();
    }

    private void applyChrome(Engine.Theme theme) {
        if (theme == null) return;
        chromeTheme = theme;
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        int surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark);
        int keyFg = ThemeRoles.readable(surface, theme.keyFg, ThemeRoles.contrastInk(surface));
        int secondary = ThemeRoles.readable(surface, theme.suggestionFg, keyFg);
        int keyBg = ThemeRoles.resolvedFill(theme.keyBg, surface,
                ThemeRoles.keycapFallback(surface, theme.keyFg, dark));
        int buttonBg = ThemeRoles.resolvedFill(theme.buttonBg, surface,
                ThemeRoles.buttonFallback(surface, theme.keyFg, dark));
        int buttonFg = ThemeRoles.readable(buttonBg, theme.buttonFg, keyFg);
        int spaceBg = ThemeRoles.resolvedFill(theme.spaceBg, surface,
                ThemeRoles.spaceFallback(surface, theme.keyFg, dark));
        int actionBg = ThemeRoles.resolvedFill(theme.actionBg, surface,
                ThemeRoles.keycapFallback(surface, theme.keyFg, dark));
        int actionFg = ThemeRoles.readable(actionBg, theme.actionFg, keyFg);
        chromeSurface = surface;
        chromeKeyFg = keyFg;
        chromeSecondary = secondary;
        chromeAccent = actionBg;
        chromeActionFg = actionFg;
        chromeButtonBg = buttonBg;
        chromeButtonFg = buttonFg;

        if (root != null) root.setBackgroundColor(surface);
        if (toolbar != null) {
            toolbar.setBackgroundColor(surface);
            toolbar.setTitleTextColor(keyFg);
            toolbar.setNavigationIconTint(keyFg);
            Drawable overflow = toolbar.getOverflowIcon();
            if (overflow != null) overflow.setTint(keyFg);
            MenuItem done = toolbar.getMenu().findItem(R.id.action_done);
            if (done != null) {
                CharSequence current = done.getTitle();
                if (current != null) {
                    SpannableString span = new SpannableString(current.toString());
                    span.setSpan(new ForegroundColorSpan(keyFg), 0, span.length(),
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    done.setTitle(span);
                }
            }
        }
        setTextColor(themeLabel, secondary);
        setTextColor(themeCounter, secondary);
        setTextColor(swipeHint, secondary);
        setTextColor(fontTitle, secondary);
        setTextColor(textSizeTitle, secondary);
        setTextColor(keyOptionsTitle, secondary);
        setTextColor(iconTitle, secondary);
        setTextColor(sizeTitle, secondary);
        setTextColor(sizeValue, keyFg);
        styleFontChips(theme);
        styleIconButtons(keyFg);
        styleSlider(keyFg);
        applyPreviewTextColors();
        applyWindowBarStyle(dark);
        if (themeAdapter != null) {
            themeAdapter.setSystemTheme(resolveSystemPreview());
            themeAdapter.notifyDataSetChanged();
        }
    }

    private static void setTextColor(TextView view, int color) {
        if (view != null) view.setTextColor(color);
    }

    private void styleFontChips(Engine.Theme theme) {
        styleChipGroup(fontGroup, theme);
        styleChipGroup(textSizeGroup, theme);
        styleChipGroup(keyOptionsGroup, theme);
    }

    private void styleChipGroup(ChipGroup group, Engine.Theme theme) {
        if (group == null) return;
        int checkedBg = chromeAccent;
        int uncheckedBg = chromeButtonBg;
        int checkedFg = chromeActionFg;
        int uncheckedFg = chromeButtonFg;
        ColorStateList bg = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{checkedBg, uncheckedBg});
        ColorStateList fg = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{checkedFg, uncheckedFg});
        ColorStateList stroke = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{checkedBg, chromeSecondary});
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (!(child instanceof Chip)) continue;
            Chip chip = (Chip) child;
            chip.setChipBackgroundColor(bg);
            chip.setTextColor(fg);
            chip.setCheckedIconTint(ColorStateList.valueOf(checkedFg));
            chip.setChipStrokeColor(stroke);
            chip.setChipStrokeWidth(1f * density);
            chip.setRippleColor(ColorStateList.valueOf(ThemeRoles.withAlpha(checkedBg, 0x33)));
        }
        if (theme == null) return;
    }

    private void styleIconButtons(int keyFg) {
        if (iconOutline == null || iconFilled == null) return;
        ColorStateList bg = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{chromeAccent, chromeButtonBg});
        ColorStateList fg = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{chromeActionFg, chromeButtonFg});
        ColorStateList stroke = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{chromeAccent, chromeSecondary});
        float density = getResources().getDisplayMetrics().density;
        for (MaterialButton button : new MaterialButton[]{iconOutline, iconFilled}) {
            button.setBackgroundTintList(bg);
            button.setTextColor(fg);
            button.setStrokeColor(stroke);
            button.setStrokeWidth(Math.round(1f * density));
            button.setCornerRadius(Math.round(10f * density));
            button.setRippleColor(ColorStateList.valueOf(
                    ThemeRoles.withAlpha(chromeAccent, 0x33)));
        }
    }

    private void styleSlider(int keyFg) {
        if (sizeSlider == null) return;
        sizeSlider.setThumbTintList(ColorStateList.valueOf(chromeAccent));
        sizeSlider.setTrackActiveTintList(ColorStateList.valueOf(chromeAccent));
        sizeSlider.setTrackInactiveTintList(ColorStateList.valueOf(chromeButtonBg));
        sizeSlider.setHaloTintList(ColorStateList.valueOf(
                ThemeRoles.withAlpha(chromeAccent, 0x33)));
        sizeSlider.setTickActiveTintList(ColorStateList.valueOf(chromeAccent));
        sizeSlider.setTickInactiveTintList(ColorStateList.valueOf(chromeButtonBg));
    }

    private void applyWindowBarStyle(boolean dark) {
        Window window = getWindow();
        if (window == null) return;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            window.setStatusBarColor(chromeSurface);
            window.setNavigationBarColor(chromeSurface);
        }
        int flags = window.getDecorView().getSystemUiVisibility();
        int light = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            light |= android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        if (dark) flags &= ~light;
        else flags |= light;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private void applyPreviewTextColors() {
        if (previewText == null) return;
        boolean empty = previewText.getText() == null || previewText.getText().length() == 0;
        previewText.setTextColor(empty ? chromeSecondary : chromeKeyFg);
    }

    private void updatePreviewText(String text) {
        if (previewText == null) return;
        String shown = text == null ? "" : text;
        boolean empty = shown.isEmpty();
        previewText.setText(empty ? getString(R.string.customization_preview_hint) : shown);
        previewText.setTextColor(empty ? chromeSecondary : chromeKeyFg);
    }

    private void updateThemeCounter() {
        if (themeCounter == null) return;
        if (themes.isEmpty()) {
            themeCounter.setText("");
            return;
        }
        themeCounter.setText(getString(R.string.customization_theme_counter,
                currentThemePos + 1, themes.size()));
    }

    private boolean onPreviewTouch(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                previewDownX = event.getX();
                previewDownY = event.getY();
                return true;
            case MotionEvent.ACTION_UP:
                float dx = event.getX() - previewDownX;
                float dy = event.getY() - previewDownY;
                float threshold = 32f * getResources().getDisplayMetrics().density;
                if (Math.abs(dx) >= threshold && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    stepTheme(dx < 0 ? 1 : -1);
                }
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (keyboardView != null && keyboardView.isReady()) {
            keyboardView.reloadFromState();
            selectTextSizeChip(keyboardView.keyTextSize());
            selectKeyOptionChips();
            applyChrome(keyboardView.engine().theme());
            updatePreviewText(keyboardView.engine() != null
                    ? keyboardView.engine().text() : "");
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (keyboardView != null) {
            keyboardView.applySystemThemeResolution();
            if (keyboardView.isReady() && keyboardView.engine() != null) {
                applyChrome(keyboardView.engine().theme());
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (keyboardView != null) keyboardView.release();
        super.onDestroy();
    }

    private interface ThemeClick {
        void onClick(int position);
    }

    private static final class ThemeAdapter extends RecyclerView.Adapter<ThemeHolder> {
        private final List<Engine.Theme> items;
        private final ThemeClick click;
        private int selected;
        private Engine.Theme systemTheme;

        ThemeAdapter(List<Engine.Theme> items, ThemeClick click) {
            this.items = items;
            this.click = click;
        }

        void setSelected(int position) {
            selected = position;
        }

        void setSystemTheme(Engine.Theme theme) {
            systemTheme = theme;
        }

        @NonNull
        @Override
        public ThemeHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_theme_card, parent, false);
            return new ThemeHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ThemeHolder holder, int position) {
            Engine.Theme theme = items.get(position);
            boolean isSystem = ThemeResolver.SYSTEM_KEY.equals(theme.key);
            Engine.Theme display = isSystem && systemTheme != null ? systemTheme : theme;
            boolean isSelected = position == selected;
            Context context = holder.itemView.getContext();
            float density = context.getResources().getDisplayMetrics().density;
            String name = isSystem
                    ? context.getString(R.string.theme_system_name) : theme.name;
            boolean dark = ThemeRoles.isDarkSurface(display.bg1, display.dark,
                    display.companionIsDark);
            int cardBg = ThemeRoles.surfaceColor(display.bg1, display.bg2, dark);
            int textFg = ThemeRoles.readable(cardBg, display.keyFg,
                    ThemeRoles.contrastInk(cardBg));
            int keyBg = ThemeRoles.resolvedFill(display.keyBg, cardBg,
                    ThemeRoles.keycapFallback(cardBg, display.keyFg, dark));
            int actionBg = ThemeRoles.resolvedFill(display.actionBg, cardBg,
                    ThemeRoles.keycapFallback(cardBg, display.keyFg, dark));
            int spaceBg = ThemeRoles.resolvedFill(display.spaceBg, cardBg,
                    ThemeRoles.spaceFallback(cardBg, display.keyFg, dark));
            int accent = actionBg;
            int stroke = isSelected ? accent : ThemeRoles.resolvedFill(
                    display.buttonBg, cardBg, display.buttonBg);
            holder.name.setText(name);
            holder.name.setTextColor(textFg);
            holder.card.setCardBackgroundColor(cardBg);
            holder.card.setStrokeColor(stroke);
            holder.card.setStrokeWidth(Math.round((isSelected ? 2f : 1f) * density));
            holder.keySwatch.setBackground(swatch(keyBg, 3f * density));
            holder.actionSwatch.setBackground(swatch(actionBg, 3f * density));
            holder.spaceSwatch.setBackground(swatch(spaceBg, 3f * density));
            holder.card.setContentDescription(name + (isSelected
                    ? ", " + context.getString(R.string.customization_selected)
                    : ""));
            holder.itemView.setOnClickListener(v -> click.onClick(holder.getAdapterPosition()));
        }

        private static GradientDrawable swatch(int color, float radius) {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setColor(color);
            drawable.setCornerRadius(radius);
            return drawable;
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }

    private static final class ThemeHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView name;
        final View keySwatch;
        final View actionSwatch;
        final View spaceSwatch;

        ThemeHolder(@NonNull View itemView) {
            super(itemView);
            card = (MaterialCardView) itemView;
            name = itemView.findViewById(R.id.theme_card_name);
            keySwatch = itemView.findViewById(R.id.theme_card_key);
            actionSwatch = itemView.findViewById(R.id.theme_card_action);
            spaceSwatch = itemView.findViewById(R.id.theme_card_space);
        }
    }
}
