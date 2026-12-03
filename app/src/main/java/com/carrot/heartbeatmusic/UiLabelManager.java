package com.carrot.heartbeatmusic;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class UiLabelManager {
    private static final String PREFS_NAME = "heartbeat_music_ui_labels";
    private final SharedPreferences preferences;
    private final Map<String, String> labelsByDefault = new HashMap<>();
    private String activeLanguage = "en";

    public UiLabelManager(Context context, String language) {
        preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        activateLanguage(language);
    }

    public synchronized void activateLanguage(String language) {
        activeLanguage = normalizeLanguage(language);
        labelsByDefault.clear();
        String body = preferences.getString(bodyKey(activeLanguage), "");
        if (body == null || body.isEmpty()) {
            return;
        }
        try {
            readLabels(new JSONObject(body));
        } catch (JSONException ignored) {
        }
    }

    public synchronized String text(String defaultValue) {
        if (defaultValue == null || defaultValue.isEmpty()) {
            return defaultValue == null ? "" : defaultValue;
        }
        String translated = labelsByDefault.get(defaultValue);
        return translated == null || translated.trim().isEmpty() ? defaultValue : translated;
    }

    public synchronized String revision(String language) {
        return preferences.getString(revisionKey(normalizeLanguage(language)), "");
    }

    public synchronized boolean needsRefresh(String language, long ttlMillis) {
        String normalizedLanguage = normalizeLanguage(language);
        long savedAt = preferences.getLong(savedAtKey(normalizedLanguage), 0L);
        return savedAt <= 0L || System.currentTimeMillis() - savedAt > ttlMillis;
    }

    public synchronized boolean update(String language, String revision, JSONObject labels) {
        String normalizedLanguage = normalizeLanguage(language);
        String nextBody = labels == null ? "{}" : labels.toString();
        String currentBody = preferences.getString(bodyKey(normalizedLanguage), "");
        String currentRevision = preferences.getString(revisionKey(normalizedLanguage), "");
        boolean changed = !nextBody.equals(currentBody) || !revision.equals(currentRevision);
        preferences.edit()
                .putString(bodyKey(normalizedLanguage), nextBody)
                .putString(revisionKey(normalizedLanguage), revision)
                .putLong(savedAtKey(normalizedLanguage), System.currentTimeMillis())
                .apply();
        if (normalizedLanguage.equals(activeLanguage)) {
            labelsByDefault.clear();
            readLabels(labels == null ? new JSONObject() : labels);
        }
        return changed;
    }

    private void readLabels(JSONObject labels) {
        Iterator<String> keys = labels.keys();
        while (keys.hasNext()) {
            String defaultValue = keys.next();
            String translated = labels.optString(defaultValue, "");
            if (!defaultValue.isEmpty() && !translated.trim().isEmpty()) {
                labelsByDefault.put(defaultValue, translated);
            }
        }
    }

    private String normalizeLanguage(String language) {
        return language == null || language.trim().isEmpty() ? "en" : language.trim().toLowerCase();
    }

    private String bodyKey(String language) {
        return "body_" + language;
    }

    private String revisionKey(String language) {
        return "revision_" + language;
    }

    private String savedAtKey(String language) {
        return "saved_at_" + language;
    }
}
