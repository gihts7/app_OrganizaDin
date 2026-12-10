package com.example.myapplication;

/**
 * Aviso da meta de saldo (saldo mínimo que a pessoa quer manter no mês).
 * Usa o saldo PREVISTO: ganhos menos TODOS os gastos, inclusive os que ainda faltam pagar.
 */
public final class Meta {

    public static final int SEM_META = 0, OK = 1, ATENCAO = 2, ABAIXO = 3;

    private Meta() { }

    /** ABAIXO: saldo menor que a meta. ATENCAO: sobra até 20% da meta. OK: acima disso. */
    public static int situacao(long previsto, long meta) {
        if (meta <= 0) return SEM_META;
        if (previsto < meta) return ABAIXO;
        return (previsto - meta) <= meta / 5 ? ATENCAO : OK;
    }

    public static String mensagem(long previsto, long meta, boolean comPendentes) {
        String ref = comPendentes ? " (já contando o que falta pagar e receber)" : "";
        long folga = previsto - meta;
        switch (situacao(previsto, meta)) {
            case ABAIXO:
                return "Atenção: faltam " + Dinheiro.formatar(meta - previsto) + " para alcançar sua meta" + ref + ".";
            case ATENCAO:
                if (folga == 0) {
                    return "Você está exatamente na meta" + ref + ". Qualquer gasto novo deixa o saldo abaixo dela.";
                }
                return "Para não falhar na sua meta, você pode gastar no máximo mais " + Dinheiro.formatar(folga) + ref + ".";
            case OK:
                return "Sua meta está segura! Seu saldo está acima da margem de 20%" + ref + ".";
            default:
                return "";
        }
    }
}
