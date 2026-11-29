package com.google.android.gms.maps;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.fragment.app.Fragment;

import org.maplibre.android.MapLibre;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;

import java.util.ArrayList;
import java.util.List;

/**
 * SantaTrackExplor : remplaçant de SupportMapFragment.
 * Carte libre OpenFreeMap (données © OpenStreetMap), sans clé ni compte.
 */
public class SupportMapFragment extends Fragment {

    /** Même carte que le site (couleurs SantaTrackExplor, tuiles OpenFreeMap) : assets/carte-style.json */
    public static final String STYLE_URL = "asset://carte-style.json";

    private MapView mapView;
    private GoogleMap map;
    private final List<OnMapReadyCallback> pending = new ArrayList<>();

    public static SupportMapFragment newInstance() {
        return new SupportMapFragment();
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        final Context ctx = requireContext();
        MapLibre.getInstance(ctx);
        FrameLayout root = new FrameLayout(ctx);
        mapView = new MapView(ctx);
        mapView.onCreate(savedInstanceState);
        root.addView(mapView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final FrameLayout overlay = new FrameLayout(ctx);
        overlay.setClipChildren(true);
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final MapView mv = mapView;
        mapView.getMapAsync(ml -> {
            if (mapView != mv) return;
            ml.setStyle(new Style.Builder().fromUri(STYLE_URL));
            map = new GoogleMap(ctx, mv, ml, overlay);
            List<OnMapReadyCallback> todo = new ArrayList<>(pending);
            pending.clear();
            for (OnMapReadyCallback cb : todo) {
                cb.onMapReady(map);
            }
        });
        return root;
    }

    public void getMapAsync(OnMapReadyCallback callback) {
        if (callback == null) return;
        if (map != null) {
            callback.onMapReady(map);
        } else {
            pending.add(callback);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (mapView != null) mapView.onStart();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override
    public void onStop() {
        if (mapView != null) mapView.onStop();
        super.onStop();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) mapView.onSaveInstanceState(outState);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }

    @Override
    public void onDestroyView() {
        if (mapView != null) mapView.onDestroy();
        mapView = null;
        map = null;
        pending.clear();
        super.onDestroyView();
    }
}
