package com.apollon.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Defaults come from assets/Apollon.json (plus Item ESP); changes are saved at once. */
final class Settings {
    interface Listener { void changed(String key); }

    private static Settings instance;
    static synchronized Settings get(Context c) {
        if (instance == null) instance = new Settings(c.getApplicationContext());
        return instance;
    }

    private final SharedPreferences prefs;
    private final JSONObject defaults;
    private JSONObject values;
    Listener listener;

    private Settings(Context c) {
        prefs = c.getSharedPreferences("apollon", Context.MODE_PRIVATE);
        try (InputStream in = c.getAssets().open("Apollon.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            defaults = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            defaults.put("itemEsp", false);
            defaults.put("itemEspColor.x", 0.66);
            defaults.put("itemEspColor.y", 0.33);
            defaults.put("itemEspColor.z", 0.97);
            values = new JSONObject(defaults.toString());
            JSONObject saved = new JSONObject(prefs.getString("values", "{}"));
            for (Iterator<String> it = saved.keys(); it.hasNext(); ) {
                String k = it.next();
                if (values.has(k)) values.put(k, saved.get(k));
            }
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("Apollon.json is broken", e);
        }
    }

    List<String> keys() {
        List<String> list = new ArrayList<>();
        for (Iterator<String> it = defaults.keys(); it.hasNext(); ) list.add(it.next());
        java.util.Collections.sort(list);
        return list;
    }

    boolean has(String k) { return defaults.has(k); }
    Object def(String k) { return defaults.opt(k); }
    boolean bool(String k) { return values.optBoolean(k); }
    double num(String k) { return values.optDouble(k, 0); }
    JSONArray list(String k) { JSONArray a = values.optJSONArray(k); return a != null ? a : new JSONArray(); }

    void set(String k, Object v) {
        try { values.put(k, v); } catch (JSONException e) { return; } // NaN / infinity
        save();
        if (listener != null) listener.changed(k);
    }

    void reset() {
        try { values = new JSONObject(defaults.toString()); } catch (JSONException e) { throw new IllegalStateException(e); }
        save();
        if (listener != null) listener.changed(null);
    }

    private void save() { prefs.edit().putString("values", values.toString()).apply(); }

    boolean hotkey() { return prefs.getBoolean("hotkey", true); }
    void setHotkey(boolean on) { prefs.edit().putBoolean("hotkey", on).apply(); }
}
