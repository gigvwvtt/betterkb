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

/** Debug-only data profile card, switch orchestration and result summary. */
public final class DeveloperProfileSection extends SettingsSection {
    private DataProfile.Resolution lastProfileSwitchResolution;
    private String lastProfileSwitchRequested = "";
    private String lastProfileSwitchSummary;
    private long profileSwitchStartNanos;

    public DeveloperProfileSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    void build(LinearLayout content) {
        LinearLayout intro = ui.column();
        intro.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        intro.setBackground(ui.dashed(palette.cardSoft, palette.lineStrong, 18f));
        TextView introText = ui.body(getString(R.string.variant_final_dev_intro), 13f, palette.muted);
        introText.setLineSpacing(0f, 1.18f);
        intro.addView(introText);
        addCard(content, intro, 6f);

        addSection(content, getString(R.string.variant_final_dev_profile_section));
        String requested = DataProfile.persistedRequested(ctx);
        int profileIndex = DataProfile.PRIVATE.equals(requested) ? 1 : 0;
        SegmentControl profileSegment = ui.segment(new String[]{
                getString(R.string.variant_final_dev_profile_public),
                getString(R.string.variant_final_dev_profile_private)}, profileIndex,
                index -> switchProfile(index == 1 ? DataProfile.PRIVATE : DataProfile.PUBLIC));
        content.addView(profileSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("profile", profileSegment);

        DataProfile.Resolution resolution = EngineHolder.activeResolution(ctx);
        MaterialCardView descCard = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout descCol = ui.column();
        descCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        descCol.addView(ui.body(getString(resolution.isPrivate()
                ? R.string.variant_final_dev_profile_private_desc
                : R.string.variant_final_dev_profile_public_desc), 13f, palette.ink));
        TextView status = ui.body(profileSummary(resolution), 12f, palette.muted);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(6f);
        descCol.addView(status, statusLp);
        descCard.addView(descCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, descCard, 10f);

        if (lastProfileSwitchSummary != null && !lastProfileSwitchSummary.isEmpty()) {
            MaterialCardView resultCard = ui.card(palette.tealSoft, palette.line, 18f);
            LinearLayout resultCol = ui.column();
            resultCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
            resultCol.addView(ui.label(getString(R.string.variant_final_profile_switch_title),
                    11.5f, palette.teal));
            TextView resultText = ui.body(lastProfileSwitchSummary, 13f, palette.ink);
            resultText.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            resultLp.topMargin = dp(6f);
            resultCol.addView(resultText, resultLp);
            resultCard.addView(resultCol, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, resultCard, 10f);
            anchor("profile_result", resultCard);
        }

    }

    String profileLabel(String profile) {
        if (DataProfile.PRIVATE.equals(profile)) {
            return getString(R.string.variant_final_dev_profile_private_label);
        }
        return getString(R.string.variant_final_dev_profile_public_label);
    }

    String sourceLabel(String source) {
        if (DataProfile.SOURCE_PREF.equals(source)) {
            return getString(R.string.variant_final_dev_source_pref);
        }
        if (DataProfile.SOURCE_DEFAULT.equals(source)) {
            return getString(R.string.variant_final_dev_source_default);
        }
        if (DataProfile.SOURCE_INTENT.equals(source)) {
            return getString(R.string.variant_final_dev_source_intent);
        }
        if (DataProfile.SOURCE_ENV.equals(source)) {
            return getString(R.string.variant_final_dev_source_env);
        }
        if (DataProfile.SOURCE_RELEASE.equals(source)) {
            return getString(R.string.variant_final_dev_source_release);
        }
        return source == null ? "" : source;
    }

    String profileSummary(DataProfile.Resolution res) {
        if (res == null) return "";
        if (res.fallback) {
            String reason = res.detail == null || res.detail.isEmpty()
                    ? res.reason : res.reason + " " + res.detail;
            return getString(R.string.variant_final_dev_profile_fallback,
                    profileLabel(res.active), profileLabel(res.requested), reason);
        }
        return getString(R.string.variant_final_dev_profile_status,
                profileLabel(res.active), sourceLabel(res.source));
    }

    String profileSwitchSummary(DataProfile.Resolution res, Engine e) {
        if (res == null || e == null) return "";
        String base = getString(R.string.variant_final_profile_switch_summary,
                profileLabel(res.active), e.userWords().size());
        if (res.fallback) {
            String reason = res.detail == null || res.detail.isEmpty()
                    ? res.reason : res.reason + " " + res.detail;
            base += "\n" + getString(R.string.variant_final_dev_profile_fallback,
                    profileLabel(res.active), profileLabel(res.requested), reason);
        }
        return base;
    }

    void switchProfile(String requested) {
        if (!BuildConfig.DEBUG) return;
        if (isProfileSwitching() || isFinishing() || isDestroyed()) return;
        DataProfile.Resolution current = EngineHolder.activeResolution(ctx);
        String persisted = DataProfile.persistedRequested(ctx);
        if (requested.equals(current.active) && requested.equals(persisted)) {
            trace("profile.same", "requested=" + requested);
            toast(getString(R.string.variant_final_dev_profile_same));
            return;
        }
        saveScroll();
        releaseKeyboard();
        clearEngine();
        lastProfileSwitchSummary = null;
        lastProfileSwitchResolution = null;
        lastProfileSwitchRequested = requested;
        showProfileSwitchOverlay(requested);
        profileSwitchStartNanos = telemetry.startNanos();
        DataProfile.Resolution target;
        try {
            target = EngineHolder.switchProfile(ctx, requested);
        } catch (Throwable t) {
            setProfileSwitching(false);
            dismissBlockingOverlay(false);
            trace("profile.switch_failed", "requested=" + requested + " reason=exception");
            toast(getString(R.string.variant_final_profile_switch_failed,
                    profileLabel(requested)));
            render();
            return;
        }
        BetterKbService.notifyProfileChanged();
        trace("profile.switch", "requested=" + requested + " active=" + target.active
                + " fallback=" + target.fallback);
        EngineHolder.whenReady(ctx, e -> {
            dismissBlockingOverlay(false);
            setProfileSwitching(false);
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                bindEngine(e);
                setEngineFailed(false);
                syncStoredTheme();
                lastProfileSwitchResolution = target;
                lastProfileSwitchSummary = profileSwitchSummary(target, e);
                telemetry.timed("profile.ready", "requested=" + requested
                        + " active=" + target.active + " fallback=" + target.fallback
                        + " words=" + e.userWords().size(), profileSwitchStartNanos);
                render();
            } else {
                clearEngine();
                setEngineFailed(true);
                resetNavigationToHome();
                lastProfileSwitchSummary = null;
                lastProfileSwitchResolution = null;
                telemetry.timed("profile.failed", "requested=" + requested
                        + " active=" + target.active + " reason=engine_load",
                        profileSwitchStartNanos);
                toast(getString(R.string.variant_final_profile_switch_failed,
                        profileLabel(requested)));
                render();
            }
        });
    }
}
