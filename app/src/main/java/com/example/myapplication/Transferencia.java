package com.example.myapplication;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Transferência entre saldo bancário e dinheiro físico.
 * Cada transferência cria DOIS lançamentos ligados pelo mesmo "transferenciaId":
 * uma saída (em "gastos") na última planilha editada da origem e uma entrada (em "ganhos")
 * na última planilha editada do destino. Ambos levam "transferencia": true, então não contam
 * como ganho/gasto comum nos totais, só movem o saldo.
 */
public final class Transferencia {

    private Transferencia() { }

    public static void transferir(Context c, String origem, String destino, long centavos) throws JSONException {
        JSONArray todas = PlanilhaStorage.listar(c);
        JSONObject deOrigem = Locais.ultimaEditada(todas, origem);
        JSONObject doDestino = Locais.ultimaEditada(todas, destino);
        if (deOrigem == null) deOrigem = novaPlanilha(origem);   // lado sem planilha: cria uma
        if (doDestino == null) doDestino = novaPlanilha(destino);

        long id = System.currentTimeMillis();
        adicionar(deOrigem, "gastos", item(false, destino, centavos, id));
        adicionar(doDestino, "ganhos", item(true, origem, centavos, id));
        // não mexe em "updated": a transferência não conta como edição da planilha
        PlanilhaStorage.salvar(c, deOrigem);
        PlanilhaStorage.salvar(c, doDestino);
    }

    /** Remove os dois lados da transferência, onde quer que estejam. Devolve quantos lançamentos saíram. */
    public static int desfazer(Context c, long transferenciaId) {
        JSONArray todas = PlanilhaStorage.listar(c);
        int removidos = 0;
        for (int i = 0; i < todas.length(); i++) {
            JSONObject p = todas.optJSONObject(i);
            if (p == null) continue;
            int antes = removidos;
            for (String chave : new String[]{"ganhos", "gastos"}) {
                JSONArray a = p.optJSONArray(chave);
                if (a == null) continue;
                JSONArray ficam = new JSONArray();
                for (int k = 0; k < a.length(); k++) {
                    JSONObject x = a.optJSONObject(k);
                    if (x != null && Dinheiro.ehTransferencia(x) && x.optLong("transferenciaId") == transferenciaId) {
                        removidos++;
                    } else {
                        ficam.put(a.opt(k));
                    }
                }
                try {
                    if (ficam.length() != a.length()) p.put(chave, ficam);
                } catch (JSONException ignored) {
                }
            }
            if (removidos > antes) PlanilhaStorage.salvar(c, p);
        }
        return removidos;
    }

    /** Depois de excluir uma planilha: desfaz, nas outras, o outro lado das transferências que ela tinha. */
    public static void desfazerDaPlanilha(Context c, JSONObject planilha) {
        for (long id : ids(planilha)) desfazer(c, id);
    }

    public static List<Long> ids(JSONObject planilha) {
        List<Long> r = new ArrayList<>();
        for (String chave : new String[]{"ganhos", "gastos"}) {
            JSONArray a = planilha.optJSONArray(chave);
            if (a == null) continue;
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.optJSONObject(i);
                if (Dinheiro.ehTransferencia(x) && !r.contains(x.optLong("transferenciaId"))) r.add(x.optLong("transferenciaId"));
            }
        }
        return r;
    }

    public static int contarTransferencias(JSONObject planilha) {
        return ids(planilha).size();
    }

    /** Quantidade de movimentações ativas (ganhos e gastos, inclusive transferências) da planilha. */
    public static int contarMovimentos(JSONObject planilha) {
        int n = 0;
        for (String chave : new String[]{"ganhos", "gastos"}) {
            JSONArray a = planilha.optJSONArray(chave);
            if (a == null) continue;
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.optJSONObject(i);
                if (x != null && !x.optBoolean("excluida", false)) n++;
            }
        }
        return n;
    }

    // ---------------------------------------------------------------- internos

    private static JSONObject item(boolean entrada, String contraparte, long centavos, long id) throws JSONException {
        String lado = Locais.DINHEIRO.equals(contraparte) ? "dinheiro físico" : "saldo bancário";
        JSONObject x = new JSONObject();
        x.put("descricao", entrada ? "Transferência recebida do " + lado : "Transferência enviada ao " + lado);
        x.put("centavos", centavos);
        x.put("categoria", "Transferência");
        x.put("data", id);
        x.put("transferencia", true);
        x.put("transferenciaId", id);
        x.put("contraparte", contraparte);
        if (!entrada) x.put("pago", true);
        return x;
    }

    private static void adicionar(JSONObject planilha, String chave, JSONObject item) throws JSONException {
        JSONArray a = planilha.optJSONArray(chave);
        if (a == null) {
            a = new JSONArray();
            planilha.put(chave, a);
        }
        a.put(item);
    }

    /** Planilha criada automaticamente quando o lado ainda não tem nenhuma. */
    private static JSONObject novaPlanilha(String tipo) throws JSONException {
        long agora = System.currentTimeMillis();
        JSONObject p = new JSONObject();
        p.put("id", agora);
        p.put("criada", agora);
        p.put("updated", agora);
        p.put("ganhos", new JSONArray());
        p.put("gastos", new JSONArray());
        if (Locais.DINHEIRO.equals(tipo)) {
            p.put("nome", "Dinheiro físico");
            p.put("tipo", Locais.DINHEIRO);
        } else {
            java.util.Calendar hoje = java.util.Calendar.getInstance();
            String mes = new SimpleDateFormat("MMMM", new Locale("pt", "BR")).format(new Date(agora));
            p.put("nome", Character.toUpperCase(mes.charAt(0)) + mes.substring(1) + " " + hoje.get(java.util.Calendar.YEAR));
            p.put("mesReferencia", hoje.get(java.util.Calendar.MONTH) + 1);
            p.put("anoReferencia", hoje.get(java.util.Calendar.YEAR));
        }
        return p;
    }
}
