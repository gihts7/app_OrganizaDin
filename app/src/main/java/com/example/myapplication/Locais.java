package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONObject;

/** As duas áreas do app: saldo bancário (planilhas de sempre) e dinheiro físico (saldo contínuo, sem mês). */
public final class Locais {

    public static final String BANCO = "banco", DINHEIRO = "dinheiro";

    private Locais() { }

    /** Planilhas antigas não têm o campo "tipo" e são do banco. */
    public static String tipoDe(JSONObject planilha) {
        return DINHEIRO.equals(planilha.optString("tipo", BANCO)) ? DINHEIRO : BANCO;
    }

    public static String nome(String tipo) {
        return DINHEIRO.equals(tipo) ? "Saldo de dinheiro físico" : "Saldo bancário";
    }

    /** Só as planilhas do tipo pedido (os mesmos objetos da lista original). */
    public static JSONArray filtrar(JSONArray todas, String tipo) {
        JSONArray r = new JSONArray();
        for (int i = 0; i < todas.length(); i++) {
            JSONObject p = todas.optJSONObject(i);
            if (p != null && tipoDe(p).equals(tipo)) r.put(p);
        }
        return r;
    }

    /** Soma do saldo atual de todas as planilhas do tipo. */
    public static long saldo(JSONArray todas, String tipo) {
        long total = 0;
        for (int i = 0; i < todas.length(); i++) {
            JSONObject p = todas.optJSONObject(i);
            if (p != null && tipoDe(p).equals(tipo)) total += Saldo.da(p).atual();
        }
        return total;
    }

    /** Saldo da área = soma das planilhas + saldo inicial informado manualmente. */
    public static long saldoTotal(android.content.Context c, JSONArray todas, String tipo) {
        return saldo(todas, tipo) + SaldoInicial.de(c, tipo);
    }

    /** Planilha do tipo com maior "updated" (a última editada). Null se não houver nenhuma. */
    public static JSONObject ultimaEditada(JSONArray todas, String tipo) {
        JSONObject melhor = null;
        long melhorData = Long.MIN_VALUE;
        for (int i = 0; i < todas.length(); i++) {
            JSONObject p = todas.optJSONObject(i);
            if (p == null || !tipoDe(p).equals(tipo)) continue;
            long data = p.optLong("updated", p.optLong("criada", p.optLong("id")));
            if (data > melhorData) {
                melhorData = data;
                melhor = p;
            }
        }
        return melhor;
    }
}
