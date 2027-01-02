package com.kiko.aparcado;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.location.Location;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Mapa de los alrededores del último sitio, con teselas de OpenStreetMap. Se guarda cifrado en el móvil. */
class Mapa {
    static final int ZOOM_MIN = 13, ZOOM_INICIAL = 17, ZOOM_MAX = 18;
    private static final int TESELA = 256, ANCHO = 640, ALTO = 384;
    private static final long MAX_CACHE = 8_000_000, CADUCA_MS = 7 * 24 * 3600_000L;
    private static final int AZUL = 0xFF1A73E8;
    private static final float ALTURA_COCHE = 0.4f; // algo por encima del centro: abajo va la barra

    private static String archivo(long id, int zoom) { return "mapa-" + id + "-" + zoom + ".png"; }

    static boolean hay(Context c, long id, int zoom) { return Archivos.hay(c, archivo(id, zoom)); }

    /**
     * El mapa guardado con el coche encima, o null si no hay ninguno de este sitio. Si falta el nivel pedido,
     * amplía o reduce el más cercano, para responder al momento mientras llega el bueno.
     */
    static Bitmap imagen(Context c, Sitio s, int zoom, Location yo) {
        int mejor = 0;
        for (int z = ZOOM_MIN; z <= ZOOM_MAX; z++)
            if (hay(c, s.id, z) && (mejor == 0 || Math.abs(z - zoom) < Math.abs(mejor - zoom))) mejor = z;
        if (mejor == 0) return null;
        byte[] datos = Archivos.leer(c, archivo(s.id, mejor));
        Bitmap original = datos == null ? null : BitmapFactory.decodeByteArray(datos, 0, datos.length);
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
        if (yo != null) pintarYo(lienzo, p, s, zoom, yo, metrosPorPixel);
        return b;
    }

    /** Lo que se ve seguro del mapa, respecto al coche: el widget recorta los bordes y tiene botones arriba y una barra abajo. */
    private static final int LADO = 250, ARRIBA = 85, ABAJO = 80;

    /** Cuántas veces hay que acercarse al coche para caber en la zona visible: 1 o menos si ya se cabe. */
    private static double exceso(double dx, double dy) {
        return Math.max(Math.abs(dx) / LADO, dy < 0 ? -dy / ARRIBA : dy / ABAJO);
    }

    /** El nivel más cercano, sin pasar de «max», en el que se ven el coche y ese punto. Si no hay ninguno, «max». */
    static int zoomPara(Sitio s, double lat, double lon, int max) {
        for (int z = max; z >= ZOOM_MIN; z--)
            if (exceso(pixelX(lon, z) - pixelX(s.lon, z), pixelY(lat, z) - pixelY(s.lat, z)) <= 1) return z;
        return max;
    }

    /** Punto azul, o una flecha en el borde si queda fuera. */
    private static void pintarYo(Canvas c, Paint p, Sitio s, int zoom, Location yo, double metrosPorPixel) {
        double dx = pixelX(yo.getLongitude(), zoom) - pixelX(s.lon, zoom), dy = pixelY(yo.getLatitude(), zoom) - pixelY(s.lat, zoom);
        double exceso = exceso(dx, dy);
        boolean fuera = exceso > 1;
        float x = ANCHO / 2f + (float) (fuera ? dx / exceso : dx), y = ALTO * ALTURA_COCHE + (float) (fuera ? dy / exceso : dy);
        if (fuera) {
            Path flecha = new Path();
            flecha.moveTo(20, 0);
            flecha.lineTo(-13, -15);
            flecha.lineTo(-6, 0);
            flecha.lineTo(-13, 15);
            flecha.close();
            c.save();
            c.translate(x, y);
            c.rotate((float) Math.toDegrees(Math.atan2(dy, dx)));
            p.setColor(0xFFFFFFFF);
            c.drawCircle(0, 0, 26, p);
            p.setColor(AZUL);
            c.drawPath(flecha, p);
            c.restore();
            return;
        }
        p.setColor(AZUL & 0xFFFFFF | 0x33000000);
        c.drawCircle(x, y, (float) Math.min(120, yo.getAccuracy() / metrosPorPixel), p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, 14, p);
        p.setColor(AZUL);
        c.drawCircle(x, y, 10, p);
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
        ExecutorService red = Executors.newFixedThreadPool(4); // de una en una tardaba 2 o 3 segundos
        try {
            Map<long[], Future<Bitmap>> teselas = new LinkedHashMap<>();
            for (long ty = Math.floorDiv(y0, TESELA); ty * TESELA < y0 + ALTO; ty++) {
                for (long tx = Math.floorDiv(x0, TESELA); tx * TESELA < x0 + ANCHO; tx++) {
                    long x = Math.floorMod(tx, n), y = ty;
                    teselas.put(new long[]{tx * TESELA - x0, ty * TESELA - y0}, red.submit(() -> tesela(c, zoom, x, y)));
                }
            }
            for (Map.Entry<long[], Future<Bitmap>> t : teselas.entrySet())
                lienzo.drawBitmap(t.getValue().get(), t.getKey()[0], t.getKey()[1], null);
        } catch (ExecutionException e) {
            throw new IOException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        } finally {
            red.shutdownNow();
        }
        recortarCache(c);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
        limpiar(c, s.id);
        Archivos.escribir(c, archivo(s.id, zoom), out.toByteArray());
    }

