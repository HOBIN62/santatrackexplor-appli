package com.google.android.gms.maps;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MapStyleOptions;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.OverlayHost;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;

import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.ArrayList;
import java.util.List;

/**
 * SantaTrackExplor : remplaçant de GoogleMap.
 * La carte est dessinée par MapLibre (données OpenStreetMap, sans clé). Les marqueurs, le tracé
 * et la bulle d'info sont des vues Android posées par-dessus et recalées à chaque mouvement.
 */
public final class GoogleMap implements OverlayHost {

    public static final int MAP_TYPE_NONE = 0, MAP_TYPE_NORMAL = 1, MAP_TYPE_SATELLITE = 2,
            MAP_TYPE_TERRAIN = 3, MAP_TYPE_HYBRID = 4;

    public interface CancelableCallback {
        void onFinish();
        void onCancel();
    }

    public interface OnMarkerClickListener {
        boolean onMarkerClick(Marker marker);
    }

    public interface OnMapClickListener {
        void onMapClick(LatLng latLng);
    }

    public interface OnInfoWindowClickListener {
        void onInfoWindowClick(Marker marker);
    }

    public interface OnCameraMoveStartedListener {
        int REASON_GESTURE = 1;
        int REASON_API_ANIMATION = 2;
        int REASON_DEVELOPER_ANIMATION = 3;
        void onCameraMoveStarted(int reason);
    }

    public interface OnCameraMoveListener {
        void onCameraMove();
    }

    public interface OnCameraIdleListener {
        void onCameraIdle();
    }

    public interface InfoWindowAdapter {
        View getInfoWindow(Marker marker);
        View getInfoContents(Marker marker);
    }

    private final Context context;
    private final MapView mapView;
    private final MapLibreMap ml;
    private final FrameLayout overlay;
    private final PolylineView lineView;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Marker> markers = new ArrayList<>();
    private final List<Polyline> polylines = new ArrayList<>();
    private final UiSettings uiSettings;
    private volatile Projection projection;
    private volatile CameraPosition cachedCamera = new CameraPosition(new LatLng(0, 0), 2f, 0f, 0f);

    private OnMarkerClickListener markerClickListener;
    private OnInfoWindowClickListener infoWindowClickListener;
    private InfoWindowAdapter infoWindowAdapter;
    private OnCameraMoveStartedListener moveStartedListener;
    private OnCameraMoveListener moveListener;
    private OnCameraIdleListener idleListener;
    private OnMapClickListener mapClickListener;

    /** Une animation de caméra est en cours (un changement de marge l'annulerait chez MapLibre). */
    private boolean animating = false;
    private int animToken = 0;
    private int[] pendingPadding = null;

    private Marker infoMarker;
    private View infoView;

    GoogleMap(Context context, MapView mapView, MapLibreMap ml, FrameLayout overlay) {
        this.context = context;
        this.mapView = mapView;
        this.ml = ml;
        this.overlay = overlay;
        this.uiSettings = new UiSettings(ml.getUiSettings());
        this.projection = new Projection(this, 1, 1);
        this.lineView = new PolylineView(context);
        overlay.addView(lineView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ml.addOnCameraMoveListener(() -> {
            refreshAll();
            if (moveListener != null) moveListener.onCameraMove();
        });
        ml.addOnCameraIdleListener(() -> {
            refreshAll();
            if (idleListener != null) idleListener.onCameraIdle();
        });
        ml.addOnCameraMoveStartedListener(reason -> {
            if (moveStartedListener != null) {
                int r = reason == 1 ? OnCameraMoveStartedListener.REASON_GESTURE
                        : reason == 2 ? OnCameraMoveStartedListener.REASON_DEVELOPER_ANIMATION
                        : OnCameraMoveStartedListener.REASON_API_ANIMATION;
                moveStartedListener.onCameraMoveStarted(r);
            }
        });
        ml.addOnMapClickListener(point -> {
            if (mapClickListener != null) {
                mapClickListener.onMapClick(new LatLng(point.getLatitude(), point.getLongitude()));
            }
            return false;
        });
        overlay.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> refreshAll());
    }

    // ------------------------------------------------------------------ conversions

