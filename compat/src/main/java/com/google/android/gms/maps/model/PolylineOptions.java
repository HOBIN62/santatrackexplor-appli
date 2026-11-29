package com.google.android.gms.maps.model;

import java.util.ArrayList;
import java.util.List;

public final class PolylineOptions {
    final List<LatLng> points = new ArrayList<>();
    int color = 0xff000000;
    float width = 10f;
    boolean geodesic = false;
    boolean visible = true;

    public PolylineOptions add(LatLng p) { points.add(p); return this; }
    public PolylineOptions add(LatLng... ps) { for (LatLng p : ps) points.add(p); return this; }
    public PolylineOptions addAll(Iterable<LatLng> ps) { for (LatLng p : ps) points.add(p); return this; }
    public PolylineOptions color(int c) { color = c; return this; }
    public PolylineOptions width(float w) { width = w; return this; }
    public PolylineOptions geodesic(boolean g) { geodesic = g; return this; }
    public PolylineOptions visible(boolean v) { visible = v; return this; }
    public PolylineOptions zIndex(float z) { return this; }

    public List<LatLng> getPoints() { return points; }
    public int getColor() { return color; }
    public float getWidth() { return width; }
    public boolean isGeodesic() { return geodesic; }
    public boolean isVisible() { return visible; }
}
