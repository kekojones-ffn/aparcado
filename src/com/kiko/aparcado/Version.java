package com.kiko.aparcado;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Versiones «1.N» (novedades) y «1.N.C» (correcciones). Dentro de la app son N·100 + C (el versionCode es otro, ver compilar.sh):
 * 1.10 → 1000, 1.10.1 → 1001, 1.11 → 1100.
 */
class Version {
    private static final Pattern FORMATO = Pattern.compile("1\\.(\\d{1,4})(?:\\.(\\d{1,2}))?");

    /** 0 si no tiene el formato esperado. */
    static int leer(String texto) {
        Matcher m = FORMATO.matcher(texto);
        if (!m.matches()) return 0;
        return Integer.parseInt(m.group(1)) * 100 + (m.group(2) == null ? 0 : Integer.parseInt(m.group(2)));
    }

    static String texto(int version) {
        return "1." + version / 100 + (version % 100 == 0 ? "" : "." + version % 100);
    }

    /** Hasta la 1.9 se guardaba solo N. */
    static int antigua(int guardada) { return guardada < 100 ? guardada * 100 : guardada; }
}
