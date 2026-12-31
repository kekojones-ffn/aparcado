package com.kiko.aparcado;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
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

/** Toma la ubicación en cuanto se apaga la radio y deja una alarma que pregunta si el coche no vuelve. */
public class UbicacionService extends Service implements LocationListener {
    static final int AUTO = 0, PRUEBA = 1, MANUAL = 2;
    // Android enseña la notificación del servicio si dura más de 10 s.
    private static final long BUSQUEDA_MS = 9_000, ESPERA_MS = 120_000, ESPERA_PRUEBA_MS = 10_000;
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
        olvidarEspera(c);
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
        // Un segundo corte antes de preguntar sustituye al primero.
        if (activo != null) limpiar();
        olvidarEspera(this);
        activo = this;
        modo = i.getIntExtra("modo", AUTO);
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
        boolean antigua = mejor == null;
        if (antigua) mejor = ultimaConocida();
        if (mejor != null) {
            sitio = new Sitio(id, mejor.getLatitude(), mejor.getLongitude(),
                    Math.round(mejor.getAccuracy()), antigua, modo == MANUAL);
            new Datos(this).anadir(sitio); // ya, por si el sistema mata la app durante la espera
        }
        if (modo == MANUAL) avisar(this, id, sitio != null);
        else esperar(inicio + (modo == AUTO ? ESPERA_MS : ESPERA_PRUEBA_MS));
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

    /** Una alarma y no el servicio: así no hace falta tener una notificación puesta durante la espera. */
    private void esperar(long hasta) {
        new Datos(this).enEspera(id);
        AlarmManager am = getSystemService(AlarmManager.class);
        PendingIntent pi = alarma(this, id, sitio != null);
        // Puntual si la app está excluida del ahorro de batería, que es lo que pide al configurarla.
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, hasta, pi);
        else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, hasta, pi);
    }

    private static PendingIntent alarma(Context c, long id, boolean encontrado) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, RespuestaReceiver.class)
                .setAction(RespuestaReceiver.PREGUNTAR).putExtra("id", id).putExtra("encontrado", encontrado),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Ha pasado la espera sin que vuelva el coche. */
    static void finEspera(Context c, long id, boolean encontrado) {
        Datos datos = new Datos(c);
        if (datos.enEspera() != id) return; // cancelada o sustituida por otra
        datos.enEspera(0);
        avisar(c, id, encontrado);
    }

    private static void avisar(Context c, long id, boolean encontrado) {
        if (!encontrado) Avisos.fallo(c, c.getString(R.string.sin_senal));
        else {
            // Puede haberse confirmado o borrado desde la app durante la espera.
            Sitio actual = new Datos(c).buscar(id);
            if (actual != null && actual.confirmado) Avisos.aparcado(c, actual);
            else if (actual != null) Avisos.preguntar(c, actual);
        }
        Widget.actualizar(c);
    }

    private static void olvidarEspera(Context c) {
        Datos datos = new Datos(c);
        long id = datos.enEspera();
        if (id == 0) return;
        c.getSystemService(AlarmManager.class).cancel(alarma(c, id, true));
        datos.enEspera(0);
        Sitio s = datos.buscar(id);
        if (s != null && !s.confirmado) datos.borrar(id);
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
