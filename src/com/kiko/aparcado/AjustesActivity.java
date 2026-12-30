package com.kiko.aparcado;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.widget.LinearLayout;

public class AjustesActivity extends Pantalla {
    @Override void pintar() {
        LinearLayout t = fila(caja, 4);
        botonIcono(t, R.drawable.ic_atras, "Volver", this::finish);
        LinearLayout col = new LinearLayout(this);
        col.setPadding(dp(14), 0, 0, 0);
        t.addView(col, margen(0, 1, 0));
        texto(col, "Ajustes", 26, true, tema.texto).setAccessibilityHeading(true);

        seccion("Tema");
        for (Tema o : Tema.TODOS) opcion(o.clave, o.nombre, o.oscuro ? "Oscuro" : "Claro", o.icono1);
        opcion(Tema.SISTEMA, "Según el móvil", "Niebla de día y Pizarra en modo oscuro", tema.icono3);

        seccion("Coche");
        LinearLayout c = panel();
        String coche = datos.cocheNombre();
        cabecera(c, R.drawable.ic_auto, tema.icono1, coche == null ? "Sin elegir" : coche,
                "Solo se pregunta al desconectarse de esta radio");
        boton(c, R.drawable.ic_auto, coche == null ? "Elegir mi coche" : "Cambiar de coche", false, this::elegirCoche);
        boton(c, R.drawable.ic_campana, "Probar la pregunta", false, () -> {
            UbicacionService.iniciar(this, UbicacionService.PRUEBA);
            aviso("La pregunta llegará en 10 a 45 segundos");
        });

        seccion("Widgets");
        int[] ids = Widget.ids(this);
        if (ids.length == 0) texto(panel(), "Mantén pulsada la pantalla de inicio, entra en Widgets y busca Aparcado.",
                15, false, tema.texto2);
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            boolean mapa = datos.widgetMapa(id);
            LinearLayout w = panel();
            cabecera(w, mapa ? R.drawable.ic_mapa : R.drawable.ic_auto, tema.icono3,
                    ids.length == 1 ? "Tu widget" : "Widget " + (i + 1), (mapa ? "Mapa" : "Datos") + " · toca para cambiarlo");
            w.setOnClickListener(x -> startActivity(new Intent(this, WidgetActivity.class)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)));
        }

        seccion("Versión");
        LinearLayout v = panel();
        boolean nueva = Actualizador.hayNueva(this);
        cabecera(v, R.drawable.ic_descarga, tema.icono3, "Aparcado 1." + Actualizador.instalada(this),
                nueva ? "Disponible la 1." + datos.versionNueva() : null);
        if (nueva) boton(v, R.drawable.ic_descarga, "Descargar", true, () -> Actualizador.instalar(this, null));
        else boton(v, R.drawable.ic_descarga, "Buscar ahora", false, () -> Actualizador.revisar(this, this::aviso));
    }

    private void opcion(String clave, String nombre, String detalle, int color) {
        boolean elegida = clave.equals(datos.tema());
        LinearLayout p = panel();
        cabecera(p, elegida ? R.drawable.ic_ok : R.drawable.ic_lugar, color, nombre,
                elegida ? detalle + " · en uso" : detalle);
        p.setSelected(elegida);
        p.setOnClickListener(x -> {
            datos.elegirTema(clave);
            if (Tema.actual(this) != tema) recreate();
        });
    }
}
