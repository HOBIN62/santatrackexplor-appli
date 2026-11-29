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
package com.google.android.apps.santatracker.games

import android.content.Intent
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import com.google.android.gms.common.api.GoogleApiClient

/**
 * SantaTrackExplor : l'ancien Google Play Jeux (GoogleApiClient + Games.API) n'existe plus.
 * Ce fragment garde la même interface mais reste toujours « déconnecté ».
 */
class PlayGamesFragment : Fragment() {

    var gamesApiClient: GoogleApiClient? = null
        private set

    private var listener: SignInListener? = null

    val isSignedIn: Boolean
        get() = false

    override fun onStart() {
        super.onStart()
        listener?.onSignInFailed()
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
    }

    fun beginUserInitiatedSignIn() {
        listener?.onSignInFailed()
    }

    companion object {
        private const val FRAGMENT_TAG = "PlayGamesFragment_Tag"

        @JvmStatic
        fun getInstance(activity: FragmentActivity, listener: SignInListener): PlayGamesFragment? {
            val fm = activity.supportFragmentManager
            var result = fm.findFragmentByTag(FRAGMENT_TAG) as PlayGamesFragment?
            if (result == null) {
                result = PlayGamesFragment()
                fm.beginTransaction().add(result, FRAGMENT_TAG).disallowAddToBackStack().commit()
            }
            result.listener = listener
            return result
        }
    }
}
