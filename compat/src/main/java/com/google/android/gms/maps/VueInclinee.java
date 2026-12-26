package com.google.android.gms.maps;

/**
 * SantaTrackExplor : dit si un point du globe est devant ou derrière la caméra.
 * Quand la carte est inclinée, un point très loin en arrière passe derrière la caméra. MapLibre
 * renvoie alors une position en miroir : le fil vert partait devant le traîneau.
 */
final class VueInclinee {
    /** Profondeur minimale (1 = centre de la carte). Tout ce qui est à l'écran est bien au-dessus. */
    static final double LIMITE = 0.2;

    /** Distance caméra-centre chez MapLibre : 1,5 fois la hauteur de la carte. */
    private static final double DISTANCE = 1.5;
    private static final double TUILE = 512.0;

    private final double cx, cy, avantX, avantY;

    VueInclinee(double lat, double lng, double zoom, double inclinaison, double orientation,
                double hauteurDp) {
        cx = lng / 360.0;
        cy = mercatorY(lat);
        double monde = TUILE * Math.pow(2, zoom);
        double k = Math.sin(Math.toRadians(inclinaison)) * monde / (DISTANCE * Math.max(1, hauteurDp));
        double cap = Math.toRadians(orientation);
        avantX = Math.sin(cap) * k;
        avantY = -Math.cos(cap) * k;
    }

    /** Profondeur du point par rapport au centre de la carte ; négative = derrière la caméra. */
    double profondeur(double lat, double lng) {
        return 1 + (lng / 360.0 - cx) * avantX + (mercatorY(lat) - cy) * avantY;
    }

    boolean devant(double lat, double lng) {
        return profondeur(lat, lng) >= LIMITE;
    }

    /**
     * Raccourcit le trait a-b à sa partie placée devant la caméra.
     * Renvoie {latA, lngA, latB, lngB}, ou null si tout le trait est derrière.
     */
    double[] couper(double latA, double lngA, double latB, double lngB) {
        double pa = profondeur(latA, lngA), pb = profondeur(latB, lngB);
        if (pa < LIMITE && pb < LIMITE) return null;
        double[] r = {latA, lngA, latB, lngB};
        if (pa >= LIMITE && pb >= LIMITE) return r;
        double t = (pa - LIMITE) / (pa - pb);
        double ya = mercatorY(latA), yb = mercatorY(latB);
        int i = pa < LIMITE ? 0 : 2;
        r[i] = latitude(ya + (yb - ya) * t);
        r[i + 1] = lngA + (lngB - lngA) * t;
        return r;
    }

    private static double mercatorY(double lat) {
        double l = Math.toRadians(Math.max(-85.0, Math.min(85.0, lat)));
        return 0.5 - Math.log(Math.tan(Math.PI / 4 + l / 2)) / (2 * Math.PI);
    }

    private static double latitude(double y) {
        return Math.toDegrees(2 * Math.atan(Math.exp((0.5 - y) * 2 * Math.PI)) - Math.PI / 2);
    }
}
