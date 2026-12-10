package com.example.myapplication;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Recebe o alarme do lembrete e também o "aparelho reiniciou" / "app atualizado" (alarmes se perdem nesses casos).
 * Em todos os casos, depois reagenda o próximo lembrete (por exemplo, o último dia do mês seguinte).
 */
public class LembreteReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        long agora = System.currentTimeMillis();
        if (Lembretes.ACAO.equals(intent.getAction())) Lembretes.publicarSeNecessario(context, agora);
        Lembretes.agendar(context, agora);
    }
}