    private double centerLng() {
        org.maplibre.android.camera.CameraPosition c = ml.getCameraPosition();
        return c == null || c.target == null ? 0.0 : c.target.getLongitude();
    }

    /** Longitude ramenée sur la copie du monde la plus proche du centre de la carte. */
    private double nearLng(double lng) {
        double c = centerLng();
        while (lng - c > 180.0) lng -= 360.0;
        while (lng - c < -180.0) lng += 360.0;
        return lng;
    }

    private org.maplibre.android.geometry.LatLng toMl(LatLng l) {
        double lat = Math.max(-85.0, Math.min(85.0, l.latitude));
        return new org.maplibre.android.geometry.LatLng(lat, nearLng(l.longitude));
    }

    PointF screenPoint(LatLng l) {
        return ml.getProjection().toScreenLocation(toMl(l));
    }

    /** Caméra du moment, pour savoir ce qui est derrière elle (voir {@link VueInclinee}). */
    private VueInclinee vue() {
        org.maplibre.android.camera.CameraPosition c = ml.getCameraPosition();
        if (c == null || c.target == null) return new VueInclinee(0, 0, 0, 0, 0, 1);
        return new VueInclinee(c.target.getLatitude(), c.target.getLongitude(), c.zoom, c.tilt, c.bearing,
                mapView.getHeight() / context.getResources().getDisplayMetrics().density);
    }

    LatLng fromScreen(PointF p) {
        org.maplibre.android.geometry.LatLng l = ml.getProjection().fromScreenLocation(p);
        return new LatLng(l.getLatitude(), l.getLongitude());
    }

