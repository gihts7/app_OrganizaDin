package com.example.myapplication;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Exportar (JSON ou CSV) e importar as planilhas. */
public final class Backup {

    private static final int LIMITE_BYTES = 5 * 1024 * 1024; // 5 MB

    private Backup() { }

    // ---------------------------------------------------------------- exportar

    /** Backup completo, que pode ser importado de volta. */
    public static File exportarJson(Context c) throws Exception {
        JSONObject raiz = new JSONObject();
        raiz.put("app", "OrganizaDin");
        raiz.put("versao", 2);
        raiz.put("exportadoEm", System.currentTimeMillis());
        raiz.put("planilhas", PlanilhaStorage.listar(c));
        raiz.put("recorrencias", RecorrenciaStorage.listar(c));
        // saldo inicial informado manualmente: sem ele, restaurar o backup deixaria os saldos errados
        raiz.put("saldoInicial", new JSONObject().put("banco", SaldoInicial.banco(c)).put("dinheiro", SaldoInicial.dinheiro(c)));
        return gravar(c, "OrganizaDin_backup_" + carimbo() + ".json", raiz.toString(2));
    }

    /** Uma linha por lançamento, separada por ponto e vírgula (abre direto no Excel em português). */
    public static File exportarCsv(Context c) throws Exception {
        StringBuilder sb = new StringBuilder("\uFEFF"); // BOM: o Excel reconhece os acentos
        sb.append("Planilha;Tipo;Descrição;Categoria;Data;Valor (R$);Área;Transferência\r\n");
        JSONArray todas = PlanilhaStorage.listar(c);
        for (int i = 0; i < todas.length(); i++) {
            JSONObject p = todas.optJSONObject(i);
            if (p == null) continue;
            linhas(sb, p, "Ganho", p.optJSONArray("ganhos"));
            linhas(sb, p, "Gasto", p.optJSONArray("gastos"));
        }
        return gravar(c, "OrganizaDin_planilhas_" + carimbo() + ".csv", sb.toString());
    }

    private static void linhas(StringBuilder sb, JSONObject p, String tipo, JSONArray itens) {
        if (itens == null) return;
        for (int i = 0; i < itens.length(); i++) {
            JSONObject it = itens.optJSONObject(i);
            if (it == null || it.optBoolean("excluida", false)) continue;   // lançamento apagado não vai para o CSV
            long data = it.optLong("data", 0);
            sb.append(campo(p.optString("nome", "Minha planilha"))).append(';')
                    .append(tipo).append(';')
                    .append(campo(it.optString("descricao"))).append(';')
                    .append(campo(it.optString("categoria", ""))).append(';')
                    .append(data > 0 ? Categorias.formatarDia(data) : "").append(';')
                    .append(Dinheiro.paraCampo(Dinheiro.centavos(it))).append(';')
                    .append(Locais.DINHEIRO.equals(Locais.tipoDe(p)) ? "Dinheiro físico" : "Banco").append(';')
                    .append(Dinheiro.ehTransferencia(it) ? "Sim" : "Não")
                    .append("\r\n");
        }
    }

    private static String campo(String t) {
        if (t.contains(";") || t.contains("\"") || t.contains("\n") || t.contains("\r")) {
            return "\"" + t.replace("\"", "\"\"") + "\"";
        }
        return t;
    }

    private static String carimbo() {
        return new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
    }

