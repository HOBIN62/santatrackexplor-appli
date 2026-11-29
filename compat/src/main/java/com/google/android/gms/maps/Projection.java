package com.google.android.gms.maps;

import android.graphics.Point;
import android.graphics.PointF;
import android.os.Looper;

import com.google.android.gms.maps.model.LatLng;

/**
 * Projection écran ↔ carte. Comme celle de Google, elle est utilisable depuis n'importe quel
 * fil d'exécution : sur le fil principal elle interroge la carte, ailleurs elle utilise une
 * grille de points relevée au dernier mouvement de caméra (interpolation).
 */
public final class Projection {
    private static final int N = 5;

    private final GoogleMap map;
    private final int width, height;
    private final double[] lat = new double[N * N];
    private final double[] lng = new double[N * N];
    private final boolean valid;

    Projection(GoogleMap map, int width, int height) {
        this.map = map;
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        boolean ok = true;
        try {
            double ref = Double.NaN;
            for (int j = 0; j < N; j++) {
                for (int i = 0; i < N; i++) {
                    LatLng l = map.fromScreen(new PointF(i * this.width / (float) (N - 1),
                            j * this.height / (float) (N - 1)));
                    double lo = l.longitude;
                    if (Double.isNaN(ref)) ref = lo;
                    while (lo - ref > 180) lo -= 360;
                    while (lo - ref < -180) lo += 360;
                    lat[j * N + i] = l.latitude;
                    lng[j * N + i] = lo;
                }
            }
        } catch (RuntimeException e) {
            ok = false;
        }
        valid = ok;
    }

    /** SantaTrackExplor : taille de la carte à l'écran (pixels), pour savoir si un point est visible. */
    public int getWidth() { return width; }
    public int getHeight() { return height; }

    private static boolean onMain() {
        return Looper.myLooper() == Looper.getMainLooper();
    }

    public LatLng fromScreenLocation(Point p) {
        if (onMain()) {
            try {
                return map.fromScreen(new PointF(p.x, p.y));
            } catch (RuntimeException ignored) {
                // grille ci-dessous
            }
        }
        if (!valid) return new LatLng(0, 0);
        double fx = Math.max(0, Math.min(N - 1, p.x * (N - 1) / (double) width));
        double fy = Math.max(0, Math.min(N - 1, p.y * (N - 1) / (double) height));
        int i = Math.min(N - 2, (int) fx), j = Math.min(N - 2, (int) fy);
        double tx = fx - i, ty = fy - j;
        double la = bil(lat, i, j, tx, ty), lo = bil(lng, i, j, tx, ty);
        return new LatLng(la, lo);
    }

    private static double bil(double[] a, int i, int j, double tx, double ty) {
        double v00 = a[j * N + i], v10 = a[j * N + i + 1];
        double v01 = a[(j + 1) * N + i], v11 = a[(j + 1) * N + i + 1];
        return (v00 * (1 - tx) + v10 * tx) * (1 - ty) + (v01 * (1 - tx) + v11 * tx) * ty;
    }

    public Point toScreenLocation(LatLng l) {
        if (onMain()) {
            try {
                PointF p = map.screenPoint(l);
                return new Point(Math.round(p.x), Math.round(p.y));
            } catch (RuntimeException ignored) {
                // approximation ci-dessous
            }
        }
        if (!valid) return new Point(0, 0);
        // Approximation affine à partir des coins de la grille
        double la0 = lat[0], lo0 = lng[0];
        double laX = lat[N - 1] - la0, loX = lng[N - 1] - lo0;
        double laY = lat[(N - 1) * N] - la0, loY = lng[(N - 1) * N] - lo0;
        double lo = l.longitude;
        while (lo - lo0 > 180) lo -= 360;
        while (lo - lo0 < -180) lo += 360;
        double dla = l.latitude - la0, dlo = lo - lo0;
        double det = laX * loY - laY * loX;
        if (Math.abs(det) < 1e-12) return new Point(0, 0);
        double u = (dla * loY - laY * dlo) / det;
        double v = (laX * dlo - dla * loX) / det;
        return new Point((int) Math.round(u * width), (int) Math.round(v * height));
    }
}
