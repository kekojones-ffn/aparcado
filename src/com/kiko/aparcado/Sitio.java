package com.kiko.aparcado;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.text.DateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** Un aparcamiento. El id es el instante en que se apagó la radio (ms). */
class Sitio {
    final long id;
    double lat, lon;
    int precision;             // metros
    boolean antigua;           // sin GPS al aparcar: última posición conocida
    boolean corregido;         // punto elegido a mano en el mapa
    boolean confirmado;
    String nota = "";

    Sitio(long id, double lat, double lon, int precision, boolean antigua, boolean confirmado) {
        this.id = id; this.lat = lat; this.lon = lon;
        this.precision = precision; this.antigua = antigua; this.confirmado = confirmado;
    }

    Sitio(JSONObject o) throws JSONException {
        this(o.getLong("id"), o.getDouble("lat"), o.getDouble("lon"),
                o.getInt("prec"), o.getBoolean("antigua"), o.getBoolean("ok"));
        nota = o.optString("nota");
        corregido = o.optBoolean("corregido");
    }

    JSONObject json() throws JSONException {
        return new JSONObject().put("id", id).put("lat", lat).put("lon", lon)
                .put("prec", precision).put("antigua", antigua).put("ok", confirmado).put("nota", nota)
                .put("corregido", corregido);
    }

    /** El idioma de la app, con las costumbres regionales del móvil si coinciden. */
    private static Locale idioma(Context c) {
        Locale movil = c.getResources().getConfiguration().getLocales().get(0), app = Locale.forLanguageTag(c.getString(R.string.idioma));
        return movil.getLanguage().equals(app.getLanguage()) ? movil : app;
    }

    private String hora(Context c) { return android.text.format.DateFormat.getTimeFormat(c).format(new Date(id)); }

    String fecha(Context c) {
        return DateFormat.getDateInstance(DateFormat.MEDIUM, idioma(c)).format(new Date(id)) + ", " + hora(c);
    }

    /** Relativa a hoy: solo para la pantalla y el widget, porque en una notificación caducaría. */
    String fechaCorta(Context c) {
        LocalDate hoy = LocalDate.now(), dia = Instant.ofEpochMilli(id).atZone(ZoneId.systemDefault()).toLocalDate();
        if (dia.equals(hoy)) return c.getString(R.string.hoy, hora(c));
        if (dia.equals(hoy.minusDays(1))) return c.getString(R.string.ayer, hora(c));
        String patron = android.text.format.DateFormat.getBestDateTimePattern(idioma(c),
                dia.getYear() == hoy.getYear() ? "dMMM" : "dMMMyyyy");
        return dia.format(DateTimeFormatter.ofPattern(patron, idioma(c))) + ", " + hora(c);
    }

    private String conPatron(Context c, String esqueleto) {
        Locale l = idioma(c);
        return Instant.ofEpochMilli(id).atZone(ZoneId.systemDefault()).format(
                DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(l, esqueleto), l));
    }

    /** «Diciembre de 2026». */
    String mes(Context c) {
        String m = conPatron(c, "LLLLyyyy");
        return m.substring(0, 1).toUpperCase(idioma(c)) + m.substring(1);
    }

    /** Todas las palabras deben estar en la nota o en la fecha, sin distinguir mayúsculas ni tildes. */
    boolean coincide(Context c, String busqueda) {
        String t = normal(nota + " " + fecha(c) + " " + fechaCorta(c) + " " + conPatron(c, "EEEEdMMMMyyyy"));
        for (String p : normal(busqueda).trim().split("\\s+")) {
            // Los números, enteros: «planta 3» no debe encontrar el día 30.
            boolean esta = p.matches("\\d+") ? t.matches("(?s)(.*\\D)?" + p + "(\\D.*)?") : t.contains(p);
            if (!esta) return false;
        }
        return true;
    }

    static String normal(String t) {
        return java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[\u2212\u2013]", "-").toLowerCase(Locale.ROOT); // «planta −2» también con guion
    }

    String detalle(Context c) {
        if (corregido) return c.getString(R.string.corregido);
        return antigua ? c.getString(R.string.aproximada) : c.getString(R.string.precision, precision);
    }

    private String coord() { return String.format(Locale.US, "%.6f,%.6f", lat, lon); }

    Intent mapa(Context c) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + coord() + "?q=" + coord() + "(" + Uri.encode(c.getString(R.string.coche)) + ")"));
    }

    /** Abre el menú de compartir del móvil con un enlace que funciona en cualquier teléfono. */
    Intent compartir(Context c) {
        String t = c.getString(R.string.compartir_texto, "https://www.google.com/maps/search/?api=1&query=" + coord());
        if (!nota.isEmpty()) t += "\n" + nota;
        return Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t),
                c.getString(R.string.compartir));
    }

    Intent comoLlegar() {
        return new Intent(Intent.ACTION_VIEW, Uri.parse(
                "https://www.google.com/maps/dir/?api=1&travelmode=walking&destination=" + coord()));
    }
}
