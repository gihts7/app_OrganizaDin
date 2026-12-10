package com.example.myapplication;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

/** Histórico mensal do patrimônio total (somente leitura) e exportação em PDF. */
public class HistoricoPatrimonioActivity extends AppCompatActivity {

    private LinearLayout lista;
    private View card;
    private TextView vazio, nota;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.historico_patrimonio);
        VisualHelper.aplicarBarrasSistema(findViewById(R.id.rootHistorico));
        VisualHelper.instalarToque(findViewById(R.id.rootHistorico));

        lista = findViewById(R.id.listaHistorico);
        card = findViewById(R.id.cardHistorico);
        vazio = findViewById(R.id.txtVazioHistorico);
        nota = findViewById(R.id.txtNotaHistorico);

        findViewById(R.id.btnVoltarHistorico).setOnClickListener(v -> finish());
        findViewById(R.id.btnExportarHistorico).setOnClickListener(v -> exportar());

        ViewGroup conteudo = findViewById(R.id.conteudoHistorico);
        if (conteudo != null) VisualHelper.animarFilhos(conteudo);
    }

    @Override
    protected void onResume() {
        super.onResume();
        HistoricoPatrimonio.verificar(this); // garante o registro mesmo se chegou direto aqui
        Lembretes.agendar(this);
        mostrar();
    }

    private void exportar() {
        List<HistoricoPatrimonio.Registro> registros = HistoricoPatrimonio.listar(this);
        if (registros.isEmpty()) {
            Toast.makeText(this, "Ainda não há registros para exportar.", Toast.LENGTH_SHORT).show();
            return;
        }
        RelatorioPdf.gerarHistoricoEMostrar(this, registros);
    }

    /** Linhas simples: mês e patrimônio total na primeira linha, banco e dinheiro na segunda. */
    private void mostrar() {
        List<HistoricoPatrimonio.Registro> registros = HistoricoPatrimonio.listar(this);
        lista.removeAllViews();
        boolean semRegistros = registros.isEmpty();
        card.setVisibility(semRegistros ? View.GONE : View.VISIBLE);
        vazio.setVisibility(semRegistros ? View.VISIBLE : View.GONE);

        boolean aproximado = false;
        for (int i = 0; i < registros.size(); i++) {
            HistoricoPatrimonio.Registro r = registros.get(i);
            aproximado |= r.aproximado;

            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.VERTICAL);
            linha.setPadding(0, dp(10), 0, dp(10));

            LinearLayout topo = new LinearLayout(this);
            topo.setGravity(Gravity.CENTER_VERTICAL);

            TextView mes = new TextView(this);
            mes.setText(r.rotulo() + (r.aproximado ? " *" : ""));
            mes.setTextColor(getColor(R.color.texto));
            mes.setTextSize(14);
            mes.setTypeface(null, 1);
            topo.addView(mes, new LinearLayout.LayoutParams(0, -2, 1));

            TextView total = new TextView(this);
            total.setText(Dinheiro.formatar(r.patrimonio));
            total.setTextColor(getColor(r.patrimonio < 0 ? R.color.vermelho : R.color.destaque));
            total.setTextSize(14);
            total.setTypeface(null, 1);
            topo.addView(total);
            linha.addView(topo);

            TextView detalhe = new TextView(this);
            detalhe.setText("Banco " + Dinheiro.formatar(r.banco) + "  •  Dinheiro " + Dinheiro.formatar(r.dinheiro));
            detalhe.setTextColor(getColor(R.color.texto_suave));
            detalhe.setTextSize(11);
            linha.addView(detalhe);
            if (r.temSaldoInicial()) {   // deixa claro o que foi informado manualmente
                TextView inicial = new TextView(this);
                inicial.setText("Inclui saldo inicial (manual): Banco " + Dinheiro.formatar(r.inicialBanco)
                        + "  •  Dinheiro " + Dinheiro.formatar(r.inicialDinheiro));
                inicial.setTextColor(getColor(R.color.texto_suave));
                inicial.setTextSize(10);
                linha.addView(inicial);
            }

            lista.addView(linha);
            if (i < registros.size() - 1) {
                View divisor = new View(this);
                divisor.setBackgroundColor(getColor(R.color.borda));
                lista.addView(divisor, new LinearLayout.LayoutParams(-1, dp(1)));
            }
        }
        nota.setVisibility(aproximado ? View.VISIBLE : View.GONE);
        nota.setText(HistoricoPatrimonio.NOTA_APROXIMADO);
    }

    private int dp(int n) {
        return (int) (n * getResources().getDisplayMetrics().density + .5f);
    }
}
