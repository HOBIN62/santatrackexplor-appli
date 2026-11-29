package com.google.android.gms.maps.model;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

import com.google.android.apps.santatracker.compat.ShimInitProvider;

public final class BitmapDescriptorFactory {

    private BitmapDescriptorFactory() {}

    public static BitmapDescriptor fromBitmap(Bitmap bitmap) {
        return new BitmapDescriptor(bitmap);
    }

    public static BitmapDescriptor fromResource(int resId) {
        Context c = ShimInitProvider.getAppContext();
        Drawable d = c == null ? null : ContextCompat.getDrawable(c, resId);
        if (d == null) {
            return new BitmapDescriptor(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888));
        }
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) {
            return new BitmapDescriptor(((BitmapDrawable) d).getBitmap());
        }
        int w = Math.max(1, d.getIntrinsicWidth());
        int h = Math.max(1, d.getIntrinsicHeight());
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(b));
        return new BitmapDescriptor(b);
    }

    public static BitmapDescriptor defaultMarker() {
        return fromResource(android.R.drawable.ic_menu_mylocation);
    }
}
