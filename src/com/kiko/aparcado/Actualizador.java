package com.kiko.aparcado;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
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
    private static Intent pendiente; // instalador que no se pudo abrir por no estar la app a la vista

    static boolean ocupado() { return ocupado; }

    static int instalada(Context c) {
        try {
            return Version.leer(c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName);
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
            if (a.getJSONObject(i).getString("name").matches("aparcado(-[0-9.]+)?\\.apk"))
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
        if (pendiente != null) {
            Intent i = pendiente;
            pendiente = null;
            p.abrir(i);
        }
        if (!esperaPermiso) return;
        esperaPermiso = false;
        if (p.getPackageManager().canRequestPackageInstalls()) instalar(p, null);
    }

    /** Descarga e instala. Devuelve false si no ha empezado; «fin» se llama en el hilo principal al terminar. */
    static boolean instalar(Pantalla p, Runnable fin) {
        if (!hayNueva(p) || ocupado) return false;
        if (!p.getPackageManager().canRequestPackageInstalls()) {
            esperaPermiso = true;
            p.aviso(p.getString(R.string.permite_instalar));
            p.abrir(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + p.getPackageName())));
            return false;
        }
        ocupado = true;
        if (fin == null) p.aviso(p.getString(R.string.descargando_act));
        Context c = p.getApplicationContext();
        String url = new Datos(c).urlNueva();
        new Thread(() -> {
            try {
                descargar(c, url);
                PRINCIPAL.post(() -> {
                    Pantalla.versionDescartada = new Datos(c).versionNueva(); // que no se vuelva a ofrecer mientras se instala
                    abrirInstalador();
                });
            } catch (IOException | RuntimeException e) {
                Log.e("Aparcado", "Fallo al actualizar", e);
                PRINCIPAL.post(() -> Toast.makeText(c, R.string.fallo_descarga, Toast.LENGTH_LONG).show());
            } finally {
                ocupado = false;
                if (fin != null) PRINCIPAL.post(fin);
            }
        }).start();
        return true;
    }

    private static void descargar(Context c, String url) throws IOException {
        try (InputStream in = conectar(url); OutputStream out = new FileOutputStream(Foto.apk(c))) {
            copiar(in, out);
        }
    }

    /**
     * Con el instalador normal de Android, igual que al abrir el APK desde el navegador. Con PackageInstaller, algunos
     * móviles cancelaban la instalación (visto en HyperOS).
     */
    private static void abrirInstalador() {
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(Foto.APK, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (Pantalla.visible != null) Pantalla.visible.abrir(i);
        else pendiente = i;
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
