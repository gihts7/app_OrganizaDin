package com.example.myapplication;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Ajustes compartilhados de áreas seguras e microinterações visuais. */
public final class VisualHelper {
    private VisualHelper() {}

    public static void aplicarBarrasSistema(View raiz) {
        if (raiz == null) return;
        final int left = raiz.getPaddingLeft();
        final int top = raiz.getPaddingTop();
        final int right = raiz.getPaddingRight();
        final int bottom = raiz.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(left + barras.left, top + barras.top,
                    right + barras.right, bottom + barras.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(raiz);
    }

    public static void animarEntrada(View view, long atraso) {
        if (view == null) return;
        view.setAlpha(0f);
        view.setTranslationY(12f * view.getResources().getDisplayMetrics().density);
        view.animate().alpha(1f).translationY(0f).setStartDelay(atraso)
                .setDuration(320).setInterpolator(new DecelerateInterpolator()).start();
    }

    public static void instalarToque(View view) {
        if (view == null) return;
        if (view.isClickable()) {
            view.setOnTouchListener((v, event) -> {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.animate().scaleX(.975f).scaleY(.975f).setDuration(85).start();
                        break;
                    case MotionEvent.ACTION_CANCEL:
                    case MotionEvent.ACTION_UP:
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                        break;
                }
                return false;
            });
        }
        if (view instanceof ViewGroup) {
            ViewGroup grupo = (ViewGroup) view;
            for (int i = 0; i < grupo.getChildCount(); i++) instalarToque(grupo.getChildAt(i));
        }
    }

    public static void animarFilhos(ViewGroup grupo) {
        if (grupo == null) return;
        for (int i = 0; i < grupo.getChildCount(); i++)
            animarEntrada(grupo.getChildAt(i), Math.min(i, 5) * 55L);
    }
}
