package com.google.android.gms.maps.model;

public final class LatLngBounds {
    public final LatLng southwest;
    public final LatLng northeast;

    public LatLngBounds(LatLng southwest, LatLng northeast) {
        this.southwest = southwest;
        this.northeast = northeast;
    }

    public LatLng getCenter() {
        return new LatLng((southwest.latitude + northeast.latitude) / 2.0,
                (southwest.longitude + northeast.longitude) / 2.0);
    }

    public boolean contains(LatLng p) {
        return p.latitude >= southwest.latitude && p.latitude <= northeast.latitude
                && p.longitude >= southwest.longitude && p.longitude <= northeast.longitude;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private double south = Double.POSITIVE_INFINITY, north = Double.NEGATIVE_INFINITY;
        private double west = Double.POSITIVE_INFINITY, east = Double.NEGATIVE_INFINITY;

        public Builder include(LatLng p) {
            if (p == null) return this;
            south = Math.min(south, p.latitude);
            north = Math.max(north, p.latitude);
            west = Math.min(west, p.longitude);
            east = Math.max(east, p.longitude);
            return this;
        }

        public LatLngBounds build() {
            if (south > north) {
                throw new IllegalStateException("no included points");
            }
            return new LatLngBounds(new LatLng(south, west), new LatLng(north, east));
        }
    }
}
