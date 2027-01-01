package com.kiko.aparcado;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Base de las pantallas: tema, fondo y piezas visuales. */
abstract class Pantalla extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final int LLENO = LinearLayout.LayoutParams.MATCH_PARENT, JUSTO = LinearLayout.LayoutParams.WRAP_CONTENT;

    Datos datos;
    Tema tema;
    LinearLayout caja;
    private ScrollView scroll;
    private Dialog ventana;
    private FrameLayout raiz;
    private View barra;
    static int versionDescartada; // no insistir hasta que se vuelva a abrir la app

    abstract void pintar();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        datos = new Datos(this);
        tema = Tema.actual(this);
        caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(18), dp(12), dp(18), dp(24));
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.addView(caja);
        raiz = new FrameLayout(this);
        raiz.setBackground(tema.dibujoFondo());
        raiz.addView(scroll);
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                    | WindowInsets.Type.ime()); // que el teclado no tape el final de la lista
            v.setPadding(s.left, s.top, s.right, s.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(raiz);
        int claras = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getInsetsController().setSystemBarsAppearance(tema.oscuro ? 0 : claras, claras);
    }

    @Override protected void onResume() {
        super.onResume();
        if (Tema.actual(this) != tema) { recreate(); return; }
        visible = this;
        datos.prefs.registerOnSharedPreferenceChangeListener(this);
        Actualizador.reanudar(this);
        repintar();
    }

    @Override protected void onDestroy() {
        if (ventana != null) ventana.dismiss();
        super.onDestroy();
    }

    static Pantalla visible; // la que está en primer plano, o null

    @Override protected void onPause() {
        if (visible == this) visible = null;
        datos.prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onPause();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String clave) { repintar(); }

    void repintar() {
        int y = scroll.getScrollY();
        caja.removeAllViews();
        pintar();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    // --- Piezas ---

    int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    RippleDrawable forma(int relleno, int borde, float radio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(relleno);
        g.setCornerRadius(dp(radio));
        if (borde != 0) g.setStroke(dp(1), borde);
        GradientDrawable mascara = new GradientDrawable();
        mascara.setColor(0xFFFFFFFF);
        mascara.setCornerRadius(dp(radio));
        return new RippleDrawable(ColorStateList.valueOf(tema.pulsacion()), g, mascara);
    }

    /** Panel de cristal vertical, separado del anterior. */
    LinearLayout panel() {
        LinearLayout p = crearPanel();
        caja.addView(p, margen(LLENO, 0, 12));
        return p;
    }

    LinearLayout crearPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(16), dp(14), dp(16), dp(14));
        p.setBackground(forma(tema.cristal, tema.borde, 26));
        return p;
    }

    LinearLayout.LayoutParams margen(int ancho, float peso, int arriba) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(ancho, JUSTO, peso);
        l.topMargin = dp(arriba);
        return l;
    }

    /** Recorta una imagen con esquinas redondeadas. */
    void redondear(View v) {
        v.setBackground(forma(tema.cristal, 0, 20));
        v.setClipToOutline(true);
    }

    LinearLayout fila(LinearLayout en, int arriba) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        en.addView(f, margen(LLENO, 0, arriba));
        return f;
    }

    TextView texto(LinearLayout en, String t, float sp, boolean fuerte, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (fuerte) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        en.addView(v, new LinearLayout.LayoutParams(LLENO, JUSTO));
        return v;
    }

    /** Título de las pantallas secundarias, con el botón de volver. */
    void tituloConVolver(String t) {
        LinearLayout f = fila(caja, 4);
        botonIcono(f, R.drawable.ic_atras, getString(R.string.volver), this::finish);
        LinearLayout col = new LinearLayout(this);
        col.setPadding(dp(14), 0, 0, 0);
        f.addView(col, margen(0, 1, 0));
        texto(col, t, 26, true, tema.texto).setAccessibilityHeading(true);
    }

    void seccion(String t) {
        TextView v = texto(caja, t, 17, true, tema.texto);
        v.setPadding(dp(4), dp(26), 0, 0);
        v.setAccessibilityHeading(true);
    }

    private ImageView imagen(int icono, int color, int lado, int relleno) {
        ImageView i = new ImageView(this);
        i.setImageResource(icono);
        i.setImageTintList(ColorStateList.valueOf(color));
        i.setPadding(dp(relleno), dp(relleno), dp(relleno), dp(relleno));
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(lado), dp(lado)));
        return i;
    }

    /** Fila con icono de color, título y detalle. */
    LinearLayout cabecera(LinearLayout en, int icono, int color, String titulo, String detalle) {
        LinearLayout f = fila(en, 0);
        ImageView i = imagen(icono, 0xFFFFFFFF, 44, 11);
        i.setBackground(forma(color, 0, 15));
        f.addView(i);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, dp(6), 0);
        f.addView(col, margen(0, 1, 0));
        texto(col, titulo, 16, true, tema.texto);
        if (detalle != null) texto(col, detalle, 13, false, tema.texto2);
        return f;
    }

    void botonIcono(LinearLayout en, int icono, String descripcion, Runnable r) {
        ImageView i = imagen(icono, tema.texto, 48, 13);
        i.setBackground(forma(tema.cristal, tema.borde, 17));
        i.setContentDescription(descripcion);
        i.setOnClickListener(v -> r.run());
        en.addView(i);
    }

    /** Botón con icono. En una fila se reparte el ancho. */
    void boton(LinearLayout en, int icono, String t, boolean principal, Runnable r) {
        boolean enFila = en.getOrientation() == LinearLayout.HORIZONTAL;
        int color = principal ? tema.sobreAcento : tema.texto;
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER);
        b.setMinimumHeight(dp(50));
        b.setPadding(dp(10), dp(8), dp(12), dp(8));
        b.setBackground(principal ? forma(tema.acento, 0, 19) : forma(tema.cristal, tema.borde, 19));
        if (icono != 0) b.addView(imagen(icono, color, 20, 0));
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(14.5f);
        v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setPadding(dp(8), 0, 0, 0);
        b.addView(v);
        b.setOnClickListener(x -> r.run());
        b.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo n) {
                super.onInitializeAccessibilityNodeInfo(h, n);
                n.setClassName("android.widget.Button");
            }
        });
        LinearLayout.LayoutParams l = margen(enFila ? 0 : LLENO, enFila ? 1 : 0, enFila ? 0 : 12);
        if (enFila && en.getChildCount() > 0) l.setMarginStart(dp(8));
        en.addView(b, l);
    }

    /** Barra inferior durante unos segundos, porque deslizar no pide confirmación. */
    void ofrecerDeshacer(String mensaje, Runnable deshacer) {
        quitarBarra();
        LinearLayout p = new LinearLayout(this);
        p.setGravity(Gravity.CENTER_VERTICAL);
        p.setPadding(dp(18), dp(8), dp(8), dp(8));
        p.setBackground(forma(tema.fondo & 0x00FFFFFF | 0xF2000000, tema.borde, 24));
        LinearLayout col = new LinearLayout(this);
        p.addView(col, margen(0, 1.2f, 0));
        texto(col, mensaje, 14.5f, false, tema.texto);
        boton(p, R.drawable.ic_deshacer, getString(R.string.deshacer), true, () -> { quitarBarra(); deshacer.run(); });
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(LLENO, JUSTO, Gravity.BOTTOM);
        int abajo = raiz.getRootWindowInsets().getInsets(WindowInsets.Type.systemBars()).bottom;
        l.setMargins(dp(18), 0, dp(18), abajo + dp(14));
        raiz.addView(p, l);
        p.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        barra = p;
        p.postDelayed(() -> { if (barra == p) quitarBarra(); }, 6000);
    }

    private void quitarBarra() {
        if (barra != null) raiz.removeView(barra);
        barra = null;
    }

    /** Verde, amarillo y rojo; más oscuros en los temas claros para que se lean. */
    private int colorSeccion(String nombre) {
        return switch (nombre) {
            case "Novedad", "New" -> tema.oscuro ? 0xFF5EE08A : 0xFF137A3A;
            case "Corregido", "Fixed" -> tema.oscuro ? 0xFFFFD54A : 0xFF7A5B00;
            case "Eliminado", "Removed" -> tema.oscuro ? 0xFFFF8A80 : 0xFFB3261E;
            default -> tema.texto2;
        };
    }

    /** Al abrir la app por primera vez tras actualizarla. */
    void contarNovedades() {
        if (ventana != null && ventana.isShowing()) return;
        List<Novedades.Seccion> l = Novedades.pendientes(this);
        if (l.isEmpty()) return;
        int version = Actualizador.instalada(this);
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(20), dp(20), dp(20), dp(18));
        p.setBackground(forma(tema.fondo & 0x00FFFFFF | 0xF0000000, tema.borde, 28));
        cabecera(p, R.drawable.ic_campana, tema.icono1, getString(R.string.novedades), "Aparcado " + Version.texto(version));
        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false); // quedaba pegada a las flechas
        s.addView(lista);
        p.addView(s, margen(LLENO, 1, 6)); // con peso: si no cabe, se encoge la lista y no el botón
        boolean varias = l.stream().flatMap(x -> x.cambios().stream()).mapToInt(Novedades.Cambio::version).distinct().count() > 1;
        for (Novedades.Seccion x : l) {
            int color = colorSeccion(x.nombre());
            plegable(lista, x.nombre(), x.cambios().size(), color, x == l.get(0), d -> tarjetas(d, x, color, varias), ver -> {});
        }
        boton(p, R.drawable.ic_ok, getString(R.string.entendido), true, () -> {
            ventana.dismiss();
            datos.versionVista(version);
        });
        flotar(p).setOnCancelListener(x -> datos.versionVista(version));
    }

    /** Sección que se abre y se cierra: título con contador y flecha. El contenido se crea la primera vez que se abre. */
    void plegable(LinearLayout en, String titulo, int cuantos, int color, boolean abierta,
            Consumer<LinearLayout> rellenar, Consumer<Boolean> alCambiar) {
        LinearLayout f = fila(en, 6);
        f.setMinimumHeight(dp(48));
        f.setPadding(dp(8), 0, dp(8), 0);
        f.setBackground(forma(0, 0, 14));
        texto(f, titulo, 16, true, color).setLayoutParams(new LinearLayout.LayoutParams(JUSTO, JUSTO));
        TextView numero = texto(f, String.valueOf(cuantos), 13, true, color);
        numero.setBackground(forma(suave(color), 0, 12));
        numero.setPadding(dp(10), dp(2), dp(10), dp(2));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(JUSTO, JUSTO);
        l.setMarginStart(dp(10));
        numero.setLayoutParams(l);
        f.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1)); // empuja la flecha a la derecha
        ImageView flecha = imagen(R.drawable.ic_flecha, tema.texto2, 24, 0);
        f.addView(flecha);
        f.setAccessibilityHeading(true);

        LinearLayout dentro = new LinearLayout(this);
        dentro.setOrientation(LinearLayout.VERTICAL);
        en.addView(dentro, margen(LLENO, 0, 0));
        Consumer<Boolean> poner = ver -> {
            if (ver && dentro.getChildCount() == 0) rellenar.accept(dentro);
            dentro.setVisibility(ver ? View.VISIBLE : View.GONE);
            flecha.setRotation(ver ? 180 : 0);
            f.setStateDescription(getString(ver ? R.string.abierta : R.string.cerrada));
        };
        poner.accept(abierta);
        f.setOnClickListener(v -> {
            boolean ver = dentro.getVisibility() != View.VISIBLE;
            poner.accept(ver);
            alCambiar.accept(ver);
        });
    }

    private static int suave(int color) { return color & 0x00FFFFFF | 0x26000000; }

    /** Una tarjeta por cambio, con su versión si hay varias. */
    private void tarjetas(LinearLayout tarjetas, Novedades.Seccion s, int color, boolean conVersion) {
        for (Novedades.Cambio c : s.cambios()) {
            LinearLayout t = fila(tarjetas, 8);
            t.setGravity(Gravity.TOP);
            t.setPadding(dp(12), dp(12), dp(12), dp(12));
            t.setBackground(forma(tema.cristal, tema.borde, 20));
            int icono = getResources().getIdentifier("ic_" + c.icono(), "drawable", getPackageName());
            ImageView i = imagen(icono == 0 ? R.drawable.ic_ok : icono, color, 42, 10);
            i.setBackground(forma(suave(color), 0, 14));
            t.addView(i);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(12), 0, 0, 0);
            t.addView(col, new LinearLayout.LayoutParams(0, JUSTO, 1));
            if (!c.titulo().isEmpty()) texto(col, c.titulo(), 15.5f, true, tema.texto);
            if (!c.detalle().isEmpty()) texto(col, c.detalle(), 14, false, c.titulo().isEmpty() ? tema.texto : tema.texto2);
            if (conVersion) texto(col, getString(R.string.version_n, Version.texto(c.version())), 12.5f, true, color).setPadding(0, dp(6), 0, 0);
        }
    }

    Dialog flotar(View contenido) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(contenido);
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setLayout(getResources().getDisplayMetrics().widthPixels - dp(36), JUSTO);
        w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        w.getAttributes().setBlurBehindRadius(dp(16));
        ventana = d;
        d.show();
        return d;
    }

    /** Ventana flotante: versión a la izquierda y botón de descarga a la derecha. */
    void ofrecerActualizacion() {
        int version = datos.versionNueva();
        if (!Actualizador.hayNueva(this) || version == versionDescartada || Actualizador.ocupado()
                || (ventana != null && ventana.isShowing())) return;
        LinearLayout p = new LinearLayout(this);
        p.setGravity(Gravity.CENTER_VERTICAL);
        p.setPadding(dp(20), dp(18), dp(16), dp(18));
        p.setBackground(forma(tema.fondo & 0x00FFFFFF | 0xE6000000, tema.borde, 28));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, dp(12), 0);
        p.addView(col, margen(0, 1, 0));
        texto(col, getString(R.string.hay_actualizacion), 17, true, tema.texto);
        texto(col, getString(R.string.version_n, Version.texto(version)), 15, false, tema.texto);
        TextView estado = texto(col, getString(R.string.pulsa_descargar), 13, false, tema.texto2);
        ImageView b = imagen(R.drawable.ic_descarga, tema.sobreAcento, 56, 15);
        b.setBackground(forma(tema.acento, 0, 19));
        b.setContentDescription(getString(R.string.descargar_version, Version.texto(version)));
        p.addView(b);

        Dialog d = flotar(p);
        View.OnClickListener descargar = v -> {
            if (!Actualizador.instalar(this, d::dismiss)) { d.dismiss(); return; }
            estado.setText(getString(R.string.descargando));
            b.setEnabled(false);
            b.setAlpha(0.5f);
            p.setEnabled(false);
        };
        b.setOnClickListener(descargar);
        p.setOnClickListener(descargar);
        d.setOnCancelListener(x -> versionDescartada = version);
    }

    // --- Utilidades comunes ---

    AlertDialog.Builder dialogo() {
        return new AlertDialog.Builder(this, tema.oscuro ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
    }

    boolean tiene(String permiso) { return checkSelfPermission(permiso) == PackageManager.PERMISSION_GRANTED; }
    void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    void abrir(Intent i) {
        try { startActivity(i); } catch (ActivityNotFoundException e) { aviso(getString(R.string.sin_app)); }
    }

    void elegirCoche() {
        if (!tiene(Manifest.permission.BLUETOOTH_CONNECT)) { aviso(getString(R.string.falta_bluetooth)); return; }
        List<BluetoothDevice> l = new ArrayList<>(
                getSystemService(BluetoothManager.class).getAdapter().getBondedDevices());
        if (l.isEmpty()) {
            aviso(getString(R.string.sin_dispositivos));
            return;
        }
        String[] nombres = new String[l.size()];
        for (int i = 0; i < nombres.length; i++) {
            String n = l.get(i).getAlias();
            nombres[i] = n != null ? n : l.get(i).getAddress();
        }
        dialogo().setTitle(getString(R.string.cual_radio))
                .setItems(nombres, (d, i) -> datos.elegirCoche(l.get(i).getAddress(), nombres[i])).show();
    }
}
