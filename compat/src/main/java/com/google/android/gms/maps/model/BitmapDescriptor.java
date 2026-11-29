package com.google.android.gms.maps.model;

import android.graphics.Bitmap;

public final class BitmapDescriptor {
    final Bitmap bitmap;

    BitmapDescriptor(Bitmap bitmap) {
        this.bitmap = bitmap;
    }

    /** Usage interne du remplaçant de carte. */
    public Bitmap getBitmap() {
        return bitmap;
    }
}
