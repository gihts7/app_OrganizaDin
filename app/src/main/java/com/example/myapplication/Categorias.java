package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Categorias dos lançamentos, agrupamento para o gráfico de pizza e formatação de datas. */
public final class Categorias {

    // "Outros" é sempre a última da lista
    public static final String[] GANHOS = {"Salário", "Extra", "Investimentos", "Outros", "Empréstimo"};
    public static final String[] GASTOS = {"Assinaturas", "Lazer", "Vestimentas", "Alimentação", "Moradia", "Transporte", "Saúde", "Educação", "Outros", "Empréstimo"};

    public static final int[] CORES = {
            0xFF6D5AA6, 0xFFC56D83, 0xFF50856B, 0xFFE0A458,
            0xFF5B8DB8, 0xFFA98DD9, 0xFF8C8C8C, 0xFFD9779F};

    private Categorias() { }

    /** Uma "fatia" da pizza: categoria, total em centavos e cor. */
    public static class Fatia {
        public final String nome;
        public final long centavos;
        public final int cor;

        Fatia(String nome, long centavos, int cor) {
            this.nome = nome;
            this.centavos = centavos;
            this.cor = cor;
        }
    }

    /** Categoria do item. Lançamentos antigos (sem categoria) contam como "Outros". */
    public static String doItem(JSONObject item) {
        String c = item.optString("categoria", "").trim();
        return c.isEmpty() ? "Outros" : c;
    }

    /** Soma os itens por categoria, da maior para a menor. */
    public static List<Fatia> agrupar(JSONArray itens) {
        Map<String, Long> soma = new LinkedHashMap<>();
        if (itens != null) {
            for (int i = 0; i < itens.length(); i++) {
                JSONObject x = itens.optJSONObject(i);
                if (x == null || Dinheiro.ehTransferencia(x)) continue;
                long v = Dinheiro.centavos(x);
                if (v <= 0) continue;
                String cat = doItem(x);
                Long atual = soma.get(cat);
                soma.put(cat, (atual == null ? 0 : atual) + v);
            }
        }
        List<Map.Entry<String, Long>> ordem = new ArrayList<>(soma.entrySet());
        Collections.sort(ordem, (a, b) -> Long.compare(b.getValue(), a.getValue()));

        List<Fatia> fatias = new ArrayList<>();
        for (int i = 0; i < ordem.size(); i++) {
            fatias.add(new Fatia(ordem.get(i).getKey(), ordem.get(i).getValue(), CORES[i % CORES.length]));
        }
        return fatias;
    }

    public static String percentual(long parte, long total) {
        if (total <= 0) return "0%";
        return Math.round(parte * 100.0 / total) + "%";
    }

    public static String formatarDia(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy", new Locale("pt", "BR")).format(new Date(millis));
    }

    /** Texto pequeno que aparece embaixo do lançamento: "Alimentação  •  12/11/2026". */
    public static String info(JSONObject item) {
        String cat = item.optString("categoria", "").trim();
        long data = item.optLong("data", 0);
        String dia = data > 0 ? formatarDia(data) : "";
        if (cat.isEmpty()) return dia;
        return dia.isEmpty() ? cat : cat + "  •  " + dia;
    }
}
