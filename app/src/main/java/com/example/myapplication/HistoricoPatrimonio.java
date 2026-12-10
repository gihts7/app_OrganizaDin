package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.TreeMap;

/**
 * Histórico mensal do patrimônio total ("fotos" do último dia de cada mês), com no máximo 24 meses.
 * Só LÊ os saldos (Locais.saldo): nunca cria lançamentos nem altera saldos.
 *
 * Regras:
 *  - um registro por mês (nunca duplica, mesmo abrindo o app várias vezes);
 *  - o mês é registrado quando chega o último dia dele (ou depois, se o app não foi aberto nessa data);
 *  - se o registro só acontece depois do fechamento, ele é marcado como "aproximado" (*);
 *  - o histórico começa na primeira verificação: não inventa meses anteriores;
 *  - ao passar de 24 registros, os mais antigos são descartados.
 */
public final class HistoricoPatrimonio {

    public static final int LIMITE = 24;
    public static final String NOTA_SALDO_INICIAL =
            "† Inclui o saldo inicial informado manualmente, que não é um fechamento mensal automático.";
    public static final String NOTA_APROXIMADO =
            "* Registrado no primeiro acesso após o fechamento do mês; os valores podem diferir do saldo do último dia.";

    private static final String PREFS = "organiza_din_dados", KEY = "historico_patrimonio", KEY_INICIO = "historico_inicio";
    private static final String[] MESES = {"Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez"};

    /** Horários (hora, minuto) dos lembretes no último dia do mês: tarde e noite. */
    private static final int[][] LEMBRETES = {{15, 0}, {20, 30}};

    private HistoricoPatrimonio() { }

    /** Um fechamento mensal. */
    public static class Registro {
        public final int ano, mes;
        public final long banco, dinheiro, patrimonio, registradoEm;
        /** Parte de banco e dinheiro que é saldo inicial informado manualmente (não é fechamento automático). */
        public final long inicialBanco, inicialDinheiro;
        public final boolean aproximado;

        Registro(int ano, int mes, long banco, long dinheiro, long patrimonio, long registradoEm, boolean aproximado,
                 long inicialBanco, long inicialDinheiro) {
            this.ano = ano;
            this.mes = mes;
            this.banco = banco;
            this.dinheiro = dinheiro;
            this.patrimonio = patrimonio;
            this.registradoEm = registradoEm;
            this.aproximado = aproximado;
            this.inicialBanco = inicialBanco;
            this.inicialDinheiro = inicialDinheiro;
        }

        public boolean temSaldoInicial() {
            return inicialBanco != 0 || inicialDinheiro != 0;
        }

        /** Ex.: "Nov/2026" */
        public String rotulo() {
            return MESES[mes - 1] + "/" + ano;
        }
    }

    // ---------------------------------------------------------------- leitura

    /** Registros do mais recente para o mais antigo (no máximo 24). */
    public static List<Registro> listar(Context c) {
        List<Registro> r = new ArrayList<>();
        for (JSONObject o : carregar(c).descendingMap().values()) {
            if (r.size() >= LIMITE) break;
            r.add(new Registro(o.optInt("ano"), o.optInt("mes"), o.optLong("banco"), o.optLong("dinheiro"),
                    o.optLong("patrimonio"), o.optLong("registradoEm"), o.optBoolean("aproximado", false),
                    o.optLong("inicialBanco", 0), o.optLong("inicialDinheiro", 0)));
        }
        return r;
    }

    public static boolean existe(Context c, int ano, int mes) {
        return carregar(c).containsKey(chave(ano, mes));
    }

    // ---------------------------------------------------------------- captura

    public static int verificar(Context c) {
        return verificar(c, System.currentTimeMillis());
    }

    /**
     * Registra os meses que já fecharam (ou que estão no último dia) e ainda não têm registro.
     * Devolve quantos registros foram criados. A data é um parâmetro para poder ser testada.
     */
    public static int verificar(Context c, long agora) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long inicio = sp.getLong(KEY_INICIO, 0);
        if (inicio == 0) {                       // primeira verificação: define de onde o histórico começa
            inicio = agora;
            sp.edit().putLong(KEY_INICIO, inicio).apply();
        }
        Calendar hoje = calendario(agora), ini = calendario(inicio);
        int chaveHoje = chave(hoje.get(Calendar.YEAR), hoje.get(Calendar.MONTH) + 1);
        int chaveIni = chave(ini.get(Calendar.YEAR), ini.get(Calendar.MONTH) + 1);
        int de = Math.max(chaveIni, chaveHoje - LIMITE);     // até 24 meses já fechados (o mês atual pode ainda não ter fechado)

