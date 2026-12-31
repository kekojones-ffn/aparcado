package com.kiko.aparcado;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lee novedades/es.txt o en.txt: apartados «# 1.N» o «# 1.N.C», del más nuevo al más antiguo, con
 * secciones «## Novedad» y líneas «- icono | Título | detalle», o «- detalle» en las antiguas.
 */
class Novedades {
    record Cambio(int version, String icono, String titulo, String detalle) {}
    record Seccion(String nombre, List<Cambio> cambios) {}

    private static final List<String> ORDEN = List.of("Novedad", "New", "Corregido", "Fixed", "Eliminado", "Removed");

    private Novedades() {}

    /** Lo que ha cambiado desde la última versión vista, con las versiones juntas en cada sección. Vacío si no hay nada. */
    static List<Seccion> pendientes(Context c) {
        Datos datos = new Datos(c);
        int actual = Actualizador.instalada(c), vista = datos.versionVista();
        if (vista >= actual) return List.of();
        if (vista == 0) {
            if (reciente(c)) { // recién instalada: no hay nada «nuevo»
                datos.versionVista(actual);
                return List.of();
            }
            vista = actual - 1; // viene de una versión que aún no lo anotaba
        }
        List<Seccion> r = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                c.getAssets().open(c.getString(R.string.idioma) + ".txt"), StandardCharsets.UTF_8))) {
            int version = 0;
            Seccion s = null;
            for (String l; (l = in.readLine()) != null; ) {
                if (l.startsWith("# ")) {
                    version = Version.leer(l.substring(2).trim());
                } else if (version <= vista || version > actual) {
                    continue;
                } else if (l.startsWith("## ")) {
                    String nombre = l.substring(3);
                    s = r.stream().filter(x -> x.nombre().equals(nombre)).findFirst().orElse(null);
                    if (s == null) r.add(s = new Seccion(nombre, new ArrayList<>()));
                } else if (l.startsWith("- ") && s != null) {
                    String[] p = l.substring(2).split(" \\| ", 3);
                    s.cambios().add(p.length == 3 ? new Cambio(version, p[0], p[1], p[2]) : new Cambio(version, "ok", "", l.substring(2)));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        r.sort(Comparator.comparingInt(x -> ORDEN.indexOf(x.nombre())));
        return r;
    }

    private static boolean reciente(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return p.firstInstallTime == p.lastUpdateTime;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
