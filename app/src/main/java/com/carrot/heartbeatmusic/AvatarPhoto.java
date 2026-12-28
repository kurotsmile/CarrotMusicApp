package com.carrot.heartbeatmusic;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class AvatarPhoto {
    private static final int SIZE = 400;
    final Bitmap preview;
    final String jpeg;

    AvatarPhoto(ContentResolver resolver, Uri uri) throws IOException {
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream stream = resolver.openInputStream(uri)) {
            if (stream != null) {
                orientation = new ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, orientation);
            }
        } catch (IOException ignored) {
            // Images without EXIF still have valid pixel data.
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException();
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.min(options.outWidth, options.outHeight) / options.inSampleSize >= SIZE * 2
                || Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 2048) {
            options.inSampleSize *= 2;
        }
        Bitmap source;
        try (InputStream stream = resolver.openInputStream(uri)) {
            source = BitmapFactory.decodeStream(stream, null, options);
        }
        if (source == null) throw new IOException();
        preview = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(preview);
        canvas.drawColor(Color.WHITE);
        canvas.translate(SIZE / 2f, SIZE / 2f);
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: canvas.scale(-1, 1); break;
            case ExifInterface.ORIENTATION_ROTATE_180: canvas.rotate(180); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: canvas.scale(1, -1); break;
            case ExifInterface.ORIENTATION_TRANSPOSE: canvas.rotate(90); canvas.scale(1, -1); break;
            case ExifInterface.ORIENTATION_ROTATE_90: canvas.rotate(90); break;
            case ExifInterface.ORIENTATION_TRANSVERSE: canvas.rotate(90); canvas.scale(-1, 1); break;
            case ExifInterface.ORIENTATION_ROTATE_270: canvas.rotate(270); break;
        }
        float scale = (float) SIZE / Math.min(source.getWidth(), source.getHeight());
        canvas.scale(scale, scale);
        canvas.drawBitmap(source, -source.getWidth() / 2f, -source.getHeight() / 2f, new Paint(Paint.FILTER_BITMAP_FLAG));
        source.recycle();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!preview.compress(Bitmap.CompressFormat.JPEG, 86, output)) throw new IOException();
        jpeg = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
    }
}
