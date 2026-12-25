/*
 * Copyright 2019. Google LLC — modifié pour SantaTrackExplor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 */

package com.google.android.apps.santatracker.tracker.api

import android.content.Context
import com.google.android.apps.santatracker.tracker.R
import com.google.android.apps.santatracker.tracker.parser.SantaParser
import com.google.android.apps.santatracker.tracker.vo.Destination
import com.google.android.apps.santatracker.tracker.vo.Metadata
import com.google.android.apps.santatracker.tracker.vo.StreamEntry
import com.google.android.apps.santatracker.util.AdminClock
import com.google.android.apps.santatracker.util.SantaLog
import java.util.concurrent.locks.ReentrantLock
import javax.inject.Inject
import kotlin.concurrent.withLock

/**
 * SantaTrackExplor : l'itinéraire officiel de Google (366 escales) est inclus dans l'appli
 * (res/raw/santa_route.json). Ses horaires sont recalés sur la tournée de l'année en cours :
 * départ le 24 décembre à 11 h (heure de Paris), retour le 25 à 12 h.
 */
class RemoteSantaApi @Inject constructor(private val context: Context) : SantaApi {

    companion object {
        private const val TAG = "RemoteSantaApi"

        /** À augmenter à chaque changement de res/raw/santa_route.json (force le rechargement). */
        private const val VERSION_ITINERAIRE = 10

        /** Clé de cache : langue + année de la tournée + version des données. */
        @JvmStatic
        fun cacheKey(language: String): String =
                language + "@" + AdminClock.routeShift() + "#" + VERSION_ITINERAIRE
    }

    override fun getDestinations(language: String): List<Destination> {
        loadJson(language)
        return destinationsField
    }

    override fun getStream(language: String): List<StreamEntry> {
        loadJson(language)
        return streamEntriesField
    }

    override fun getMetadataList(language: String): List<Metadata> {
        loadJson(language)
        return metadataListField
    }

    private val destinationsField: MutableList<Destination> = mutableListOf()
    private val streamEntriesField: MutableList<StreamEntry> = mutableListOf()
    private val metadataListField: MutableList<Metadata> = mutableListOf()
    private val lock = ReentrantLock()
    private var loadedKey: String? = null

    private fun loadJson(language: String) {
        lock.withLock {
            val key = cacheKey(language)
            if (key == loadedKey) {
                return
            }
            val apiData = try {
                context.resources.openRawResource(R.raw.santa_route).use {
                    SantaParser().parse(it)
                }
            } catch (e: Exception) {
                SantaLog.w(TAG, "Lecture de l'itinéraire impossible", e)
                return
            }
            val shift = AdminClock.routeShift()

            destinationsField.clear()
            streamEntriesField.clear()
            metadataListField.clear()

            apiData.destinations.forEach {
                destinationsField.add(it.copy(
                        arrival = if (it.arrival > 0) it.arrival + shift else it.arrival,
                        departure = if (it.departure > 0) it.departure + shift else it.departure))
            }
            apiData.streamEntries.forEach {
                streamEntriesField.add(it.copy(timestamp = it.timestamp + shift))
            }
            apiData.metadata.forEach {
                if (it.key == Metadata.KEY_LANGUAGE) {
                    metadataListField.add(Metadata(Metadata.KEY_LANGUAGE, key))
                } else {
                    metadataListField.add(it)
                }
            }
            loadedKey = key
        }
    }
}
