package com.kiko.aparcado;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

class Avisos {
    static final int BUSCANDO = 1, COCHE = 2, VERSION = 3;
    private static final int FIJO = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    private static NotificationManager gestor(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("pregunta", "Pregunta al aparcar",
                NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel("estado", "Coche aparcado y búsqueda",
                NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("version", "Versiones nuevas",
                NotificationManager.IMPORTANCE_DEFAULT));
        return nm;
    }

    private static Notification.Builder base(Context c, String canal, String titulo, String texto) {
        gestor(c);
        return new Notification.Builder(c, canal).setSmallIcon(R.drawable.ic_coche)
                .setColor(c.getColor(R.color.fondo_icono))
                .setContentTitle(titulo).setContentText(texto)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), FIJO));
    }

    private static Notification.Action boton(String texto, PendingIntent pi) {
        return new Notification.Action.Builder(null, texto, pi).build();
    }

    private static PendingIntent respuesta(Context c, String accion, long id) {
        return PendingIntent.getBroadcast(c, 0,
                new Intent(c, RespuestaReceiver.class).setAction(accion).putExtra("id", id), FIJO);
    }

    static Notification buscando(Context c) {
        return base(c, "estado", "Guardando dónde está el coche…", "Espero por si solo ha sido un corte")
                .setOngoing(true).build();
    }

    static void preguntar(Context c, Sitio s) {
        gestor(c).notify(COCHE, base(c, "pregunta", "¿Guardar dónde has aparcado?",
                s.fecha() + " · " + s.detalle())
                .addAction(boton("Guardar", respuesta(c, RespuestaReceiver.GUARDAR, s.id)))
                .addAction(boton("Descartar", respuesta(c, RespuestaReceiver.DESCARTAR, s.id)))
                .addAction(boton("Ver mapa", PendingIntent.getActivity(c, 1, s.mapa(), FIJO)))
                .build());
    }

    static void aparcado(Context c, Sitio s) {
        gestor(c).notify(COCHE, base(c, "estado", "Coche aparcado aquí", s.fecha() + " · Toca para ver el mapa")
                .setContentIntent(PendingIntent.getActivity(c, 1, s.mapa(), FIJO))
                .addAction(boton("Cómo llegar", PendingIntent.getActivity(c, 2, s.comoLlegar(), FIJO)))
                .setOngoing(true).build());
    }

    static void fallo(Context c, String motivo) {
        gestor(c).notify(COCHE, base(c, "pregunta", "No he podido guardar dónde está el coche", motivo)
                .setStyle(new Notification.BigTextStyle().bigText(motivo)).setAutoCancel(true).build());
    }

    static void versionNueva(Context c, int version) {
        Intent i = new Intent(c, MainActivity.class).setAction(MainActivity.ACTUALIZAR);
        gestor(c).notify(VERSION, base(c, "version", "Hay una actualización: 1." + version, "Pulsa para descargar")
                .setContentIntent(PendingIntent.getActivity(c, 3, i, FIJO)).setAutoCancel(true).build());
    }

    /** La app se cierra al actualizarse; esto confirma que ha ido bien y permite volver a abrirla. */
    static void actualizada(Context c) {
        gestor(c).notify(VERSION, base(c, "version", "Aparcado se ha actualizado",
                "Ya tienes la versión 1." + Actualizador.instalada(c)).setAutoCancel(true).build());
    }

    static void quitarVersion(Context c) { gestor(c).cancel(VERSION); }

    static void quitar(Context c) { gestor(c).cancel(COCHE); }
}
