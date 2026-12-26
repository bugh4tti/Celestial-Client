package com.celestial.client;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Descarga los iconos de los mods en tamano reducido, con cache pequena para gastar poca memoria. */
final class Images {
    private static final int MAX_BYTES = 3 * 1024 * 1024;

    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(4 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    void load(final String url, final ImageView target, final int size) {
        target.setTag(url);
        if (url == null || url.length() == 0) return;
        Bitmap cached = cache.get(url);
        if (cached != null) { target.setImageBitmap(cached); return; }
        pool.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bitmap = download(url, size);
                if (bitmap == null) return; // se queda el logo de Celestial
                cache.put(url, bitmap);
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (url.equals(target.getTag())) target.setImageBitmap(bitmap);
                    }
                });
            }
        });
    }

    void shutdown() { pool.shutdownNow(); }

    private static Bitmap download(String url, int size) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestProperty("User-Agent", Modrinth.USER_AGENT);
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) {
                bytes.write(buffer, 0, n);
                if (bytes.size() > MAX_BYTES) return null;
            }
            in.close();
            byte[] data = bytes.toByteArray();
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, options);
            int sample = 1;
            while (options.outWidth / (sample * 2) >= size && options.outHeight / (sample * 2) >= size) sample *= 2;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        } catch (Exception e) {
            return null;
        } catch (OutOfMemoryError e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
