package ru.betterkb.mobile.settings.developer;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.DataProfile;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.settings.AutocorrectFeatureSettings;
import ru.betterkb.mobile.settings.ui.SegmentControl;
import ru.betterkb.mobile.settings.ui.SettingsSection;

/** Debug-only autocorrect feature profile and switch section. */
public final class DeveloperAutocorrectSection extends SettingsSection {
    public DeveloperAutocorrectSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    int featureTitleRes(String key) {
        if (AutocorrectFeatureSettings.FEATURE_DEEP_SCAN.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_deep_scan;
        }
        if (AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_known_weak_kept;
        }
        if (AutocorrectFeatureSettings.FEATURE_VERB_GUARD.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_verb_guard;
        }
        return R.string.variant_final_dev_autocorrect_feature_ru_yo_fold;
    }

    int featureDescRes(String key) {
        if (AutocorrectFeatureSettings.FEATURE_DEEP_SCAN.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_deep_scan_sub;
        }
        if (AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_known_weak_kept_sub;
        }
        if (AutocorrectFeatureSettings.FEATURE_VERB_GUARD.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_verb_guard_sub;
        }
        return R.string.variant_final_dev_autocorrect_feature_ru_yo_fold_sub;
    }

    int featureProfileIndex(String profile) {
        if (AutocorrectFeatureSettings.PROFILE_LEGACY.equals(profile)) return 0;
        if (AutocorrectFeatureSettings.PROFILE_SAFE.equals(profile)) return 1;
        if (AutocorrectFeatureSettings.PROFILE_BALANCED.equals(profile)) return 2;
        return 3;
    }

    void build(LinearLayout parent) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return;
        addSection(parent, getString(R.string.variant_final_dev_autocorrect_section));
        TextView note = ui.body(getString(R.string.variant_final_dev_autocorrect_note),
                12.5f, palette.muted);
        note.setLineSpacing(0f, 1.16f);
        parent.addView(note);
        String current = engine.autocorrectFeatureProfile();
        String[] ids = {
                AutocorrectFeatureSettings.PROFILE_LEGACY,
                AutocorrectFeatureSettings.PROFILE_SAFE,
                AutocorrectFeatureSettings.PROFILE_BALANCED,
                AutocorrectFeatureSettings.PROFILE_CUSTOM
        };
        String[] labels = {
                getString(R.string.variant_final_dev_autocorrect_profile_legacy),
                getString(R.string.variant_final_dev_autocorrect_profile_safe),
                getString(R.string.variant_final_dev_autocorrect_profile_balanced),
                getString(R.string.variant_final_dev_autocorrect_profile_custom)
        };
        SegmentControl segment = ui.segment(labels, featureProfileIndex(current),
                index -> {
                    if (index >= 0 && index < 3) {
                        applyDeveloperAutocorrectProfile(ids[index]);
                    } else {
                        toast(getString(R.string.variant_final_dev_autocorrect_custom_hint));
                    }
                });
        parent.addView(segment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        MaterialCardView card = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        String[] features = {
                AutocorrectFeatureSettings.FEATURE_DEEP_SCAN,
                AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT,
                AutocorrectFeatureSettings.FEATURE_VERB_GUARD,
                AutocorrectFeatureSettings.FEATURE_RU_YO_FOLD
        };
        for (int i = 0; i < features.length; i++) {
            final String key = features[i];
            if (i > 0) ui.addDivider(list, 16f);
            list.addView(ui.switchRow(getString(featureTitleRes(key)),
                    getString(featureDescRes(key)),
                    engine.autocorrectFeatureEnabled(key),
                    on -> toggleDeveloperAutocorrectFeature(key, on)));
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 0f);
    }

    void applyDeveloperAutocorrectProfile(String profile) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return;
        boolean ok = engine.applyAutocorrectProfile(profile);
        if (ok) engine.flushState();
        trace("autocorrect.profile", "id=" + profile + " ok=" + ok
                + " active=" + engine.autocorrectFeatureProfile());
        toast(getString(ok ? R.string.variant_final_dev_autocorrect_profile_applied
                : R.string.variant_final_dev_autocorrect_profile_failed, profile));
        if (!ok) return;
        notifyService();
        saveScroll();
        render();
    }

    boolean toggleDeveloperAutocorrectFeature(String key, boolean on) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return false;
        boolean ok = engine.setAutocorrectFeature(key, on);
        trace("autocorrect.feature", "feature=" + key + " enabled=" + on + " ok=" + ok);
        if (!ok) {
            toast(getString(R.string.variant_final_dev_autocorrect_feature_failed, key));
            return false;
        }
        engine.flushState();
        notifyService();
        saveScroll();
        render();
        return true;
    }
}
