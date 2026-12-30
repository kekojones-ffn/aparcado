package com.kiko.aparcado;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class RespuestaReceiver extends BroadcastReceiver {
    static final String GUARDAR = "guardar", DESCARTAR = "descartar";

    @Override public void onReceive(Context c, Intent i) {
        long id = i.getLongExtra("id", 0);
        Avisos.quitar(c);
        if (GUARDAR.equals(i.getAction())) {
            Sitio s = new Datos(c).confirmar(id);
            if (s != null) Avisos.aparcado(c, s);
        } else if (DESCARTAR.equals(i.getAction())) {
            new Datos(c).borrar(id);
        }
    }
}
