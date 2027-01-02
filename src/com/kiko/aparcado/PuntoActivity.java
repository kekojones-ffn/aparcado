package com.kiko.aparcado;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.util.LruCache;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Mapa a pantalla completa para corregir dónde está el coche: se mueve el mapa bajo un marcador fijo. */
public class PuntoActivity extends Pantalla {
    private static final int TESELA = 256, ZOOM_MAX = 22, ZOOM_TESELAS = 19; // OpenStreetMap acaba en 19: más allá se amplía la imagen
    private Vista vista;
    private Sitio sitio;

    static Intent de(Context c, long id) { return new Intent(c, PuntoActivity.class).putExtra("id", id); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sitio = datos.buscar(getIntent().getLongExtra("id", 0));
        if (sitio == null) { finish(); return; }
        vista = new Vista(this);
        vista.zoom = b == null ? 18 : b.getInt("zoom");
        vista.centrar(b == null ? sitio.lat : b.getDouble("lat"), b == null ? sitio.lon : b.getDouble("lon"));

        FrameLayout raiz = new FrameLayout(this);
        raiz.addView(vista);
        LinearLayout abajo = new LinearLayout(this);
        abajo.setOrientation(LinearLayout.VERTICAL);
        abajo.setPadding(dp(16), dp(12), dp(16), dp(14));
        abajo.setBackground(forma(tema.fondo & 0x00FFFFFF | 0xF2000000, tema.borde, 26));
        texto(abajo, getString(R.string.punto_ayuda), 14.5f, false, tema.texto);
        LinearLayout z = fila(abajo, 10);
        boton(z, R.drawable.ic_menos, getString(R.string.alejar), false, () -> vista.cambiarZoom(-1));
        boton(z, R.drawable.ic_mas, getString(R.string.acercar), false, () -> vista.cambiarZoom(1));
        LinearLayout f = fila(abajo, 8);
        boton(f, R.drawable.ic_atras, getString(R.string.cancelar), false, this::finish);
        boton(f, R.drawable.ic_ok, getString(R.string.guardar), true, this::guardar);
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(LLENO, JUSTO, Gravity.BOTTOM);
        l.setMargins(dp(10), 0, dp(10), dp(10));
        raiz.addView(abajo, l);
        raiz.setOnApplyWindowInsetsListener((v, in) -> {
            l.bottomMargin = in.getInsets(WindowInsets.Type.systemBars()).bottom + dp(10);
            abajo.setLayoutParams(l);
            return WindowInsets.CONSUMED;
        });
        setContentView(raiz);
    }

