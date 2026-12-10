package com.example.myapplication;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;

/** Tela logo depois da entrada: saldo bancário, saldo de dinheiro físico e patrimônio total. */
public class VisaoGeralActivity extends AppCompatActivity {

    private TextView banco, dinheiro, patrimonio, chipSenha;
    private TextView notaBanco, notaDinheiro, notaPatrimonio;

    // Android 13+: pede a permissão de notificação (uma vez). Se recusar, o app segue normal, só sem lembretes.
    private final ActivityResultLauncher<String> pedirNotificacao =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> Lembretes.agendar(this));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.visao_geral);
        VisualHelper.aplicarBarrasSistema(findViewById(R.id.main));
        VisualHelper.instalarToque(findViewById(R.id.main));

        banco = findViewById(R.id.txtVisaoBanco);
        dinheiro = findViewById(R.id.txtVisaoDinheiro);
        patrimonio = findViewById(R.id.txtVisaoPatrimonio);
        notaBanco = findViewById(R.id.txtVisaoBancoInicial);
        notaDinheiro = findViewById(R.id.txtVisaoDinheiroInicial);
        notaPatrimonio = findViewById(R.id.txtVisaoPatrimonioInicial);

        findViewById(R.id.btnVoltarVisao).setOnClickListener(v -> finish());
        findViewById(R.id.btnTemaVisao).setOnClickListener(v -> Tema.escolher(this));
        findViewById(R.id.btnSaldoInicialVisao).setOnClickListener(v -> SaldoInicialDialog.abrir(this, this::atualizar));
        chipSenha = findViewById(R.id.btnSenhaVisao);
        chipSenha.setOnClickListener(v -> SenhaDialogs.menu(this, this::atualizarChipSenha));
        findViewById(R.id.cardBanco).setOnClickListener(v -> abrir(Locais.BANCO));
        findViewById(R.id.cardDinheiro).setOnClickListener(v -> abrir(Locais.DINHEIRO));
        // "Patrimônio total" continua só informativo: o toque apenas abre o histórico (leitura)
        findViewById(R.id.cardPatrimonio).setOnClickListener(v -> {
            startActivity(new Intent(this, HistoricoPatrimonioActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });
        findViewById(R.id.btnTransferir).setOnClickListener(v -> {
            startActivity(new Intent(this, TransferenciaActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !Lembretes.jaPediuPermissao(this)) {
            Lembretes.marcarPermissaoPedida(this);
            pedirNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS);
        }

        ViewGroup conteudo = findViewById(R.id.conteudoVisao);
        if (conteudo != null) VisualHelper.animarFilhos(conteudo);
    }

    @Override
    protected void onResume() {
        super.onResume();
        HistoricoPatrimonio.verificar(this); // registra o fechamento do mês, se for o caso (sem duplicar)
        Lembretes.agendar(this);             // reagenda o próximo lembrete
        atualizarChipSenha();
        atualizar();
    }

    private void atualizarChipSenha() {
        chipSenha.setText(Senha.tem(this) ? "Alterar senha" : "Senha");
    }

    private void abrir(String modo) {
        Intent in = new Intent(this, MainActivity2.class);
        in.putExtra("modo", modo);
        startActivity(in);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    /** Os saldos são sempre calculados na hora, a partir das planilhas (nada é guardado à parte). */
    private void atualizar() {
        JSONArray todas = PlanilhaStorage.listar(this);
        // saldo de cada área = planilhas + saldo inicial informado manualmente
        long b = Locais.saldoTotal(this, todas, Locais.BANCO), d = Locais.saldoTotal(this, todas, Locais.DINHEIRO);
        mostrar(banco, b);
        mostrar(dinheiro, d);
        mostrar(patrimonio, b + d);

        long ib = SaldoInicial.banco(this), id = SaldoInicial.dinheiro(this);
        nota(notaBanco, ib);
        nota(notaDinheiro, id);
        nota(notaPatrimonio, ib + id);
    }

    /** Deixa claro quanto do saldo é o saldo inicial informado manualmente. */
    private void nota(TextView v, long inicial) {
        v.setVisibility(inicial != 0 ? View.VISIBLE : View.GONE);
        v.setText("Inclui saldo inicial de " + Dinheiro.formatar(inicial));
    }

    private void mostrar(TextView v, long centavos) {
        v.setText(Dinheiro.formatar(centavos));
        v.setTextColor(getColor(centavos < 0 ? R.color.vermelho : R.color.destaque));
    }
}
