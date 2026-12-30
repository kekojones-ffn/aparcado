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
        if (ACTUALIZAR.equals(i.getAction())) Actualizador.instalar(this);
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
        texto(col, coche == null ? "Sin coche elegido" : datos.conectado() ? coche + " · conectado" : coche,
                14, false, tema.texto2);
        botonIcono(titulo, R.drawable.ic_ajustes, "Ajustes", () -> startActivity(new Intent(this, AjustesActivity.class)));

        if (Actualizador.hayNueva(this)) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_descarga, tema.icono3, "Nueva versión disponible",
                    "Aparcado 1." + datos.versionNueva());
            boton(p, R.drawable.ic_descarga, "Actualizar", true, () -> Actualizador.instalar(this));
        }
        if (!pintarPermisos()) return;
        if (coche == null) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_auto, tema.icono1, "Elige tu coche", "La radio a la que se conecta el móvil");
            boton(p, R.drawable.ic_auto, "Elegir mi coche", true, this::elegirCoche);
        }

        List<Sitio> sitios = datos.sitios();
        if (!sitios.isEmpty()) {
            Sitio s = sitios.get(0);
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_auto, tema.icono1, s.fechaCorta(),
                    (datos.conectado() ? "Último aparcamiento" : "Tu coche está aquí") + "\n" + s.detalle());
            LinearLayout f = fila(p, 14);
            boton(f, R.drawable.ic_ruta, "Cómo llegar", true, () -> abrir(s.comoLlegar()));
            boton(f, R.drawable.ic_mapa, "Mapa", false, () -> abrir(s.mapa()));
            if (!s.confirmado) boton(p, R.drawable.ic_ok, "Confirmar este sitio", false, () -> confirmar(s));
        }
        boton(caja, R.drawable.ic_guardar, "Guardar ahora", sitios.isEmpty(), () -> {
            UbicacionService.iniciar(this, UbicacionService.MANUAL);
            aviso("Buscando ubicación…");
        });

        seccion("Historial");
        if (sitios.isEmpty()) texto(panel(), "Aquí verás dónde has ido aparcando.", 15, false, tema.texto2);
        for (Sitio s : sitios) pintarSitio(s);
    }

    private void pintarSitio(Sitio s) {
        LinearLayout p = panel();
        cabecera(p, s.confirmado ? R.drawable.ic_lugar : R.drawable.ic_reloj,
                s.confirmado ? tema.icono1 : tema.icono2, s.fechaCorta(),
                s.confirmado ? s.detalle() : "Sin confirmar");
        p.setOnClickListener(v -> { abierto = abierto == s.id ? 0 : s.id; repintar(); });
        if (abierto != s.id) return;
        LinearLayout f = fila(p, 12);
        boton(f, R.drawable.ic_mapa, "Mapa", false, () -> abrir(s.mapa()));
        boton(f, R.drawable.ic_ruta, "Cómo llegar", false, () -> abrir(s.comoLlegar()));
        LinearLayout g = fila(p, 8);
        if (!s.confirmado) boton(g, R.drawable.ic_ok, "Guardar", true, () -> confirmar(s));
        boton(g, R.drawable.ic_borrar, "Borrar", false, () -> dialogo()
                .setMessage("¿Borrar el aparcamiento del " + s.fecha() + "?")
                .setPositiveButton("Borrar", (d, w) -> datos.borrar(s.id))
                .setNegativeButton("Cancelar", null).show());
    }

    private void confirmar(Sitio s) { datos.confirmar(s.id); }

    /** Devuelve false si faltan los permisos imprescindibles. */
    private boolean pintarPermisos() {
        if (!tiene(Manifest.permission.ACCESS_FINE_LOCATION) || !tiene(Manifest.permission.BLUETOOTH_CONNECT)
                || !tiene(Manifest.permission.POST_NOTIFICATIONS)) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_escudo, tema.icono1, "Permisos necesarios",
                    "Ubicación precisa, Bluetooth y notificaciones");
            boton(p, R.drawable.ic_ok, "Dar permisos", true, () -> requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS}, 1));
            boton(p, R.drawable.ic_ajustes, "Abrir los ajustes de la app", false, this::ajustesApp);
            return false;
        }
        if (!tiene(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_lugar, tema.icono1, "Ubicación: «Permitir siempre»",
                    "Sin eso no funciona con la app cerrada");
            boton(p, R.drawable.ic_ok, "Permitir siempre", true,
                    () -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2));
        }
        if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_escudo, tema.icono3, "Ahorro de batería", "Puede impedir que llegue la pregunta");
            boton(p, R.drawable.ic_ok, "Quitar restricción", true,
                    () -> abrir(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName()))));
        }
        boolean xiaomi = "xiaomi".equalsIgnoreCase(android.os.Build.MANUFACTURER);
        if (xiaomi && !datos.prefs.getBoolean("autoinicio", false)) {
            LinearLayout p = panel();
            cabecera(p, R.drawable.ic_reloj, tema.icono2, "Inicio automático", "Actívalo para «Aparcado»");
            boton(p, R.drawable.ic_ajustes, "Abrir inicio automático", true, () -> {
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
