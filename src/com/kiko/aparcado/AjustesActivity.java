package com.kiko.aparcado;

import android.appwidget.AppWidgetManager;
import android.Manifest;
import android.content.Intent;
import android.provider.Settings;
import android.net.Uri;
import android.widget.LinearLayout;

public class AjustesActivity extends Pantalla {
    @Override void pintar() {
        LinearLayout t = fila(caja, 4);
        botonIcono(t, R.drawable.ic_atras, getString(R.string.volver), this::finish);
        LinearLayout col = new LinearLayout(this);
        col.setPadding(dp(14), 0, 0, 0);
        t.addView(col, margen(0, 1, 0));
        texto(col, getString(R.string.ajustes), 26, true, tema.texto).setAccessibilityHeading(true);

        seccion(getString(R.string.tema));
        for (Tema o : Tema.TODOS) opcion(o.clave, getString(o.nombre), o.oscuro ? getString(R.string.oscuro) : getString(R.string.claro), o.icono1);
        opcion(Tema.SISTEMA, getString(R.string.segun_movil), getString(R.string.segun_movil_detalle), tema.icono3);

        seccion(getString(R.string.coche));
        LinearLayout c = panel();
        String coche = datos.cocheNombre();
        cabecera(c, R.drawable.ic_auto, tema.icono1, coche == null ? getString(R.string.sin_elegir) : coche,
                getString(R.string.solo_esta_radio));
        boton(c, R.drawable.ic_auto, coche == null ? getString(R.string.elegir_coche) : getString(R.string.cambiar_coche), false, this::elegirCoche);
        boton(c, R.drawable.ic_campana, getString(R.string.probar), false, () -> {
            UbicacionService.iniciar(this, UbicacionService.PRUEBA);
            aviso(getString(R.string.probar_aviso));
        });

        seccion("Widgets");
        int[] ids = Widget.ids(this);
        if (ids.length == 0) texto(panel(), getString(R.string.widget_como),
                15, false, tema.texto2);
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            boolean mapa = datos.widgetMapa(id);
            LinearLayout w = panel();
            cabecera(w, mapa ? R.drawable.ic_mapa : R.drawable.ic_auto, tema.icono3,
                    ids.length == 1 ? getString(R.string.tu_widget) : getString(R.string.widget_n, i + 1),
                    getString(R.string.widget_modo, mapa ? getString(R.string.mapa) : getString(R.string.datos)));
            w.setOnClickListener(x -> startActivity(new Intent(this, WidgetActivity.class)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)));
        }

        boolean sinFotos = datos.fotosPedido() && !tiene(Manifest.permission.READ_MEDIA_IMAGES);
        if (datos.camara() != null || sinFotos) seccion(getString(R.string.fotos));
        if (sinFotos) {
            LinearLayout au = panel();
            cabecera(au, R.drawable.ic_foto, tema.icono1, getString(R.string.foto_sola), getString(R.string.foto_sola_ajustes));
            boton(au, R.drawable.ic_foto, getString(R.string.dar_permiso), false, () -> abrir(new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        }
        if (datos.camara() != null) {
            LinearLayout fo = panel();
            cabecera(fo, R.drawable.ic_foto, tema.icono2, Camaras.nombre(this, datos.camara()), getString(R.string.camara_fija));
            boton(fo, R.drawable.ic_foto, getString(R.string.camara_preguntar), false, () -> datos.camara(null));
        }

        seccion(getString(R.string.privacidad));
        LinearLayout pr = panel();
        cabecera(pr, R.drawable.ic_escudo, tema.icono1, getString(R.string.privacidad_titulo), null);
        texto(pr, getString(R.string.privacidad_resumen), 14.5f, false, tema.texto2).setPadding(0, dp(12), 0, 0);
        boton(pr, R.drawable.ic_escudo, getString(R.string.privacidad_mas), false, () -> abrir(new Intent(
                Intent.ACTION_VIEW, Uri.parse("https://github.com/" + Actualizador.REPO + getString(R.string.privacidad_ancla)))));

        seccion(getString(R.string.version_seccion));
        LinearLayout v = panel();
        boolean nueva = Actualizador.hayNueva(this);
        cabecera(v, R.drawable.ic_descarga, tema.icono3, "Aparcado " + Version.texto(Actualizador.instalada(this)),
                nueva ? getString(R.string.disponible, Version.texto(datos.versionNueva())) : null);
        if (nueva && datos.falloInstalar() != null) {
            texto(v, getString(R.string.fallo_motivo, datos.falloInstalar()), 14.5f, false, tema.texto2).setPadding(0, dp(12), 0, 0);
            boton(v, R.drawable.ic_descarga, getString(R.string.con_navegador), false, () -> abrir(new Intent(
                    Intent.ACTION_VIEW, Uri.parse(datos.urlNueva()))));
        }
        if (nueva) boton(v, R.drawable.ic_descarga, getString(R.string.descargar), true, () -> Actualizador.instalar(this, null));
        else boton(v, R.drawable.ic_descarga, getString(R.string.buscar_ahora), false, () -> Actualizador.revisar(this, r -> {
            if (!Actualizador.hayNueva(this)) aviso(r); // si la hay, ya aparece el botón y el mensaje lo taparía
        }));
    }

    static boolean visible;
    @Override protected void onStart() { super.onStart(); visible = true; }
    @Override protected void onStop() { visible = false; super.onStop(); }

    private void opcion(String clave, String nombre, String detalle, int color) {
        boolean elegida = clave.equals(datos.tema());
        LinearLayout p = panel();
        cabecera(p, elegida ? R.drawable.ic_ok : R.drawable.ic_lugar, color, nombre,
                elegida ? getString(R.string.en_uso, detalle) : detalle);
        p.setSelected(elegida);
        p.setOnClickListener(x -> {
            datos.elegirTema(clave);
            if (Tema.actual(this) != tema) recreate();
        });
    }
}
