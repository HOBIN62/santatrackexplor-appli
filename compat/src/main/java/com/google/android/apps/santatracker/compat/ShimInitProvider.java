package com.google.android.apps.santatracker.compat;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

/**
 * Capture le contexte de l'application au démarrage, pour que les remplaçants
 * de Firebase (supprimé) puissent lire les ressources par défaut.
 */
public class ShimInitProvider extends ContentProvider {

    private static Context sContext;

    public static Context getAppContext() {
        return sContext;
    }

    @Override
    public boolean onCreate() {
        Context c = getContext();
        sContext = c == null ? null : c.getApplicationContext();
        return true;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
