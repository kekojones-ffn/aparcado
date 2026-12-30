package com.kiko.aparcado;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Busca versiones en las releases de GitHub (etiquetas v1.N o v1.N.C; ver {@link Version}).
 * No envía ningún dato. Android rechaza cualquier APK que no lleve la misma firma.
 */
class Actualizador {
    static final String REPO = "kekojones-ffn/aparcado";
    private static final String DESCARGAS = "https://github.com/" + REPO + "/releases/download/";
    private static final long CADA_MS = 6 * 3600_000L;
    private static final int MAX_BYTES = 50_000_000;
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());
    private static volatile boolean ocupado;
    private static boolean esperaPermiso;
    static volatile int sesion; // la última instalación pedida
    /** Ventana de confirmación de Android. Si llega con la app en segundo plano, Android no deja abrirla. */
    static volatile Intent confirmacion;

    static boolean ocupado() { return ocupado; }

    static int instalada(Context c) {
        try {
            return (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean hayNueva(Context c) { return new Datos(c).versionNueva() > instalada(c); }

    static void revisarSiToca(Context c) {
        if (!hayNueva(c)) Avisos.quitarVersion(c);
        if (System.currentTimeMillis() - new Datos(c).ultimaRevision() > CADA_MS) revisar(c, null);
    }

    /** Consulta en segundo plano. Si se pasa «fin», recibe el resultado en el hilo principal. */
    static void revisar(Context contexto, Consumer<String> fin) {
        Context c = contexto.getApplicationContext();
        new Thread(() -> {
            String r;
            try {
                consultar(c);
                r = hayNueva(c) ? c.getString(R.string.hay_nueva) : c.getString(R.string.al_dia);
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w("Aparcado", "No se pudo buscar la versión", e);
                r = c.getString(R.string.sin_comprobar);
            }
            String texto = r;
            if (fin != null) PRINCIPAL.post(() -> fin.accept(texto));
        }).start();
    }

    /** Bloquea: no llamar desde el hilo principal. */
    static void consultar(Context c) throws IOException, JSONException {
        Datos datos = new Datos(c);
        JSONObject o;
        try (InputStream in = conectar("https://api.github.com/repos/" + REPO + "/releases/latest")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            copiar(in, b);
            o = new JSONObject(b.toString("UTF-8"));
        } catch (FileNotFoundException e) { // todavía no hay ninguna release
            datos.revisado(0, null);
            return;
        }
        String etiqueta = o.getString("tag_name");
        int version = Version.leer(etiqueta.substring(1));
        if (version == 0) throw new JSONException("Etiqueta inesperada: " + etiqueta);
        String url = null;
        JSONArray a = o.getJSONArray("assets");
        for (int i = 0; i < a.length(); i++)
            if ("aparcado.apk".equals(a.getJSONObject(i).getString("name")))
                url = a.getJSONObject(i).getString("browser_download_url");
        if (url == null || !url.startsWith(DESCARGAS)) throw new JSONException("La release no tiene APK");
        datos.revisado(version, url);
        if (version > instalada(c) && datos.versionAvisada() != version) {
            Avisos.versionNueva(c, version);
            datos.avisada(version);
        }
    }

    /** Al volver de dar el permiso para instalar, sigue sin que haya que pulsar otra vez. */
    static void reanudar(Pantalla p) {
        // Con un margen, para que antes llegue el resultado si se acaba de cancelar.
        if (confirmacion != null) PRINCIPAL.postDelayed(() -> {
            if (p.hasWindowFocus()) confirmar(p);
        }, 800);
        if (!esperaPermiso) return;
        esperaPermiso = false;
        if (p.getPackageManager().canRequestPackageInstalls()) instalar(p, null);
    }

    /** Abre la confirmación pendiente, una sola vez. */
    private static boolean confirmar(Pantalla p) {
        Intent i = confirmacion;
        if (i == null) return false;
        confirmacion = null;
        p.abrir(i);
        return true;
    }

    /** Descarga e instala. Devuelve false si no ha empezado; «fin» se llama en el hilo principal al terminar. */
    static boolean instalar(Pantalla p, Runnable fin) {
        if (!hayNueva(p) || ocupado || confirmar(p)) return false;
        if (!p.getPackageManager().canRequestPackageInstalls()) {
            esperaPermiso = true;
            p.aviso(p.getString(R.string.permite_instalar));
            p.abrir(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + p.getPackageName())));
            return false;
        }
        ocupado = true;
        new Datos(p).falloInstalar(null);
        if (fin == null) p.aviso(p.getString(R.string.descargando_act));
        Context c = p.getApplicationContext();
        String url = new Datos(c).urlNueva();
        new Thread(() -> {
            try {
                descargar(c, url);
            } catch (IOException | RuntimeException e) {
                Log.e("Aparcado", "Fallo al actualizar", e);
                PRINCIPAL.post(() -> InstalacionReceiver.aviso(c, c.getString(R.string.fallo_descarga)));
            } finally {
                ocupado = false;
                if (fin != null) PRINCIPAL.post(fin);
            }
        }).start();
        return true;
    }

    private static void descargar(Context c, String url) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(c.getPackageName());
        // Se está actualizando a sí misma: Android puede instalar sin volver a preguntar.
        sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        // Los intentos anteriores sin terminar estorbarían a este.
        for (PackageInstaller.SessionInfo vieja : pi.getMySessions()) {
            try {
                pi.abandonSession(vieja.getSessionId());
            } catch (RuntimeException e) {
                Log.w("Aparcado", "No se pudo descartar una instalación anterior", e);
            }
        }
        int id = pi.createSession(sp);
        sesion = id;
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = conectar(url); OutputStream out = s.openWrite("aparcado.apk", 0, -1)) {
                copiar(in, out);
                s.fsync(out);
            }
            // Mutable porque el sistema añade el resultado; el destino es explícito y privado.
            s.commit(PendingIntent.getBroadcast(c, 0, new Intent(c, InstalacionReceiver.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
        } catch (IOException | RuntimeException e) {
            pi.abandonSession(id);
            throw e;
        }
    }

    private static InputStream conectar(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15_000);
        h.setReadTimeout(30_000);
        h.setRequestProperty("User-Agent", "Aparcado");
        return h.getInputStream();
    }

    private static void copiar(InputStream in, OutputStream out) throws IOException {
        byte[] b = new byte[16_384];
        int n, total = 0;
        while ((n = in.read(b)) > 0) {
            total += n;
            if (total > MAX_BYTES) throw new IOException("Descarga demasiado grande");
            out.write(b, 0, n);
        }
    }
}
