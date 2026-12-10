package com.example.myapplication;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

/**
 * Máscara de valor "estilo banco": a pessoa digita só os números e o campo se formata sozinho.
 * Digitar 1 2 3 4 5 6 vira 1.234,56. O "aoMudar" (opcional) roda depois de cada alteração.
 */
public class MascaraDinheiro implements TextWatcher {

    private final EditText campo;
    private final Runnable aoMudar;
    private boolean editando = false;

    public MascaraDinheiro(EditText campo) {
        this(campo, null);
    }

    public MascaraDinheiro(EditText campo, Runnable aoMudar) {
        this.campo = campo;
        this.aoMudar = aoMudar;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) { }

    @Override
    public void afterTextChanged(Editable s) {
        if (editando) return;
        String digitos = s.toString().replaceAll("\\D", "");
        if (digitos.length() > 12) digitos = digitos.substring(0, 12); // mesmo limite do Dinheiro
        String novo = digitos.isEmpty() ? "" : Dinheiro.paraMascara(Long.parseLong(digitos));
        if (!novo.equals(s.toString())) {
            editando = true;
            // setText (e não s.replace): o campo é "só números" e o filtro dele tiraria a vírgula e o ponto
            campo.setText(novo);
            campo.setSelection(campo.length());
            editando = false;
        }
        if (aoMudar != null) aoMudar.run();
    }
}
