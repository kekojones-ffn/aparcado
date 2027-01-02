package com.kiko.aparcado;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.crypto.AEADBadTagException;
import org.json.JSONArray;
import org.json.JSONException;

/** Coche, ajustes e historial, solo en el móvil. El historial va cifrado y se toca únicamente desde el hilo principal. */
class Datos {
    private static final int MAXIMO = 200;
    private static String ultimoCifrado, ultimoClaro; // para no descifrar en cada consulta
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
    /** Nivel elegido por el usuario mientras el widget se aleja para enseñar dónde está. 0 si no se ha alejado. */
    int zoomAntes() { return prefs.getInt("zoom_antes", 0); }
    void zoomAntes(int nivel) { prefs.edit().putInt("zoom_antes", nivel).commit(); }
    void olvidarWidget(int id) { prefs.edit().remove("widget_mapa_" + id).commit(); }

    int versionNueva() { return Version.antigua(prefs.getInt("version", 0)); }
    String urlNueva() { return prefs.getString("url", null); }
    int versionVista() { return Version.antigua(prefs.getInt("vista", 0)); }
    void versionVista(int version) { prefs.edit().putInt("vista", version).commit(); }
    int versionAvisada() { return Version.antigua(prefs.getInt("avisada", 0)); }
    long ultimaRevision() { return prefs.getLong("revision", 0); }
    void avisada(int version) { prefs.edit().putInt("avisada", version).commit(); }
    void revisado(int version, String url) {
        prefs.edit().putInt("version", version).putString("url", url)
                .putLong("revision", System.currentTimeMillis()).commit();
    }

    /** Hasta la 1.8 estaba sin cifrar en «sitios»; se convierte la primera vez que se lee. */
    private String leerHistorial() {
        String cifrado = prefs.getString("historial", null), antiguo = prefs.getString("sitios", null);
        if (cifrado == null) {
            if (antiguo == null) return "[]";
            try {
                guardarHistorial(antiguo);
            } catch (GeneralSecurityException e) {
                Log.e("Aparcado", "El historial sigue sin cifrar, se reintentará", e);
            }
            return antiguo;
        }
        synchronized (Datos.class) {
            if (cifrado.equals(ultimoCifrado)) return ultimoClaro;
        }
        try {
            String claro = descifrar(cifrado);
            recordar(cifrado, claro);
            return claro;
        } catch (AEADBadTagException e) {
            // Datos traídos de otro móvil: sin su clave no hay forma de leerlos.
            Log.e("Aparcado", "Historial cifrado con otra clave", e);
            prefs.edit().remove("historial").commit();
            return "[]";
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo leer el historial", e); // mejor que darlo por vacío y pisarlo
        }
    }

    private void guardarHistorial(String claro) throws GeneralSecurityException {
        String cifrado = Base64.getEncoder().encodeToString(
                Cifra.cifrar(c, claro.getBytes(StandardCharsets.UTF_8), "historial"));
        // El anterior no se quita hasta comprobar que el nuevo se lee bien.
        if (!claro.equals(descifrar(cifrado))) throw new GeneralSecurityException("Historial no verificado");
        recordar(cifrado, claro);
        prefs.edit().putString("historial", cifrado).remove("sitios").commit();
    }

    private String descifrar(String cifrado) throws GeneralSecurityException {
        return new String(Cifra.descifrar(c, Base64.getDecoder().decode(cifrado), "historial"), StandardCharsets.UTF_8);
    }

    private static synchronized void recordar(String cifrado, String claro) {
        ultimoCifrado = cifrado;
        ultimoClaro = claro;
    }

    /** Del más reciente al más antiguo. */
    List<Sitio> sitios() {
        List<Sitio> r = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(leerHistorial());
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

    /** Cambia el punto por el elegido en el mapa. */
    Sitio mover(long id, double lat, double lon) {
        List<Sitio> l = sitios();
        Sitio r = null;
        for (Sitio s : l) if (s.id == id) {
            s.lat = lat; s.lon = lon; s.precision = 0; s.antigua = false; s.corregido = true;
            r = s;
        }
        if (r != null) Mapa.olvidar(c, id);
        guardar(l);
        return r;
    }

    /** Añade los sitios de una copia que no estén ya, sin tocar los actuales. Devuelve cuántos han entrado. */
    int fusionar(List<Sitio> copia) {
        List<Sitio> l = sitios();
        Set<Long> ids = new HashSet<>(), nuevos = new HashSet<>();
        for (Sitio s : l) ids.add(s.id);
        for (Sitio s : copia) if (ids.add(s.id)) { l.add(s); nuevos.add(s.id); }
        l.sort((a, b) -> Long.compare(b.id, a.id));
        if (l.size() > MAXIMO) l = l.subList(0, MAXIMO);
        int entran = 0;
        for (Sitio s : l) if (nuevos.contains(s.id)) entran++;
        guardar(l);
        return entran;
    }

    private void guardar(List<Sitio> l) {
        JSONArray a = new JSONArray();
        try {
            for (Sitio s : l) a.put(s.json());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        try {
            guardarHistorial(a.toString());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar el historial", e);
        }
        if (l.isEmpty()) Mapa.limpiar(c, 0);
        Widget.actualizar(c);
    }
}
