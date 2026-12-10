package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private EditText campoSenha;
    private TextView erroSenha, criarSenha;
    private boolean entrou = false; // true depois de abrir a tela dos 3 cards (ao voltar, bloqueia de novo)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.inicio);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        VisualHelper.instalarToque(findViewById(R.id.main));
        campoSenha = findViewById(R.id.edtSenhaEntrada);
        erroSenha = findViewById(R.id.txtErroSenha);
        criarSenha = findViewById(R.id.btnCriarSenha);

        Button comecar = findViewById(R.id.button);
        comecar.setOnClickListener(v -> tentarEntrar());
        campoSenha.setOnEditorActionListener((v, acao, evento) -> {
            if (acao == EditorInfo.IME_ACTION_DONE) {
                tentarEntrar();
                return true;
            }
            return false;
        });
        criarSenha.setOnClickListener(v -> SenhaDialogs.criar(this, this::atualizarSenha));

        // só anima quando a tela abre de verdade (não ao trocar o tema, que recria a tela)
        if (savedInstanceState == null) {
            animarEntrada(findViewById(R.id.imgLogo), findViewById(R.id.blocoTitulo),
                    findViewById(R.id.txtLema), comecar);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (entrou) {          // voltou da tela dos 3 cards: pede a senha de novo
            entrou = false;
            Senha.bloquear();
        }
        atualizarSenha();
    }

    /** Com senha salva: mostra o campo. Sem senha: mostra a opção discreta de criar. */
    private void atualizarSenha() {
        boolean tem = Senha.tem(this);
        campoSenha.setVisibility(tem ? View.VISIBLE : View.GONE);
        criarSenha.setVisibility(tem ? View.GONE : View.VISIBLE);
        erroSenha.setVisibility(View.GONE);
    }

    private void tentarEntrar() {
        if (Senha.tem(this)) {
            if (!Senha.verificar(this, campoSenha.getText().toString())) {
                erroSenha.setVisibility(View.VISIBLE);   // aviso de senha incorreta
                campoSenha.setText("");
                return;
            }
        }
        Senha.liberar();
        campoSenha.setText("");
        erroSenha.setVisibility(View.GONE);
        entrou = true;
        startActivity(new Intent(this, VisaoGeralActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    /** Cada elemento aparece com fade e sobe um pouco, um depois do outro. */
    private void animarEntrada(View... ordem) {
        float desloc = 24 * getResources().getDisplayMetrics().density;
        for (int i = 0; i < ordem.length; i++) {
            View v = ordem[i];
            v.setAlpha(0f);
            v.setTranslationY(desloc);
            v.setScaleX(0.92f);
            v.setScaleY(0.92f);
            v.animate()
                    .alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setStartDelay(150L * i)
                    .setDuration(500)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }
}
