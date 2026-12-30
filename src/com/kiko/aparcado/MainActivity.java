package com.kiko.aparcado;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Pantalla {
    static final String ACTUALIZAR = "com.kiko.aparcado.ACTUALIZAR";
    static final String FOTO = "com.kiko.aparcado.FOTO";
    private static final int CAMARA = 7, GALERIA = 8, PERMISO_FOTOS = 9;
    private String camaraEnEspera; // se abre al responder al permiso de fotos
    private long fotoId; // sitio para el que está abierta la cámara
    private boolean alVolver, fuera; // esperando a volver de la cámara; la app ha dejado de verse
    private long salida; // cuándo se abrió la cámara
    private long desde; // lo mismo, en segundos de reloj, para buscar la foto en la galería
    private long abierto; // sitio del historial con las acciones desplegadas

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        RevisionJob.programar(this);
        Actualizador.revisarSiToca(this);
        if (b == null) {
            Foto.limpiar(this);
            Context app = getApplicationContext();
            new Thread(() -> Archivos.migrar(app)).start();
            atender(getIntent());
        } else {
            fotoId = b.getLong("foto");
            alVolver = fuera = b.getBoolean("alVolver");
            desde = b.getLong("desde");
        }
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putLong("foto", fotoId);
        b.putBoolean("alVolver", alVolver);
        b.putLong("desde", desde);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        atender(i);
    }

    private void atender(Intent i) {
        if (ACTUALIZAR.equals(i.getAction())) Actualizador.instalar(this, null);
        if (FOTO.equals(i.getAction())) hacerFoto(i.getLongExtra("id", 0));
    }

    @Override void repintar() {
        super.repintar();
        contarNovedades();
        ofrecerActualizacion();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        repintar();
        String paquete = camaraEnEspera;
        camaraEnEspera = null;
        if (c == PERMISO_FOTOS && paquete != null) abrirCamara(paquete);
    }

    @Override void pintar() {
        String coche = datos.cocheNombre();
        LinearLayout titulo = fila(caja, 4);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(4), 0, dp(8), 0);
        titulo.addView(col, margen(0, 1, 0));
        texto(col, "Aparcado", 30, true, tema.texto).setAccessibilityHeading(true);
        texto(col, coche == null ? getString(R.string.sin_coche) : datos.conectado() ? getString(R.string.conectado, coche) : coche,
                14, false, tema.texto2);
        botonIcono(titulo, R.drawable.ic_ajustes, getString(R.string.ajustes), () -> startActivity(new Intent(this, AjustesActivity.class)));

        if (!pintarPermisos()) return;
        if (coche == null) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_auto, tema.icono1, getString(R.string.elige_coche), getString(R.string.elige_coche_detalle));
            boton(p, R.drawable.ic_auto, getString(R.string.elegir_coche), true, this::elegirCoche);
        }

        List<Sitio> sitios = datos.sitios();
        if (!sitios.isEmpty()) {
            Sitio s = sitios.get(0);
            LinearLayout p = panel();
            LinearLayout alto = cabecera(p, R.drawable.ic_auto, tema.icono1, s.fechaCorta(this),
                    (datos.conectado() ? getString(R.string.ultimo) : getString(R.string.aqui)) + "\n" + s.detalle(this));
            botonIcono(alto, R.drawable.ic_compartir, getString(R.string.compartir), () -> abrir(s.compartir(this)));
            pintarNotaYFoto(p, s);
            LinearLayout f = fila(p, 14);
            boton(f, R.drawable.ic_ruta, getString(R.string.como_llegar), true, () -> abrir(s.comoLlegar()));
            boton(f, R.drawable.ic_mapa, getString(R.string.mapa), false, () -> abrir(s.mapa(this)));
            botonesNotaYFoto(p, s);
            if (!s.confirmado) boton(p, R.drawable.ic_ok, getString(R.string.confirmar_sitio), false, () -> confirmar(s));
        }
        boton(caja, R.drawable.ic_guardar, getString(R.string.guardar_ahora), sitios.isEmpty(), () -> {
            UbicacionService.iniciar(this, UbicacionService.MANUAL);
            aviso(getString(R.string.buscando));
        });

        seccion(getString(R.string.historial));
        if (sitios.isEmpty()) texto(panel(), getString(R.string.historial_vacio), 15, false, tema.texto2);
        for (Sitio s : sitios) pintarSitio(s);
    }

    private void pintarSitio(Sitio s) {
        LinearLayout p = crearPanel();
        caja.addView(new Deslizable(this, p, () -> {
            datos.borrar(s.id);
            ofrecerDeshacer(getString(R.string.eliminada), () -> datos.restaurar(s));
        }), margen(LLENO, 0, 12));
        cabecera(p, s.confirmado ? R.drawable.ic_lugar : R.drawable.ic_reloj,
                s.confirmado ? tema.icono1 : tema.icono2, s.fechaCorta(this),
                !s.confirmado ? getString(R.string.sin_confirmar) : s.nota.isEmpty() ? s.detalle(this) : s.nota);
        p.setOnClickListener(v -> { abierto = abierto == s.id ? 0 : s.id; repintar(); });
        if (abierto != s.id) return;
        pintarNotaYFoto(p, s);
        LinearLayout f = fila(p, 12);
        boton(f, R.drawable.ic_mapa, getString(R.string.mapa), false, () -> abrir(s.mapa(this)));
        boton(f, R.drawable.ic_ruta, getString(R.string.como_llegar), false, () -> abrir(s.comoLlegar()));
        botonesNotaYFoto(p, s);
        LinearLayout g = fila(p, 8);
        if (!s.confirmado) boton(g, R.drawable.ic_ok, getString(R.string.guardar), true, () -> confirmar(s));
        else boton(g, R.drawable.ic_compartir, getString(R.string.compartir), false, () -> abrir(s.compartir(this)));
        boton(g, R.drawable.ic_borrar, getString(R.string.borrar), false, () -> dialogo()
                .setMessage(getString(R.string.borrar_pregunta, s.fecha(this)))
                .setPositiveButton(getString(R.string.borrar), (d, w) -> datos.borrar(s.id))
                .setNegativeButton(getString(R.string.cancelar), null).show());
    }

    private void pintarNotaYFoto(LinearLayout p, Sitio s) {
        if (!s.nota.isEmpty()) texto(p, s.nota, 16, false, tema.texto).setPadding(0, dp(12), 0, 0);
        Bitmap b = Foto.hay(this, s.id) ? Foto.miniatura(this, s.id) : null;
        if (b == null) return;
        ImageView v = new ImageView(this);
        v.setImageBitmap(b);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        redondear(v);
        v.setContentDescription(getString(R.string.ver_foto));
        v.setOnClickListener(x -> verFoto(s));
        LinearLayout.LayoutParams l = margen(LLENO, 0, 12);
        l.height = dp(150);
        p.addView(v, l);
    }

    private void botonesNotaYFoto(LinearLayout p, Sitio s) {
        LinearLayout f = fila(p, 8);
        boton(f, R.drawable.ic_nota, getString(R.string.nota), false, () -> escribirNota(s));
        boton(f, R.drawable.ic_foto, getString(R.string.foto), false, () -> {
            if (!Foto.hay(this, s.id)) { hacerFoto(s.id); return; }
            dialogo().setItems(new String[]{getString(R.string.ver_foto), getString(R.string.cambiar_foto),
                    getString(R.string.quitar_foto)}, (d, i) -> {
                if (i == 0) verFoto(s);
                else if (i == 1) hacerFoto(s.id);
                else { Foto.borrar(this, s.id); repintar(); }
            }).show();
        });
    }

    private void escribirNota(Sitio s) {
        AlertDialog.Builder d = dialogo();
        EditText e = new EditText(d.getContext());
        e.setText(s.nota);
        e.setSelection(s.nota.length());
        e.setHint(R.string.nota_ejemplo);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        FrameLayout m = new FrameLayout(this);
        m.setPadding(dp(20), dp(8), dp(20), 0);
        m.addView(e);
        AlertDialog a = d.setTitle(R.string.nota).setView(m)
                .setPositiveButton(R.string.guardar, (x, w) -> {
                    Sitio n = datos.anotar(s.id, e.getText().toString());
                    if (n != null) Avisos.refrescar(this, n);
                })
                .setNegativeButton(R.string.cancelar, null).create();
        a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        a.show();
        e.requestFocus();
    }

    private void verFoto(Sitio s) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(Foto.entera(this, s.id));
        v.setAdjustViewBounds(true);
        v.setContentDescription(getString(R.string.foto));
        redondear(v);
        Dialog d = flotar(v);
        v.setOnClickListener(x -> d.dismiss());
    }

    private void hacerFoto(long id) {
        if (datos.buscar(id) == null) return;
        fotoId = id;
        dialogo().setItems(new String[]{getString(R.string.hacer_foto), getString(R.string.elegir_hecha)},
                (d, n) -> { if (n == 0) abrirCamara(); else elegirFoto(); }).show();
    }

    private void abrirCamara() {
        if (Camaras.soloLaDeFabrica(this)) {
            Foto.temporal(this).delete();
            try {
                startActivityForResult(Camaras.pedirFoto(), CAMARA);
            } catch (ActivityNotFoundException | SecurityException e) {
                Log.e("Aparcado", "No se pudo abrir la cámara", e);
                aviso(getString(R.string.sin_app));
            }
            return;
        }
        List<String> camaras = Camaras.paquetes(this);
        String fija = datos.camara();
        if (camaras.isEmpty()) aviso(getString(R.string.sin_app));
        else if (camaras.size() == 1) abrirCamara(camaras.get(0));
        else if (fija != null && camaras.contains(fija)) abrirCamara(fija);
        else elegirCamara(camaras);
    }

    private void abrirCamara(String paquete) {
        if (!tiene(Manifest.permission.READ_MEDIA_IMAGES) && !datos.fotosPedido()) {
            dialogo().setTitle(R.string.foto_sola).setMessage(R.string.foto_sola_por_que)
                    .setPositiveButton(R.string.continuar, (d, w) -> {
                        datos.fotosYaPedido();
                        camaraEnEspera = paquete;
                        requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,
                                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED}, PERMISO_FOTOS);
                    })
                    .setNegativeButton(R.string.ahora_no, (d, w) -> {
                        datos.fotosYaPedido();
                        abrirCamara(paquete);
                    }).show();
            return;
        }
        alVolver = true;
        fuera = false;
        salida = SystemClock.elapsedRealtime();
        desde = System.currentTimeMillis() / 1000;
        try {
            startActivity(Camaras.icono(this, paquete));
            aviso(getString(tiene(Manifest.permission.READ_MEDIA_IMAGES) ? R.string.vuelve_sola : R.string.vuelve));
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.e("Aparcado", "No se pudo abrir " + paquete, e);
            alVolver = false;
            aviso(getString(R.string.sin_app));
        }
    }

    /** Como el menú de Android, que no sirve aquí: ver {@link Camaras}. */
    private void elegirCamara(List<String> camaras) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(20), dp(22), dp(20), dp(20));
        p.setBackground(forma(tema.fondo | 0xFF000000, tema.borde, 28));
        texto(p, getString(R.string.completar_con), 18, true, tema.texto).setGravity(Gravity.CENTER);
        LinearLayout apps = new LinearLayout(this);
        HorizontalScrollView hueco = new HorizontalScrollView(this);
        hueco.setHorizontalScrollBarEnabled(false);
        hueco.addView(apps);
        p.addView(hueco, margen(LinearLayout.LayoutParams.MATCH_PARENT, 0, 16));
        String[] elegida = {camaras.get(0)};
        for (String paquete : camaras) {
            LinearLayout app = new LinearLayout(this);
            app.setOrientation(LinearLayout.VERTICAL);
            app.setGravity(Gravity.CENTER_HORIZONTAL);
            app.setPadding(dp(6), dp(10), dp(6), dp(10));
            ImageView icono = new ImageView(this);
            try {
                icono.setImageDrawable(getPackageManager().getApplicationIcon(paquete));
            } catch (PackageManager.NameNotFoundException e) {
                icono.setImageResource(R.drawable.ic_foto);
            }
            app.addView(icono, new LinearLayout.LayoutParams(dp(52), dp(52)));
            TextView nombre = texto(app, Camaras.nombre(this, paquete), 13, false, tema.texto);
            nombre.setGravity(Gravity.CENTER);
            nombre.setMaxLines(2);
            nombre.setPadding(0, dp(8), 0, 0);
            app.setOnClickListener(v -> {
                elegida[0] = paquete;
                for (int i = 0; i < apps.getChildCount(); i++) marcar(apps.getChildAt(i), apps.getChildAt(i) == v);
            });
            marcar(app, paquete.equals(elegida[0]));
            apps.addView(app, new LinearLayout.LayoutParams(dp(92), LinearLayout.LayoutParams.MATCH_PARENT));
        }
        LinearLayout f = fila(p, 18);
        Dialog d = flotar(p);
        d.getWindow().setGravity(Gravity.BOTTOM);
        boton(f, 0, getString(R.string.una_vez), false, () -> { d.dismiss(); abrirCamara(elegida[0]); });
        boton(f, 0, getString(R.string.siempre_boton), true, () -> {
            d.dismiss();
            datos.camara(elegida[0]);
            abrirCamara(elegida[0]);
        });
    }

    private void marcar(View app, boolean elegida) {
        app.setBackground(forma(elegida ? tema.cristal : 0, elegida ? tema.acento : 0, 18));
        app.setSelected(elegida);
    }

    private void elegirFoto() {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), GALERIA);
        } catch (ActivityNotFoundException e) {
            aviso(getString(R.string.sin_app));
        }
    }

    @Override protected void onStop() {
        super.onStop();
        fuera = true;
    }

    /** De vuelta de la cámara: se añade la foto recién hecha o, sin permiso para verla, se elige en la galería. */
    @Override protected void onResume() {
        super.onResume();
        if (!alVolver || !fuera) return;
        alVolver = false;
        if (SystemClock.elapsedRealtime() - salida < 2500) aviso(getString(R.string.camara_cerrada)); // no ha dado tiempo a hacer una foto
        else if (tiene(Manifest.permission.READ_MEDIA_IMAGES)) buscarFoto(fotoId);
        else elegirFoto();
    }

    /** La cámara puede tardar en guardarla (las que revelan desde RAW, más de 20 s): se espera hasta 40 s a que aparezca y deje de cambiar de tamaño. */
    private void buscarFoto(long id) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(20), dp(20), dp(20), dp(18));
        p.setBackground(forma(tema.fondo | 0xFF000000, tema.borde, 28));
        texto(p, getString(R.string.buscando_foto), 17, true, tema.texto).setGravity(Gravity.CENTER);
        Dialog d = flotar(p);
        AtomicBoolean fin = new AtomicBoolean(); // lo pone quien termina primero: la búsqueda o el usuario
        d.setOnDismissListener(x -> fin.set(true));
        boton(p, R.drawable.ic_foto, getString(R.string.elegir_hecha), false, () -> { d.dismiss(); elegirFoto(); });
        Context app = getApplicationContext();
        long inicio = desde;
        new Thread(() -> {
            Camaras.Hallazgo anterior = null, foto = null;
            try {
                for (int i = 0; i < 80 && foto == null && !fin.get(); i++) {
                    if (i > 0) Thread.sleep(500);
                    Camaras.Hallazgo h = Camaras.reciente(app, inicio);
                    if (h != null && h.igual(anterior)) foto = h;
                    anterior = h;
                }
            } catch (InterruptedException | RuntimeException e) {
                Log.e("Aparcado", "No se pudo buscar la foto", e);
            }
            Uri uri = foto == null ? null : foto.uri;
            runOnUiThread(() -> {
                if (isDestroyed() || fin.get()) return;
                d.dismiss();
                if (uri == null) elegirFoto();
                else { fotoId = 0; guardarFoto(id, uri); }
            });
        }).start();
    }

    @Override protected void onActivityResult(int codigo, int resultado, Intent i) {
        Uri elegida = codigo == GALERIA && i != null ? i.getData() : null;
        if (codigo != CAMARA && codigo != GALERIA) { super.onActivityResult(codigo, resultado, i); return; }
        long id = fotoId;
        fotoId = 0;
        if (resultado != RESULT_OK || elegida == null && Foto.temporal(this).length() == 0) {
            Foto.temporal(this).delete();
            return;
        }
        guardarFoto(id, elegida);
    }

    /** Guarda la elegida o, si es null, la que ha dejado la cámara en el temporal. */
    private void guardarFoto(long id, Uri elegida) {
        new Thread(() -> {
            boolean bien = false;
            try {
                if (elegida != null) try (InputStream in = getContentResolver().openInputStream(elegida)) {
                    Files.copy(in, Foto.temporal(this).toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                Foto.guardar(getApplicationContext(), id);
                bien = true;
            } catch (IOException | RuntimeException e) {
                Log.e("Aparcado", "No se pudo guardar la foto", e);
            }
            boolean ok = bien;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (ok) repintar();
                else aviso(getString(R.string.fallo_foto));
            });
        }).start();
    }

    private void confirmar(Sitio s) { datos.confirmar(s.id); }

    /** Devuelve false si faltan los permisos imprescindibles. */
    private boolean pintarPermisos() {
        if (!tiene(Manifest.permission.ACCESS_FINE_LOCATION) || !tiene(Manifest.permission.BLUETOOTH_CONNECT)
                || !tiene(Manifest.permission.POST_NOTIFICATIONS)) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_escudo, tema.icono1, getString(R.string.permisos),
                    getString(R.string.permisos_detalle));
            boton(p, R.drawable.ic_ok, getString(R.string.dar_permisos), true, () -> requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS}, 1));
            boton(p, R.drawable.ic_ajustes, getString(R.string.ajustes_app), false, this::ajustesApp);
            return false;
        }
        if (!tiene(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_lugar, tema.icono1, getString(R.string.siempre_titulo),
                    getString(R.string.siempre_detalle));
            boton(p, R.drawable.ic_ok, getString(R.string.siempre), true,
                    () -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2));
        }
        if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_escudo, tema.icono3, getString(R.string.bateria), getString(R.string.bateria_detalle));
            boton(p, R.drawable.ic_ok, getString(R.string.quitar_restriccion), true,
                    () -> abrir(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName()))));
        }
        boolean xiaomi = "xiaomi".equalsIgnoreCase(android.os.Build.MANUFACTURER);
        if (xiaomi && !datos.prefs.getBoolean("autoinicio", false)) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_reloj, tema.icono2, getString(R.string.autoinicio), getString(R.string.autoinicio_detalle));
            boton(p, R.drawable.ic_ajustes, getString(R.string.autoinicio_abrir), true, () -> {
                datos.prefs.edit().putBoolean("autoinicio", true).commit();
                try {
                    startActivity(new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                            "com.miui.permcenter.autostart.AutoStartManagementActivity")));
                } catch (ActivityNotFoundException | SecurityException e) {
                    ajustesApp();
                }
            });
        }
        return true;
    }

    private void ajustesApp() {
        abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }
}
