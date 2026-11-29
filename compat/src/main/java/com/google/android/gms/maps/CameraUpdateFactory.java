package com.google.android.gms.maps;

import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;

public final class CameraUpdateFactory {
    private CameraUpdateFactory() {}

    public static CameraUpdate newLatLng(LatLng l) {
        CameraUpdate u = new CameraUpdate(CameraUpdate.LATLNG);
        u.latLng = l;
        return u;
    }

    public static CameraUpdate newLatLngZoom(LatLng l, float zoom) {
        CameraUpdate u = new CameraUpdate(CameraUpdate.LATLNG_ZOOM);
        u.latLng = l;
        u.zoom = zoom;
        return u;
    }

    public static CameraUpdate newCameraPosition(CameraPosition p) {
        CameraUpdate u = new CameraUpdate(CameraUpdate.POSITION);
        u.position = p;
        return u;
    }

    public static CameraUpdate newLatLngBounds(LatLngBounds b, int padding) {
        CameraUpdate u = new CameraUpdate(CameraUpdate.BOUNDS);
        u.bounds = b;
        u.padding = padding;
        return u;
    }

    public static CameraUpdate zoomTo(float zoom) {
        CameraUpdate u = new CameraUpdate(CameraUpdate.ZOOM_TO);
        u.zoom = zoom;
        return u;
    }

    public static CameraUpdate zoomBy(float amount) {
        CameraUpdate u = new CameraUpdate(CameraUpdate.ZOOM_BY);
        u.zoom = amount;
        return u;
    }

    public static CameraUpdate zoomIn() { return zoomBy(1f); }
    public static CameraUpdate zoomOut() { return zoomBy(-1f); }
}
