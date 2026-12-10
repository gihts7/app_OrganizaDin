package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Saldo de partida do banco e do dinheiro físico, informado manualmente (para quem começa a usar o app
 * já tendo dinheiro). Não é um lançamento: não pertence a nenhuma planilha e não altera as planilhas salvas.
 * Entra só na soma do saldo de cada área (Locais.saldoTotal).
 */
public final class SaldoInicial {

    private static final String PREFS = "organiza_din_dados", K_BANCO = "saldo_inicial_banco", K_DINHEIRO = "saldo_inicial_dinheiro";

    private SaldoInicial() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static long banco(Context c) {
        return prefs(c).getLong(K_BANCO, 0);
    }

    public static long dinheiro(Context c) {
        return prefs(c).getLong(K_DINHEIRO, 0);
    }

    public static long de(Context c, String tipo) {
        return Locais.DINHEIRO.equals(tipo) ? dinheiro(c) : banco(c);
    }

    public static boolean temValor(Context c) {
        return banco(c) != 0 || dinheiro(c) != 0;
    }

    public static void definir(Context c, long banco, long dinheiro) {
        prefs(c).edit().putLong(K_BANCO, banco).putLong(K_DINHEIRO, dinheiro).apply();
    }
}
