package ru.betterkb.mobile;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import ru.betterkb.mobile.settings.LicenseCatalog;
import ru.betterkb.mobile.ui.EdgeToEdge;

/** About/Licenses screen listing bundled data and open-source license texts. */
public class LicenseActivity extends AppCompatActivity {
    private static final int BG = 0xFF111827;
    private static final int TEXT = 0xFFE5EDF8;
    private static final int MUTED = 0xFF9FB0C7;
    private static final int ACCENT = 0xFF60A5FA;
    private static final int ROW_BG = 0xFF172033;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float density = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(density, 16), dp(density, 12), dp(density, 16), dp(density, 12));
        setContentView(root);
        EdgeToEdge.apply(this, root);

        TextView back = new TextView(this);
        back.setText(R.string.licenses_back);
        back.setTextColor(ACCENT);
        back.setTextSize(14f);
        back.setPadding(0, dp(density, 4), dp(density, 12), dp(density, 8));
        back.setOnClickListener(v -> finish());
        root.addView(back);

        TextView title = new TextView(this);
        title.setText(R.string.licenses_title);
        title.setTextColor(TEXT);
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView intro = new TextView(this);
        intro.setText(R.string.licenses_intro);
        intro.setTextColor(MUTED);
        intro.setTextSize(12.5f);
        intro.setPadding(0, dp(density, 6), 0, dp(density, 10));
        root.addView(intro);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        for (LicenseCatalog.Section section : LicenseCatalog.sections()) {
            TextView header = new TextView(this);
            header.setText(sectionTitle(section.id));
            header.setTextColor(ACCENT);
            header.setTextSize(13f);
            header.setTypeface(Typeface.DEFAULT_BOLD);
            header.setPadding(0, dp(density, 12), 0, dp(density, 4));
            content.addView(header);
            for (LicenseCatalog.Document doc : section.documents) {
                content.addView(documentRow(doc, density));
            }
        }
    }

    private String sectionTitle(String id) {
        switch (id) {
            case "public": return getString(R.string.licenses_section_public);
            case "q6": return getString(R.string.licenses_section_q6);
            case "morphology": return getString(R.string.licenses_section_morphology);
            case "themes": return getString(R.string.licenses_section_themes);
            case "fonts": return getString(R.string.licenses_section_fonts);
            case "icons": return getString(R.string.licenses_section_icons);
            default: return id;
        }
    }

    private View documentRow(LicenseCatalog.Document doc, float density) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(density, 12), dp(density, 9), dp(density, 12), dp(density, 9));
        row.setBackgroundColor(ROW_BG);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(density, 5);
        row.setLayoutParams(rowLp);
        row.setClickable(true);
        row.setOnClickListener(v -> {
            Intent intent = new Intent(LicenseActivity.this, LicenseTextActivity.class);
            intent.putExtra(LicenseTextActivity.EXTRA_TITLE, doc.title);
            intent.putExtra(LicenseTextActivity.EXTRA_ASSET, doc.assetPath);
            startActivity(intent);
        });

        TextView name = new TextView(this);
        name.setText(doc.title);
        name.setTextColor(TEXT);
        name.setTextSize(14f);
        row.addView(name);

        if (doc.detail != null && !doc.detail.isEmpty()) {
            TextView detail = new TextView(this);
            detail.setText(doc.detail);
            detail.setTextColor(MUTED);
            detail.setTextSize(11.5f);
            detail.setPadding(0, dp(density, 2), 0, 0);
            row.addView(detail);
        }
        return row;
    }

    private static int dp(float density, int value) {
        return Math.round(value * density);
    }
}
