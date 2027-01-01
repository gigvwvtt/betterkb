package ru.betterkb.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.ui.EdgeToEdge;
import ru.betterkb.mobile.ui.IconStyle;
import ru.betterkb.mobile.ui.KeyboardFonts;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Native customization screen with a live, interactive keyboard preview.
 * Theme, font, icon style and size changes apply and persist immediately.
 */
public class CustomizationActivity extends AppCompatActivity {
    private SharedPreferences prefs;
    private View root;
    private KeyboardView keyboardView;
    private TextView previewText;
    private TextView themeCounter;
    private TextView sizeValue;
    private RecyclerView themePager;
    private LinearLayoutManager themeLayout;
    private PagerSnapHelper snapHelper;
    private ThemeAdapter themeAdapter;
    private ChipGroup fontGroup;
    private MaterialButtonToggleGroup iconGroup;
    private MaterialButton iconOutline;
    private MaterialButton iconFilled;
    private Slider sizeSlider;

    private final List<Engine.Theme> themes = new ArrayList<>();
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

        MaterialToolbar toolbar = findViewById(R.id.customization_toolbar);
        toolbar.setNavigationContentDescription(R.string.customization_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.customization_menu);
        toolbar.setOnMenuItemClickListener(this::onToolbarMenu);

        previewText = findViewById(R.id.customization_preview_text);
        themeCounter = findViewById(R.id.customization_theme_counter);
        sizeValue = findViewById(R.id.customization_size_value);
        themePager = findViewById(R.id.customization_theme_pager);
        fontGroup = findViewById(R.id.customization_font_group);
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
            }
        });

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

    private void bindEngine(Engine engine) {
        restoring = true;
        themes.clear();
        themes.addAll(engine.themes());
        themeAdapter.notifyDataSetChanged();
        themeCounter.setVisibility(themes.isEmpty() ? View.GONE : View.VISIBLE);
        String currentKey = engine.theme().key;
        currentThemePos = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (themes.get(i).key.equals(currentKey)) {
                currentThemePos = i;
                break;
            }
        }
        themeAdapter.setSelected(currentThemePos);
        if (!themes.isEmpty()) {
            final int scrollPos = currentThemePos;
            themePager.post(() -> themePager.scrollToPosition(scrollPos));
        }
        buildFontChips();
        String style = IconStyle.normalize(prefs.getString(IconStyle.PREFS_KEY, IconStyle.OUTLINE));
        prefs.edit().putString(IconStyle.PREFS_KEY, style).apply();
        iconGroup.check(IconStyle.FILLED.equals(style) ? iconFilled.getId() : iconOutline.getId());
        String size = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        int sizeIndex = KeyboardSize.index(size);
        sizeSlider.setValue(sizeIndex);
        sizeValue.setText(size);
        keyboardView.reloadFromState();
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
        themeAdapter.notifyDataSetChanged();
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

    private void updatePreviewText(String text) {
        if (previewText == null) return;
        String shown = text == null ? "" : text;
        boolean empty = shown.isEmpty();
        previewText.setText(empty ? getString(R.string.customization_preview_hint) : shown);
        previewText.setTextColor(empty ? 0xFF8E8E93 : 0xFFFFFFFF);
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
            updatePreviewText(keyboardView.engine() != null
                    ? keyboardView.engine().text() : "");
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

        ThemeAdapter(List<Engine.Theme> items, ThemeClick click) {
            this.items = items;
            this.click = click;
        }

        void setSelected(int position) {
            selected = position;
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
            boolean isSelected = position == selected;
            holder.name.setText(theme.name);
            GradientDrawable swatch = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{theme.bg1, theme.bg2, theme.bg3});
            swatch.setCornerRadius(4f * holder.itemView.getResources()
                    .getDisplayMetrics().density);
            holder.swatch.setBackground(swatch);
            holder.card.setStrokeColor(isSelected ? 0xFFFFFFFF : 0x33FFFFFF);
            holder.card.setStrokeWidth(Math.round((isSelected ? 2f : 1f)
                    * holder.itemView.getResources().getDisplayMetrics().density));
            holder.card.setContentDescription(theme.name + (isSelected
                    ? ", " + holder.itemView.getContext().getString(R.string.customization_selected)
                    : ""));
            holder.itemView.setOnClickListener(v -> click.onClick(holder.getAdapterPosition()));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }

    private static final class ThemeHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView name;
        final View swatch;

        ThemeHolder(@NonNull View itemView) {
            super(itemView);
            card = (MaterialCardView) itemView;
            name = itemView.findViewById(R.id.theme_card_name);
            swatch = itemView.findViewById(R.id.theme_card_swatch);
        }
    }
}
