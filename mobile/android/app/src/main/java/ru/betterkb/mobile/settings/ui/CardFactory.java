package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;

import com.google.android.material.card.MaterialCardView;

import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Material card factory for the palette-driven settings shell. */
final class CardFactory {
    private final Context context;
    private final SettingsPalette p;
    private final SettingsUiKit ui;

    CardFactory(Context context, SettingsPalette p, SettingsUiKit ui) {
        this.context = context;
        this.p = p;
        this.ui = ui;
    }

    MaterialCardView card() {
        return card(p.card, p.line, 20f);
    }

    MaterialCardView card(int bg, int stroke, float radiusDp) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(bg);
        card.setRadius(ui.dp(radiusDp));
        card.setCardElevation(0f);
        card.setStrokeWidth(stroke == 0 ? 0 : ui.dp(1f));
        if (stroke != 0) card.setStrokeColor(stroke);
        card.setUseCompatPadding(false);
        return card;
    }

    MaterialCardView clickableCard(int bg, int stroke, float radiusDp,
            View.OnClickListener listener) {
        MaterialCardView card = card(bg, stroke, radiusDp);
        card.setClickable(true);
        card.setFocusable(true);
        card.setRippleColor(ColorStateList.valueOf(p.withAlpha(p.ink, 0x1C)));
        card.setOnClickListener(listener);
        return card;
    }

    MaterialCardView clickableCard(View.OnClickListener listener) {
        return clickableCard(p.card, p.line, 20f, listener);
    }
}
