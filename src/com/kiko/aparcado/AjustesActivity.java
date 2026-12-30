package com.kiko.aparcado;

import android.widget.LinearLayout;

public class AjustesActivity extends Pantalla {
    @Override void pintar() {
        LinearLayout t = fila(caja, 4);
        botonIcono(t, R.drawable.ic_atras, "Volver", this::finish);
        LinearLayout col = new LinearLayout(this);
        col.setPadding(dp(14), 0, 0, 0);
        t.addView(col, margen(0, 1, 0));
        texto(col, "Ajustes", 26, true, tema.texto).setAccessibilityHeading(true);

        seccion("Tema");
        for (Tema o : Tema.TODOS) opcion(o.clave, o.nombre, o.oscuro ? "Oscuro" : "Claro", o.icono1);
        opcion(Tema.SISTEMA, "Según el móvil", "Niebla de día y Pizarra en modo oscuro", tema.icono3);

        seccion("Coche");
        LinearLayout c = panel();
        String coche = datos.cocheNombre();
        cabecera(c, R.drawable.ic_auto, tema.icono1, coche == null ? "Sin elegir" : coche,
                "Solo se pregunta al desconectarse de esta radio");
        boton(c, R.drawable.ic_auto, coche == null ? "Elegir mi coche" : "Cambiar de coche", false, this::elegirCoche);
        boton(c, R.drawable.ic_campana, "Probar la pregunta", false, () -> {
            UbicacionService.iniciar(this, UbicacionService.PRUEBA);
            aviso("La pregunta llegará en 10 a 45 segundos");
        });

        seccion("Versión");
        LinearLayout v = panel();
        boolean nueva = Actualizador.hayNueva(this);
        cabecera(v, R.drawable.ic_descarga, tema.icono3, "Aparcado 1." + Actualizador.instalada(this),
                nueva ? "Disponible la 1." + datos.versionNueva() : "Se comprueba una vez al día");
        if (nueva) boton(v, R.drawable.ic_descarga, "Actualizar", true, () -> Actualizador.instalar(this));
        else boton(v, R.drawable.ic_descarga, "Buscar ahora", false, () -> Actualizador.revisar(this, this::aviso));
    }

    private void opcion(String clave, String nombre, String detalle, int color) {
        boolean elegida = clave.equals(datos.tema());
        LinearLayout p = panel();
        cabecera(p, elegida ? R.drawable.ic_ok : R.drawable.ic_lugar, color, nombre,
                elegida ? detalle + " · en uso" : detalle);
        p.setSelected(elegida);
        p.setOnClickListener(x -> {
            datos.elegirTema(clave);
            if (Tema.actual(this) != tema) recreate();
        });
    }
}
