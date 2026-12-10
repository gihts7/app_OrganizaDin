package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Valores em dinheiro são guardados em CENTAVOS (long) para não ter erro de arredondamento.
 * Ex.: R$ 1.234,56  ->  123456
 */
public final class Dinheiro {

    private static final Locale PT_BR = new Locale("pt", "BR");
    private static final long MAX = 999_999_999_999L; // ~ R$ 9,9 bilhões

    private Dinheiro() { }

    /**
     * Converte o texto digitado em centavos. Aceita "1.234,56", "1234,56", "12,5", "12.50", "R$ 10".
     * Lança exceção se o valor for inválido ou tiver mais de 2 casas decimais.
     */
    public static long parse(String texto) {
        String s = texto.replace("R$", "").replaceAll("\\s", "").replace("\u00A0", "");
        if (s.contains(",")) {
            s = s.replace(".", "").replace(",", ".");          // 1.234,56 -> 1234.56
        } else if (s.matches("\\d{1,3}(\\.\\d{3})+")) {
            s = s.replace(".", "");                            // 1.234 -> 1234 (milhar)
        }                                                      // senão: "12.50" já é decimal
        if (!s.matches("(\\d+(\\.\\d{0,2})?|\\.\\d{1,2})")) {
            throw new NumberFormatException("Valor inválido");
        }
        long centavos = new BigDecimal(s).movePointRight(2).longValueExact();
        if (centavos > MAX) throw new NumberFormatException("Valor muito alto");
        return centavos;
    }

    /** 123456 -> "R$ 1.234,56" */
    public static String formatar(long centavos) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(BigDecimal.valueOf(centavos, 2));
    }

    /** 123456 -> "1234,56" (para preencher o campo de edição, sem R$ e sem ponto de milhar) */
    public static String paraCampo(long centavos) {
        return (centavos / 100) + "," + String.format(PT_BR, "%02d", centavos % 100);
    }

    /** 123456 -> "1.234,56" (para a máscara do campo: com milhar, sem R$) */
    public static String paraMascara(long centavos) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(PT_BR))
                .format(BigDecimal.valueOf(centavos, 2));
    }

    /** Lê o valor de um item. Planilhas antigas (campo "valor" em reais) continuam funcionando. */
    public static long centavos(JSONObject item) {
        if (item.has("centavos")) return item.optLong("centavos");
        return Math.round(item.optDouble("valor") * 100);
    }

    /**
     * Ganho que já conta no saldo. Ganho comum sempre conta; ganho recorrente só depois de
     * marcado como recebido (igual às despesas recorrentes, que só contam como gasto pago depois de pagas).
     */
    public static boolean recebido(JSONObject item) {
        return !item.optBoolean("recorrente", false) || item.optBoolean("recebido", false);
    }

    /** Soma dos ganhos que já contam (recebidos). */
    public static long somaGanhos(JSONArray itens) {
        long total = 0;
        if (itens != null) for (int i = 0; i < itens.length(); i++) {
            JSONObject x = itens.optJSONObject(i);
            if (x != null && !x.optBoolean("excluida", false) && !ehTransferencia(x) && recebido(x)) total += centavos(x);
        }
        return total;
    }

    /** Soma dos ganhos recorrentes que ainda não foram marcados como recebidos. */
    public static long somaAReceber(JSONArray itens) {
        long total = 0;
        if (itens != null) for (int i = 0; i < itens.length(); i++) {
            JSONObject x = itens.optJSONObject(i);
            if (x != null && !x.optBoolean("excluida", false) && !ehTransferencia(x) && !recebido(x)) total += centavos(x);
        }
        return total;
    }

    /** Lançamento criado por uma transferência entre dinheiro físico e saldo bancário (não é ganho nem gasto comum). */
    public static boolean ehTransferencia(JSONObject item) {
        return item != null && item.optBoolean("transferencia", false);
    }

    /** Transferências líquidas: entradas (guardadas em "ganhos") menos saídas (guardadas em "gastos"). */
    public static long somaTransferencias(JSONArray ganhos, JSONArray gastos) {
        long total = 0;
        if (ganhos != null) for (int i = 0; i < ganhos.length(); i++) {
            JSONObject x = ganhos.optJSONObject(i);
            if (ehTransferencia(x)) total += centavos(x);
        }
        if (gastos != null) for (int i = 0; i < gastos.length(); i++) {
            JSONObject x = gastos.optJSONObject(i);
            if (ehTransferencia(x)) total -= centavos(x);
        }
        return total;
    }

    /** Valor curto para rótulos de gráfico: 850, 1,2k, 12k, 1,5M */
    public static String compacto(long centavos) {
        double r = centavos / 100.0;
        if (r >= 1_000_000) return String.format(PT_BR, "%.1fM", r / 1_000_000);
        if (r >= 9_950) return String.format(PT_BR, "%dk", Math.round(r / 1000));
        if (r >= 1_000) return String.format(PT_BR, "%.1fk", r / 1000);
        return String.valueOf(Math.round(r));
    }

    /** Soma dos lançamentos ainda não pagos (despesas recorrentes pendentes). */
    public static long somaPendentes(JSONArray itens) {
        long total = 0;
        if (itens != null) for (int i = 0; i < itens.length(); i++) {
            JSONObject x = itens.optJSONObject(i);
            if (x != null && !x.optBoolean("excluida", false) && !ehTransferencia(x) && !x.optBoolean("pago", true)) total += centavos(x);
        }
        return total;
    }

    /** Soma somente lançamentos pagos. Registros antigos sem "pago" continuam contando como pagos. */
    public static long somaPagos(JSONArray itens) {
        long total = 0;
        if (itens != null) for (int i = 0; i < itens.length(); i++) {
            JSONObject x = itens.optJSONObject(i);
            if (x != null && !x.optBoolean("excluida", false) && !ehTransferencia(x) && x.optBoolean("pago", true)) total += centavos(x);
        }
        return total;
    }

    public static long soma(JSONArray itens) {
        long total = 0;
        if (itens != null) {
            for (int i = 0; i < itens.length(); i++) {
                JSONObject x = itens.optJSONObject(i);
                if (x != null && !x.optBoolean("excluida", false) && !ehTransferencia(x)) total += centavos(x);
            }
        }
        return total;
    }
}
