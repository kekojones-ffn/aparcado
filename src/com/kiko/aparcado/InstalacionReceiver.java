package com.kiko.aparcado;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** La app se acaba de actualizar. */
public class InstalacionReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
        Foto.apk(c).delete();
        Datos datos = new Datos(c);
        int actual = Actualizador.instalada(c);
        // La numeración retrocedió de la 1.12.10 a la 1.12.1: lo anotado con números más altos ya no vale.
        if (datos.versionVista() > actual) datos.versionVista(actual - 1);
        if (Actualizador.hayNueva(c)) datos.revisado(0, null);
        RevisionJob.programar(c);
        Avisos.actualizada(c);
    }
}
