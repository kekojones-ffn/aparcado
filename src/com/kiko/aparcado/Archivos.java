package com.kiko.aparcado;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import javax.crypto.AEADBadTagException;

/** Fotos y mapas cifrados. Los que quedaron sin cifrar de la 1.8 o anteriores se convierten al leerlos o al abrir la app. */
class Archivos {
    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "cifrado");
        d.mkdirs();
        return d;
    }

    private static File cifrado(Context c, String nombre) { return new File(dir(c), nombre); }
    private static File antiguo(Context c, String nombre) { return new File(c.getFilesDir(), nombre); }

    static boolean hay(Context c, String nombre) { return cifrado(c, nombre).exists() || antiguo(c, nombre).exists(); }
    static long bytes(Context c, String nombre) { return cifrado(c, nombre).length() + antiguo(c, nombre).length(); }

    static Set<String> nombres(Context c, String prefijo) {
        Set<String> r = new TreeSet<>();
        for (File d : new File[]{dir(c), c.getFilesDir()}) {
            String[] l = d.list((x, n) -> n.startsWith(prefijo));
            if (l != null) r.addAll(Arrays.asList(l));
        }
        return r;
    }

    static synchronized void escribir(Context c, String nombre, byte[] datos) throws IOException {
        // Primero a un temporal, para no dejar nunca un archivo a medias.
        File tmp = new File(dir(c), "tmp");
        try {
            Files.write(tmp.toPath(), Cifra.cifrar(c, datos, nombre));
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
        Files.move(tmp.toPath(), cifrado(c, nombre).toPath(), StandardCopyOption.REPLACE_EXISTING);
        antiguo(c, nombre).delete();
    }

    /** null si no existe o no se puede leer. */
    static synchronized byte[] leer(Context c, String nombre) {
        try {
            if (cifrado(c, nombre).exists()) return descifrar(c, nombre);
            if (antiguo(c, nombre).exists()) return convertir(c, nombre);
        } catch (AEADBadTagException e) {
            Log.e("Aparcado", "Archivo cifrado con otra clave o dañado: " + nombre, e);
            cifrado(c, nombre).delete();
        } catch (IOException | GeneralSecurityException e) {
            Log.e("Aparcado", "No se pudo leer " + nombre, e);
        }
        return null;
    }

    private static byte[] descifrar(Context c, String nombre) throws IOException, GeneralSecurityException {
        return Cifra.descifrar(c, Files.readAllBytes(cifrado(c, nombre).toPath()), nombre);
    }

    /** El original solo se borra después de comprobar que la copia cifrada se lee igual. */
    private static byte[] convertir(Context c, String nombre) throws IOException {
        byte[] datos = Files.readAllBytes(antiguo(c, nombre).toPath());
        File tmp = new File(dir(c), "tmp");
        try {
            Files.write(tmp.toPath(), Cifra.cifrar(c, datos, nombre));
            if (!Arrays.equals(datos, Cifra.descifrar(c, Files.readAllBytes(tmp.toPath()), nombre)))
                throw new IOException("La copia cifrada no coincide");
            Files.move(tmp.toPath(), cifrado(c, nombre).toPath(), StandardCopyOption.REPLACE_EXISTING);
            antiguo(c, nombre).delete();
        } catch (IOException | GeneralSecurityException e) {
            Log.e("Aparcado", "Sigue sin cifrar, se reintentará: " + nombre, e);
        }
        return datos;
    }

    static synchronized void borrar(Context c, String nombre) {
        cifrado(c, nombre).delete();
        antiguo(c, nombre).delete();
    }

    /** Convierte lo que quede de versiones anteriores. */
    static void migrar(Context c) {
        for (String prefijo : new String[]{"foto-", "mapa-"})
            for (String n : nombres(c, prefijo)) if (antiguo(c, n).exists()) leer(c, n);
        new File(c.getFilesDir(), "mapa.tmp").delete();
        File cache = new File(c.getCacheDir(), "teselas"); // caché sin cifrar de la 1.8
        File[] l = cache.listFiles();
        if (l != null) for (File f : l) f.delete();
        cache.delete();
    }
}
