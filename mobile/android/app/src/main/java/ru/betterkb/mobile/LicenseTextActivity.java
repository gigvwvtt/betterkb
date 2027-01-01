package ru.betterkb.mobile;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.util.Linkify;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import ru.betterkb.mobile.ui.EdgeToEdge;

/** Full selectable license or attribution text read from the bundled license assets. */
public class LicenseTextActivity extends AppCompatActivity {
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_ASSET = "asset";

    private static final int BG = 0xFF111827;
    private static final int TEXT = 0xFFE5EDF8;
    private static final int MUTED = 0xFF9FB0C7;
    private static final int ACCENT = 0xFF60A5FA;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float density = getResources().getDisplayMetrics().density;
        String titleText = getIntent().getStringExtra(EXTRA_TITLE);
        if (titleText == null || titleText.isEmpty()) titleText = getString(R.string.licenses_title);
        String asset = getIntent().getStringExtra(EXTRA_ASSET);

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
        title.setText(titleText);
        title.setTextColor(TEXT);
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        if (asset != null && !asset.isEmpty()) {
            TextView path = new TextView(this);
            path.setText(asset);
            path.setTextColor(MUTED);
            path.setTextSize(11f);
            path.setPadding(0, dp(density, 2), 0, dp(density, 8));
            root.addView(path);
        }

        ScrollView scroll = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(readText(asset));
        body.setTextColor(TEXT);
        body.setTextSize(12.5f);
        body.setLineSpacing(0f, 1.15f);
        body.setTextIsSelectable(true);
        body.setPadding(0, dp(density, 4), 0, dp(density, 16));
        Linkify.addLinks(body, Linkify.WEB_URLS);
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private String readText(String asset) {
        if (asset == null || asset.isEmpty()) return getString(R.string.licenses_asset_missing);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getAssets().open(asset), StandardCharsets.UTF_8))) {
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) out.append(line).append('\n');
            return out.toString();
        } catch (Exception ex) {
            return getString(R.string.licenses_asset_missing) + "\n" + asset;
        }
    }

    private static int dp(float density, int value) {
        return Math.round(value * density);
    }
}
