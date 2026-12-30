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
        nm.createNotificationChannel(new NotificationChannel("pregunta", c.getString(R.string.canal_pregunta),
                NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel("estado", c.getString(R.string.canal_estado),
                NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("version", c.getString(R.string.canal_version),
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
        return base(c, "estado", c.getString(R.string.guardando), c.getString(R.string.guardando_detalle))
                .setOngoing(true).build();
    }

    static void preguntar(Context c, Sitio s) {
        gestor(c).notify(COCHE, base(c, "pregunta", c.getString(R.string.pregunta),
                s.fecha(c) + " · " + s.detalle(c))
                .addAction(boton(c.getString(R.string.guardar), respuesta(c, RespuestaReceiver.GUARDAR, s.id)))
                .addAction(boton(c.getString(R.string.descartar), respuesta(c, RespuestaReceiver.DESCARTAR, s.id)))
                .addAction(boton(c.getString(R.string.ver_mapa), PendingIntent.getActivity(c, 1, s.mapa(c), FIJO)))
                .build());
    }

    static void aparcado(Context c, Sitio s) {
        gestor(c).notify(COCHE, base(c, "estado", c.getString(R.string.aparcado_aqui), c.getString(R.string.toca_mapa, s.fecha(c)))
                .setContentIntent(PendingIntent.getActivity(c, 1, s.mapa(c), FIJO))
                .addAction(boton(c.getString(R.string.como_llegar), PendingIntent.getActivity(c, 2, s.comoLlegar(), FIJO)))
                .setOngoing(true).build());
    }

    static void fallo(Context c, String motivo) {
        gestor(c).notify(COCHE, base(c, "pregunta", c.getString(R.string.fallo), motivo)
                .setStyle(new Notification.BigTextStyle().bigText(motivo)).setAutoCancel(true).build());
    }

    static void versionNueva(Context c, int version) {
        Intent i = new Intent(c, MainActivity.class).setAction(MainActivity.ACTUALIZAR);
        gestor(c).notify(VERSION, base(c, "version", c.getString(R.string.aviso_version, version), c.getString(R.string.pulsa_descargar))
                .setContentIntent(PendingIntent.getActivity(c, 3, i, FIJO)).setAutoCancel(true).build());
    }

    /** La app se cierra al actualizarse; esto confirma que ha ido bien y permite volver a abrirla. */
    static void actualizada(Context c) {
        gestor(c).notify(VERSION, base(c, "version", c.getString(R.string.actualizado),
                c.getString(R.string.ya_tienes, Actualizador.instalada(c))).setAutoCancel(true).build());
    }

    static void quitarVersion(Context c) { gestor(c).cancel(VERSION); }

    static void quitar(Context c) { gestor(c).cancel(COCHE); }
}
