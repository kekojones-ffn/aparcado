package com.kiko.aparcado;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Paleta de la app. El efecto cristal son paneles translúcidos sobre un fondo de manchas difuminadas. */
class Tema {
    static final String SISTEMA = "sistema";

    final String clave;
    final int nombre;
    final boolean oscuro;
    final int texto, texto2, fondo, mancha1, mancha2, mancha3, cristal, borde, acento, sobreAcento, icono1, icono2, icono3;

    private Tema(String clave, int nombre, boolean oscuro, long... c) {
        this.clave = clave; this.nombre = nombre; this.oscuro = oscuro;
        texto = (int) c[0]; texto2 = (int) c[1]; fondo = (int) c[2];
        mancha1 = (int) c[3]; mancha2 = (int) c[4]; mancha3 = (int) c[5];
        cristal = (int) c[6]; borde = (int) c[7]; acento = (int) c[8]; sobreAcento = (int) c[9];
        icono1 = (int) c[10]; icono2 = (int) c[11]; icono3 = (int) c[12];
    }

    static final Tema[] TODOS = {
        new Tema("aurora", R.string.tema_aurora, true, 0xFFFFFFFFL, 0xFFE8E7FAL, 0xFF17133AL, 0xFF5A34C4L, 0xFF086475L, 0xFF8A2466L,
                0x1FFFFFFFL, 0x3DFFFFFFL, 0xFFFFFFFFL, 0xFF2A1F6BL, 0xFF7650F5L, 0xFFC43B8EL, 0xFF0B8799L),
        new Tema("atardecer", R.string.tema_atardecer, false, 0xFF3B1730L, 0xFF562C43L, 0xFFFFE9DCL, 0xFFFF9A62L, 0xFFFF7FA5L, 0xFFFFC64DL,
                0x8CFFFFFFL, 0xD9FFFFFFL, 0xFFB82954L, 0xFFFFFFFFL, 0xFFD9466AL, 0xFFC25A12L, 0xFF8A4BB8L),
        new Tema("costa", R.string.tema_costa, false, 0xFF08303DL, 0xFF1B424EL, 0xFFE0F6F4L, 0xFF4FD0C4L, 0xFF84BEFFL, 0xFFB9E86BL,
                0x8CFFFFFFL, 0xE6FFFFFFL, 0xFF075E76L, 0xFFFFFFFFL, 0xFF0A7D8CL, 0xFFB85C10L, 0xFF3267C9L),
        new Tema("niebla", R.string.tema_niebla, false, 0xFF29303BL, 0xFF48505EL, 0xFFEEF0F4L, 0xFFC3CFE5L, 0xFFCFE0D6L, 0xFFE9D6DAL,
                0x99FFFFFFL, 0xD9FFFFFFL, 0xFF4F6282L, 0xFFFFFFFFL, 0xFF6B7FA3L, 0xFFA0776AL, 0xFF648876L),
        new Tema("pizarra", R.string.tema_pizarra, true, 0xFFE9ECF1L, 0xFFC8CED8L, 0xFF1C2026L, 0xFF3A4660L, 0xFF34483FL, 0xFF4B3B45L,
                0x14FFFFFFL, 0x24FFFFFFL, 0xFFB9C7E0L, 0xFF1F2733L, 0xFF5D7196L, 0xFF8E6A5CL, 0xFF587868L),
    };

    static Tema de(String clave) {
        for (Tema t : TODOS) if (t.clave.equals(clave)) return t;
        return TODOS[0];
    }

    static Tema actual(Context c) {
        String clave = new Datos(c).tema();
        if (!SISTEMA.equals(clave)) return de(clave);
        boolean noche = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        return de(noche ? "pizarra" : "niebla");
    }

    /** El widget cambia solo entre día y noche, así que necesita los dos temas a la vez. */
    static Tema delWidget(Context c, boolean noche) {
        String clave = new Datos(c).tema();
        return SISTEMA.equals(clave) ? de(noche ? "pizarra" : "niebla") : de(clave);
    }

    Drawable dibujoFondo() {
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

            @Override public void draw(Canvas c) {
                float an = getBounds().width(), al = getBounds().height();
                c.drawColor(fondo);
                mancha(c, mancha1, an * 0.95f, al * 0.06f, an * 0.80f);
                mancha(c, mancha2, 0, al * 0.45f, an * 0.75f);
                mancha(c, mancha3, an, al * 0.92f, an * 0.80f);
            }

            private void mancha(Canvas c, int color, float x, float y, float r) {
                if (r <= 0) return;
                p.setShader(new RadialGradient(x, y, r,
                        new int[]{color, color & 0x00FFFFFF | 0x99000000, color & 0x00FFFFFF},
                        new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, r, p);
            }

            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter f) {}
            @Override @Deprecated public int getOpacity() { return PixelFormat.OPAQUE; }
        };
    }

    int pulsacion() { return oscuro ? Color.argb(50, 255, 255, 255) : Color.argb(30, 0, 0, 0); }
}
