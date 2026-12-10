package com.example.myapplication;

import android.app.Activity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

/** Informar ou editar o saldo inicial do banco e do dinheiro físico (mesmos campos dos outros diálogos). */
public final class SaldoInicialDialog {

    private SaldoInicialDialog() { }

    public static void abrir(Activity a, Runnable aoConcluir) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 8), dp(a, 18), 0);

        box.addView(texto(a, "Informe com quanto você começa em cada saldo. Esses valores entram no saldo, "
                + "mas não são lançamentos e não mudam as suas planilhas.", R.color.texto_suave, 12, false), margem(a, 12));

        EditText banco = campo(a, "0,00", SaldoInicial.banco(a));
        EditText dinheiro = campo(a, "0,00", SaldoInicial.dinheiro(a));
        box.addView(texto(a, "Saldo inicial do banco (R$)", R.color.texto, 12, true), margem(a, 4));
        box.addView(banco, new LinearLayout.LayoutParams(-1, dp(a, 46)));
        box.addView(texto(a, "Saldo inicial do dinheiro físico (R$)", R.color.texto, 12, true), margem(a, 4, 12));
        box.addView(dinheiro, new LinearLayout.LayoutParams(-1, dp(a, 46)));

        TextView erro = texto(a, "", R.color.vermelho, 12, false);
        erro.setVisibility(View.GONE);
        box.addView(erro, margem(a, 8));

        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle("Saldo inicial")
                .setView(box)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null)   // o clique é tratado abaixo para o diálogo não fechar com erro
                .create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            try {
                long b = valor(banco), din = valor(dinheiro);
                SaldoInicial.definir(a, b, din);
            } catch (Exception e) {
                erro.setText("Informe valores válidos. Ex.: 1.500,00");
                erro.setVisibility(View.VISIBLE);
                return;
            }
            d.dismiss();
            if (aoConcluir != null) aoConcluir.run();
        });
    }

    /** Campo vazio vale zero. */
    private static long valor(EditText e) {
        String t = e.getText().toString().trim();
        return t.isEmpty() ? 0 : Dinheiro.parse(t);
    }

    private static EditText campo(Activity a, String dica, long atual) {
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setHint(dica);
        e.setTextSize(13);
        e.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), dp(a, 8));
        e.setBackgroundResource(R.drawable.bg_campo);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.addTextChangedListener(new MascaraDinheiro(e));
        if (atual > 0) e.setText(Dinheiro.paraCampo(atual));
        return e;
    }

    private static TextView texto(Activity a, String t, int cor, int sp, boolean negrito) {
        TextView v = new TextView(a);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(a.getColor(cor));
        if (negrito) v.setTypeface(null, 1);
        return v;
    }

    private static LinearLayout.LayoutParams margem(Activity a, int baixo) {
        return margem(a, baixo, 0);
    }

    private static LinearLayout.LayoutParams margem(Activity a, int baixo, int cima) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, baixo);
        lp.topMargin = dp(a, cima);
        return lp;
    }

    private static int dp(Activity a, int n) {
        return (int) (n * a.getResources().getDisplayMetrics().density + .5f);
    }
}
