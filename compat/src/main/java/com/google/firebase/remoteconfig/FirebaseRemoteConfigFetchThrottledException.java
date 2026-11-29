package com.google.firebase.remoteconfig;

public class FirebaseRemoteConfigFetchThrottledException extends Exception {

    private final long mThrottleEnd;

    public FirebaseRemoteConfigFetchThrottledException(long throttleEndTimeMillis) {
        super("throttled");
        mThrottleEnd = throttleEndTimeMillis;
    }

    public long getThrottleEndTimeMillis() {
        return mThrottleEnd;
    }
}
