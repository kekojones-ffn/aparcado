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
        int id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0);
        if (Actualizador.sesion != 0 && id != Actualizador.sesion) return; // de un intento anterior ya descartado
        int estado = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (estado == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmar = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            if (confirmar == null) return;
            confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Actualizador.confirmacion = confirmar; // si Android no deja abrirla ahora, se abre al volver a la app
            c.startActivity(confirmar);
        } else if (estado != PackageInstaller.STATUS_SUCCESS) {
            Actualizador.confirmacion = null;
            String motivo = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Log.e("Aparcado", "Instalación: " + estado + " " + motivo);
            // Entero en Ajustes: un mensaje flotante lo cortaría y allí taparía el botón.
            new Datos(c).falloInstalar(estado + (motivo == null ? "" : ": " + motivo));
            if (!AjustesActivity.visible) aviso(c, c.getString(R.string.fallo_instalar));
        }
    }

    static void aviso(Context c, String t) { Toast.makeText(c, t, Toast.LENGTH_LONG).show(); }
}
