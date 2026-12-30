package com.kiko.aparcado;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** Coche, ajustes e historial, solo en el móvil. El historial se toca únicamente desde el hilo principal. */
class Datos {
    private static final int MAXIMO = 200;
    final SharedPreferences prefs;
    private final Context c;

    Datos(Context c) { this.c = c; prefs = c.getSharedPreferences("datos", Context.MODE_PRIVATE); }

    String cocheMac() { return prefs.getString("mac", null); }
    String cocheNombre() { return prefs.getString("nombre", null); }
    void elegirCoche(String mac, String nombre) {
        prefs.edit().putString("mac", mac).putString("nombre", nombre)
                .putBoolean("conectado", false).commit();
    }
    boolean conectado() { return prefs.getBoolean("conectado", false); }
    void conectado(boolean si) { prefs.edit().putBoolean("conectado", si).commit(); Widget.actualizar(c); }

    String tema() { return prefs.getString("tema", "aurora"); }
    void elegirTema(String clave) { prefs.edit().putString("tema", clave).commit(); Widget.actualizar(c); }

    boolean widgetMapa(int id) { return prefs.getBoolean("widget_mapa_" + id, false); }
    void widgetMapa(int id, boolean mapa) { prefs.edit().putBoolean("widget_mapa_" + id, mapa).commit(); }
    int zoom() { return prefs.getInt("zoom", Mapa.ZOOM_INICIAL); }
    void zoom(int nivel) { prefs.edit().putInt("zoom", nivel).commit(); }
    void olvidarWidget(int id) { prefs.edit().remove("widget_mapa_" + id).commit(); }

    int versionNueva() { return prefs.getInt("version", 0); }
    String urlNueva() { return prefs.getString("url", null); }
    int versionVista() { return prefs.getInt("vista", 0); }
    void versionVista(int version) { prefs.edit().putInt("vista", version).commit(); }
    int versionAvisada() { return prefs.getInt("avisada", 0); }
    long ultimaRevision() { return prefs.getLong("revision", 0); }
    void avisada(int version) { prefs.edit().putInt("avisada", version).commit(); }
    void revisado(int version, String url) {
        prefs.edit().putInt("version", version).putString("url", url)
                .putLong("revision", System.currentTimeMillis()).commit();
    }

    /** Del más reciente al más antiguo. */
    List<Sitio> sitios() {
        List<Sitio> r = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("sitios", "[]"));
            for (int i = 0; i < a.length(); i++) r.add(new Sitio(a.getJSONObject(i)));
        } catch (JSONException e) {
            throw new IllegalStateException("Historial dañado", e);
        }
        return r;
    }

    Sitio buscar(long id) {
        for (Sitio s : sitios()) if (s.id == id) return s;
        return null;
    }

    void anadir(Sitio s) {
        List<Sitio> l = sitios();
        l.add(0, s);
        guardar(l.size() > MAXIMO ? l.subList(0, MAXIMO) : l);
    }

    /** Devuelve a su sitio un aparcamiento recién borrado. */
    void restaurar(Sitio s) {
        List<Sitio> l = sitios();
        l.removeIf(o -> o.id == s.id);
        l.add(s);
        l.sort((a, b) -> Long.compare(b.id, a.id));
        guardar(l);
    }

    void borrar(long id) {
        List<Sitio> l = sitios();
        l.removeIf(s -> s.id == id);
        guardar(l);
    }

    Sitio confirmar(long id) {
        List<Sitio> l = sitios();
        Sitio r = null;
        for (Sitio s : l) if (s.id == id) { s.confirmado = true; r = s; }
        guardar(l);
        return r;
    }

    Sitio anotar(long id, String nota) {
        List<Sitio> l = sitios();
        Sitio r = null;
        for (Sitio s : l) if (s.id == id) { s.nota = nota.trim(); r = s; }
        guardar(l);
        return r;
    }

    private void guardar(List<Sitio> l) {
        JSONArray a = new JSONArray();
        try {
            for (Sitio s : l) a.put(s.json());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("sitios", a.toString()).commit();
        if (l.isEmpty()) Mapa.limpiar(c, 0);
        Widget.actualizar(c);
    }
}