        TreeMap<Integer, JSONObject> mapa = carregar(c);
        JSONArray todas = PlanilhaStorage.listar(c);
        // o saldo de cada área já inclui o saldo inicial; ele é guardado à parte para ficar claro no histórico
        long inicialBanco = SaldoInicial.banco(c), inicialDinheiro = SaldoInicial.dinheiro(c);
        long banco = Locais.saldo(todas, Locais.BANCO) + inicialBanco, dinheiro = Locais.saldo(todas, Locais.DINHEIRO) + inicialDinheiro;

        int criados = 0;
        for (int k = de; k <= chaveHoje; k++) {
            int ano = k / 12, mes = k % 12 + 1, ultimo = ultimoDia(ano, mes);
            boolean fechado = k < chaveHoje || hoje.get(Calendar.DAY_OF_MONTH) == ultimo;
            if (!fechado || mapa.containsKey(k)) continue;
            boolean aproximado = agora > fimDoDia(ano, mes, ultimo);
            mapa.put(k, json(ano, mes, banco, dinheiro, agora, aproximado, inicialBanco, inicialDinheiro));
            criados++;
        }
        if (criados > 0) gravar(c, mapa);
        return criados;
    }

    // ---------------------------------------------------------------- lembretes (usa as mesmas regras de data)

    /**
     * Próximo horário de lembrete (15:00 ou 20:30 do último dia de um mês que ainda não tem registro),
     * depois de "agora". Devolve -1 se não houver.
     */
    public static long proximoLembrete(Context c, long agora) {
        TreeMap<Integer, JSONObject> mapa = carregar(c);
        Calendar hoje = calendario(agora);
        int base = chave(hoje.get(Calendar.YEAR), hoje.get(Calendar.MONTH) + 1);
        for (int k = base; k <= base + 2; k++) {
            if (mapa.containsKey(k)) continue;   // mês já registrado: sem lembrete
            int ano = k / 12, mes = k % 12 + 1, ultimo = ultimoDia(ano, mes);
            for (int[] h : LEMBRETES) {
                long t = new GregorianCalendar(ano, mes - 1, ultimo, h[0], h[1], 0).getTimeInMillis();
                if (t > agora) return t;
            }
        }
        return -1;
    }

    /** Hoje é o último dia do mês e o mês ainda não tem registro? Então vale lembrar. */
    public static boolean deveLembrar(Context c, long agora) {
        Calendar hoje = calendario(agora);
        int ano = hoje.get(Calendar.YEAR), mes = hoje.get(Calendar.MONTH) + 1;
        return hoje.get(Calendar.DAY_OF_MONTH) == ultimoDia(ano, mes) && !existe(c, ano, mes);
    }

    public static boolean ehTarde(long agora) {
        return calendario(agora).get(Calendar.HOUR_OF_DAY) < 18;
    }

    // ---------------------------------------------------------------- datas

    /** Último dia real do mês (28, 29, 30 ou 31). */
    public static int ultimoDia(int ano, int mes) {
        return new GregorianCalendar(ano, mes - 1, 1).getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    private static long fimDoDia(int ano, int mes, int dia) {
        return new GregorianCalendar(ano, mes - 1, dia, 23, 59, 59).getTimeInMillis() + 999;
    }

    private static Calendar calendario(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c;
    }

    private static int chave(int ano, int mes) {
        return ano * 12 + (mes - 1);
    }

    // ---------------------------------------------------------------- armazenamento

    private static JSONObject json(int ano, int mes, long banco, long dinheiro, long agora, boolean aproximado,
                                   long inicialBanco, long inicialDinheiro) {
        try {
            JSONObject o = new JSONObject();
            o.put("ano", ano);
            o.put("mes", mes);
            o.put("banco", banco);
            o.put("dinheiro", dinheiro);
            o.put("patrimonio", banco + dinheiro);
            o.put("registradoEm", agora);
            o.put("aproximado", aproximado);
            o.put("inicialBanco", inicialBanco);
            o.put("inicialDinheiro", inicialDinheiro);
            return o;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static TreeMap<Integer, JSONObject> carregar(Context c) {
        TreeMap<Integer, JSONObject> mapa = new TreeMap<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null || o.optInt("mes") < 1 || o.optInt("mes") > 12) continue;
                int k = chave(o.optInt("ano"), o.optInt("mes"));
                if (!mapa.containsKey(k)) mapa.put(k, o);   // nunca duplica o mesmo mês
            }
        } catch (JSONException ignored) {
        }
        return mapa;
    }

    /** Grava mantendo só os 24 meses mais recentes (os mais antigos são descartados). */
    private static void gravar(Context c, TreeMap<Integer, JSONObject> mapa) {
        JSONArray a = new JSONArray();
        int n = 0;
        for (JSONObject o : mapa.descendingMap().values()) {
            if (n++ >= LIMITE) break;
            a.put(o);
        }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply();
    }
}
