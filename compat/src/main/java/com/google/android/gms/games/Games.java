package com.google.android.gms.games;

import android.content.Intent;

import com.google.android.gms.common.api.GoogleApiClient;

/** Remplaçant sans effet de l'ancien Google Play Jeux (supprimé par Google). */
public final class Games {

    private Games() {}

    public static final AchievementsApi Achievements = new AchievementsApi();
    public static final LeaderboardsApi Leaderboards = new LeaderboardsApi();

    public static void signOut(GoogleApiClient client) {
        // rien
    }

    public static final class AchievementsApi {
        public void unlock(GoogleApiClient client, String id) {}
        public void increment(GoogleApiClient client, String id, int steps) {}
        public Intent getAchievementsIntent(GoogleApiClient client) { return null; }
    }

    public static final class LeaderboardsApi {
        public void submitScore(GoogleApiClient client, String id, long score) {}
        public void submitScore(GoogleApiClient client, String id, long score, String tag) {}
        public Intent getLeaderboardIntent(GoogleApiClient client, String id) { return null; }
        public Intent getAllLeaderboardsIntent(GoogleApiClient client) { return null; }
    }
}
