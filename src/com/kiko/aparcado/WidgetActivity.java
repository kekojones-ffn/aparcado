package com.kiko.aparcado;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

/** Elige el modo de un widget, al colocarlo o desde Ajustes. */
public class WidgetActivity extends Pantalla {
    private int id;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) finish();
    }

    @Override void pintar() {
        LinearLayout t = fila(caja, 4);
        botonIcono(t, R.drawable.ic_atras, "Volver", this::finish);
        LinearLayout col = new LinearLayout(this);
        col.setPadding(dp(14), 0, 0, 0);
        t.addView(col, margen(0, 1, 0));
        texto(col, "Tu widget", 26, true, tema.texto).setAccessibilityHeading(true);

        LinearLayout d = panel();
        cabecera(d, R.drawable.ic_auto, tema.icono1, "Datos", "Hora del aparcamiento y botones");
        boton(d, R.drawable.ic_ok, "Usar datos", true, () -> elegir(false));

        LinearLayout m = panel();
        cabecera(m, R.drawable.ic_mapa, tema.icono3, "Mapa", "El coche en el mapa, con la hora y los botones");
        texto(m, "Al guardar un aparcamiento, el mapa se pide a OpenStreetMap, que verá tu dirección IP y la zona "
                + "aproximada, no el punto exacto.",
                13, false, tema.texto2).setPadding(0, dp(10), 0, 0);
        boton(m, R.drawable.ic_ok, "Usar mapa", true, () -> elegir(true));
    }

    private void elegir(boolean mapa) {
        datos.widgetMapa(id, mapa);
        Widget.actualizar(this);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        finish();
    }
}
