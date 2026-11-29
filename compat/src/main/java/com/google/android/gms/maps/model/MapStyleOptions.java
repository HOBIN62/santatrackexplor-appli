package com.google.android.gms.maps.model;

import android.content.Context;

/** Le style Google n'est pas utilisé : la carte OpenStreetMap a son propre style. */
public final class MapStyleOptions {
    public MapStyleOptions(String json) {}

    public static MapStyleOptions loadRawResourceStyle(Context context, int resourceId) {
        return new MapStyleOptions("");
    }
}
