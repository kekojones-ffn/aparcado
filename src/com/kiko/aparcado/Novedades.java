package com.kiko.aparcado;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Lee novedades/es.txt o en.txt: apartados «# 1.N» o «# 1.N.C», del más nuevo al más antiguo, con
 * secciones «## Novedad» y líneas «- icono | Título | detalle», o «- detalle» en las antiguas.
 */
class Novedades {
    record Cambio(String icono, String titulo, String detalle) {}
    record Seccion(String nombre, List<Cambio> cambios) {}

    final int version;
    final List<Seccion> secciones = new ArrayList<>();

    private Novedades(int version) { this.version = version; }

    /** Lo que ha cambiado desde la última versión vista. Vacío si no hay nada que contar. */
    static List<Novedades> pendientes(Context c) {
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
        List<Novedades> r = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                c.getAssets().open(c.getString(R.string.idioma) + ".txt"), StandardCharsets.UTF_8))) {
            Novedades n = null;
            for (String l; (l = in.readLine()) != null; ) {
                if (l.startsWith("# ")) {
                    n = new Novedades(Version.leer(l.substring(2).trim()));
                    if (n.version > vista && n.version <= actual) r.add(n);
                } else if (l.startsWith("- ") && n != null) {
                    String[] p = l.substring(2).split(" \\| ", 3);
                    n.secciones.get(n.secciones.size() - 1).cambios().add(
                            p.length == 3 ? new Cambio(p[0], p[1], p[2]) : new Cambio("ok", "", l.substring(2)));
                } else if (l.startsWith("## ") && n != null) {
                    n.secciones.add(new Seccion(l.substring(3), new ArrayList<>()));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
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
