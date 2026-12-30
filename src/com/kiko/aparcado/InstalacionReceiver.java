package com.kiko.aparcado;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.util.Log;
import android.widget.Toast;

/** Recibe el resultado de Android al instalar una actualización. */
public class InstalacionReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
            RevisionJob.programar(c);
            Avisos.actualizada(c);
            return;
        }
        int estado = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (estado == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmar = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            if (confirmar != null) c.startActivity(confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (estado != PackageInstaller.STATUS_SUCCESS && estado != PackageInstaller.STATUS_FAILURE_ABORTED) {
            Log.e("Aparcado", "Instalación: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            aviso(c, "Android no ha podido instalar la actualización");
        }
    }

    static void aviso(Context c, String t) { Toast.makeText(c, t, Toast.LENGTH_LONG).show(); }
}
