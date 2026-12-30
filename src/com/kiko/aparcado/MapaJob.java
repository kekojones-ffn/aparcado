package com.kiko.aparcado;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.util.Log;
import java.io.IOException;

/** Descarga el mapa del último sitio cuando hay conexión, y reintenta si falla. */
public class MapaJob extends JobService {
    private static final int ID = 2;

    /** «forzar» reintenta ya, sin esperar a que toque el siguiente intento. */
    static void programar(Context c, long sitio, int zoom, boolean forzar) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        JobInfo pendiente = js.getPendingJob(ID);
        if (!forzar && pendiente != null && pendiente.getExtras().getLong("sitio") == sitio
                && pendiente.getExtras().getInt("zoom") == zoom) return;
        PersistableBundle e = new PersistableBundle();
        e.putLong("sitio", sitio);
        e.putInt("zoom", zoom);
        JobInfo.Builder b = new JobInfo.Builder(ID, new ComponentName(c, MapaJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setExtras(e);
        if (js.schedule(b.setExpedited(true).build()) != JobScheduler.RESULT_SUCCESS)
            js.schedule(b.setExpedited(false).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        Sitio s = new Datos(this).buscar(p.getExtras().getLong("sitio"));
        if (s == null) return false; // borrado mientras esperaba
        Context c = getApplicationContext();
        int zoom = p.getExtras().getInt("zoom");
        new Thread(() -> {
            boolean bien = false;
            try {
                Mapa.descargar(c, s, zoom);
                bien = true;
            } catch (IOException | RuntimeException e) {
                Log.w("Aparcado", "No se pudo descargar el mapa", e);
            }
            boolean ok = bien;
            new Handler(Looper.getMainLooper()).post(() -> {
                jobFinished(p, !ok);
                if (ok) Widget.actualizar(c);
            });
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }
}
