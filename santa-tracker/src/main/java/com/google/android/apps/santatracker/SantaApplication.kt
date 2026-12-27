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

package com.google.android.apps.santatracker

import android.app.Activity
import android.app.Service
import com.google.android.apps.santatracker.di.AppInjector
import android.app.Application
import com.google.android.apps.santatracker.util.AdminClock
import dagger.android.AndroidInjector
import dagger.android.DispatchingAndroidInjector
import dagger.android.HasActivityInjector
import dagger.android.HasServiceInjector
import java.util.concurrent.Executor
import javax.inject.Inject

/** The [android.app.Application] for this Santa application.  */
class SantaApplication : Application(), HasActivityInjector, HasServiceInjector {

    @Inject lateinit var dispatchingActivityInjector: DispatchingAndroidInjector<Activity>
    @Inject lateinit var dispatchingServiceInjector: DispatchingAndroidInjector<Service>

    @Inject lateinit var executor: Executor

    override fun onCreate() {
        super.onCreate()

        AppInjector.init(this)

        // SantaTrackExplor : horloge simulée de l'espace admin
        AdminClock.init(this)

        // SantaTrackExplor : textes et réglages du site prêts avant toute page, même quand Android
        // rouvre directement une histoire après avoir fermé l'appli
        com.google.android.apps.santatracker.accueil.Textes.init(this)
        com.google.android.apps.santatracker.accueil.Distant.init(this)

        // SantaTrackExplor : pages en largeur sur la télé
        com.google.android.apps.santatracker.accueil.Tele.suivre(this)

    }

    override fun activityInjector(): AndroidInjector<Activity>? {
        return dispatchingActivityInjector
    }

    override fun serviceInjector(): AndroidInjector<Service>? {
        return dispatchingServiceInjector
    }
}