    /** La pantalla no usa la lista con desplazamiento de las demás. */
    @Override void pintar() {}

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        if (vista == null) return;
        b.putInt("zoom", vista.zoom);
        b.putDouble("lat", vista.lat());
        b.putDouble("lon", vista.lon());
    }

    @Override protected void onDestroy() {
        if (vista != null) vista.red.shutdownNow();
        Mapa.recortarCache(this);
        super.onDestroy();
    }

    private void guardar() {
        Sitio n = datos.mover(sitio.id, vista.lat(), vista.lon());
        if (n != null) Avisos.refrescar(this, n);
        finish();
    }

    /** Solo pide las teselas que se ven, como exige OpenStreetMap, y usa la misma caché cifrada que el widget. */
    private class Vista extends View {
        int zoom;
        private double x, y; // centro, en píxeles del mundo a este nivel
        private float antesX, antesY, escala = 1;
        private final LruCache<String, Bitmap> teselas = new LruCache<>(48);
        private final Set<String> pedidas = new HashSet<>(), fallidas = new HashSet<>();
        final ExecutorService red = Executors.newFixedThreadPool(2);
        private final Paint pintura = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final ScaleGestureDetector pellizco;
        private final float ampliacion; // en pantallas densas la letra del mapa sería ilegible

        Vista(Context c) {
            super(c);
            ampliacion = Math.max(1, getResources().getDisplayMetrics().density * 0.6f);
            setContentDescription(getString(R.string.punto_ayuda));
            pellizco = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    escala *= d.getScaleFactor();
                    if (escala > 1.5f) { escala = 1; cambiarZoom(1); }
                    else if (escala < 0.67f) { escala = 1; cambiarZoom(-1); }
                    return true;
                }
            });
        }

        void centrar(double lat, double lon) {
            x = Mapa.pixelX(lon, zoom);
            y = Mapa.pixelY(lat, zoom);
        }

        double lat() { return Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * y / ((1 << zoom) * (double) TESELA))))); }

        double lon() { return x / ((1 << zoom) * (double) TESELA) * 360 - 180; }

        private int nivel() { return Math.min(zoom, ZOOM_TESELAS); }

        void cambiarZoom(int paso) {
            int nuevo = Math.max(Mapa.ZOOM_MIN, Math.min(ZOOM_MAX, zoom + paso));
            double f = Math.pow(2, nuevo - zoom);
            x *= f;
            y *= f;
            zoom = nuevo;
            fallidas.clear();
            invalidate();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            pellizco.onTouchEvent(e);
            // La media de los dedos, sin contar el que se está levantando: así no hay saltos.
            int fuera = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1;
            float mx = 0, my = 0;
            int n = 0;
            for (int i = 0; i < e.getPointerCount(); i++) {
                if (i == fuera) continue;
                mx += e.getX(i);
                my += e.getY(i);
                n++;
            }
            mx /= n;
            my /= n;
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                x -= (mx - antesX) / ampliacion;
                y -= (my - antesY) / ampliacion;
                invalidate();
            } else if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                fallidas.clear(); // reintenta al volver a tocar
                invalidate();
            }
            antesX = mx;
            antesY = my;
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xFFF2EFE9);
            float cx = getWidth() / 2f, cy = getHeight() * 0.4f; // abajo va el panel
            c.save();
            c.translate(cx, cy);
            c.scale(ampliacion, ampliacion);
            int nivel = nivel(), n = 1 << nivel;
            double lado = TESELA * Math.pow(2, zoom - nivel);
            long desdeX = (long) Math.floor((x - cx / ampliacion) / lado), hastaX = (long) Math.floor((x + (getWidth() - cx) / ampliacion) / lado);
            long desdeY = (long) Math.floor((y - cy / ampliacion) / lado), hastaY = (long) Math.floor((y + (getHeight() - cy) / ampliacion) / lado);
            for (long ty = Math.max(0, desdeY); ty <= Math.min(n - 1, hastaY); ty++) {
                for (long tx = desdeX; tx <= hastaX; tx++) {
                    Bitmap b = tesela(nivel, Math.floorMod(tx, n), ty);
                    if (b == null) continue;
                    double izq = tx * lado - x, arr = ty * lado - y;
                    Rect r = new Rect((int) Math.round(izq), (int) Math.round(arr), (int) Math.round(izq + lado), (int) Math.round(arr + lado));
                    c.drawBitmap(b, null, r, pintura);
                }
            }
            c.restore();

            // La punta del marcador señala el centro.
            Drawable m = getDrawable(R.drawable.ic_lugar).mutate();
            int alto = dp(52), punta = alto * 21 / 24;
            m.setBounds((int) cx - alto / 2, (int) cy - punta, (int) cx + alto / 2, (int) cy - punta + alto);
            m.setTint(tema.icono2);
            m.draw(c);
            pintura.setColor(tema.icono2);
            c.drawCircle(cx, cy, dp(3), pintura);

            // Atribución obligatoria de OpenStreetMap.
            pintura.setTextSize(dp(12));
            String credito = "© OpenStreetMap";
            float ancho = pintura.measureText(credito), arriba = dp(40);
            pintura.setColor(0xCCFFFFFF);
            c.drawRect(getWidth() - ancho - dp(12), arriba, getWidth(), arriba + dp(20), pintura);
            pintura.setColor(0xFF222222);
            c.drawText(credito, getWidth() - ancho - dp(6), arriba + dp(14), pintura);
        }

        private Bitmap tesela(int z, long tx, long ty) {
            String clave = z + "/" + tx + "/" + ty;
            Bitmap b = teselas.get(clave);
            if (b != null || fallidas.contains(clave) || !pedidas.add(clave)) return b;
            Context app = getApplicationContext();
            red.execute(() -> {
                Bitmap nueva = null;
                // Lo que ya no se ve no se pide: se habrá cambiado de nivel.
                if (z == nivel()) try {
                    nueva = Mapa.tesela(app, z, tx, ty);
                } catch (IOException | RuntimeException e) {
                    Log.w("Aparcado", "No se pudo cargar el mapa", e);
                }
                Bitmap r = nueva;
                post(() -> {
                    pedidas.remove(clave);
                    if (r != null) teselas.put(clave, r);
                    else if (z == nivel()) fallidas.add(clave);
                    invalidate();
                });
            });
            return null;
        }
    }
}
