package com.google.android.gms.maps.model;

public final class MarkerOptions {
    LatLng position = new LatLng(0, 0);
    BitmapDescriptor icon;
    String title;
    String snippet;
    float anchorU = 0.5f, anchorV = 1f;
    boolean visible = true;
    float alpha = 1f;
    float rotation = 0f;
    float zIndex = 0f;
    boolean flat = false;

    public MarkerOptions position(LatLng p) { position = p; return this; }
    public MarkerOptions icon(BitmapDescriptor i) { icon = i; return this; }
    public MarkerOptions title(String t) { title = t; return this; }
    public MarkerOptions snippet(String s) { snippet = s; return this; }
    public MarkerOptions anchor(float u, float v) { anchorU = u; anchorV = v; return this; }
    public MarkerOptions visible(boolean v) { visible = v; return this; }
    public MarkerOptions alpha(float a) { alpha = a; return this; }
    public MarkerOptions rotation(float r) { rotation = r; return this; }
    public MarkerOptions zIndex(float z) { zIndex = z; return this; }
    public MarkerOptions flat(boolean f) { flat = f; return this; }
    public MarkerOptions infoWindowAnchor(float u, float v) { return this; }
    public MarkerOptions draggable(boolean d) { return this; }

    public LatLng getPosition() { return position; }
    public BitmapDescriptor getIcon() { return icon; }
    public String getTitle() { return title; }
    public String getSnippet() { return snippet; }
    public float getAnchorU() { return anchorU; }
    public float getAnchorV() { return anchorV; }
    public boolean isVisible() { return visible; }
    public float getAlpha() { return alpha; }
    public float getRotation() { return rotation; }
    public float getZIndex() { return zIndex; }
}
