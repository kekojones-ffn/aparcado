package com.kiko.aparcado;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.InputType;
import android.util.Log;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.crypto.AEADBadTagException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Guardar y restaurar la copia de seguridad. El archivo lo elige el usuario con el selector de Android. */
public class CopiaActivity extends Pantalla {
    private static final int CREAR = 1, ABRIR = 2;
    private static volatile boolean trabajando;

    @Override void pintar() {
        LinearLayout t = fila(caja, 4);
        botonIcono(t, R.drawable.ic_atras, getString(R.string.volver), this::finish);
        LinearLayout col = new LinearLayout(this);
        col.setPadding(dp(14), 0, 0, 0);
        t.addView(col, margen(0, 1, 0));
        texto(col, getString(R.string.copia), 26, true, tema.texto).setAccessibilityHeading(true);

        LinearLayout p = panel();
        cabecera(p, R.drawable.ic_escudo, tema.icono1, getString(R.string.copia_titulo), null);
        texto(p, getString(R.string.copia_detalle), 14.5f, false, tema.texto2).setPadding(0, dp(12), 0, 0);
        boton(p, R.drawable.ic_guardar, getString(R.string.exportar), true, () -> elegir(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType("application/octet-stream")
                .putExtra(Intent.EXTRA_TITLE, "aparcado-" + LocalDate.now() + ".aparcado"), CREAR));
        boton(p, R.drawable.ic_descarga, getString(R.string.restaurar), false,
                () -> elegir(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), ABRIR));
    }

    private void elegir(Intent i, int codigo) {
        if (trabajando) { aviso(getString(R.string.copia_trabajando)); return; }
        try {
            startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE), codigo);
        } catch (ActivityNotFoundException e) {
            aviso(getString(R.string.sin_app));
        }
    }

    @Override protected void onActivityResult(int codigo, int resultado, Intent i) {
        if (resultado != RESULT_OK || i == null || i.getData() == null) return;
        Uri u = i.getData();
        if (codigo == CREAR) pedirContrasena(true, c -> exportar(u, c), () -> descartar(getApplicationContext(), u));
        else if (codigo == ABRIR) pedirContrasena(false, c -> restaurar(u, c), () -> {});
    }

    private EditText campo(Context c, LinearLayout en, int pista) {
        EditText e = new EditText(c);
        e.setHint(pista);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        en.addView(e);
        return e;
    }

    /** Al crear la copia se pide dos veces: una errata la dejaría sin poder abrirse. */
    private void pedirContrasena(boolean nueva, Consumer<char[]> seguir, Runnable cancelar) {
        AlertDialog.Builder d = dialogo();
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(8), dp(20), 0);
        EditText uno = campo(d.getContext(), l, R.string.contrasena);
        EditText dos = nueva ? campo(d.getContext(), l, R.string.contrasena_repetir) : null;
        AlertDialog a = d.setTitle(R.string.contrasena).setMessage(nueva ? getString(R.string.contrasena_aviso) : null)
                .setView(l).setPositiveButton(R.string.aceptar, null)
                .setNegativeButton(R.string.cancelar, (x, w) -> cancelar.run()).create();
        a.setOnCancelListener(x -> cancelar.run());
        a.show();
        a.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { // sin cerrar si no vale
            String s = uno.getText().toString();
            if (nueva && s.length() < Copia.CONTRASENA_MINIMA) uno.setError(getString(R.string.contrasena_corta, Copia.CONTRASENA_MINIMA));
            else if (nueva && !s.equals(dos.getText().toString())) dos.setError(getString(R.string.contrasena_distinta));
            else if (!s.isEmpty()) {
                a.dismiss();
                seguir.accept(s.toCharArray());
            }
        });
    }

    private static void descartar(Context c, Uri u) {
        try {
            DocumentsContract.deleteDocument(c.getContentResolver(), u);
        } catch (IOException | RuntimeException e) {
            Log.w("Aparcado", "No se pudo borrar el archivo a medias", e);
        }
    }

    private void exportar(Uri u, char[] contrasena) {
        Context app = getApplicationContext();
        List<Sitio> sitios = datos.sitios(); // el historial solo se toca desde el hilo principal
        String mac = datos.cocheMac(), nombre = datos.cocheNombre();
        trabajar(() -> {
            try (OutputStream out = app.getContentResolver().openOutputStream(u, "wt")) {
                JSONArray a = new JSONArray(), fotos = new JSONArray();
                List<byte[]> contenido = new ArrayList<>();
                for (Sitio s : sitios) {
                    a.put(s.json());
                    byte[] f = Foto.hay(app, s.id) ? Foto.bytes(app, s.id) : null;
                    if (f == null) continue;
                    fotos.put(s.id);
                    contenido.add(f);
                }
                JSONObject indice = new JSONObject().put("sitios", a).put("fotos", fotos).putOpt("mac", mac).putOpt("nombre", nombre);
                Copia.Escritor e = new Copia.Escritor(out, contrasena);
                e.bloque(indice.toString().getBytes(StandardCharsets.UTF_8));
                for (byte[] f : contenido) e.bloque(f);
                return app.getString(R.string.copia_hecha, sitios.size());
            } catch (IOException | GeneralSecurityException | JSONException | RuntimeException e) {
                Log.e("Aparcado", "No se pudo crear la copia", e);
                descartar(app, u);
                return app.getString(R.string.copia_fallo);
            }
        });
    }

    private void restaurar(Uri u, char[] contrasena) {
        Context app = getApplicationContext();
        trabajar(() -> {
            try (InputStream in = app.getContentResolver().openInputStream(u)) {
                Copia.Lector l = new Copia.Lector(in, contrasena);
                JSONObject indice = new JSONObject(new String(l.bloque(), StandardCharsets.UTF_8));
                List<Sitio> sitios = new ArrayList<>();
                JSONArray a = indice.getJSONArray("sitios");
                for (int i = 0; i < a.length(); i++) sitios.add(new Sitio(a.getJSONObject(i)));
                // Primero los sitios: una foto sin sitio se borraría al abrir la app.
                int nuevos = enPrincipal(() -> {
                    Datos d = new Datos(app);
                    if (d.cocheMac() == null && indice.has("mac"))
                        d.elegirCoche(indice.optString("mac"), indice.optString("nombre"));
                    return d.fusionar(sitios);
                });
                JSONArray fotos = indice.getJSONArray("fotos");
                for (int i = 0; i < fotos.length(); i++) {
                    long id = fotos.getLong(i);
                    byte[] f = l.bloque();
                    if (enPrincipal(() -> new Datos(app).buscar(id) != null) && !Foto.hay(app, id)) Foto.restaurar(app, id, f);
                }
                return app.getString(R.string.restaurada, nuevos);
            } catch (AEADBadTagException e) {
                return app.getString(R.string.contrasena_mala);
            } catch (IOException | GeneralSecurityException | JSONException | RuntimeException e) {
                Log.e("Aparcado", "No se pudo restaurar", e);
                return app.getString(R.string.restaurar_fallo);
            }
        });
    }

    private interface Dato<T> { T dar(); }

    private <T> T enPrincipal(Dato<T> d) {
        java.util.concurrent.FutureTask<T> t = new java.util.concurrent.FutureTask<>(d::dar);
        getMainExecutor().execute(t);
        try {
            return t.get();
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Derivar la clave tarda un segundo: fuera del hilo principal. */
    private void trabajar(Dato<String> tarea) {
        trabajando = true;
        aviso(getString(R.string.copia_trabajando));
        Context app = getApplicationContext();
        new Thread(() -> {
            String r;
            try {
                r = tarea.dar();
            } finally {
                trabajando = false;
            }
            app.getMainExecutor().execute(() -> android.widget.Toast.makeText(app, r, android.widget.Toast.LENGTH_LONG).show());
        }).start();
    }
}
