package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Números da tela de resumo, calculados a partir de todas as planilhas. */
public final class Estatisticas {

    /** Ganhos e gastos de um mês (somando as planilhas daquele mês). */
    public static class Mes {
        public final int ano, mes;
        public final long ganhos, gastos;

        Mes(int ano, int mes, long ganhos, long gastos) {
            this.ano = ano;
            this.mes = mes;
            this.ganhos = ganhos;
            this.gastos = gastos;
        }

        public String rotulo() {
            return String.format("%02d/%02d", mes, ano % 100);
        }
    }

    public static final int MAX_MESES = 6;

    /** Recorte da tela de estatísticas: período (pelo mês de referência das planilhas) e categoria. */
    public static final class Filtro {
        public static final int TODOS = 0, ESTE_MES = 1, ULTIMOS_3_MESES = 2, ANO_ATUAL = 3;

        public final int periodo;
        public final String categoria;   // null = todas as categorias

        public Filtro(int periodo, String categoria) {
            this.periodo = periodo;
            this.categoria = categoria;
        }

        public boolean ativo() {
            return periodo != TODOS || categoria != null;
        }

        /** Planilhas sem mês de referência só aparecem em "Todos". */
        boolean incluiPlanilha(JSONObject p, long agora) {
            if (periodo == TODOS) return true;
            int mes = p.optInt("mesReferencia", 0), ano = p.optInt("anoReferencia", 0);
            if (mes < 1 || mes > 12 || ano < 2000) return false;
            Calendar hoje = Calendar.getInstance();
            hoje.setTimeInMillis(agora);
            int anoAtual = hoje.get(Calendar.YEAR), atual = anoAtual * 12 + hoje.get(Calendar.MONTH) + 1;
            int este = ano * 12 + mes;
            switch (periodo) {
                case ESTE_MES: return este == atual;
                case ULTIMOS_3_MESES: return este <= atual && este >= atual - 2;
                case ANO_ATUAL: return ano == anoAtual;
                default: return true;
            }
        }

        /** Com uma categoria escolhida, transferências ficam de fora (não pertencem a nenhuma categoria). */
        boolean incluiItem(JSONObject item) {
            if (categoria == null) return true;
            return !Dinheiro.ehTransferencia(item) && categoria.equalsIgnoreCase(Categorias.doItem(item));
        }
    }

    public final int planilhas;
    public final long ganhos, pagos, pendentes, aReceber, transferencias;
    public final long maiorGasto, maiorGanho;
    public final String maiorGastoDescricao, maiorGastoPlanilha, maiorGanhoDescricao, maiorGanhoPlanilha;
    /** Todos os gastos ativos (pagos e a pagar), de todas as planilhas, para o gráfico por categoria. */
    public final JSONArray gastosAtivos;
    /** Últimos meses com planilha, do mais antigo para o mais novo. */
    public final List<Mes> meses;

    private Estatisticas(int planilhas, long ganhos, long pagos, long pendentes, long aReceber, long transferencias,
                         long maiorGasto, String mgDesc, String mgPlan,
                         long maiorGanho, String maDesc, String maPlan,
                         JSONArray gastosAtivos, List<Mes> meses) {
        this.planilhas = planilhas;
        this.ganhos = ganhos;
        this.pagos = pagos;
        this.pendentes = pendentes;
        this.aReceber = aReceber;
        this.transferencias = transferencias;
        this.maiorGasto = maiorGasto;
        this.maiorGastoDescricao = mgDesc;
        this.maiorGastoPlanilha = mgPlan;
        this.maiorGanho = maiorGanho;
        this.maiorGanhoDescricao = maDesc;
        this.maiorGanhoPlanilha = maPlan;
        this.gastosAtivos = gastosAtivos;
        this.meses = meses;
    }

    /**
     * Estatísticas de um recorte. Só LÊ os dados: monta uma visão filtrada em memória e calcula em cima dela,
     * sem alterar nada que está salvo nas planilhas.
     */
    public static Estatisticas de(JSONArray todas, Filtro filtro, long agora) {
        if (filtro == null || !filtro.ativo()) return de(todas);
        JSONArray visao = new JSONArray();
        for (int i = 0; i < todas.length(); i++) {
            JSONObject p = todas.optJSONObject(i);
            if (p == null || !filtro.incluiPlanilha(p, agora)) continue;
            try {
                JSONObject v = new JSONObject();
                v.put("nome", p.optString("nome", "Minha planilha"));
                v.put("mesReferencia", p.optInt("mesReferencia", 0));
                v.put("anoReferencia", p.optInt("anoReferencia", 0));
                v.put("ganhos", filtrarItens(p.optJSONArray("ganhos"), filtro));
                v.put("gastos", filtrarItens(p.optJSONArray("gastos"), filtro));
                visao.put(v);
            } catch (org.json.JSONException ignored) {
            }
        }
        return de(visao);
    }

