package com.google.firebase.remoteconfig;

public final class FirebaseRemoteConfigSettings {

    private final boolean mDeveloperMode;

    private FirebaseRemoteConfigSettings(boolean developerMode) {
        mDeveloperMode = developerMode;
    }

    public boolean isDeveloperModeEnabled() {
        return mDeveloperMode;
    }

    public static final class Builder {
        private boolean mDeveloperMode;

        public Builder setDeveloperModeEnabled(boolean enabled) {
            mDeveloperMode = enabled;
            return this;
        }

        public FirebaseRemoteConfigSettings build() {
            return new FirebaseRemoteConfigSettings(mDeveloperMode);
        }
    }
}
