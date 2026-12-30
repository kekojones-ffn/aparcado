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
    static final int ZOOM_MIN = 15, ZOOM_INICIAL = 17, ZOOM_MAX = 18;
    private static final int TESELA = 256, ANCHO = 640, ALTO = 384;
    private static final float ALTURA_COCHE = 0.4f; // algo por encima del centro: abajo va la barra

    private static File archivo(Context c, long id, int zoom) {
        return new File(c.getFilesDir(), "mapa-" + id + "-" + zoom + ".png");
    }

    static boolean hay(Context c, long id, int zoom) { return archivo(c, id, zoom).exists(); }

    /**
     * El mapa guardado con el coche encima, o null si no hay ninguno de este sitio. Si falta el nivel pedido,
     * amplía o reduce el más cercano, para responder al momento mientras llega el bueno.
     */
    static Bitmap imagen(Context c, Sitio s, int zoom) {
        int mejor = 0;
        for (int z = ZOOM_MIN; z <= ZOOM_MAX; z++)
            if (hay(c, s.id, z) && (mejor == 0 || Math.abs(z - zoom) < Math.abs(mejor - zoom))) mejor = z;
        if (mejor == 0) return null;
        Bitmap original = BitmapFactory.decodeFile(archivo(c, s.id, mejor).getPath());
        if (original == null) return null;
        Bitmap b = Bitmap.createBitmap(ANCHO, ALTO, Bitmap.Config.ARGB_8888);
        Canvas base = new Canvas(b);
        base.drawColor(0xFFF2EFE9); // el color del suelo en OpenStreetMap
        float escala = (float) Math.pow(2, zoom - mejor);
        base.scale(escala, escala, ANCHO / 2f, ALTO * ALTURA_COCHE);
        base.drawBitmap(original, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        int color = Tema.actual(c).icono1;
        float x = ANCHO / 2f, y = ALTO * ALTURA_COCHE;
        Canvas lienzo = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        double metrosPorPixel = 156543.034 * Math.cos(Math.toRadians(s.lat)) / (1 << zoom);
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

    static double pixelX(double lon, int zoom) { return (lon + 180) / 360 * (1 << zoom) * TESELA; }

    static double pixelY(double lat, int zoom) {
        double r = Math.toRadians(lat);
        return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * (1 << zoom) * TESELA;
    }

    /** Bloquea: no llamar desde el hilo principal. */
    static synchronized void descargar(Context c, Sitio s, int zoom) throws IOException {
        if (hay(c, s.id, zoom)) return;
        long x0 = Math.round(pixelX(s.lon, zoom) - ANCHO / 2.0), y0 = Math.round(pixelY(s.lat, zoom) - ALTO * ALTURA_COCHE);
        Bitmap b = Bitmap.createBitmap(ANCHO, ALTO, Bitmap.Config.ARGB_8888);
        Canvas lienzo = new Canvas(b);
        int n = 1 << zoom;
        // Guarda las teselas y respeta su caducidad: al aparcar siempre en la misma calle no se repiten.
        if (HttpResponseCache.getInstalled() == null)
            HttpResponseCache.install(new File(c.getCacheDir(), "teselas"), 8_000_000);
        for (long ty = Math.floorDiv(y0, TESELA); ty * TESELA < y0 + ALTO; ty++) {
            for (long tx = Math.floorDiv(x0, TESELA); tx * TESELA < x0 + ANCHO; tx++) {
                Bitmap t = tesela(c, zoom, Math.floorMod(tx, n), ty);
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
        limpiar(c, s.id);
        if (!tmp.renameTo(archivo(c, s.id, zoom))) throw new IOException("No se pudo guardar el mapa");
    }

    /** Borra los mapas de los demás sitios. */
    static void limpiar(Context c, long salvo) {
        File[] l = c.getFilesDir().listFiles((d, nombre) -> nombre.startsWith("mapa-") && !nombre.startsWith("mapa-" + salvo + "-"));
        if (l != null) for (File f : l) f.delete();
    }

    private static Bitmap tesela(Context c, int zoom, long x, long y) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(
                "https://tile.openstreetmap.org/" + zoom + "/" + x + "/" + y + ".png").openConnection();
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
