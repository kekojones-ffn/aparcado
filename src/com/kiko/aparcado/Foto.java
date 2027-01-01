package com.kiko.aparcado;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Fotos de los sitios, cifradas y privadas de la app. Como proveedor solo ofrece la
 * actualización descargada, con permiso puntual para el instalador.
 */
public class Foto extends ContentProvider {
    static final Uri APK = Uri.parse("content://com.kiko.aparcado.foto/aparcado.apk");
    private static final int LADO = 1280, CALIDAD = 80;
    private static final long MAX_BYTES = 50_000_000; // entre todas
    private static final LruCache<Long, Bitmap> MINIATURAS = new LruCache<>(4);

    static File apk(Context c) { return new File(c.getCacheDir(), "aparcado.apk"); }
    static File temporal(Context c) { return new File(c.getCacheDir(), "foto.jpg"); }
    private static String archivo(long id) { return "foto-" + id + ".jpg"; }
    static boolean hay(Context c, long id) { return Archivos.hay(c, archivo(id)); }

    /** Reduce la foto de la cámara, la endereza y le quita los metadatos. Bloquea un momento. */
    static void guardar(Context c, long id) throws IOException {
        File tmp = temporal(c);
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(tmp), (d, info, s) -> {
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int an = info.getSize().getWidth(), al = info.getSize().getHeight();
                float e = Math.min(1f, (float) LADO / Math.max(an, al));
                d.setTargetSize(Math.max(1, Math.round(an * e)), Math.max(1, Math.round(al * e)));
            });
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, CALIDAD, out);
            Archivos.escribir(c, archivo(id), out.toByteArray());
            MINIATURAS.remove(id);
            recortar(c, id);
        } finally {
            tmp.delete();
        }
    }

    static byte[] bytes(Context c, long id) { return Archivos.leer(c, archivo(id)); }

    /** Una foto de una copia de seguridad, que ya venía reducida y sin metadatos. */
    static void restaurar(Context c, long id, byte[] datos) throws IOException {
        Archivos.escribir(c, archivo(id), datos);
        MINIATURAS.remove(id);
        recortar(c, id);
    }

    /** Si entre todas pasan del máximo, borra las más antiguas. El sitio y su nota se conservan. */
    private static void recortar(Context c, long salvo) {
        List<Long> ids = new ArrayList<>();
        long total = 0;
        for (String n : Archivos.nombres(c, "foto-")) {
            ids.add(Long.parseLong(n.substring(5, n.length() - 4)));
            total += Archivos.bytes(c, n);
        }
        Collections.sort(ids);
        for (long id : ids) {
            if (total <= MAX_BYTES) return;
            if (id == salvo) continue;
            total -= Archivos.bytes(c, archivo(id));
            borrar(c, id);
        }
    }

    static Bitmap entera(Context c, long id) { return leer(c, id, 1); }

    private static Bitmap leer(Context c, long id, int reduccion) {
        byte[] d = Archivos.leer(c, archivo(id));
        if (d == null) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = reduccion;
        return BitmapFactory.decodeByteArray(d, 0, d.length, o);
    }

    static Bitmap miniatura(Context c, long id) {
        Bitmap b = MINIATURAS.get(id);
        if (b == null) {
            b = leer(c, id, 2);
            if (b != null) MINIATURAS.put(id, b);
        }
        return b;
    }

    static void borrar(Context c, long id) {
        Archivos.borrar(c, archivo(id));
        MINIATURAS.remove(id);
    }

    /** Borra las de sitios que ya no existen. Se hace al abrir la app, para que «Deshacer» recupere también la foto. */
    static void limpiar(Context c) {
        Set<String> validas = new HashSet<>();
        for (Sitio s : new Datos(c).sitios()) validas.add(archivo(s.id));
        for (String n : Archivos.nombres(c, "foto-")) if (!validas.contains(n)) Archivos.borrar(c, n);
    }

    @Override public boolean onCreate() { return true; }
    @Override public ParcelFileDescriptor openFile(Uri u, String modo) throws FileNotFoundException {
        if (!APK.equals(u)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(apk(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri u) { return "application/vnd.android.package-archive"; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
