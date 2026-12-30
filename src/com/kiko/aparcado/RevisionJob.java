package com.kiko.aparcado;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Busca versiones nuevas una vez al día, cuando hay conexión. */
public class RevisionJob extends JobService {
    private static final int ID = 1;

    static void programar(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(ID) != null) return;
        js.schedule(new JobInfo.Builder(ID, new ComponentName(c, RevisionJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(24 * 3600_000L).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        Actualizador.revisar(this, r -> jobFinished(p, false));
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}
