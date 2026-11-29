package com.google.android.gms.maps.model;

/** Usage interne : lien entre marqueurs/tracés et la carte qui les dessine. */
public interface OverlayHost {
    void onMarkerChanged(Marker marker);
    void onMarkerRemoved(Marker marker);
    void onInfoWindowRequested(Marker marker, boolean show);
    boolean isInfoWindowShown(Marker marker);
    void onPolylineChanged(Polyline polyline);
    void onPolylineRemoved(Polyline polyline);
}
