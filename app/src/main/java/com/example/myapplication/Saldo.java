package com.example.myapplication;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Saldo de UMA planilha.
 * Saldo atual    = ganhos recebidos - gastos pagos + transferências líquidas.
 * Saldo previsto = saldo atual - gastos que faltam pagar + ganhos que faltam receber.
 * As transferências não entram em "ganhos" nem em "gastos": só movem o saldo.
 */
public final class Saldo {

    public final long ganhos, pagos, pendentes, aReceber, transferencias;

    private Saldo(long ganhos, long pagos, long pendentes, long aReceber, long transferencias) {
        this.ganhos = ganhos;
        this.pagos = pagos;
        this.pendentes = pendentes;
        this.aReceber = aReceber;
        this.transferencias = transferencias;
    }

    public static Saldo da(JSONObject planilha) {
        JSONArray ganhos = planilha.optJSONArray("ganhos"), gastos = planilha.optJSONArray("gastos");
        return new Saldo(Dinheiro.somaGanhos(ganhos), Dinheiro.somaPagos(gastos),
                Dinheiro.somaPendentes(gastos), Dinheiro.somaAReceber(ganhos), Dinheiro.somaTransferencias(ganhos, gastos));
    }

    public long atual() {
        return ganhos - pagos + transferencias;
    }

    public long previsto() {
        return atual() - pendentes + aReceber;
    }
}
