package com.kiko.aparcado;

import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

public class RespuestaReceiver extends BroadcastReceiver {
    static final String GUARDAR = "guardar", DESCARTAR = "descartar", NOTA = "nota", PREGUNTAR = "preguntar";

    @Override public void onReceive(Context c, Intent i) {
        long id = i.getLongExtra("id", 0);
        if (PREGUNTAR.equals(i.getAction())) {
            UbicacionService.finEspera(c, id, i.getBooleanExtra("encontrado", false));
            return;
        }
        if (NOTA.equals(i.getAction())) {
            Bundle b = RemoteInput.getResultsFromIntent(i);
            CharSequence t = b == null ? null : b.getCharSequence(NOTA);
            Sitio s = t == null ? new Datos(c).buscar(id) : new Datos(c).anotar(id, t.toString());
            if (s != null) Avisos.aparcado(c, s); // también quita el «enviando» de la notificación
            else Avisos.quitar(c);
            return;
        }
        Avisos.quitar(c);
        if (GUARDAR.equals(i.getAction())) {
            Sitio s = new Datos(c).confirmar(id);
            if (s != null) Avisos.aparcado(c, s);
        } else if (DESCARTAR.equals(i.getAction())) {
            new Datos(c).borrar(id);
        }
    }
}
