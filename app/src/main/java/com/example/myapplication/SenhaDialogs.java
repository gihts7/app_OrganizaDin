package com.example.myapplication;

import android.app.Activity;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

/** Diálogos de senha (criar, alterar, remover), com os mesmos campos dos outros diálogos do app. */
public final class SenhaDialogs {

    private SenhaDialogs() { }

    /** Faz a validação e a ação. Devolve a mensagem de erro, ou null se deu certo (aí o diálogo fecha). */
    private interface Acao {
        String executar(String[] valores);
    }

    /** Sem senha: abre "criar". Com senha: pergunta se quer alterar ou remover. */
    public static void menu(Activity a, Runnable aoConcluir) {
        if (!Senha.tem(a)) {
            criar(a, aoConcluir);
            return;
        }
        new AlertDialog.Builder(a)
                .setTitle("Senha")
                .setItems(new String[]{"Alterar senha", "Remover senha"}, (d, qual) -> {
                    if (qual == 0) alterar(a, aoConcluir);
                    else remover(a, aoConcluir);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    public static void criar(Activity a, Runnable aoConcluir) {
        dialogo(a, "Criar senha",
                "Atenção: não há recuperação de senha. Se esquecer, só será possível entrar limpando os dados do app, o que apaga tudo.",
                new String[]{"Nova senha", "Confirmar nova senha"}, "Salvar",
                v -> {
                    String erro = validarNova(v[0], v[1]);
                    if (erro != null) return erro;
                    Senha.definir(a, v[0]);
                    return null;
                }, aoConcluir);
    }

    private static void alterar(Activity a, Runnable aoConcluir) {
        dialogo(a, "Alterar senha", null,
                new String[]{"Senha atual", "Nova senha", "Confirmar nova senha"}, "Salvar",
                v -> {
                    if (!Senha.verificar(a, v[0])) return "Senha atual incorreta.";
                    String erro = validarNova(v[1], v[2]);
                    if (erro != null) return erro;
                    Senha.definir(a, v[1]);
                    return null;
                }, aoConcluir);
    }

    private static void remover(Activity a, Runnable aoConcluir) {
        dialogo(a, "Remover senha", "O app passa a abrir sem senha.",
                new String[]{"Senha atual"}, "Remover",
                v -> {
                    if (!Senha.verificar(a, v[0])) return "Senha atual incorreta.";
                    Senha.remover(a);
                    return null;
                }, aoConcluir);
    }

    private static String validarNova(String nova, String confirmar) {
        if (nova.length() < Senha.MINIMO) return "Use pelo menos " + Senha.MINIMO + " caracteres.";
        if (!nova.equals(confirmar)) return "As senhas não conferem.";
        return null;
    }

    // ---------------------------------------------------------------- montagem do diálogo

    private static void dialogo(Activity a, String titulo, String aviso, String[] dicas, String botao,
                                Acao acao, Runnable aoConcluir) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 8), dp(a, 18), 0);

        if (aviso != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(a, 10);
            box.addView(texto(a, aviso, R.color.texto_suave), lp);
        }
        EditText[] campos = new EditText[dicas.length];
        for (int i = 0; i < dicas.length; i++) {
            campos[i] = campo(a, dicas[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(a, 46));
            lp.bottomMargin = dp(a, 8);
            box.addView(campos[i], lp);
        }
        TextView erro = texto(a, "", R.color.vermelho);
        erro.setVisibility(View.GONE);
        box.addView(erro);

        AlertDialog dialogo = new AlertDialog.Builder(a)
                .setTitle(titulo)
                .setView(box)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(botao, null)   // o clique é tratado abaixo para o diálogo não fechar com erro
                .create();
        dialogo.show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String[] valores = new String[campos.length];
            for (int i = 0; i < campos.length; i++) valores[i] = campos[i].getText().toString();
            String msg = acao.executar(valores);
            if (msg != null) {
                erro.setText(msg);
                erro.setVisibility(View.VISIBLE);
                return;
            }
            dialogo.dismiss();
            if (aoConcluir != null) aoConcluir.run();
        });
    }

    private static EditText campo(Activity a, String dica) {
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setHint(dica);
        e.setTextSize(13);
        e.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), dp(a, 8));
        e.setBackgroundResource(R.drawable.bg_campo);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return e;
    }

    private static TextView texto(Activity a, String t, int cor) {
        TextView v = new TextView(a);
        v.setText(t);
        v.setTextSize(12);
        v.setTextColor(a.getColor(cor));
        return v;
    }

    private static int dp(Activity a, int n) {
        return (int) (n * a.getResources().getDisplayMetrics().density + .5f);
    }
}
