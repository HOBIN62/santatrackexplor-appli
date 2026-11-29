package com.google.android.gms.maps.model;

public final class CameraPosition {
    public final LatLng target;
    public final float zoom;
    public final float tilt;
    public final float bearing;

    public CameraPosition(LatLng target, float zoom, float tilt, float bearing) {
        this.target = target;
        this.zoom = zoom;
        this.tilt = tilt;
        this.bearing = bearing;
    }

    public static CameraPosition fromLatLngZoom(LatLng target, float zoom) {
        return new CameraPosition(target, zoom, 0f, 0f);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static Builder builder(CameraPosition camera) {
        return new Builder(camera);
    }

    public static final class Builder {
        private LatLng target = new LatLng(0, 0);
        private float zoom, tilt, bearing;

        public Builder() {}

        public Builder(CameraPosition c) {
            if (c != null) {
                target = c.target;
                zoom = c.zoom;
                tilt = c.tilt;
                bearing = c.bearing;
            }
        }

        public Builder target(LatLng t) { target = t; return this; }
        public Builder zoom(float z) { zoom = z; return this; }
        public Builder tilt(float t) { tilt = t; return this; }
        public Builder bearing(float b) { bearing = b; return this; }

        public CameraPosition build() {
            return new CameraPosition(target, zoom, tilt, bearing);
        }
    }
}