    private org.maplibre.android.camera.CameraUpdate toMl(CameraUpdate u) {
        switch (u.type) {
            case CameraUpdate.LATLNG:
                return org.maplibre.android.camera.CameraUpdateFactory.newLatLng(toMl(u.latLng));
            case CameraUpdate.LATLNG_ZOOM:
                return org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                        toMl(u.latLng), Math.max(0, u.zoom - 1));
            case CameraUpdate.POSITION: {
                CameraPosition p = u.position;
                org.maplibre.android.camera.CameraPosition.Builder b =
                        new org.maplibre.android.camera.CameraPosition.Builder()
                                .target(toMl(p.target))
                                .bearing(p.bearing)
                                .tilt(Math.min(60f, p.tilt));
                if (p.zoom > 0) {
                    b.zoom(Math.max(0, p.zoom - 1));
                }
                return org.maplibre.android.camera.CameraUpdateFactory.newCameraPosition(b.build());
            }
            case CameraUpdate.BOUNDS: {
                LatLng sw = u.bounds.southwest, ne = u.bounds.northeast;
                if (Math.abs(sw.latitude - ne.latitude) < 1e-6 && Math.abs(sw.longitude - ne.longitude) < 1e-6) {
                    return org.maplibre.android.camera.CameraUpdateFactory.newLatLng(toMl(sw));
                }
                org.maplibre.android.geometry.LatLngBounds b =
                        new org.maplibre.android.geometry.LatLngBounds.Builder()
                                .include(toMl(sw)).include(toMl(ne)).build();
                return org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(b, u.padding);
            }
            case CameraUpdate.ZOOM_TO:
                return org.maplibre.android.camera.CameraUpdateFactory.zoomTo(Math.max(0, u.zoom - 1));
            case CameraUpdate.ZOOM_BY:
            default:
                return org.maplibre.android.camera.CameraUpdateFactory.zoomBy(u.zoom);
        }
    }

    // ------------------------------------------------------------------ API publique

    private static boolean onMain() {
        return Looper.myLooper() == Looper.getMainLooper();
    }

    /** Relevé de la caméra et de la projection (lisibles depuis tous les fils). */
    private void snapshot() {
        cachedCamera = readCamera();
        projection = new Projection(this, overlay.getWidth(), overlay.getHeight());
    }

    public CameraPosition getCameraPosition() {
        if (!onMain()) {
            return cachedCamera;
        }
        CameraPosition c = readCamera();
        cachedCamera = c;
        return c;
    }

    private CameraPosition readCamera() {
        org.maplibre.android.camera.CameraPosition c = ml.getCameraPosition();
        if (c == null || c.target == null) {
            return new CameraPosition(new LatLng(0, 0), 2f, 0f, 0f);
        }
        return new CameraPosition(new LatLng(c.target.getLatitude(), c.target.getLongitude()),
                (float) c.zoom + 1f, (float) c.tilt, (float) c.bearing);
    }

    public Projection getProjection() {
        if (onMain()) {
            snapshot();
        }
        return projection;
    }

    public UiSettings getUiSettings() {
        return uiSettings;
    }

    public float getMaxZoomLevel() { return 21f; }
    public float getMinZoomLevel() { return 1f; }

    public void moveCamera(CameraUpdate update) {
        if (update == null) return;
        if (!onMain()) {
            main.post(() -> moveCamera(update));
            return;
        }
        try {
            ml.moveCamera(toMl(update));
        } catch (RuntimeException e) {
            // position impossible : on ignore
        }
        refreshAll();
    }

    public void animateCamera(CameraUpdate update) {
        animateCamera(update, null);
    }

    public void animateCamera(CameraUpdate update, CancelableCallback callback) {
        animateCamera(update, 1000, callback);
    }

    public void animateCamera(CameraUpdate update, int durationMs, final CancelableCallback callback) {
        if (update == null) return;
        if (!onMain()) {
            main.post(() -> animateCamera(update, durationMs, callback));
            return;
        }
        try {
            if (durationMs <= 0) {
                ml.moveCamera(toMl(update));
                refreshAll();
                if (callback != null) callback.onFinish();
                return;
            }
            final int token = ++animToken;
            animating = true;
            ml.animateCamera(toMl(update), durationMs, new MapLibreMap.CancelableCallback() {
                @Override
                public void onCancel() {
                    if (token == animToken) animating = false;
                    applyPendingPadding();
                    if (callback != null) callback.onCancel();
                }

                @Override
                public void onFinish() {
                    if (token == animToken) animating = false;
                    applyPendingPadding();
                    refreshAll();
                    if (callback != null) callback.onFinish();
                }
            });
        } catch (RuntimeException e) {
            if (callback != null) callback.onCancel();
        }
    }

    public void stopAnimation() {
        if (!onMain()) {
            main.post(this::stopAnimation);
            return;
        }
        ml.cancelTransitions();
    }

    public void setPadding(int left, int top, int right, int bottom) {
        if (!onMain()) {
            main.post(() -> setPadding(left, top, right, bottom));
            return;
        }
        // Chez Google, changer la marge ne coupe pas le mouvement de caméra en cours ; chez MapLibre, si.
        // On attend donc la fin de l'animation pour l'appliquer.
        if (animating) {
            pendingPadding = new int[]{left, top, right, bottom};
            return;
        }
        try {
            ml.moveCamera(org.maplibre.android.camera.CameraUpdateFactory.paddingTo(left, top, right, bottom));
        } catch (RuntimeException e) {
            // ignoré
        }
    }

    private void applyPendingPadding() {
        int[] p = pendingPadding;
        if (p == null) return;
        pendingPadding = null;
        main.post(() -> setPadding(p[0], p[1], p[2], p[3]));
    }

    public boolean setMapStyle(MapStyleOptions style) {
        return true;
    }

    public void setMapType(int type) {}
    public int getMapType() { return MAP_TYPE_NORMAL; }
    public void setBuildingsEnabled(boolean e) {}
    public void setIndoorEnabled(boolean e) {}
    public void setTrafficEnabled(boolean e) {}
    public void setMinZoomPreference(float z) { ml.setMinZoomPreference(Math.max(0, z - 1)); }
    public void setMaxZoomPreference(float z) { ml.setMaxZoomPreference(Math.max(0, z - 1)); }

    public void setOnMarkerClickListener(OnMarkerClickListener l) { markerClickListener = l; }
    public void setOnInfoWindowClickListener(OnInfoWindowClickListener l) { infoWindowClickListener = l; }
    public void setInfoWindowAdapter(InfoWindowAdapter a) { infoWindowAdapter = a; }
    public void setOnCameraMoveStartedListener(OnCameraMoveStartedListener l) { moveStartedListener = l; }
    public void setOnCameraMoveListener(OnCameraMoveListener l) { moveListener = l; }
    public void setOnCameraIdleListener(OnCameraIdleListener l) { idleListener = l; }
    public void setOnMapClickListener(OnMapClickListener l) { mapClickListener = l; }

    public Marker addMarker(MarkerOptions options) {
        final Marker m = new Marker(this, options);
        runOnMain(() -> {
            ImageView v = new ImageView(context);
            v.setOnClickListener(view -> onMarkerClicked(m));
            m.view = v;
            markers.add(m);
            overlay.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            applyIcon(m);
            refreshMarker(m);
        });
        return m;
    }

    public Polyline addPolyline(PolylineOptions options) {
        Polyline p = new Polyline(this, options);
        runOnMain(() -> {
            polylines.add(p);
            lineView.invalidate();
        });
        return p;
    }

    public void clear() {
        runOnMain(() -> {
            for (Marker m : new ArrayList<>(markers)) {
                m.remove();
            }
            for (Polyline p : new ArrayList<>(polylines)) {
                p.remove();
            }
            hideInfo();
        });
    }

    // ------------------------------------------------------------------ dessin

    private void runOnMain(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run();
        } else {
            main.post(r);
        }
    }

    private static float baseZ(Marker m) {
        String t = m.getTitle();
        if (t == null) return 1f;
        switch (t) {
            case "MARKER_PAST": return 0f;
            case "PresentMarker": return 3f;
            case "santa-marker": return 4f;
            default: return 2f;
        }
    }

    private void applyIcon(Marker m) {
        ImageView v = (ImageView) m.view;
        if (v == null) return;
        if (m.getIcon() != null && m.getIcon().getBitmap() != null) {
            v.setImageBitmap(m.getIcon().getBitmap());
        }
    }

    private void refreshMarker(Marker m) {
        ImageView v = (ImageView) m.view;
        if (v == null || m.isRemoved()) return;
        if (!m.isVisible() || m.getPosition() == null) {
            v.setVisibility(View.GONE);
            return;
        }
        LatLng lieu = m.getPosition();
        if (!vue().devant(lieu.latitude, nearLng(lieu.longitude))) {
            v.setVisibility(View.GONE);
            return;
        }
        int w = 1, h = 1;
        if (m.getIcon() != null && m.getIcon().getBitmap() != null) {
            w = m.getIcon().getBitmap().getWidth();
            h = m.getIcon().getBitmap().getHeight();
        }
        PointF p = screenPoint(m.getPosition());
        v.setTranslationX(p.x - w * m.getAnchorU());
        v.setTranslationY(p.y - h * m.getAnchorV());
        v.setPivotX(w * m.getAnchorU());
        v.setPivotY(h * m.getAnchorV());
        v.setRotation(m.getRotation());
        v.setAlpha(m.getAlpha());
        v.setTranslationZ(baseZ(m) + m.getZIndex());
        v.setVisibility(View.VISIBLE);
        if (m == infoMarker) {
            placeInfo();
        }
    }

    private void refreshAll() {
        snapshot();
        for (int i = 0; i < markers.size(); i++) {
            refreshMarker(markers.get(i));
        }
        lineView.invalidate();
        placeInfo();
    }

    private void onMarkerClicked(Marker m) {
        if (markerClickListener != null && markerClickListener.onMarkerClick(m)) {
            return;
        }
        m.showInfoWindow();
        animateCamera(CameraUpdateFactory.newLatLng(m.getPosition()), 500, null);
    }

    private void hideInfo() {
        if (infoView != null) {
            overlay.removeView(infoView);
        }
        infoView = null;
        infoMarker = null;
    }

    private void showInfo(Marker m) {
        hideInfo();
        View v = null;
        if (infoWindowAdapter != null) {
            v = infoWindowAdapter.getInfoWindow(m);
            if (v == null) {
                View contents = infoWindowAdapter.getInfoContents(m);
                if (contents != null) {
                    FrameLayout bubble = new FrameLayout(context);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(Color.WHITE);
                    bg.setCornerRadius(12 * context.getResources().getDisplayMetrics().density);
                    bubble.setBackground(bg);
                    int pad = Math.round(8 * context.getResources().getDisplayMetrics().density);
                    bubble.setPadding(pad, pad, pad, pad);
                    bubble.addView(contents);
                    v = bubble;
                }
            }
        }
        if (v == null) {
            if (m.getTitle() == null) return;
            TextView t = new TextView(context);
            t.setText(m.getTitle());
            t.setBackgroundColor(Color.WHITE);
            v = t;
        }
        if (v.getParent() instanceof ViewGroup) {
            ((ViewGroup) v.getParent()).removeView(v);
        }
        infoView = v;
        infoMarker = m;
        v.setTranslationZ(10f);
        v.setOnClickListener(view -> {
            if (infoWindowClickListener != null) infoWindowClickListener.onInfoWindowClick(m);
        });
        overlay.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        placeInfo();
    }

    private void placeInfo() {
        if (infoView == null || infoMarker == null) return;
        if (!infoMarker.isVisible()) {
            infoView.setVisibility(View.GONE);
            return;
        }
        infoView.setVisibility(View.VISIBLE);
        int maxW = Math.max(1, overlay.getWidth());
        infoView.measure(View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int w = infoView.getMeasuredWidth();
        int h = infoView.getMeasuredHeight();
        int iconH = 0;
        if (infoMarker.getIcon() != null && infoMarker.getIcon().getBitmap() != null) {
            iconH = Math.round(infoMarker.getIcon().getBitmap().getHeight() * infoMarker.getAnchorV());
        }
        PointF p = screenPoint(infoMarker.getPosition());
        infoView.setTranslationX(p.x - w / 2f);
        infoView.setTranslationY(p.y - iconH - h);
    }

    // ------------------------------------------------------------------ OverlayHost

    @Override
    public void onMarkerChanged(Marker marker) {
        runOnMain(() -> {
            applyIcon(marker);
            refreshMarker(marker);
        });
    }

    @Override
    public void onMarkerRemoved(Marker marker) {
        runOnMain(() -> {
            markers.remove(marker);
            if (marker.view instanceof View) {
                overlay.removeView((View) marker.view);
            }
            marker.view = null;
            if (marker == infoMarker) hideInfo();
        });
    }

    @Override
    public void onInfoWindowRequested(Marker marker, boolean show) {
        runOnMain(() -> {
            if (show) {
                showInfo(marker);
            } else if (marker == infoMarker) {
                hideInfo();
            }
        });
    }

    @Override
    public boolean isInfoWindowShown(Marker marker) {
        return marker == infoMarker && infoView != null;
    }

    @Override
    public void onPolylineChanged(Polyline polyline) {
        runOnMain(lineView::invalidate);
    }

    @Override
    public void onPolylineRemoved(Polyline polyline) {
        runOnMain(() -> {
            polylines.remove(polyline);
            lineView.invalidate();
        });
    }

    /** Dessine les tracés (chemin du Père Noël). */
    private final class PolylineView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        PolylineView(Context c) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setWillNotDraw(false);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (polylines.isEmpty()) return;
            VueInclinee vue = vue();
            for (int i = 0; i < polylines.size(); i++) {
                Polyline pl = polylines.get(i);
                if (!pl.isVisible()) continue;
                List<LatLng> pts = pl.getPoints();
                if (pts.size() < 2) continue;
                path.reset();
                boolean suite = false;
                for (int j = 1; j < pts.size(); j++) {
                    LatLng a = pts.get(j - 1), b = pts.get(j);
                    // on ne garde que la partie du trait placée devant la caméra
                    double[] c = vue.couper(a.latitude, nearLng(a.longitude), b.latitude, nearLng(b.longitude));
                    if (c == null) {
                        suite = false;
                        continue;
                    }
                    if (!suite) {
                        PointF p = screenPoint(new LatLng(c[0], c[1]));
                        path.moveTo(p.x, p.y);
                    }
                    PointF q = screenPoint(new LatLng(c[2], c[3]));
                    path.lineTo(q.x, q.y);
                    suite = vue.devant(b.latitude, nearLng(b.longitude));
                }
                paint.setColor(pl.getColor());
                paint.setStrokeWidth(pl.getWidth());
                canvas.drawPath(path, paint);
            }
        }
    }
}
