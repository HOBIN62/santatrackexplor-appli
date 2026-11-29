package com.google.android.gms.maps.model;

import java.util.ArrayList;
import java.util.List;

public final class Polyline {
    private final OverlayHost host;
    private List<LatLng> points;
    private int color;
    private float width;
    private boolean geodesic, visible;
    private boolean removed;

    public Polyline(OverlayHost host, PolylineOptions o) {
        this.host = host;
        this.points = new ArrayList<>(o.points);
        this.color = o.color;
        this.width = o.width;
        this.geodesic = o.geodesic;
        this.visible = o.visible;
    }

    private void changed() { if (!removed) host.onPolylineChanged(this); }

    public List<LatLng> getPoints() { return new ArrayList<>(points); }
    public void setPoints(List<LatLng> p) { points = p == null ? new ArrayList<>() : new ArrayList<>(p); changed(); }
    public int getColor() { return color; }
    public void setColor(int c) { color = c; changed(); }
    public float getWidth() { return width; }
    public void setWidth(float w) { width = w; changed(); }
    public boolean isGeodesic() { return geodesic; }
    public void setGeodesic(boolean g) { geodesic = g; changed(); }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean v) { visible = v; changed(); }
    public boolean isRemoved() { return removed; }

    public void remove() {
        if (!removed) {
            removed = true;
            host.onPolylineRemoved(this);
        }
    }
}
