package com.google.android.gms.maps.model;

/** SantaTrackExplor : remplaçant de LatLng (Google Maps) pour la carte OpenStreetMap. */
public final class LatLng {
    public final double latitude;
    public final double longitude;

    public LatLng(double latitude, double longitude) {
        this.latitude = Math.max(-90.0, Math.min(90.0, latitude));
        double lng = longitude;
        if (lng < -180.0 || lng >= 180.0) {
            lng = ((lng + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
        }
        this.longitude = lng;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LatLng)) return false;
        LatLng l = (LatLng) o;
        return Double.compare(latitude, l.latitude) == 0 && Double.compare(longitude, l.longitude) == 0;
    }

    @Override
    public int hashCode() {
        long a = Double.doubleToLongBits(latitude);
        long b = Double.doubleToLongBits(longitude);
        return (int) (a ^ (a >>> 32)) * 31 + (int) (b ^ (b >>> 32));
    }

    @Override
    public String toString() {
        return "lat/lng: (" + latitude + "," + longitude + ")";
    }
}
