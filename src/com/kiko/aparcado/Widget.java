package com.kiko.aparcado;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/** Widget de inicio. Cada uno tiene su modo: datos o mapa. */
public class Widget extends AppWidgetProvider {
    private static final String REFRESCAR = "com.kiko.aparcado.REFRESCAR", CARGAR = "com.kiko.aparcado.CARGAR";
    private static final int FIJO = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    @Override public void onReceive(Context c, Intent i) {
        if (REFRESCAR.equals(i.getAction()) || Intent.ACTION_LOCALE_CHANGED.equals(i.getAction())) actualizar(c);
        else if (CARGAR.equals(i.getAction())) {
            List<Sitio> l = new Datos(c).sitios();
            if (!l.isEmpty()) MapaJob.programar(c, l.get(0).id, true);
        } else super.onReceive(c, i);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { actualizar(c); }

    @Override public void onDeleted(Context c, int[] ids) {
        Datos d = new Datos(c);
        for (int id : ids) d.olvidarWidget(id);
    }

    static int[] ids(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, Widget.class));
    }

    static void actualizar(Context c) {
        int[] ids = ids(c);
        if (ids.length == 0) return;
        Datos datos = new Datos(c);
        List<Sitio> l = datos.sitios();
        Sitio s = l.isEmpty() ? null : l.get(0);
        boolean hayMapa = false;
        for (int id : ids) hayMapa |= datos.widgetMapa(id);
        Bitmap mapa = hayMapa && s != null ? Mapa.imagen(c, s) : null;
        for (int id : ids) {
            boolean modoMapa = datos.widgetMapa(id);
            Bitmap b = modoMapa ? mapa : null;
            boolean cargar = modoMapa && mapa == null && s != null;
            AppWidgetManager.getInstance(c).updateAppWidget(id, new RemoteViews(Map.of(
                    new SizeF(100, 100), vista(c, datos, s, b, cargar, true),
                    new SizeF(230, 100), vista(c, datos, s, b, cargar, false))));
        }
        // OpenStreetMap no permite descargas automáticas en segundo plano: el mapa solo se pide cuando
        // el usuario guarda el sitio (en la notificación o en la app) o pulsa «Cargar mapa».
        if (hayMapa && s != null && s.confirmado && mapa == null && !UbicacionService.enCurso())
            MapaJob.programar(c, s.id, false);
        // «Hoy» y «Ayer» cambian a medianoche. Sin despertar el móvil.
        long medianoche = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, medianoche + 1000, PendingIntent.getBroadcast(
                c, 0, new Intent(c, Widget.class).setAction(REFRESCAR), FIJO));
    }

    private static RemoteViews vista(Context c, Datos datos, Sitio s, Bitmap mapa,
            boolean cargar, boolean pequeno) {
        Tema d = Tema.delWidget(c, false), n = Tema.delWidget(c, true); // de día y de noche
        RemoteViews v = new RemoteViews(c.getPackageName(), mapa != null ? R.layout.widget_mapa : R.layout.widget_datos);
        int alfa = 0xE6000000;
        fondo(v, mapa != null ? R.id.barra : android.R.id.background,
                d.fondo & 0xFFFFFF | alfa, n.fondo & 0xFFFFFF | alfa);
        color(v, R.id.titulo, "setTextColor", d.texto, n.texto);
        color(v, R.id.detalle, "setTextColor", d.texto2, n.texto2);
        fondo(v, R.id.llegar, d.acento, n.acento);
        color(v, R.id.llegar_icono, "setColorFilter", d.sobreAcento, n.sobreAcento);
        fondo(v, R.id.guardar, d.texto & 0xFFFFFF | 0x24000000, n.texto & 0xFFFFFF | 0x24000000);
        color(v, R.id.guardar_icono, "setColorFilter", d.texto, n.texto);
        if (mapa != null) {
            v.setImageViewBitmap(R.id.mapa, mapa);
            v.setViewVisibility(R.id.detalle, pequeno ? View.GONE : View.VISIBLE);
        } else {
            fondo(v, R.id.icono, d.icono1, n.icono1);
            color(v, R.id.llegar_texto, "setTextColor", d.sobreAcento, n.sobreAcento);
            color(v, R.id.guardar_texto, "setTextColor", d.texto, n.texto);
        }

        v.setTextViewText(R.id.titulo, s == null ? c.getString(R.string.sin_guardar) : s.fechaCorta(c));
        v.setTextViewText(R.id.detalle, s == null ? c.getString(R.string.sin_ubicacion) : !s.confirmado ? c.getString(R.string.sin_confirmar)
                : datos.conectado() ? c.getString(R.string.ultimo) : c.getString(R.string.aqui));
        v.setViewVisibility(R.id.llegar, s == null || pequeno && cargar ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.guardar, pequeno && s != null && !cargar ? View.GONE : View.VISIBLE);

        v.setOnClickPendingIntent(android.R.id.background,
                PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), FIJO));
        v.setContentDescription(R.id.llegar, c.getString(R.string.como_llegar));
        v.setContentDescription(R.id.guardar, cargar ? c.getString(R.string.cargar_mapa) : c.getString(R.string.guardar_ahora));
        if (mapa == null) { // el idioma de la app puede no ser el del escritorio
            v.setTextViewText(R.id.llegar_texto, c.getString(R.string.como_llegar));
            v.setTextViewText(R.id.guardar_texto, c.getString(R.string.guardar_ahora));
        }
        if (cargar) {
            v.setImageViewResource(R.id.guardar_icono, R.drawable.ic_mapa);
            v.setTextViewText(R.id.guardar_texto, c.getString(R.string.cargar_mapa));
            v.setOnClickPendingIntent(R.id.guardar, PendingIntent.getBroadcast(c, 0,
                    new Intent(c, Widget.class).setAction(CARGAR), FIJO));
        } else {
            v.setOnClickPendingIntent(R.id.guardar, PendingIntent.getForegroundService(c, 0,
                    new Intent(c, UbicacionService.class).putExtra("modo", UbicacionService.MANUAL), FIJO));
        }
        if (s != null) v.setOnClickPendingIntent(R.id.llegar, PendingIntent.getActivity(c, 2, s.comoLlegar(), FIJO));
        return v;
    }

    private static void color(RemoteViews v, int id, String metodo, int dia, int noche) {
        v.setColorInt(id, metodo, dia, noche);
    }

    private static void fondo(RemoteViews v, int id, int dia, int noche) {
        v.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(dia), ColorStateList.valueOf(noche));
    }
}
