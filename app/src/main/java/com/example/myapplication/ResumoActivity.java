package com.example.myapplication;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.EdgeToEdge;
import android.view.ViewGroup;

import org.json.JSONArray;

/** Resumo geral (todas as planilhas) e estatísticas. */
public class ResumoActivity extends AppCompatActivity {

    private TextView saldo, ganhos, pagos, pendentes, aReceber, previsto, qtd;
    private View rowPendentes, rowAReceber, rowPrevisto;
    private TextView sobra, sobraSub, media, maiorGasto, maiorGastoSub, maiorGanho, maiorGanhoSub;
    private PizzaView pizza;
    private BarrasView barras;
    private String modo = Locais.BANCO;
    private TextView transf;
    private View rowTransf;

    // filtros (só na área bancária)
    private int periodoSel = Estatisticas.Filtro.TODOS;
    private String categoriaSel = null;
    private TextView[] chips;
    private TextView rotuloSaldo, notaInicial, catTop, catTopSub;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.resumo_geral);
        modo = Locais.DINHEIRO.equals(getIntent().getStringExtra("modo")) ? Locais.DINHEIRO : Locais.BANCO;
        VisualHelper.aplicarBarrasSistema(findViewById(R.id.rootResumo));
        VisualHelper.instalarToque(findViewById(R.id.rootResumo));

        saldo = findViewById(R.id.txtRSaldo);
        ganhos = findViewById(R.id.txtRGanhos);
        pagos = findViewById(R.id.txtRPagos);
        pendentes = findViewById(R.id.txtRPendentes);
        aReceber = findViewById(R.id.txtRAReceber);
        previsto = findViewById(R.id.txtRPrevisto);
        qtd = findViewById(R.id.txtRQtd);
        rowPendentes = findViewById(R.id.rowRPendentes);
        rowAReceber = findViewById(R.id.rowRAReceber);
        rowPrevisto = findViewById(R.id.rowRPrevisto);
        sobra = findViewById(R.id.txtESobra);
        sobraSub = findViewById(R.id.txtESobraSub);
        media = findViewById(R.id.txtEMedia);
        maiorGasto = findViewById(R.id.txtEMaiorGasto);
        maiorGastoSub = findViewById(R.id.txtEMaiorGastoSub);
        maiorGanho = findViewById(R.id.txtEMaiorGanho);
        maiorGanhoSub = findViewById(R.id.txtEMaiorGanhoSub);
        pizza = findViewById(R.id.pizzaResumo);
        barras = findViewById(R.id.barrasResumo);
        transf = findViewById(R.id.txtRTransf);
        rowTransf = findViewById(R.id.rowRTransf);

        rotuloSaldo = findViewById(R.id.txtRSaldoRotulo);
        notaInicial = findViewById(R.id.txtRInicial);
        catTop = findViewById(R.id.txtECatTop);
        catTopSub = findViewById(R.id.txtECatTopSub);

        if (Locais.DINHEIRO.equals(modo)) {
            // dinheiro físico é um saldo contínuo: não tem meses, filtros nem destaque de categoria
            ((TextView) findViewById(R.id.txtTituloResumo)).setText("Resumo do dinheiro físico");
            findViewById(R.id.cardMeses).setVisibility(View.GONE);
            findViewById(R.id.blocoFiltros).setVisibility(View.GONE);
            findViewById(R.id.cardCatTop).setVisibility(View.GONE);
        } else {
            prepararFiltros();
        }

        findViewById(R.id.btnVoltarResumo).setOnClickListener(v -> finish());
        ViewGroup conteudo = findViewById(R.id.conteudoResumo);
        if (conteudo != null) VisualHelper.animarFilhos(conteudo);
    }

    /** Opções do filtro de categoria: todas + as categorias de ganhos e de gastos (sem repetir "Outros"). */
    private static String[] opcoesCategoria() {
        java.util.List<String> l = new java.util.ArrayList<>();
        l.add("Todas as categorias");
        for (String c : Categorias.GANHOS) if (!l.contains(c)) l.add(c);
        for (String c : Categorias.GASTOS) if (!l.contains(c)) l.add(c);
        return l.toArray(new String[0]);
    }

    private void prepararFiltros() {
        chips = new TextView[]{findViewById(R.id.chipFiltroTodos), findViewById(R.id.chipFiltroMes),
                findViewById(R.id.chipFiltro3Meses), findViewById(R.id.chipFiltroAno)};
        for (int i = 0; i < chips.length; i++) {
            final int periodo = i; // posição = constante do filtro (0 Todos, 1 Este mês, 2 Últimos 3 meses, 3 Ano atual)
            chips[i].setOnClickListener(v -> {
                periodoSel = periodo;
                destacarChips();
                atualizar();
            });
        }
        destacarChips();

        final String[] opcoes = opcoesCategoria();
        android.widget.Spinner spn = findViewById(R.id.spnFiltroCategoria);
        spn.setAdapter(Tema.adaptador(this, opcoes));
        spn.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                categoriaSel = pos == 0 ? null : opcoes[pos];
                atualizar();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
    }

    /** O período escolhido usa o estilo do botão principal; os outros ficam como os chips de sempre. */
    private void destacarChips() {
        for (int i = 0; i < chips.length; i++) {
            boolean sel = i == periodoSel;
            chips[i].setBackgroundResource(sel ? R.drawable.bg_botao_roxo : R.drawable.bg_icone);
            chips[i].setTextColor(getColor(sel ? R.color.branco : R.color.icone));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Locais.DINHEIRO.equals(modo)) RecorrenciaStorage.aplicarTodas(this); // para os números baterem com os da lista
        atualizar();
    }

    private void atualizar() {
        JSONArray todas = Locais.filtrar(PlanilhaStorage.listar(this), modo);
        boolean banco = !Locais.DINHEIRO.equals(modo);
        Estatisticas.Filtro filtro = banco ? new Estatisticas.Filtro(periodoSel, categoriaSel) : null;
        // dinheiro físico segue exatamente como era (sem filtros)
        Estatisticas e = banco ? Estatisticas.de(todas, filtro, System.currentTimeMillis()) : Estatisticas.de(todas);

        boolean recorte = filtro != null && filtro.ativo();
        rotuloSaldo.setText(recorte ? "Saldo do recorte filtrado" : "Saldo de todas as planilhas");
        long inicial = SaldoInicial.de(this, modo);
        // o resumo é só das planilhas: o saldo inicial informado manualmente fica de fora e é dito claramente
        notaInicial.setVisibility(inicial != 0 ? View.VISIBLE : View.GONE);
        notaInicial.setText("Não inclui o saldo inicial de " + Dinheiro.formatar(inicial) + " (informado manualmente).");

        // ---- resumo geral
        saldo.setText(Dinheiro.formatar(e.saldoAtual()));
        saldo.setScaleX(0.98f); saldo.setScaleY(0.98f);
        saldo.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
        saldo.setTextColor(getColor(e.saldoAtual() < 0 ? R.color.vermelho : R.color.destaque));
        ganhos.setText(Dinheiro.formatar(e.ganhos));
        pagos.setText(Dinheiro.formatar(e.pagos));
        rowPendentes.setVisibility(e.pendentes > 0 ? View.VISIBLE : View.GONE);
        pendentes.setText(Dinheiro.formatar(e.pendentes));
        rowAReceber.setVisibility(e.aReceber > 0 ? View.VISIBLE : View.GONE);
        aReceber.setText(Dinheiro.formatar(e.aReceber));
        rowPrevisto.setVisibility(e.pendentes > 0 || e.aReceber > 0 ? View.VISIBLE : View.GONE);
        previsto.setText(Dinheiro.formatar(e.previsto()));
        previsto.setTextColor(getColor(e.previsto() < 0 ? R.color.vermelho : R.color.texto));
        rowTransf.setVisibility(e.transferencias != 0 ? View.VISIBLE : View.GONE);
        transf.setText((e.transferencias > 0 ? "+ " : "− ") + Dinheiro.formatar(Math.abs(e.transferencias)));
        qtd.setText(e.planilhas == 0 ? "Nenhuma planilha ainda"
                : e.planilhas == 1 ? "1 planilha" : e.planilhas + " planilhas");

        // ---- estatísticas
        Integer s = e.sobraPercentual();
        sobra.setText(s == null ? "—" : s + "%");
        sobra.setTextColor(getColor(s != null && s < 0 ? R.color.vermelho : R.color.texto));
        sobraSub.setText(s == null ? "Sem ganhos lançados" : "dos ganhos sobra, contando o que falta pagar");

        media.setText(e.planilhas == 0 ? "—" : Dinheiro.formatar(e.mediaGastosPorPlanilha()));

        maiorGasto.setText(e.maiorGasto > 0 ? Dinheiro.formatar(e.maiorGasto) : "—");
        maiorGastoSub.setText(e.maiorGasto > 0 ? e.maiorGastoDescricao + "  •  " + e.maiorGastoPlanilha : "Nenhum gasto ainda");
        maiorGanho.setText(e.maiorGanho > 0 ? Dinheiro.formatar(e.maiorGanho) : "—");
        maiorGanhoSub.setText(e.maiorGanho > 0 ? e.maiorGanhoDescricao + "  •  " + e.maiorGanhoPlanilha : "Nenhum ganho ainda");

        // ---- categoria que mais pesou (área bancária; considera só os gastos do recorte)
        if (banco) {
            Categorias.Fatia top = e.categoriaQueMaisPesou();
            long totalGastos = Dinheiro.soma(e.gastosAtivos);
            catTop.setText(top == null ? "—" : top.nome);
            catTopSub.setText(top == null ? "Nenhum gasto neste recorte"
                    : Dinheiro.formatar(top.centavos) + "  •  " + Categorias.percentual(top.centavos, totalGastos)
                    + " dos gastos (pagos e a pagar)");
        }

        // ---- gráficos
        pizza.setDados(Categorias.agrupar(e.gastosAtivos), Dinheiro.soma(e.gastosAtivos));
        barras.setDados(e.meses);
    }
}
