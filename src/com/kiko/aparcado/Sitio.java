package com.kiko.aparcado;

import android.content.Intent;
import android.net.Uri;
import java.text.DateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** Un aparcamiento. El id es el instante en que se apagó la radio (ms). */
class Sitio {
    final long id;
    final double lat, lon;
    final int precision;       // metros
    final boolean antigua;     // sin GPS al aparcar: última posición conocida
    boolean confirmado;

    Sitio(long id, double lat, double lon, int precision, boolean antigua, boolean confirmado) {
        this.id = id; this.lat = lat; this.lon = lon;
        this.precision = precision; this.antigua = antigua; this.confirmado = confirmado;
    }

    Sitio(JSONObject o) throws JSONException {
        this(o.getLong("id"), o.getDouble("lat"), o.getDouble("lon"),
                o.getInt("prec"), o.getBoolean("antigua"), o.getBoolean("ok"));
    }

    JSONObject json() throws JSONException {
        return new JSONObject().put("id", id).put("lat", lat).put("lon", lon)
                .put("prec", precision).put("antigua", antigua).put("ok", confirmado);
    }

    String fecha() {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, new Locale("es", "ES"))
                .format(new Date(id));
    }

    /** Relativa a hoy: solo para la pantalla, porque en una notificación caducaría. */
    String fechaCorta() {
        ZonedDateTime z = Instant.ofEpochMilli(id).atZone(ZoneId.systemDefault());
        LocalDate hoy = LocalDate.now(), dia = z.toLocalDate();
        String hora = z.format(DateTimeFormatter.ofPattern("HH:mm"));
        if (dia.equals(hoy)) return "Hoy, " + hora;
        if (dia.equals(hoy.minusDays(1))) return "Ayer, " + hora;
        return z.format(DateTimeFormatter.ofPattern(dia.getYear() == hoy.getYear() ? "d MMM" : "d MMM yyyy",
                new Locale("es", "ES"))) + ", " + hora;
    }

    String detalle() {
        return antigua ? "Ubicación aproximada: no había señal GPS" : "Precisión: unos " + precision + " m";
    }

    private String coord() { return String.format(Locale.US, "%.6f,%.6f", lat, lon); }

    Intent mapa() {
        return new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + coord() + "?q=" + coord() + "(Coche)"));
    }

    Intent comoLlegar() {
        return new Intent(Intent.ACTION_VIEW, Uri.parse(
                "https://www.google.com/maps/dir/?api=1&travelmode=walking&destination=" + coord()));
    }
}
