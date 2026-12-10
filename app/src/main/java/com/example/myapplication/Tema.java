package com.example.myapplication;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;

/** Tema do app: 0 = seguir o sistema, 1 = claro, 2 = escuro (a escolha fica salva). */
public final class Tema {

    private static final String PREFS = "organiza_din_config", KEY = "tema";

    private Tema() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void aplicar(Context c) {
        int modo;
        switch (prefs(c).getInt(KEY, 0)) {
            case 1:
                modo = AppCompatDelegate.MODE_NIGHT_NO;
                break;
            case 2:
                modo = AppCompatDelegate.MODE_NIGHT_YES;
                break;
            default:
                modo = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
        AppCompatDelegate.setDefaultNightMode(modo);
    }

    public static void escolher(Activity a) {
        String[] opcoes = {"Seguir o sistema", "Claro", "Escuro"};
        new AlertDialog.Builder(a)
                .setTitle("Tema")
                .setSingleChoiceItems(opcoes, prefs(a).getInt(KEY, 0), (d, qual) -> {
                    prefs(a).edit().putInt(KEY, qual).apply();
                    d.dismiss();
                    aplicar(a); // o Android refaz as telas já com o novo tema
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /** Adaptador de Spinner com as cores do tema (claro ou escuro). */
    public static ArrayAdapter<String> adaptador(Context ctx, String[] itens) {
        final float d = ctx.getResources().getDisplayMetrics().density;
        return new ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, itens) {
            @Override
            public View getView(int pos, View v, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, v, parent);
                t.setTextColor(ctx.getColor(R.color.texto));
                t.setTextSize(12);
                t.setPadding((int) (8 * d), 0, 0, 0);
                return t;
            }

            @Override
            public View getDropDownView(int pos, View v, ViewGroup parent) {
                TextView t = (TextView) super.getDropDownView(pos, v, parent);
                t.setTextColor(ctx.getColor(R.color.texto));
                t.setTextSize(13);
                t.setBackgroundColor(ctx.getColor(R.color.bg_cartao));
                t.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
                return t;
            }
        };
    }
}
