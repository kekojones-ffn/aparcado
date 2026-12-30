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
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Set;

/**
 * Fotos de los sitios, privadas de la app. Como proveedor solo ofrece un archivo temporal, donde la app
 * de cámara deja la foto con un permiso puntual.
 */
public class Foto extends ContentProvider {
    static final Uri DESTINO = Uri.parse("content://com.kiko.aparcado.foto/foto.jpg");
    private static final int LADO = 1600;
    private static final LruCache<Long, Bitmap> MINIATURAS = new LruCache<>(4);

    static File temporal(Context c) { return new File(c.getCacheDir(), "foto.jpg"); }
    private static File archivo(Context c, long id) { return new File(c.getFilesDir(), "foto-" + id + ".jpg"); }
    static boolean hay(Context c, long id) { return archivo(c, id).exists(); }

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
            try (OutputStream out = new FileOutputStream(archivo(c, id))) {
                b.compress(Bitmap.CompressFormat.JPEG, 85, out);
            }
            MINIATURAS.remove(id);
        } finally {
            tmp.delete();
        }
    }

    static Bitmap entera(Context c, long id) { return BitmapFactory.decodeFile(archivo(c, id).getPath()); }

    static Bitmap miniatura(Context c, long id) {
        Bitmap b = MINIATURAS.get(id);
        if (b == null) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            b = BitmapFactory.decodeFile(archivo(c, id).getPath(), o);
            if (b != null) MINIATURAS.put(id, b);
        }
        return b;
    }

    static void borrar(Context c, long id) {
        archivo(c, id).delete();
        MINIATURAS.remove(id);
    }

    /** Borra las de sitios que ya no existen. Se hace al abrir la app, para que «Deshacer» recupere también la foto. */
    static void limpiar(Context c) {
        Set<String> validas = new HashSet<>();
        for (Sitio s : new Datos(c).sitios()) validas.add(archivo(c, s.id).getName());
        File[] l = c.getFilesDir().listFiles((d, n) -> n.startsWith("foto-") && !validas.contains(n));
        if (l != null) for (File f : l) f.delete();
    }

    @Override public boolean onCreate() { return true; }
    @Override public ParcelFileDescriptor openFile(Uri u, String modo) throws FileNotFoundException {
        if (!DESTINO.equals(u)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(temporal(getContext()), ParcelFileDescriptor.parseMode(modo));
    }
    @Override public String getType(Uri u) { return "image/jpeg"; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
