package com.kiko.aparcado;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** La app se acaba de actualizar. */
public class InstalacionReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
        Foto.apk(c).delete();
        RevisionJob.programar(c);
        Avisos.actualizada(c);
    }
}
