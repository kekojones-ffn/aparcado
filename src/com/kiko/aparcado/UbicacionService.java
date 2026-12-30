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

/** Toma la ubicación en cuanto se apaga la radio, espera por si vuelve y entonces pregunta. */
public class UbicacionService extends Service implements LocationListener {
    static final int AUTO = 0, PRUEBA = 1, MANUAL = 2;
    private static final long BUSQUEDA_MS = 45_000, ESPERA_MS = 120_000, ESPERA_PRUEBA_MS = 10_000;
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
    private boolean buscado, esperado;

    static void iniciar(Context c, int modo) {
        try {
            c.startForegroundService(new Intent(c, UbicacionService.class).putExtra("modo", modo));
        } catch (RuntimeException e) {
            Log.e("Aparcado", "Servicio bloqueado", e);
            Avisos.fallo(c, "Android ha bloqueado el servicio. Abre la app y pulsa «Guardar ahora».");
        }
    }

    static boolean enCurso() { return activo != null; }

    /** El coche ha vuelto a conectarse: era un corte, o ya te has ido. */
    static void cancelar() {
        if (activo == null) return;
        if (activo.sitio != null) new Datos(activo).borrar(activo.sitio.id);
        activo.cerrar();
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        try {
            startForeground(Avisos.BUSCANDO, Avisos.buscando(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } catch (RuntimeException e) {
            Log.e("Aparcado", "Sin permiso para el servicio", e);
            Avisos.fallo(this, "Falta el permiso de ubicación «Permitir siempre». Abre la app para activarlo.");
            stopSelf();
            return START_NOT_STICKY;
        }
        // Un segundo corte antes de preguntar sustituye al primero.
        if (activo != null) {
            if (sitio != null) new Datos(this).borrar(sitio.id);
            limpiar();
        }
        activo = this;
        modo = i.getIntExtra("modo", AUTO);
        id = System.currentTimeMillis();
        inicio = SystemClock.elapsedRealtime();
        mejor = null; sitio = null; buscado = false; esperado = false;

        despierto = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "aparcado:ubicacion");
        despierto.acquire(ESPERA_MS + 60_000);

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
        reloj.postDelayed(() -> { esperado = true; resolver(); },
                modo == AUTO ? ESPERA_MS : modo == PRUEBA ? ESPERA_PRUEBA_MS : 0);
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
        boolean antigua = mejor == null;
        if (antigua) mejor = ultimaConocida();
        if (mejor != null) {
            sitio = new Sitio(id, mejor.getLatitude(), mejor.getLongitude(),
                    Math.round(mejor.getAccuracy()), antigua, modo == MANUAL);
            new Datos(this).anadir(sitio); // ya, por si el sistema mata la app durante la espera
        }
        resolver();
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

    private void resolver() {
        if (!buscado || !esperado) return;
        if (sitio == null) Avisos.fallo(this, "No había señal, o la ubicación del móvil está apagada.");
        else {
            // Puede haberse confirmado o borrado desde la app durante la espera.
            Sitio actual = new Datos(this).buscar(sitio.id);
            if (actual != null && actual.confirmado) Avisos.aparcado(this, actual);
            else if (actual != null) Avisos.preguntar(this, actual);
        }
        cerrar();
        Widget.actualizar(this);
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
        if (activo == this) activo = null;
    }

    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}
    @Override public IBinder onBind(Intent i) { return null; }
}
