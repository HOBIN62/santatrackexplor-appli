package com.google.android.gms.maps;

public final class UiSettings {
    private final org.maplibre.android.maps.UiSettings ui;
    private boolean zoomControls, mapToolbar, myLocationButton, indoorPicker;

    UiSettings(org.maplibre.android.maps.UiSettings ui) {
        this.ui = ui;
    }

    public void setCompassEnabled(boolean e) { ui.setCompassEnabled(e); }
    public boolean isCompassEnabled() { return ui.isCompassEnabled(); }
    public void setRotateGesturesEnabled(boolean e) { ui.setRotateGesturesEnabled(e); }
    public boolean isRotateGesturesEnabled() { return ui.isRotateGesturesEnabled(); }
    public void setTiltGesturesEnabled(boolean e) { ui.setTiltGesturesEnabled(e); }
    public boolean isTiltGesturesEnabled() { return ui.isTiltGesturesEnabled(); }
    public void setScrollGesturesEnabled(boolean e) { ui.setScrollGesturesEnabled(e); }
    public boolean isScrollGesturesEnabled() { return ui.isScrollGesturesEnabled(); }
    public void setZoomGesturesEnabled(boolean e) { ui.setZoomGesturesEnabled(e); }
    public boolean isZoomGesturesEnabled() { return ui.isZoomGesturesEnabled(); }
    public void setAllGesturesEnabled(boolean e) { ui.setAllGesturesEnabled(e); }
    public void setZoomControlsEnabled(boolean e) { zoomControls = e; }
    public boolean isZoomControlsEnabled() { return zoomControls; }
    public void setMapToolbarEnabled(boolean e) { mapToolbar = e; }
    public boolean isMapToolbarEnabled() { return mapToolbar; }
    public void setMyLocationButtonEnabled(boolean e) { myLocationButton = e; }
    public boolean isMyLocationButtonEnabled() { return myLocationButton; }
    public void setIndoorLevelPickerEnabled(boolean e) { indoorPicker = e; }
    public boolean isIndoorLevelPickerEnabled() { return indoorPicker; }
}
