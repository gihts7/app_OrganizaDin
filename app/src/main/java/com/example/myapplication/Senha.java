package com.example.myapplication;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * Senha opcional do app. Só guarda o HASH (SHA-256 de "sal + senha") e o sal, nunca a senha em texto.
 * É um bloqueio de tela, não uma criptografia dos dados. Não há recuperação de senha.
 */
public final class Senha {

    public static final int MINIMO = 4;

    private static final String PREFS = "organiza_din_dados", K_HASH = "senha_app_hash", K_SALT = "senha_app_salt";

    /** Vale só enquanto o app está em memória: se o Android matar o app, a senha volta a ser pedida. */
    private static volatile boolean liberada = false;

    private Senha() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean tem(Context c) {
        return !prefs(c).getString(K_HASH, "").isEmpty();
    }

    public static boolean verificar(Context c, String digitada) {
        String salvo = prefs(c).getString(K_HASH, "");
        if (salvo.isEmpty()) return false;
        String calculado = hash(prefs(c).getString(K_SALT, ""), digitada);
        return MessageDigest.isEqual(salvo.getBytes(StandardCharsets.UTF_8), calculado.getBytes(StandardCharsets.UTF_8));
    }

    /** Cria ou troca a senha (gera um sal novo a cada vez). */
    public static void definir(Context c, String nova) {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        String salt = hex(b);
        prefs(c).edit().putString(K_SALT, salt).putString(K_HASH, hash(salt, nova)).apply();
    }

    public static void remover(Context c) {
        prefs(c).edit().putString(K_HASH, "").putString(K_SALT, "").apply();
    }

    // ---- sessão: a tela de entrada libera depois de acertar a senha

    public static boolean liberada() {
        return liberada;
    }

    public static void liberar() {
        liberada = true;
    }

    public static void bloquear() {
        liberada = false;
    }

    // ---- hash

    static String hash(String salt, String senha) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest((salt + senha).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // SHA-256 existe em todo Android
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte x : bytes) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
