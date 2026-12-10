package com.example.myapplication;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/**
 * Lembretes no último dia do mês (15:00 e 20:30) para abrir o app e registrar o fechamento do patrimônio.
 * Há sempre UM alarme pendente: o próximo lembrete que ainda faz sentido. Cada vez que ele dispara
 * (ou que o app abre, ou o aparelho reinicia) o próximo é calculado de novo.
 * Alarmes sem horário exato (não exigem permissão especial): podem atrasar alguns minutos.
 */
public final class Lembretes {

    public static final String ACAO = "com.example.myapplication.LEMBRETE_FECHAMENTO";

    private static final String CANAL = "fechamento_mes";
    private static final String PREFS = "organiza_din_config", K_PEDIU = "notificacao_permissao_pedida";
    private static final int REQ_ALARME = 7001, REQ_ABRIR = 7002, ID_NOTIFICACAO = 7003;

    private Lembretes() { }

    public static void criarCanal(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel canal = new NotificationChannel(CANAL, "Lembrete de fechamento do mês",
                NotificationManager.IMPORTANCE_DEFAULT);
        canal.setDescription("Lembra de abrir o app no último dia do mês para registrar o patrimônio.");
        nm.createNotificationChannel(canal);
    }

    public static void agendar(Context c) {
        agendar(c, System.currentTimeMillis());
    }

    /** Define (ou troca) o alarme do próximo lembrete. Pode ser chamado quantas vezes quiser. */
    public static void agendar(Context c, long agora) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pendenteAlarme(c);
        long quando = HistoricoPatrimonio.proximoLembrete(c, agora);
        if (quando < 0) {
            am.cancel(pi);
            return;
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi);
    }

    /** Mostra o lembrete só se hoje é o último dia e o mês ainda não foi registrado. */
    public static void publicarSeNecessario(Context c, long agora) {
        if (!HistoricoPatrimonio.deveLembrar(c, agora)) return;
        NotificationManagerCompat nm = NotificationManagerCompat.from(c);
        if (!nm.areNotificationsEnabled()) return;   // permissão recusada: o app segue normal, sem lembrete
        Intent abrir = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (abrir == null) return;
        criarCanal(c);

        String texto = HistoricoPatrimonio.ehTarde(agora)
                ? "Hoje é o último dia do mês. Abra o app para registrar o fechamento do seu patrimônio."
                : "Ainda dá tempo! Abra o OrganizaDin para registrar o fechamento do mês.";
        PendingIntent pi = PendingIntent.getActivity(c, REQ_ABRIR, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(c, CANAL)
                .setSmallIcon(R.drawable.ic_notificacao)
                .setContentTitle("OrganizaDin")
                .setContentText(texto)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(texto))
                .setColor(c.getColor(R.color.destaque))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();
        try {
            nm.notify(ID_NOTIFICACAO, n);
        } catch (SecurityException ignored) {
        }
    }

    // ---- a permissão de notificação (Android 13+) é pedida uma única vez

    public static boolean jaPediuPermissao(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(K_PEDIU, false);
    }

    public static void marcarPermissaoPedida(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_PEDIU, true).apply();
    }

    private static PendingIntent pendenteAlarme(Context c) {
        Intent in = new Intent(c, LembreteReceiver.class).setAction(ACAO);
        return PendingIntent.getBroadcast(c, REQ_ALARME, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
