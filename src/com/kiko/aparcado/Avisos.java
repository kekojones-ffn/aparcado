package com.kiko.aparcado;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.service.notification.StatusBarNotification;
import java.util.List;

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

    /** Android la exige, pero no la enseña si el servicio acaba en menos de 10 s. */
    static Notification buscando(Context c) {
        return base(c, "estado", c.getString(R.string.guardando), null).setOngoing(true)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_DEFERRED).build();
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
        gestor(c).notify(COCHE, base(c, "estado", c.getString(R.string.aparcado_aqui), s.nota.isEmpty()
                ? c.getString(R.string.toca_mapa, s.fecha(c)) : s.nota + " · " + s.fecha(c))
                .setContentIntent(PendingIntent.getActivity(c, 1, s.mapa(c), FIJO))
                .addAction(boton(c.getString(R.string.como_llegar), PendingIntent.getActivity(c, 2, s.comoLlegar(), FIJO)))
                .addAction(escribirNota(c, s))
                .addAction(boton(c.getString(R.string.foto), PendingIntent.getActivity(c, 4,
                        new Intent(c, MainActivity.class).setAction(MainActivity.FOTO).putExtra("id", s.id), FIJO)))
                .setOngoing(true).build());
    }

    /** Se escribe en la propia notificación. Mutable porque Android añade el texto; el destino es explícito. */
    private static Notification.Action escribirNota(Context c, Sitio s) {
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent(c, RespuestaReceiver.class)
                .setAction(RespuestaReceiver.NOTA).putExtra("id", s.id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        return new Notification.Action.Builder(null, c.getString(R.string.nota), pi)
                .addRemoteInput(new RemoteInput.Builder(RespuestaReceiver.NOTA)
                        .setLabel(c.getString(R.string.nota_ejemplo)).build()).build();
    }

    /** Actualiza «Coche aparcado aquí» si está a la vista y es de este sitio. */
    static void refrescar(Context c, Sitio s) {
        List<Sitio> l = new Datos(c).sitios();
        if (l.isEmpty() || l.get(0).id != s.id || !s.confirmado) return;
        for (StatusBarNotification n : gestor(c).getActiveNotifications())
            if (n.getId() == COCHE && "estado".equals(n.getNotification().getChannelId())) aparcado(c, s);
    }

    static void fallo(Context c, String motivo) {
        gestor(c).notify(COCHE, base(c, "pregunta", c.getString(R.string.fallo), motivo)
                .setStyle(new Notification.BigTextStyle().bigText(motivo)).setAutoCancel(true).build());
    }

    static void versionNueva(Context c, int version) {
        Intent i = new Intent(c, MainActivity.class).setAction(MainActivity.ACTUALIZAR);
        gestor(c).notify(VERSION, base(c, "version", c.getString(R.string.aviso_version, Version.texto(version)), c.getString(R.string.pulsa_descargar))
                .setContentIntent(PendingIntent.getActivity(c, 3, i, FIJO)).setAutoCancel(true).build());
    }

    /** La app se cierra al actualizarse; esto confirma que ha ido bien y permite volver a abrirla. */
    static void actualizada(Context c) {
        gestor(c).notify(VERSION, base(c, "version", c.getString(R.string.actualizado),
                c.getString(R.string.ya_tienes, Version.texto(Actualizador.instalada(c)))).setAutoCancel(true).build());
    }

    static void quitarVersion(Context c) { gestor(c).cancel(VERSION); }

    static void quitar(Context c) { gestor(c).cancel(COCHE); }
}
