package com.google.firebase.remoteconfig;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.util.Log;

import com.google.android.apps.santatracker.compat.ShimInitProvider;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Remplaçant local de Firebase Remote Config.
 * Valeurs = res/xml/remote_config_defaults.xml, éventuellement remplacées par le bloc
 * « clientSpecific » renvoyé par le serveur SantaTrackExplor (voir {@link #applyServerValues}).
 */
public final class FirebaseRemoteConfig {

    private static final String TAG = "STE-Config";
    private static FirebaseRemoteConfig sInstance;

    private final Map<String, String> mDefaults = new HashMap<>();
    private final Map<String, String> mServer = new HashMap<>();
    private boolean mDefaultsLoaded = false;

    public static synchronized FirebaseRemoteConfig getInstance() {
        if (sInstance == null) {
            sInstance = new FirebaseRemoteConfig();
        }
        return sInstance;
    }

    private synchronized void ensureDefaults() {
        if (mDefaultsLoaded) {
            return;
        }
        Context c = ShimInitProvider.getAppContext();
        if (c == null) {
            return;
        }
        int id = c.getResources().getIdentifier("remote_config_defaults", "xml", c.getPackageName());
        if (id != 0) {
            setDefaults(id);
        }
    }

    public synchronized void setDefaults(int resourceId) {
        Context c = ShimInitProvider.getAppContext();
        if (c == null) {
            return;
        }
        XmlResourceParser parser = null;
        try {
            parser = c.getResources().getXml(resourceId);
            String tag = null;
            String key = null;
            String value = null;
            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    tag = parser.getName();
                    if ("entry".equals(tag)) {
                        key = null;
                        value = null;
                    }
                } else if (event == XmlPullParser.TEXT) {
                    if ("key".equals(tag)) {
                        key = parser.getText().trim();
                    } else if ("value".equals(tag)) {
                        value = parser.getText().trim();
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    if ("entry".equals(parser.getName()) && key != null) {
                        mDefaults.put(key, value == null ? "" : value);
                    }
                    tag = null;
                }
                event = parser.next();
            }
            mDefaultsLoaded = true;
        } catch (Exception e) {
            Log.w(TAG, "Lecture des valeurs par défaut impossible", e);
        } finally {
            if (parser != null) {
                parser.close();
            }
        }
    }

    public void setConfigSettings(FirebaseRemoteConfigSettings settings) {
        // rien
    }

    /** Valeurs envoyées par le serveur (bloc clientSpecific de l'API). */
    public synchronized void applyServerValues(JSONObject values) {
        if (values == null) {
            return;
        }
        Iterator<String> keys = values.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            mServer.put(k, values.optString(k, ""));
        }
    }

    public Task<Void> fetch(long cacheExpirationSeconds) {
        return Tasks.forResult(null);
    }

    public Task<Void> fetch() {
        return Tasks.forResult(null);
    }

    public boolean activateFetched() {
        return true;
    }

    private synchronized String raw(String key) {
        ensureDefaults();
        if (mServer.containsKey(key)) {
            return mServer.get(key);
        }
        String v = mDefaults.get(key);
        return v == null ? "" : v;
    }

    public String getValue(String key) {
        return raw(key);
    }

    public String getString(String key) {
        return raw(key);
    }

    public boolean getBoolean(String key) {
        String v = raw(key).toLowerCase();
        return v.equals("true") || v.equals("1") || v.equals("yes") || v.equals("on");
    }

    public long getLong(String key) {
        try {
            return (long) Double.parseDouble(raw(key));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    public double getDouble(String key) {
        try {
            return Double.parseDouble(raw(key));
        } catch (NumberFormatException e) {
            return 0d;
        }
    }
}
