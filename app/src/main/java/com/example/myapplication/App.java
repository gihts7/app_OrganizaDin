package com.example.myapplication;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;

/**
 * Ao abrir o app: aplica o tema, prepara os lembretes do último dia do mês e, se existir senha,
 * impede que qualquer tela abra sem passar pela tela de entrada (por exemplo, depois de o Android
 * ter encerrado o app e recriado a última tela).
 */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Tema.aplicar(this);
        Lembretes.criarCanal(this);
        Lembretes.agendar(this);

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                if (activity instanceof MainActivity) return;   // a entrada é onde a senha é digitada
                if (Senha.tem(App.this) && !Senha.liberada()) {
                    startActivity(new Intent(App.this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    activity.finish();
                }
            }

            @Override public void onActivityStarted(Activity activity) { }
            @Override public void onActivityResumed(Activity activity) { }
            @Override public void onActivityPaused(Activity activity) { }
            @Override public void onActivityStopped(Activity activity) { }
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) { }
            @Override public void onActivityDestroyed(Activity activity) { }
        });
    }
}
