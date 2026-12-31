package org.telegram.ui.Components;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;

import org.telegram.messenger.DispatchQueue;

public class ProfileMetaballView {

    public static final DispatchQueue profileBlurQueue = new DispatchQueue("profileBlurQueue");

    public static class BlurBitmapHolder {
        Canvas canvas;
        Bitmap bitmap;
        boolean destroying, destroyed;
        boolean isBusy, hasContent;
        int key = 0;

        public BlurBitmapHolder(BlurBitmapHolder holder) {
            bitmap = Bitmap.createBitmap(holder.bitmap.getWidth(), holder.bitmap.getHeight(), Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
        }

        public BlurBitmapHolder(int w, int h) {
            bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
        }

        public void clear() {
            if (destroyed) return;
            hasContent = false;
            bitmap.eraseColor(Color.TRANSPARENT);
        }

        public void ready() {
            hasContent = true;
            key++;
        }

        public boolean canUse(int w, int h) {
            if (destroyed) return false;
            return bitmap.getWidth() == w &&
                    bitmap.getHeight() == h;
        }

        public boolean canUse(BlurBitmapHolder holder) {
            if (destroyed) return false;
            return bitmap.getWidth() == holder.bitmap.getWidth() &&
                    bitmap.getHeight() == holder.bitmap.getHeight();
        }

        public void recycle() {
            destroying = true;
            if (!isBusy) {
                destroyed = true;
                bitmap.recycle();
            }
        }

        public void lock() {
            isBusy = true;
        }

        public void unlock() {
            isBusy = false;
            if (!destroyed && destroying) {
                destroyed = true;
                bitmap.recycle();
            }
        }
    }
}