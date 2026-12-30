package com.kiko.aparcado;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.net.http.HttpResponseCache;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Mapa de los alrededores del último sitio, con teselas de OpenStreetMap. Se guarda en el móvil. */
class Mapa {
    private static final int ZOOM = 17, TESELA = 256, ANCHO = 640, ALTO = 384;
    private static final float ALTURA_COCHE = 0.4f; // algo por encima del centro: abajo va la barra

    private static File archivo(Context c, long id) { return new File(c.getFilesDir(), "mapa-" + id + ".png"); }

    /** El mapa guardado con el coche encima, o null si aún no se ha descargado. */
    static Bitmap imagen(Context c, Sitio s) {
        File f = archivo(c, s.id);
        if (!f.exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inMutable = true;
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
        if (b == null) return null;
        int color = Tema.actual(c).icono1;
        float x = ANCHO / 2f, y = ALTO * ALTURA_COCHE;
        Canvas lienzo = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        double metrosPorPixel = 156543.034 * Math.cos(Math.toRadians(s.lat)) / (1 << ZOOM);
        p.setColor(color & 0xFFFFFF | 0x33000000);
        lienzo.drawCircle(x, y, (float) Math.min(150, Math.max(36, s.precision / metrosPorPixel)), p);
        p.setColor(0xFFFFFFFF);
        lienzo.drawCircle(x, y, 27, p);
        p.setColor(color);
        lienzo.drawCircle(x, y, 23, p);
        Drawable coche = c.getDrawable(R.drawable.ic_auto);
        coche.setBounds((int) x - 14, (int) y - 14, (int) x + 14, (int) y + 14);
        coche.draw(lienzo);
        return b;
    }

    static double pixelX(double lon) { return (lon + 180) / 360 * (1 << ZOOM) * TESELA; }

    static double pixelY(double lat) {
        double r = Math.toRadians(lat);
        return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * (1 << ZOOM) * TESELA;
    }

    /** Bloquea: no llamar desde el hilo principal. */
    static void descargar(Context c, Sitio s) throws IOException {
        long x0 = Math.round(pixelX(s.lon) - ANCHO / 2.0), y0 = Math.round(pixelY(s.lat) - ALTO * ALTURA_COCHE);
        Bitmap b = Bitmap.createBitmap(ANCHO, ALTO, Bitmap.Config.ARGB_8888);
        Canvas lienzo = new Canvas(b);
        int n = 1 << ZOOM;
        // Guarda las teselas y respeta su caducidad: al aparcar siempre en la misma calle no se repiten.
        if (HttpResponseCache.getInstalled() == null)
            HttpResponseCache.install(new File(c.getCacheDir(), "teselas"), 8_000_000);
        for (long ty = Math.floorDiv(y0, TESELA); ty * TESELA < y0 + ALTO; ty++) {
            for (long tx = Math.floorDiv(x0, TESELA); tx * TESELA < x0 + ANCHO; tx++) {
                Bitmap t = tesela(c, Math.floorMod(tx, n), ty);
                lienzo.drawBitmap(t, tx * TESELA - x0, ty * TESELA - y0, null);
            }
        }
        HttpResponseCache cache = HttpResponseCache.getInstalled();
        if (cache != null) cache.flush();
        // Primero a un temporal, para que el widget nunca lea un archivo a medias.
        File tmp = new File(c.getFilesDir(), "mapa.tmp");
        try (OutputStream out = new FileOutputStream(tmp)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        limpiar(c);
        if (!tmp.renameTo(archivo(c, s.id))) throw new IOException("No se pudo guardar el mapa");
    }

    static void limpiar(Context c) {
        File[] l = c.getFilesDir().listFiles((d, nombre) -> nombre.startsWith("mapa-"));
        if (l != null) for (File f : l) f.delete();
    }

    private static Bitmap tesela(Context c, long x, long y) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(
                "https://tile.openstreetmap.org/" + ZOOM + "/" + x + "/" + y + ".png").openConnection();
        h.setConnectTimeout(15_000);
        h.setReadTimeout(20_000);
        // OpenStreetMap exige que cada app se identifique.
        h.setRequestProperty("User-Agent", "Aparcado/1." + Actualizador.instalada(c) + " (Android)");
        try (InputStream in = h.getInputStream()) {
            // Al bloquear responde 200 con un cartel en vez del mapa.
            if (h.getHeaderField("x-blocked") != null) throw new IOException("OpenStreetMap ha bloqueado la petición");
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b == null) throw new IOException("Tesela ilegible");
            return b;
        }
    }
}
