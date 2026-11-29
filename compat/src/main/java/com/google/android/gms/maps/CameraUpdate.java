package com.google.android.gms.maps;

import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;

/** Description d'un mouvement de caméra, traduite pour MapLibre au moment de l'exécuter. */
public final class CameraUpdate {
    static final int LATLNG = 0, LATLNG_ZOOM = 1, POSITION = 2, BOUNDS = 3, ZOOM_TO = 4, ZOOM_BY = 5;

    final int type;
    LatLng latLng;
    float zoom;
    CameraPosition position;
    LatLngBounds bounds;
    int padding;

    CameraUpdate(int type) {
        this.type = type;
    }
}
