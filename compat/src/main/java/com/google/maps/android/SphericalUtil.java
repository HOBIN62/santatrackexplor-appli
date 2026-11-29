package com.google.maps.android;

import com.google.android.gms.maps.model.LatLng;

/** Calculs sphériques (remplace android-maps-utils). */
public final class SphericalUtil {
    private static final double EARTH_RADIUS = 6371009;

    private SphericalUtil() {}

    public static double computeHeading(LatLng from, LatLng to) {
        double fromLat = Math.toRadians(from.latitude);
        double fromLng = Math.toRadians(from.longitude);
        double toLat = Math.toRadians(to.latitude);
        double toLng = Math.toRadians(to.longitude);
        double dLng = toLng - fromLng;
        double heading = Math.atan2(
                Math.sin(dLng) * Math.cos(toLat),
                Math.cos(fromLat) * Math.sin(toLat) - Math.sin(fromLat) * Math.cos(toLat) * Math.cos(dLng));
        double deg = Math.toDegrees(heading);
        return ((deg + 180) % 360 + 360) % 360 - 180;
    }

    public static LatLng interpolate(LatLng from, LatLng to, double fraction) {
        double fromLat = Math.toRadians(from.latitude);
        double fromLng = Math.toRadians(from.longitude);
        double toLat = Math.toRadians(to.latitude);
        double toLng = Math.toRadians(to.longitude);
        double cosFromLat = Math.cos(fromLat);
        double cosToLat = Math.cos(toLat);
        double angle = computeAngleBetween(from, to);
        double sinAngle = Math.sin(angle);
        if (sinAngle < 1E-6) {
            return new LatLng(from.latitude + fraction * (to.latitude - from.latitude),
                    from.longitude + fraction * (to.longitude - from.longitude));
        }
        double a = Math.sin((1 - fraction) * angle) / sinAngle;
        double b = Math.sin(fraction * angle) / sinAngle;
        double x = a * cosFromLat * Math.cos(fromLng) + b * cosToLat * Math.cos(toLng);
        double y = a * cosFromLat * Math.sin(fromLng) + b * cosToLat * Math.sin(toLng);
        double z = a * Math.sin(fromLat) + b * Math.sin(toLat);
        double lat = Math.atan2(z, Math.sqrt(x * x + y * y));
        double lng = Math.atan2(y, x);
        return new LatLng(Math.toDegrees(lat), Math.toDegrees(lng));
    }

    static double computeAngleBetween(LatLng from, LatLng to) {
        double lat1 = Math.toRadians(from.latitude), lat2 = Math.toRadians(to.latitude);
        double dLat = lat1 - lat2;
        double dLng = Math.toRadians(from.longitude) - Math.toRadians(to.longitude);
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * Math.asin(Math.min(1.0, Math.sqrt(h)));
    }

    public static double computeDistanceBetween(LatLng from, LatLng to) {
        return computeAngleBetween(from, to) * EARTH_RADIUS;
    }
}
