package ru.betterkb.mobile.settings;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Parsed numeric tuning catalog returned by the Blood backend. */
public final class TuningCatalog {
    public static final String SCHEMA = "betterkb.tuning.catalog.v1";

    private final List<TuningParam> params;
    private final Map<String, TuningParam> byKey;

    private TuningCatalog(List<TuningParam> params, Map<String, TuningParam> byKey) {
        this.params = params;
        this.byKey = byKey;
    }

    public static TuningCatalog empty() {
        return new TuningCatalog(Collections.emptyList(), Collections.emptyMap());
    }

    /**
     * Parse the native catalog JSON. Malformed entries and unknown kinds are
     * skipped without throwing so an older or newer native build cannot crash
     * Settings.
     */
    public static TuningCatalog parse(String json) {
        if (json == null || json.trim().isEmpty()) return empty();
        List<TuningParam> list = new ArrayList<>();
        Map<String, TuningParam> map = new LinkedHashMap<>();
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("params");
            if (arr == null) return empty();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String key = o.optString("key", "");
                String kind = o.optString("kind", "");
                if (key.isEmpty()) continue;
                if (!TuningParam.KIND_INT.equals(kind)
                        && !TuningParam.KIND_FLOAT.equals(kind)
                        && !TuningParam.KIND_BOOL.equals(kind)) {
                    continue;
                }
                double def = o.optDouble("default", Double.NaN);
                double min = o.optDouble("min", Double.NaN);
                double max = o.optDouble("max", Double.NaN);
                if (Double.isNaN(def) || Double.isNaN(min) || Double.isNaN(max) || min > max) {
                    continue;
                }
                double step = o.optDouble("step", TuningParam.KIND_INT.equals(kind) ? 1.0 : 0.001);
                if (!(step > 0.0)) step = TuningParam.KIND_INT.equals(kind) ? 1.0 : 0.001;
                TuningParam p = new TuningParam(
                        key,
                        kind,
                        o.optString("group", ""),
                        o.optString("subgroup", ""),
                        o.optString("lang", ""),
                        o.optString("bucket", ""),
                        o.optString("unit", ""),
                        def,
                        min,
                        max,
                        step,
                        o.optString("label", ""),
                        o.optString("description", ""));
                list.add(p);
                map.put(key, p);
            }
        } catch (JSONException ignored) {
            return empty();
        }
        return new TuningCatalog(Collections.unmodifiableList(list),
                Collections.unmodifiableMap(map));
    }

    public List<TuningParam> parameters() {
        return params;
    }

    public TuningParam param(String key) {
        return key == null ? null : byKey.get(key);
    }

    public boolean isEmpty() {
        return params.isEmpty();
    }
}