    private static File gravar(Context c, String nome, String texto) throws IOException {
        File dir = new File(c.getCacheDir(), "relatorios"); // pasta já liberada no FileProvider
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Sem pasta de cache");
        File f = new File(dir, nome);
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write(texto);
        }
        return f;
    }

    /** Abre a folha de compartilhamento do Android (Drive, WhatsApp, e-mail, "Salvar em"...). */
    public static void compartilhar(Activity a, File arquivo, String mime) {
        Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".fileprovider", arquivo);
        Intent s = new Intent(Intent.ACTION_SEND);
        s.setType(mime);
        s.putExtra(Intent.EXTRA_STREAM, uri);
        s.putExtra(Intent.EXTRA_SUBJECT, arquivo.getName());
        s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        a.startActivity(Intent.createChooser(s, "Salvar ou enviar arquivo"));
    }

    // ---------------------------------------------------------------- importar

    public static String lerTexto(Context c, Uri uri) throws IOException {
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Arquivo indisponível");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > LIMITE_BYTES) throw new IOException("Arquivo grande demais");
                out.write(buf, 0, n);
            }
            return out.toString("UTF-8");
        }
    }

    /** Valida o texto e devolve só as planilhas válidas. Lança exceção se não for um backup. */
    public static JSONArray ler(String texto) throws JSONException {
        String t = texto.trim();
        if (t.startsWith("\uFEFF")) t = t.substring(1);
        JSONArray bruto = t.startsWith("[") ? new JSONArray(t) : new JSONObject(t).getJSONArray("planilhas");
        JSONArray ok = new JSONArray();
        for (int i = 0; i < bruto.length(); i++) {
            JSONObject p = bruto.optJSONObject(i);
            if (p == null || !p.has("id")) continue;
            if (p.optJSONArray("ganhos") == null) p.put("ganhos", new JSONArray());
            if (p.optJSONArray("gastos") == null) p.put("gastos", new JSONArray());
            ok.put(p);
        }
        if (ok.length() == 0) throw new JSONException("Nenhuma planilha no arquivo");
        return ok;
    }

    /** Raiz do backup quando o arquivo é no formato novo ({"planilhas": [...], ...}); null se for só uma lista. */
    private static JSONObject raiz(String texto) throws JSONException {
        String t = texto.trim();
        if (t.startsWith("\uFEFF")) t = t.substring(1);
        return t.startsWith("{") ? new JSONObject(t) : null;
    }

    /** O que a importação faria neste aparelho (sem alterar nada). */
    public static final class Analise {
        public final int total, substituidas, novas, recorrenciasSubstituidas;
        public final boolean saldoInicialSubstituido, temDadosNoAparelho;

        Analise(int total, int substituidas, int recorrenciasSubstituidas, boolean saldoInicialSubstituido, boolean temDadosNoAparelho) {
            this.total = total;
            this.substituidas = substituidas;
            this.novas = total - substituidas;
            this.recorrenciasSubstituidas = recorrenciasSubstituidas;
            this.saldoInicialSubstituido = saldoInicialSubstituido;
            this.temDadosNoAparelho = temDadosNoAparelho;
        }

        /** Existe algo salvo no aparelho que o arquivo vai sobrescrever? */
        public boolean sobrescreve() {
            return substituidas > 0 || recorrenciasSubstituidas > 0 || saldoInicialSubstituido;
        }
    }

    /** Valida o arquivo e conta o que seria substituído: planilhas e recorrências com o mesmo código e o saldo inicial. */
    public static Analise analisar(Context c, String texto) throws JSONException {
        JSONArray planilhas = ler(texto);
        java.util.Set<Long> idsAqui = new java.util.HashSet<>();
        JSONArray locais = PlanilhaStorage.listar(c);
        for (int i = 0; i < locais.length(); i++) {
            JSONObject p = locais.optJSONObject(i);
            if (p != null) idsAqui.add(p.optLong("id"));
        }
        int substituidas = 0;
        for (int i = 0; i < planilhas.length(); i++) {
            if (idsAqui.contains(planilhas.getJSONObject(i).optLong("id"))) substituidas++;
        }

        JSONObject raiz = raiz(texto);
        int recorrencias = 0;
        boolean saldoInicial = false;
        if (raiz != null) {
            JSONArray rs = raiz.optJSONArray("recorrencias");
            JSONArray aqui = RecorrenciaStorage.listar(c);
            java.util.Set<Long> idsRec = new java.util.HashSet<>();
            for (int i = 0; i < aqui.length(); i++) {
                JSONObject r = aqui.optJSONObject(i);
                if (r != null) idsRec.add(r.optLong("id"));
            }
            if (rs != null) for (int i = 0; i < rs.length(); i++) {
                JSONObject r = rs.optJSONObject(i);
                if (r != null && idsRec.contains(r.optLong("id"))) recorrencias++;
            }
            JSONObject si = raiz.optJSONObject("saldoInicial");
            saldoInicial = si != null && SaldoInicial.temValor(c)
                    && (si.optLong("banco") != SaldoInicial.banco(c) || si.optLong("dinheiro") != SaldoInicial.dinheiro(c));
        }
        boolean temDados = locais.length() > 0 || RecorrenciaStorage.listar(c).length() > 0 || SaldoInicial.temValor(c);
        return new Analise(planilhas.length(), substituidas, recorrencias, saldoInicial, temDados);
    }

    /** Salva as planilhas do backup. Quem tem o mesmo id é substituído; as outras são adicionadas. */
    public static int importar(Context c, String texto) throws JSONException {
        JSONArray planilhas = ler(texto);
        for (int i = 0; i < planilhas.length(); i++) {
            PlanilhaStorage.salvar(c, planilhas.getJSONObject(i));
        }
        JSONObject raiz = raiz(texto);
        if (raiz != null) {
            JSONArray recorrencias = raiz.optJSONArray("recorrencias");
            if (recorrencias != null) for (int i = 0; i < recorrencias.length(); i++) {
                JSONObject r = recorrencias.optJSONObject(i);
                if (r != null) RecorrenciaStorage.salvar(c, r);
            }
            JSONObject si = raiz.optJSONObject("saldoInicial");   // backups antigos não têm
            if (si != null) SaldoInicial.definir(c, Math.max(0, si.optLong("banco")), Math.max(0, si.optLong("dinheiro")));
        }
        return planilhas.length();
    }
}
