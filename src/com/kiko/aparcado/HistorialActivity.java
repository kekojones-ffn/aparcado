package com.kiko.aparcado;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Todos los aparcamientos, por meses plegables, con buscador. */
public class HistorialActivity extends PantallaSitios {
    private EditText buscador;
    private LinearLayout lista;
    private Set<String> abiertos; // meses desplegados; null hasta la primera vez, que abre el más reciente
    private String busqueda = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) busqueda = b.getString("busqueda", "");
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("busqueda", busqueda);
    }

    /** El buscador no se vuelve a crear: perdería el foco y el teclado. */
    @Override void repintar() {
        if (lista == null) super.repintar();
        else pintarLista();
    }

    @Override void pintar() {
        tituloConVolver(getString(R.string.historial));
        buscador = new EditText(this);
        buscador.setText(busqueda);
        buscador.setHint(R.string.buscar_sitio);
        buscador.setTextSize(16);
        buscador.setTextColor(tema.texto);
        buscador.setHintTextColor(tema.texto2);
        buscador.setInputType(InputType.TYPE_CLASS_TEXT);
        buscador.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        buscador.setBackground(forma(tema.cristal, tema.borde, 19));
        buscador.setPadding(dp(16), dp(13), dp(16), dp(13));
        caja.addView(buscador, margen(LLENO, 0, 16));
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        caja.addView(lista, margen(LLENO, 0, 4));
        Runnable buscar = this::pintarLista;
        buscador.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int n, int d) {}
            @Override public void onTextChanged(CharSequence s, int i, int a, int n) {}
            @Override public void afterTextChanged(Editable e) {
                busqueda = e.toString();
                lista.removeCallbacks(buscar);
                lista.postDelayed(buscar, 150); // al dejar de escribir
            }
        });
        pintarLista();
    }

    private void pintarLista() {
        lista.removeAllViews();
        List<Sitio> sitios = datos.sitios();
        if (sitios.isEmpty()) { mensaje(R.string.historial_vacio); return; }
        if (!busqueda.isBlank()) {
            sitios.removeIf(s -> !s.coincide(this, busqueda));
            if (sitios.isEmpty()) mensaje(R.string.sin_resultados);
            for (Sitio s : sitios) pintarSitio(lista, s);
            return;
        }
        Map<String, List<Sitio>> meses = new LinkedHashMap<>();
        for (Sitio s : sitios) meses.computeIfAbsent(s.mes(this), x -> new ArrayList<>()).add(s);
        if (abiertos == null) abiertos = new HashSet<>(Set.of(sitios.get(0).mes(this)));
        meses.forEach((mes, l) -> plegable(lista, mes, l.size(), tema.texto, abiertos.contains(mes),
                en -> { for (Sitio s : l) pintarSitio(en, s); },
                ver -> { if (ver) abiertos.add(mes); else abiertos.remove(mes); }));
    }

    private void mensaje(int t) {
        LinearLayout p = crearPanel();
        lista.addView(p, margen(LLENO, 0, 12));
        texto(p, getString(t), 15, false, tema.texto2);
    }
}