    /** Borra los mapas de un sitio que se ha movido. */
    static void olvidar(Context c, long id) {
        for (String n : Archivos.nombres(c, "mapa-" + id + "-")) Archivos.borrar(c, n);
    }

    /** Borra los mapas de los demás sitios. */
    static void limpiar(Context c, long salvo) {
        for (String n : Archivos.nombres(c, "mapa-")) if (!n.startsWith("mapa-" + salvo + "-")) Archivos.borrar(c, n);
    }

    private static File cache(Context c) {
        File d = new File(c.getCacheDir(), "mapas");
        d.mkdirs();
        return d;
    }

    static void recortarCache(Context c) {
        File[] l = cache(c).listFiles();
        if (l == null) return;
        Arrays.sort(l, Comparator.comparingLong(File::lastModified).reversed());
        long total = 0;
        for (File f : l) if ((total += f.length()) > MAX_CACHE) f.delete();
    }

    /**
     * Guarda cada tesela 7 días, como pide OpenStreetMap: al aparcar siempre en la misma calle no se repiten.
     * Van cifradas y con un nombre opaco, porque juntas dirían por dónde aparcas.
     */
    static Bitmap tesela(Context c, int zoom, long x, long y) throws IOException {
        String ruta = zoom + "/" + x + "/" + y;
        File f;
        byte[] guardada = null;
        try {
            f = new File(cache(c), Cifra.nombre(c, ruta));
            if (f.exists()) guardada = Cifra.descifrar(c, Files.readAllBytes(f.toPath()), ruta);
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
        byte[] datos = guardada;
        if (guardada == null || System.currentTimeMillis() - f.lastModified() > CADUCA_MS) {
            try {
                datos = pedir(c, ruta);
                Files.write(f.toPath(), Cifra.cifrar(c, datos, ruta));
            } catch (GeneralSecurityException e) {
                throw new IOException(e);
            } catch (IOException e) {
                if (guardada == null) throw e;
                datos = guardada; // sin conexión, mejor un mapa de hace unos días que ninguno
            }
        }
        Bitmap b = BitmapFactory.decodeByteArray(datos, 0, datos.length);
        if (b == null) {
            f.delete();
            throw new IOException("Tesela ilegible");
        }
        return b;
    }

    private static byte[] pedir(Context c, String ruta) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL("https://tile.openstreetmap.org/" + ruta + ".png").openConnection();
        h.setConnectTimeout(15_000);
        h.setReadTimeout(20_000);
        // OpenStreetMap exige que cada app se identifique.
        h.setRequestProperty("User-Agent", "Aparcado/" + Version.texto(Actualizador.instalada(c)) + " (Android)");
        try (InputStream in = h.getInputStream()) {
            // Al bloquear responde 200 con un cartel en vez del mapa.
            if (h.getHeaderField("x-blocked") != null) throw new IOException("OpenStreetMap ha bloqueado la petición");
            return in.readAllBytes();
        }
    }
}
