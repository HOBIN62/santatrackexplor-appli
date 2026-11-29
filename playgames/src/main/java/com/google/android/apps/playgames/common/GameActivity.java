/*
 * Copyright 2019. Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.android.apps.playgames.common;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Window;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.apps.playgames.R;
import com.google.android.apps.santatracker.games.PlayGamesFragment;
import com.google.android.apps.santatracker.games.SignInListener;
import com.google.android.apps.santatracker.util.ImmersiveModeHelper;
import com.google.android.apps.santatracker.util.SantaLog;
import com.google.android.gms.common.api.GoogleApiClient;

@SuppressLint("Registered")
public abstract class GameActivity extends AppCompatActivity implements SignInListener {

    private static final String TAG = "GameActivity";

    /** Non-visible fragment encapsulating Play Games logic. */
    private PlayGamesFragment mGamesFragment;

    // we need a separate API client for App Indexing
    // so that view and ViewEnd events can be recorded even
    // when the user is not signed in
    boolean mSignedIn = false;

    // base URL for deep links required by App Indexing
    // Deep link intent filter entries in AndroidManifest.xml must match
    // the data part of this prefix
    private static Uri BASE_APP_URI;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        supportRequestWindowFeature(Window.FEATURE_ACTION_BAR_OVERLAY);

        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayShowTitleEnabled(false);
            actionBar.setHomeButtonEnabled(false);
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setBackgroundDrawable(
                    new ColorDrawable(ContextCompat.getColor(this, android.R.color.transparent)));
        }

        mGamesFragment = PlayGamesFragment.getInstance(this, this);

        // add App Indexing API
        BASE_APP_URI =
                Uri.parse(
                        "android-app://"
                                + getApplicationContext().getPackageName()
                                + "/"
                                + getResources()
                                        .getString(R.string.santa_tracker_deep_link_prefix));

        ImmersiveModeHelper.setImmersiveSticky(getWindow());
        ImmersiveModeHelper.installSystemUiVisibilityChangeListener(getWindow());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            ImmersiveModeHelper.setImmersiveSticky(getWindow());
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        appIndexingRecordView();
    }

    @Override
    public void onStop() {
        super.onStop();
        appIndexingRecordViewEnd();
    }

    @Override
    public void onActivityResult(int req, int resp, Intent data) {
        super.onActivityResult(req, resp, data);
        mGamesFragment.onActivityResult(req, resp, data);
    }

    @Override
    public void onSignInFailed() {
        mSignedIn = false;
    }

    @Override
    public void onSignInSucceeded() {
        mSignedIn = true;
    }

    public boolean isSignedIn() {
        return mSignedIn;
    }

    public void beginUserInitiatedSignIn() {
        mGamesFragment.beginUserInitiatedSignIn();
    }

    public GoogleApiClient getGamesApiClient() {
        return mGamesFragment.getGamesApiClient();
    }

    // App Indexing (Google) n'existe plus : rien à enregistrer.
    private void appIndexingRecordView() {}

    private void appIndexingRecordViewEnd() {}

    /**
     * See https://developers.google.com/app-indexing/webmasters/appindexingapi
     *
     * @return deep link representing this game
     */
    public Uri getGameDeepLinkUri() {
        return BASE_APP_URI.buildUpon().appendPath(String.valueOf(getGameId())).build();
    }

    /**
     * This is the ID which becomes a part of the deep link. For example:
     * android-app://com.google.android.apps.santatracker/http/google.com/santatracker/gumball This
     * value need not be human-readable, it sent in the Intent back to the Santa Tracker by the
     * Google App. When extending this class and providing new deep links, make sure to update the
     * corresponding intent-filter in AndroidManifest.xml.
     *
     * @return deep link component to identify the game to app indexing API
     */
    public abstract String getGameId();

    /**
     * This name will be shown to users in the Google app for autocompletion
     *
     * @return user-visible game title
     */
    public abstract String getGameTitle();
}
