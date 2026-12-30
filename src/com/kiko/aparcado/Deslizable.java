package com.kiko.aparcado;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/** Al deslizar su contenido a la derecha descubre un fondo rojo con una papelera y, si se llega al límite, lo elimina. */
class Deslizable extends FrameLayout {
    private static final int ROJO = 0xFFD32F3C;
    private static final float LIMITE = 0.4f; // parte del ancho a partir de la cual se elimina

    private final Paint rojo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable papelera;
    private final View contenido;
    private final Runnable alEliminar;
    private final float densidad;
    private final int umbral;
    private float x0, y0, avance;
    private boolean arrastrando, pasado, eliminado;
    private VelocityTracker velocidad;

    Deslizable(Context c, View contenido, Runnable alEliminar) {
        super(c);
        this.contenido = contenido;
        this.alEliminar = alEliminar;
        densidad = getResources().getDisplayMetrics().density;
        umbral = ViewConfiguration.get(c).getScaledTouchSlop();
        rojo.setColor(ROJO);
        papelera = c.getDrawable(R.drawable.ic_borrar).mutate();
        setWillNotDraw(false);
        addView(contenido, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    /** Solo pinta la zona descubierta: el panel es translúcido y el rojo se vería a través. */
    @Override protected void onDraw(Canvas c) {
        float ancho = Math.min(avance - 6 * densidad, getWidth());
        if (ancho <= 0) return;
        float radio = Math.min(26 * densidad, ancho / 2);
        c.drawRoundRect(0, 0, ancho, getHeight(), radio, radio, rojo);
        int lado = Math.round(26 * densidad);
        float hueco = lado + 20 * densidad;
        if (ancho < hueco) return;
        int x = Math.round(Math.min(ancho / 2, 44 * densidad)) - lado / 2, y = (getHeight() - lado) / 2;
        papelera.setBounds(x, y, x + lado, y + lado);
        papelera.setAlpha(Math.round(255 * Math.min(1, (ancho - hueco) / (24 * densidad))));
        papelera.draw(c);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (eliminado) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            empezar(e);
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            seguir(e);
        }
        return arrastrando;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (eliminado) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> empezar(e);
            case MotionEvent.ACTION_MOVE -> seguir(e);
            case MotionEvent.ACTION_UP -> soltar(false);
            case MotionEvent.ACTION_CANCEL -> soltar(true);
            default -> { }
        }
        return true;
    }

    private void empezar(MotionEvent e) {
        x0 = e.getRawX();
        y0 = e.getRawY();
        arrastrando = false;
        pasado = false;
        if (velocidad != null) velocidad.recycle();
        velocidad = VelocityTracker.obtain();
        velocidad.addMovement(e);
    }

    private void seguir(MotionEvent e) {
        if (velocidad == null) return;
        velocidad.addMovement(e);
        float dx = e.getRawX() - x0, dy = e.getRawY() - y0;
        if (!arrastrando && dx > umbral && dx > 1.5f * Math.abs(dy)) {
            arrastrando = true;
            x0 += umbral; // sin salto al empezar
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (!arrastrando) return;
        mover(Math.max(0, e.getRawX() - x0));
        boolean ahora = avance > getWidth() * LIMITE;
        if (ahora && !pasado) performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        pasado = ahora;
    }

    private void soltar(boolean cancelado) {
        float v = 0;
        if (velocidad != null) {
            velocidad.computeCurrentVelocity(1000);
            v = velocidad.getXVelocity();
            velocidad.recycle();
            velocidad = null;
        }
        if (!arrastrando) return;
        arrastrando = false;
        boolean rapido = v > 1200 * densidad && avance > getWidth() * 0.15f;
        eliminado = !cancelado && v > -300 * densidad && (pasado || rapido);
        android.animation.ValueAnimator a = android.animation.ValueAnimator
                .ofFloat(avance, eliminado ? getWidth() + 6 * densidad : 0);
        a.setDuration(200);
        a.addUpdateListener(x -> mover((float) x.getAnimatedValue()));
        a.start();
        // Aparte de la animación: también debe ocurrir si el móvil las tiene desactivadas.
        if (eliminado) postDelayed(alEliminar, 220);
    }

    private void mover(float x) {
        avance = x;
        contenido.setTranslationX(x);
        invalidate();
    }
}
