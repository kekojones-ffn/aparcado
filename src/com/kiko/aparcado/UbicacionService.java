package com.kiko.aparcado;

import android.Manifest;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

/** Toma la ubicación en cuanto se apaga la radio y pregunta si guardarla. */
public class UbicacionService extends Service implements LocationListener {
    static final int AUTO = 0, PRUEBA = 1, MANUAL = 2, YO = 3; // YO: dónde está el usuario, para el widget; no guarda nada
    // Android enseña la notificación del servicio si dura más de 10 s.
    private static final long BUSQUEDA_MS = 9_000, CORTE_MS = 120_000;
    private static final long MAX_ANTIGUA_MS = 15 * 60_000;
    private static final String[] FUENTES = {LocationManager.FUSED_PROVIDER,
            LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER};

    private static UbicacionService activo;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private LocationManager lm;
    private PowerManager.WakeLock despierto;
    private int modo;
    private long id, inicio;
    private Location mejor;
    private Sitio sitio;
    private boolean buscado;

    static void iniciar(Context c, int modo) {
        try {
            c.startForegroundService(new Intent(c, UbicacionService.class).putExtra("modo", modo));
        } catch (RuntimeException e) {
            Log.e("Aparcado", "Servicio bloqueado", e);
            Avisos.fallo(c, c.getString(R.string.bloqueado));
        }
    }

    static boolean enCurso() { return activo != null; }

    /** El coche ha vuelto a conectarse: era un corte, o ya te has ido. */
    static void cancelar(Context c) {
        if (activo != null) activo.cerrar();
        if (Widget.buscandoYo) { Widget.buscandoYo = false; Widget.actualizar(c); }
        olvidarReciente(c);
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        try {
            startForeground(Avisos.BUSCANDO, Avisos.buscando(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } catch (RuntimeException e) {
            Log.e("Aparcado", "Sin permiso para el servicio", e);
            Avisos.fallo(this, getString(R.string.falta_siempre));
            stopSelf();
            return START_NOT_STICKY;
        }
        int pedido = i.getIntExtra("modo", AUTO);
        if (pedido == YO && activo != null) return START_NOT_STICKY; // no interrumpe otra búsqueda
        // Un segundo corte seguido sustituye al primero.
        if (activo != null) limpiar();
        if (pedido != YO) olvidarReciente(this);
        activo = this;
        modo = pedido;
        Widget.buscandoYo = modo == YO;
        if (modo == YO) Widget.actualizar(this);
        id = System.currentTimeMillis();
        inicio = SystemClock.elapsedRealtime();
        mejor = null; sitio = null; buscado = false;

        despierto = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "aparcado:ubicacion");
        despierto.acquire(BUSQUEDA_MS + 10_000);

        lm = getSystemService(LocationManager.class);
        boolean alguna = false;
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            for (String f : FUENTES) {
                if (lm.hasProvider(f) && lm.isProviderEnabled(f)) {
                    lm.requestLocationUpdates(f, 1000, 0, this, Looper.getMainLooper());
                    alguna = true;
                }
            }
        }
        reloj.postDelayed(this::finBusqueda, alguna ? BUSQUEDA_MS : 0);
        return START_NOT_STICKY;
    }

    @Override public void onLocationChanged(Location l) {
        if (activo != this || buscado || !l.hasAccuracy() || l.getElapsedRealtimeMillis() < inicio - 5000) return;
        if (mejor == null || puntos(l) < puntos(mejor)) mejor = l;
        if (l.getAccuracy() <= 15) finBusqueda();
    }

    /** Error probable en metros: imprecisión más lo que puedes haberte alejado andando. */
    private double puntos(Location l) {
        return l.getAccuracy() + 1.3 * Math.max(0, l.getElapsedRealtimeMillis() - inicio) / 1000;
    }

    private void finBusqueda() {
        if (buscado) return;
        buscado = true;
        lm.removeUpdates(this);
        if (modo == YO) {
            cerrar();
            Widget.ubicado(this, mejor);
            return;
        }
        boolean antigua = mejor == null;
        if (antigua) mejor = ultimaConocida();
        if (mejor != null) {
            sitio = new Sitio(id, mejor.getLatitude(), mejor.getLongitude(),
                    Math.round(mejor.getAccuracy()), antigua, modo == MANUAL);
            new Datos(this).anadir(sitio);
        }
        preguntar();
        cerrar();
        Widget.actualizar(this);
    }

    /** Garajes y sitios sin señal. */
    private Location ultimaConocida() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            return null;
        Location r = null;
        for (String f : FUENTES) {
            Location l = lm.hasProvider(f) ? lm.getLastKnownLocation(f) : null;
            if (l != null && inicio - l.getElapsedRealtimeMillis() < MAX_ANTIGUA_MS
                    && (r == null || l.getElapsedRealtimeMillis() > r.getElapsedRealtimeMillis())) r = l;
        }
        return r;
    }

    private void preguntar() {
        if (sitio == null) Avisos.fallo(this, getString(R.string.sin_senal));
        else if (sitio.confirmado) Avisos.aparcado(this, sitio);
        else Avisos.preguntar(this, sitio);
    }

    /** Si el coche vuelve enseguida era un corte: el sitio sin responder sobra. Pasado ese rato se conserva «sin confirmar». */
    private static void olvidarReciente(Context c) {
        Datos datos = new Datos(c);
        for (Sitio s : datos.sitios())
            if (!s.confirmado && System.currentTimeMillis() - s.id < CORTE_MS) datos.borrar(s.id);
    }

    private void limpiar() {
        reloj.removeCallbacksAndMessages(null);
        if (lm != null) lm.removeUpdates(this);
        if (despierto != null && despierto.isHeld()) despierto.release();
    }

    private void cerrar() {
        limpiar();
        activo = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public void onDestroy() {
        limpiar();
        if (activo != this) return;
        activo = null;
        if (Widget.buscandoYo) { Widget.buscandoYo = false; Widget.actualizar(this); } // cerrado a medias por Android
    }

    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}
    @Override public IBinder onBind(Intent i) { return null; }
}