    private static JSONArray filtrarItens(JSONArray itens, Filtro filtro) {
        JSONArray r = new JSONArray();
        if (itens == null) return r;
        for (int i = 0; i < itens.length(); i++) {
            JSONObject it = itens.optJSONObject(i);
            if (it != null && filtro.incluiItem(it)) r.put(it);
        }
        return r;
    }

    public static Estatisticas de(JSONArray todas) {
        int n = 0;
        long g = 0, pg = 0, pe = 0, ar = 0, tr = 0, maiorGasto = 0, maiorGanho = 0;
        String mgDesc = "", mgPlan = "", maDesc = "", maPlan = "";
        JSONArray ativos = new JSONArray();
        TreeMap<Integer, long[]> porMes = new TreeMap<>(); // ano*12+(mes-1) -> {ganhos, gastos}

        for (int i = 0; i < todas.length(); i++) {
            JSONObject p = todas.optJSONObject(i);
            if (p == null) continue;
            n++;
            String nome = p.optString("nome", "Minha planilha");
            JSONArray ganhosArr = p.optJSONArray("ganhos"), gastosArr = p.optJSONArray("gastos");

            g += Dinheiro.somaGanhos(ganhosArr);       // só ganhos já recebidos
            ar += Dinheiro.somaAReceber(ganhosArr);
            pg += Dinheiro.somaPagos(gastosArr);
            pe += Dinheiro.somaPendentes(gastosArr);
            tr += Dinheiro.somaTransferencias(ganhosArr, gastosArr);

            if (ganhosArr != null) for (int k = 0; k < ganhosArr.length(); k++) {
                JSONObject it = ganhosArr.optJSONObject(k);
                if (it == null || it.optBoolean("excluida", false) || Dinheiro.ehTransferencia(it) || !Dinheiro.recebido(it)) continue;
                long v = Dinheiro.centavos(it);
                if (v > maiorGanho) {
                    maiorGanho = v;
                    maDesc = it.optString("descricao");
                    maPlan = nome;
                }
            }
            if (gastosArr != null) for (int k = 0; k < gastosArr.length(); k++) {
                JSONObject it = gastosArr.optJSONObject(k);
                if (it == null || it.optBoolean("excluida", false) || Dinheiro.ehTransferencia(it)) continue;
                ativos.put(it);
                long v = Dinheiro.centavos(it);
                if (v > maiorGasto) {
                    maiorGasto = v;
                    mgDesc = it.optString("descricao");
                    mgPlan = nome;
                }
            }

            int mes = p.optInt("mesReferencia", 0), ano = p.optInt("anoReferencia", 0);
            if (mes >= 1 && mes <= 12 && ano >= 2000) {
                long[] acc = porMes.get(ano * 12 + mes - 1);
                if (acc == null) {
                    acc = new long[2];
                    porMes.put(ano * 12 + mes - 1, acc);
                }
                acc[0] += Dinheiro.somaGanhos(ganhosArr);
                acc[1] += Dinheiro.soma(gastosArr);
            }
        }

        List<Mes> todosMeses = new ArrayList<>();
        for (Map.Entry<Integer, long[]> e : porMes.entrySet()) {
            todosMeses.add(new Mes(e.getKey() / 12, e.getKey() % 12 + 1, e.getValue()[0], e.getValue()[1]));
        }
        List<Mes> ultimos = todosMeses.subList(Math.max(0, todosMeses.size() - MAX_MESES), todosMeses.size());

        return new Estatisticas(n, g, pg, pe, ar, tr, maiorGasto, mgDesc, mgPlan, maiorGanho, maDesc, maPlan,
                ativos, new ArrayList<>(ultimos));
    }

    /** Categoria com o maior gasto no recorte (pagos e a pagar), ou null se não há gastos. */
    public Categorias.Fatia categoriaQueMaisPesou() {
        List<Categorias.Fatia> fatias = Categorias.agrupar(gastosAtivos);
        return fatias.isEmpty() ? null : fatias.get(0);
    }

    public long totalGastos() {
        return pagos + pendentes;
    }

    public long saldoAtual() {
        return ganhos - pagos + transferencias;
    }

    public long previsto() {
        return ganhos - pagos - pendentes + aReceber + transferencias;
    }

    public long mediaGastosPorPlanilha() {
        return planilhas == 0 ? 0 : totalGastos() / planilhas;
    }

    /** Quanto dos ganhos sobra (em %), contando tudo que falta pagar. Null se não há ganhos. */
    public Integer sobraPercentual() {
        if (ganhos <= 0) return null;
        return (int) Math.round((ganhos - totalGastos()) * 100.0 / ganhos);
    }
}
