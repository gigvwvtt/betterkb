package ru.betterkb.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.settings.QuickActionsDialog;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.settings.SettingsFilter;
import ru.betterkb.mobile.settings.SettingsScreenBuilder;
import ru.betterkb.mobile.ui.EdgeToEdge;

/** Material settings screen, grouped as a searchable scrollable list. */
public class SettingsActivity extends AppCompatActivity {
    private static final String STATE_SEARCH = "search_query";
    private Engine engine;
    private SettingsFragment fragment;
    private EditText search;
    private TextView loading;
    private boolean fragmentAttached = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        loading = findViewById(R.id.settings_loading);
        EdgeToEdge.applyWithIme(this, findViewById(R.id.settings_root));

        search = findViewById(R.id.settings_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (fragment != null) fragment.applyFilter(s == null ? "" : s.toString());
            }
        });
        if (savedInstanceState != null) {
            search.setText(savedInstanceState.getString(STATE_SEARCH, ""));
        }
        prefsEngineAsync();
    }

    private void prefsEngineAsync() {
        Engine ready = EngineHolder.peek();
        if (ready != null && ready.isOpen()) {
            attachEngine(ready);
            return;
        }
        if (loading != null) loading.setVisibility(View.VISIBLE);
        findViewById(R.id.settings_fragment).setVisibility(View.GONE);
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) attachEngine(e);
        });
    }

    private void attachEngine(Engine ready) {
        engine = ready;
        if (loading != null) loading.setVisibility(View.GONE);
        View container = findViewById(R.id.settings_fragment);
        container.setVisibility(View.VISIBLE);
        if (!fragmentAttached) {
            fragmentAttached = true;
            Fragment existing = getSupportFragmentManager().findFragmentById(R.id.settings_fragment);
            if (existing instanceof SettingsFragment) {
                fragment = (SettingsFragment) existing;
            } else {
                fragment = new SettingsFragment();
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.settings_fragment, fragment)
                        .commitNowAllowingStateLoss();
            }
        }
        if (fragment != null) {
            fragment.bindEngine(ready);
            if (search != null) fragment.applyFilter(search.getText().toString());
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (search != null) {
            outState.putString(STATE_SEARCH, search.getText().toString());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (engine != null) engine.flushState();
        BetterKbService.notifySettingsChanged();
    }

    @Override
    protected void onDestroy() {
        engine = null;
        fragment = null;
        super.onDestroy();
    }

    public static class SettingsFragment extends PreferenceFragmentCompat
            implements SettingsScreenBuilder.Host {
        private static final String PREFS = "betterkb_ui";
        private Engine engine;
        private SharedPreferences prefs;
        private String pendingFilter = "";
        private boolean preferencesBuilt = false;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context context = requireContext();
            prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            SettingsActivity activity = getActivity() instanceof SettingsActivity
                    ? (SettingsActivity) getActivity() : null;
            engine = activity != null && activity.engine != null
                    ? activity.engine : EngineHolder.peek();
            getPreferenceManager().setSharedPreferencesName(PREFS);

            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
            setPreferenceScreen(screen);
            if (engine != null && engine.isOpen()) {
                buildPreferences(screen);
            }
            applyFilter(pendingFilter);
        }

        private void buildPreferences(PreferenceScreen screen) {
            if (preferencesBuilt || screen == null || engine == null || !engine.isOpen()) return;
            Context context = requireContext();
            if (prefs == null) prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            new SettingsScreenBuilder(context, engine, prefs, this).build(screen);
            preferencesBuilt = true;
        }

        /** Called when the shared engine becomes ready after a restored fragment shell. */
        void bindEngine(Engine ready) {
            if (ready == null || !ready.isOpen()) return;
            engine = ready;
            if (preferencesBuilt || !isAdded()) return;
            PreferenceScreen screen = getPreferenceScreen();
            if (screen == null) return;
            buildPreferences(screen);
            applyFilter(pendingFilter);
        }

        void applyFilter(String query) {
            pendingFilter = query == null ? "" : query;
            PreferenceScreen screen = getPreferenceScreen();
            if (screen != null) SettingsFilter.apply(screen, pendingFilter);
        }

        @Override
        public void notifyService() {
            BetterKbService.notifySettingsChanged();
        }

        @Override
        public void reload() {
            requireActivity().recreate();
        }

        @Override
        public void toast(String message) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }

        @Override
        public void applyCurrentFilter() {
            applyFilter(pendingFilter);
        }

        @Override
        public void updateQuickActionsSummary() {
            Preference pref = findPreference("quick_actions_config");
            Context context = getContext();
            if (pref == null || context == null) return;
            pref.setSummary(QuickActionsDialog.summary(context,
                    QuickActionsPrefs.load(context)));
        }
    }
}
