package com.kiko.aparcado;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.LinearLayout;
import java.util.List;

public class MainActivity extends Pantalla {
    static final String ACTUALIZAR = "com.kiko.aparcado.ACTUALIZAR";
    private long abierto; // sitio del historial con las acciones desplegadas

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        RevisionJob.programar(this);
        Actualizador.revisarSiToca(this);
        if (b == null) atender(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        atender(i);
    }

    private void atender(Intent i) {
        if (ACTUALIZAR.equals(i.getAction())) Actualizador.instalar(this, null);
    }

    @Override void repintar() {
        super.repintar();
        contarNovedades();
        ofrecerActualizacion();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { repintar(); }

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
            cabecera(p, R.drawable.ic_auto, tema.icono1, s.fechaCorta(this),
                    (datos.conectado() ? getString(R.string.ultimo) : getString(R.string.aqui)) + "\n" + s.detalle(this));
            LinearLayout f = fila(p, 14);
            boton(f, R.drawable.ic_ruta, getString(R.string.como_llegar), true, () -> abrir(s.comoLlegar()));
            boton(f, R.drawable.ic_mapa, getString(R.string.mapa), false, () -> abrir(s.mapa(this)));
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
                s.confirmado ? s.detalle(this) : getString(R.string.sin_confirmar));
        p.setOnClickListener(v -> { abierto = abierto == s.id ? 0 : s.id; repintar(); });
        if (abierto != s.id) return;
        LinearLayout f = fila(p, 12);
        boton(f, R.drawable.ic_mapa, getString(R.string.mapa), false, () -> abrir(s.mapa(this)));
        boton(f, R.drawable.ic_ruta, getString(R.string.como_llegar), false, () -> abrir(s.comoLlegar()));
        LinearLayout g = fila(p, 8);
        if (!s.confirmado) boton(g, R.drawable.ic_ok, getString(R.string.guardar), true, () -> confirmar(s));
        boton(g, R.drawable.ic_borrar, getString(R.string.borrar), false, () -> dialogo()
                .setMessage(getString(R.string.borrar_pregunta, s.fecha(this)))
                .setPositiveButton(getString(R.string.borrar), (d, w) -> datos.borrar(s.id))
                .setNegativeButton(getString(R.string.cancelar), null).show());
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
