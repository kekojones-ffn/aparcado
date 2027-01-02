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
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Widget de inicio. Cada uno tiene su modo: datos o mapa. */
public class Widget extends AppWidgetProvider {
    private static final String REFRESCAR = "com.kiko.aparcado.REFRESCAR", CARGAR = "com.kiko.aparcado.CARGAR",
            ACERCAR = "com.kiko.aparcado.ACERCAR", ALEJAR = "com.kiko.aparcado.ALEJAR",
            OCULTAR = "com.kiko.aparcado.OCULTAR";
    private static final long YO_MS = 5 * 60_000; // después, lo más probable es que ya no estés ahí
    private static final ExecutorService RED = Executors.newSingleThreadExecutor();
    private static final AtomicInteger cambios = new AtomicInteger(); // cambios de zoom en marcha
    private static final int FIJO = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    // Solo en memoria: dónde está el usuario no se guarda.
    static boolean buscandoYo;
    private static boolean falloYo;
    private static Location yo;

    /** Resultado de buscar al usuario; null si no se ha encontrado. */
    static void ubicado(Context c, Location l) {
        Datos datos = new Datos(c);
        List<Sitio> sitios = datos.sitios();
        buscandoYo = false;
        yo = l;
        falloYo = l == null;
        if (l != null && !sitios.isEmpty()) {
            Sitio s = sitios.get(0);
            int zoom = datos.zoom(), elegido = datos.zoomAntes() != 0 ? datos.zoomAntes() : zoom;
            int nuevo = Mapa.zoomPara(s, l.getLatitude(), l.getLongitude(), elegido);
            if (nuevo != zoom) {
                datos.zoomAntes(nuevo == elegido ? 0 : elegido);
                datos.zoom(nuevo);
                if (!Mapa.hay(c, s.id, nuevo)) MapaJob.programar(c, s.id, nuevo, true);
            }
        }
        // Sin despertar el móvil: basta con que se quite cuando se vuelva a mirar.
        c.getSystemService(AlarmManager.class).set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + YO_MS,
                PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction(OCULTAR), FIJO));
        actualizar(c);
    }

    private static void ocultarYo(Context c) {
        yo = null;
        falloYo = false;
        Datos datos = new Datos(c);
        if (datos.zoomAntes() != 0) {
            datos.zoom(datos.zoomAntes());
            datos.zoomAntes(0);
        }
        actualizar(c);
    }

    /** «A 230 m del coche», en línea recta. */
    private static String distancia(Context c, Sitio s) {
        float[] m = new float[1];
        Location.distanceBetween(s.lat, s.lon, yo.getLatitude(), yo.getLongitude(), m);
        if (m[0] < 15) return c.getString(R.string.yo_junto);
        return m[0] < 1000 ? c.getString(R.string.yo_metros, Math.round(m[0] / 10) * 10) : c.getString(R.string.yo_km, m[0] / 1000);
    }

    @Override public void onReceive(Context c, Intent i) {
        if (REFRESCAR.equals(i.getAction()) || Intent.ACTION_LOCALE_CHANGED.equals(i.getAction())) actualizar(c);
        else if (CARGAR.equals(i.getAction())) {
            List<Sitio> l = new Datos(c).sitios();
            if (!l.isEmpty()) MapaJob.programar(c, l.get(0).id, new Datos(c).zoom(), true);
        } else if (ACERCAR.equals(i.getAction())) {
            cambiarZoom(c, 1);
        } else if (ALEJAR.equals(i.getAction())) {
            cambiarZoom(c, -1);
        } else if (OCULTAR.equals(i.getAction())) {
            ocultarYo(c);
        } else super.onReceive(c, i);
    }

    /** Enseña al momento el mapa que haya, escalado, y descarga el bueno sin esperar a un trabajo programado. */
    private void cambiarZoom(Context c, int paso) {
        Datos datos = new Datos(c);
        int zoom = datos.zoom() + paso;
        List<Sitio> l = datos.sitios();
        if (l.isEmpty() || zoom < Mapa.ZOOM_MIN || zoom > Mapa.ZOOM_MAX) return;
        Sitio s = l.get(0);
        datos.zoom(zoom);
        datos.zoomAntes(0); // lo ha elegido el usuario
        cambios.incrementAndGet();
        actualizar(c);
        Handler h = new Handler(Looper.getMainLooper());
        PendingResult r = goAsync();
        AtomicBoolean cerrado = new AtomicBoolean();
        Runnable cerrar = () -> { if (!cerrado.getAndSet(true)) r.finish(); };
        h.postDelayed(cerrar, 8000); // Android no deja alargar más un aviso
        RED.execute(() -> {
            try {
                if (new Datos(c).zoom() == zoom) Mapa.descargar(c, s, zoom); // si no, ya se ha pulsado otra vez
            } catch (IOException | RuntimeException e) {
                Log.w("Aparcado", "No se pudo descargar el zoom " + zoom, e);
            }
            h.post(() -> { cambios.decrementAndGet(); actualizar(c); }); // si ha fallado, lo reintenta el trabajo
            // Solo el nivel siguiente en la misma dirección: OpenStreetMap no permite precargar varios.
            int siguiente = zoom + paso;
            try {
                if (new Datos(c).zoom() == zoom && Mapa.hay(c, s.id, zoom)
                        && siguiente >= Mapa.ZOOM_MIN && siguiente <= Mapa.ZOOM_MAX) Mapa.descargar(c, s, siguiente);
            } catch (IOException | RuntimeException e) {
                Log.w("Aparcado", "No se pudo adelantar el zoom " + siguiente, e);
            }
            h.post(cerrar);
        });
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
        int zoom = datos.zoom();
        for (int id : ids) hayMapa |= datos.widgetMapa(id);
        Bitmap mapa = hayMapa && s != null ? Mapa.imagen(c, s, zoom, yo) : null;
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
        if (hayMapa && s != null && s.confirmado && !Mapa.hay(c, s.id, zoom)
                && cambios.get() == 0 && !UbicacionService.enCurso()) MapaJob.programar(c, s.id, zoom, false);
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
            v.setViewVisibility(R.id.zoom, pequeno ? View.GONE : View.VISIBLE);
            fondo(v, R.id.zoom, d.fondo & 0xFFFFFF | alfa, n.fondo & 0xFFFFFF | alfa);
            botonZoom(c, v, R.id.alejar, ALEJAR, R.string.alejar, datos.zoom() > Mapa.ZOOM_MIN, d, n);
            botonZoom(c, v, R.id.acercar, ACERCAR, R.string.acercar, datos.zoom() < Mapa.ZOOM_MAX, d, n);
            color(v, R.id.yo, "setColorFilter", d.texto, n.texto);
            v.setContentDescription(R.id.yo, c.getString(R.string.yo));
            v.setOnClickPendingIntent(R.id.yo, PendingIntent.getForegroundService(c, 1, // 0 es «Guardar ahora»
                    new Intent(c, UbicacionService.class).putExtra("modo", UbicacionService.YO), FIJO));
        } else {
            fondo(v, R.id.icono, d.icono1, n.icono1);
            color(v, R.id.llegar_texto, "setTextColor", d.sobreAcento, n.sobreAcento);
            color(v, R.id.guardar_texto, "setTextColor", d.texto, n.texto);
        }

        v.setTextViewText(R.id.titulo, s == null ? c.getString(R.string.sin_guardar) : s.fechaCorta(c));
        v.setTextViewText(R.id.detalle, s == null ? c.getString(R.string.sin_ubicacion) : !s.confirmado ? c.getString(R.string.sin_confirmar)
                : !s.nota.isEmpty() ? s.nota : datos.conectado() ? c.getString(R.string.ultimo) : c.getString(R.string.aqui));
        if (mapa != null && (buscandoYo || falloYo || yo != null)) v.setTextViewText(R.id.detalle,
                buscandoYo ? c.getString(R.string.yo_buscando) : falloYo ? c.getString(R.string.yo_fallo) : distancia(c, s));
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

    private static void botonZoom(Context c, RemoteViews v, int id, String accion, int texto, boolean activo,
            Tema d, Tema n) {
        color(v, id, "setColorFilter", d.texto, n.texto);
        v.setInt(id, "setImageAlpha", activo ? 255 : 90);
        v.setContentDescription(id, c.getString(texto));
        v.setOnClickPendingIntent(id, PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction(accion), FIJO));
    }

    private static void color(RemoteViews v, int id, String metodo, int dia, int noche) {
        v.setColorInt(id, metodo, dia, noche);
    }

    private static void fondo(RemoteViews v, int id, int dia, int noche) {
        v.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(dia), ColorStateList.valueOf(noche));
    }
}
