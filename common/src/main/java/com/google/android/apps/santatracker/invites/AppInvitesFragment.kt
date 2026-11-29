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
package com.google.android.apps.santatracker.invites

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import com.google.android.apps.santatracker.common.R
import com.google.android.apps.santatracker.util.MeasurementManager
import com.google.android.apps.santatracker.util.SantaLog
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * SantaTrackExplor : Google App Invites n'existe plus. Le partage passe par la feuille de
 * partage Android (WhatsApp, SMS, e-mail...).
 */
class AppInvitesFragment : Fragment() {

    private var firebaseAnalytics: FirebaseAnalytics? = null

    interface GetInvitationCallback {
        fun onInvitation(invitationId: String, deepLink: String)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        firebaseAnalytics = FirebaseAnalytics.getInstance(requireContext())
    }

    fun sendGameInvite(gameName: String, gameId: String, score: Int) {
        sendInvite(getString(R.string.invite_message_game_fmt, score, gameName), BASE_URI)
        MeasurementManager.recordInvitationSent(firebaseAnalytics!!, "game", gameId)
    }

    fun sendGenericInvite() {
        sendInvite(getString(R.string.invite_message_generic), BASE_URI)
        MeasurementManager.recordInvitationSent(firebaseAnalytics!!, "generic", BASE_URI.toString())
    }

    private fun sendInvite(message: String, uri: Uri) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.invite_title))
            putExtra(Intent.EXTRA_TEXT, message + "\n" + uri.toString())
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.invite_title)))
        } catch (e: ActivityNotFoundException) {
            SantaLog.w(TAG, "Aucune appli de partage", e)
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun getInvite(callback: GetInvitationCallback?, launchDeepLink: Boolean) {
        // Plus d'invitations entrantes.
    }

    companion object {
        private const val TAG = "AppInvitesFragment"
        private const val FRAGMENT_TAG = "AppInvitesFragment"

        val BASE_URI: Uri = Uri.parse("https://test.generationcineado.fr/")

        @JvmStatic
        fun getInstance(activity: FragmentActivity): AppInvitesFragment? {
            val fm = activity.supportFragmentManager
            var result = fm.findFragmentByTag(FRAGMENT_TAG) as AppInvitesFragment?
            if (result == null) {
                result = AppInvitesFragment()
                fm.beginTransaction().add(result, FRAGMENT_TAG).disallowAddToBackStack().commit()
            }
            return result
        }
    }
}
