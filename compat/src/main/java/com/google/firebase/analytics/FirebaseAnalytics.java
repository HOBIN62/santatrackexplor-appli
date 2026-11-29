package com.google.firebase.analytics;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;

/** Remplaçant sans envoi de données : les statistiques restent sur l'appareil (logcat). */
public final class FirebaseAnalytics {

    private static final FirebaseAnalytics INSTANCE = new FirebaseAnalytics();

    public static final class Event {
        public static final String APP_OPEN = "app_open";
        public static final String LEVEL_UP = "level_up";
        public static final String LOGIN = "login";
        public static final String POST_SCORE = "post_score";
        public static final String SELECT_CONTENT = "select_content";
        public static final String SHARE = "share";
        public static final String UNLOCK_ACHIEVEMENT = "unlock_achievement";
        private Event() {}
    }

    public static final class Param {
        public static final String ACHIEVEMENT_ID = "achievement_id";
        public static final String CONTENT_TYPE = "content_type";
        public static final String ITEM_ID = "item_id";
        public static final String LEVEL = "level";
        public static final String SCORE = "score";
        private Param() {}
    }

    private FirebaseAnalytics() {}

    public static FirebaseAnalytics getInstance(Context context) {
        return INSTANCE;
    }

    public void logEvent(String name, Bundle params) {
        Log.v("STE-Stats", name + " " + params);
    }

    public void setUserProperty(String name, String value) {
        // rien
    }

    public void setAnalyticsCollectionEnabled(boolean enabled) {
        // rien
    }
}
