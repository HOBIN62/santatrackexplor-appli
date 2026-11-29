package com.google.android.gms.maps.model;

/** Marqueur dessiné par-dessus la carte OpenStreetMap. */
public final class Marker {
    private static int sNextId = 0;

    private final OverlayHost host;
    private final String id;
    private LatLng position;
    private BitmapDescriptor icon;
    private String title;
    private String snippet;
    private final float anchorU, anchorV;
    private boolean visible;
    private float alpha, rotation, zIndex;
    private Object tag;
    private boolean removed;

    /** Données de dessin, pour la carte. */
    public Object view;

    public Marker(OverlayHost host, MarkerOptions o) {
        this.host = host;
        this.id = "m" + (sNextId++);
        this.position = o.position;
        this.icon = o.icon;
        this.title = o.title;
        this.snippet = o.snippet;
        this.anchorU = o.anchorU;
        this.anchorV = o.anchorV;
        this.visible = o.visible;
        this.alpha = o.alpha;
        this.rotation = o.rotation;
        this.zIndex = o.zIndex;
    }

    private void changed() {
        if (!removed) host.onMarkerChanged(this);
    }

    public String getId() { return id; }
    public LatLng getPosition() { return position; }
    public void setPosition(LatLng p) { if (p != null) { position = p; changed(); } }
    public BitmapDescriptor getIcon() { return icon; }
    public void setIcon(BitmapDescriptor i) { icon = i; changed(); }
    public String getTitle() { return title; }
    public void setTitle(String t) { title = t; }
    public String getSnippet() { return snippet; }
    public void setSnippet(String s) { snippet = s; }
    public float getAnchorU() { return anchorU; }
    public float getAnchorV() { return anchorV; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean v) { if (visible != v) { visible = v; changed(); } }
    public float getAlpha() { return alpha; }
    public void setAlpha(float a) { alpha = a; changed(); }
    public float getRotation() { return rotation; }
    public void setRotation(float r) { rotation = r; changed(); }
    public float getZIndex() { return zIndex; }
    public void setZIndex(float z) { zIndex = z; changed(); }
    public Object getTag() { return tag; }
    public void setTag(Object t) { tag = t; }
    public void showInfoWindow() { if (!removed) host.onInfoWindowRequested(this, true); }
    public void hideInfoWindow() { if (!removed) host.onInfoWindowRequested(this, false); }
    public boolean isInfoWindowShown() { return !removed && host.isInfoWindowShown(this); }
    public boolean isRemoved() { return removed; }

    public void remove() {
        if (!removed) {
            removed = true;
            host.onMarkerRemoved(this);
        }
    }
}
