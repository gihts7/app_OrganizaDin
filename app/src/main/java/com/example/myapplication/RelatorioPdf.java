package com.example.myapplication;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Date;
import java.util.Locale;

/**
 * Gera o relatório (ganhos, gastos e saldo) de uma planilha em PDF (A4)
 * usando apenas a API nativa do Android (android.graphics.pdf.PdfDocument).
 */
public class RelatorioPdf {

    private static final Locale PT_BR = new Locale("pt", "BR");

    // Página A4 em pontos (1/72")
    private static final int W = 595, H = 842, M = 40;

    private static final int ROXO_ESCURO = 0xFF4B3F72;
    private static final int ROXO_MEDIO = 0xFF6D5AA6;
    private static final int CINZA = 0xFF80749E;
    private static final int LAVANDA = 0xFFE9E4FB;
    private static final int LINHA = 0xFFDCCFF7;
    private static final int VERDE = 0xFF50856B;
    private static final int VERMELHO = 0xFFC56D83;

    // ---------------------------------------------------------------- API pública

    /** Data de criação da planilha. Planilhas antigas (sem o campo "criada") usam o id, que é o instante de criação. */
    public static long criadaEm(JSONObject p) {
        return p.optLong("criada", p.optLong("id"));
    }

    public static String formatarData(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", PT_BR).format(new Date(millis));
    }

    /** Gera o PDF e pergunta se o usuário quer abrir ou compartilhar/salvar. */
    public static void gerarEMostrar(Activity act, JSONObject planilha) {
        final String nome = planilha.optString("nome", "Minha planilha");
        final Uri uri;
        try {
            File arquivo = new RelatorioPdf(planilha).gerar(act);
            uri = FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", arquivo);
        } catch (Exception e) {
            Toast.makeText(act, "Não foi possível gerar o PDF.", Toast.LENGTH_LONG).show();
            return;
        }

        mostrarOpcoes(act, uri, nome, "Relatório - " + nome);
    }

    /** Histórico mensal do patrimônio em PDF (mesmo visual e mesmo "Abrir / Compartilhar" dos relatórios). */
    public static void gerarHistoricoEMostrar(Activity act, List<HistoricoPatrimonio.Registro> registros) {
        final Uri uri;
        try {
            File arquivo = new RelatorioPdf(null).gerarHistorico(act, registros);
            uri = FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", arquivo);
        } catch (Exception e) {
            Toast.makeText(act, "Não foi possível gerar o PDF.", Toast.LENGTH_LONG).show();
            return;
        }
        mostrarOpcoes(act, uri, "Histórico do patrimônio", "Histórico do patrimônio");
    }

    /** Diálogo "Relatório pronto": abrir o PDF ou compartilhar / salvar. */
    private static void mostrarOpcoes(Activity act, Uri uri, String nome, String assunto) {
        new AlertDialog.Builder(act)
                .setTitle("Relatório pronto")
                .setMessage(nome)
                .setNegativeButton("Fechar", null)
                .setNeutralButton("Compartilhar / salvar", (d, w) -> {
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType("application/pdf");
                    s.putExtra(Intent.EXTRA_STREAM, uri);
                    s.putExtra(Intent.EXTRA_SUBJECT, assunto);
                    s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    act.startActivity(Intent.createChooser(s, "Compartilhar relatório"));
                })
                .setPositiveButton("Abrir", (d, w) -> {
                    Intent v = new Intent(Intent.ACTION_VIEW);
                    v.setDataAndType(uri, "application/pdf");
                    v.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        act.startActivity(v);
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(act, "Nenhum app para abrir PDF. Use \"Compartilhar / salvar\".",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    // ---------------------------------------------------------------- geração

    private final JSONObject planilha;
    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private Canvas canvas;
    private int numPagina = 0;
    private float y;

    private final TextPaint pTexto = paint(11, ROXO_ESCURO, false);
    private final TextPaint pNegrito = paint(11, ROXO_ESCURO, true);
    private final TextPaint pPequeno = paint(9, CINZA, false);
    private final TextPaint pValor = paint(11, ROXO_ESCURO, false);
    private final TextPaint pValorNegrito = paint(11, ROXO_ESCURO, true);
    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    private RelatorioPdf(JSONObject planilha) {
        this.planilha = planilha;
        pValor.setTextAlign(Paint.Align.RIGHT);
        pValorNegrito.setTextAlign(Paint.Align.RIGHT);
        pStroke.setStyle(Paint.Style.STROKE);
        pStroke.setStrokeWidth(0.7f);
        pStroke.setColor(LINHA);
    }

    private static TextPaint paint(float size, int color, boolean bold) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return p;
    }

    private File gerar(Activity act) throws IOException {
        String nome = planilha.optString("nome", "Minha planilha");
        // transferências não são ganho nem gasto comum: saem destas tabelas e aparecem em seção própria
        JSONArray ganhosBrutos = planilha.optJSONArray("ganhos");
        JSONArray ganhos = new JSONArray();
        if (ganhosBrutos != null) {
            for (int i = 0; i < ganhosBrutos.length(); i++) {
                JSONObject item = ganhosBrutos.optJSONObject(i);
                if (item != null && !item.optBoolean("excluida", false) && !Dinheiro.ehTransferencia(item)
                        && Dinheiro.recebido(item)) ganhos.put(item); // só ganhos já recebidos
            }
        }
        // o PDF mostra só os gastos realmente pagos (os pendentes ficam de fora)
        JSONArray gastosBrutos = planilha.optJSONArray("gastos");
        JSONArray gastos = new JSONArray();
        if (gastosBrutos != null) {
            for (int i = 0; i < gastosBrutos.length(); i++) {
                JSONObject item = gastosBrutos.optJSONObject(i);
                if (item != null && !item.optBoolean("excluida", false) && !Dinheiro.ehTransferencia(item)
                        && item.optBoolean("pago", true)) gastos.put(item);
            }
        }
        long pendentes = Dinheiro.somaPendentes(gastosBrutos);
        long aReceber = Dinheiro.somaAReceber(ganhosBrutos);
        long liquido = Dinheiro.somaTransferencias(ganhosBrutos, gastosBrutos);
        boolean temTransf = Transferencia.contarTransferencias(planilha) > 0;
        long totalGanhos = soma(ganhos), totalGastos = soma(gastos), saldo = totalGanhos - totalGastos + liquido;

        novaPagina();
        cabecalho(nome);
        secao("Ganhos", ganhos, VERDE, "Total de ganhos", totalGanhos);
        if (aReceber > 0) {
            garantir(16);
            canvas.drawText("Não inclui " + money(aReceber) + " em ganhos a receber (ainda não recebidos).", M + 6, y + 10, pPequeno);
            y += 16;
        }
        y += 14;
        secao("Gastos", gastos, VERMELHO, "Total de gastos", totalGastos);
        if (pendentes > 0) {
            garantir(16);
            canvas.drawText("Não inclui " + money(pendentes) + " em gastos pendentes (ainda não pagos).", M + 6, y + 10, pPequeno);
            y += 16;
        }
        y += 14;
        if (temTransf) {
            secaoTransferencias(ganhosBrutos, gastosBrutos, liquido);
            y += 14;
        }
        graficoCategorias(gastos, totalGastos);
        y += 18;
        resumo(totalGanhos, totalGastos, saldo, planilha.optLong("metaCentavos", 0), temTransf, liquido);
        rodape();
        doc.finishPage(page);

        String seguro = nome.replaceAll("[^\\p{L}\\p{N}_-]+", "_");
        if (seguro.length() > 40) seguro = seguro.substring(0, 40);
        return gravar(act, "Relatorio_" + seguro + ".pdf");
    }

    /** Grava o PDF na pasta de cache (já liberada no FileProvider) e fecha o documento. */
    private File gravar(Activity act, String nomeArquivo) throws IOException {
        File dir = new File(act.getCacheDir(), "relatorios");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Sem pasta de cache");
        File saida = new File(dir, nomeArquivo);
        try (FileOutputStream out = new FileOutputStream(saida)) {
            doc.writeTo(out);
        } finally {
            doc.close();
        }
        return saida;
    }

    // ---------------------------------------------------------------- histórico do patrimônio

    // colunas da tabela (bordas direitas dos valores)
    private static final float COL_PATRIMONIO = M + 255, COL_BANCO = M + 390, COL_DINHEIRO = W - M - 6;

    private File gerarHistorico(Activity act, List<HistoricoPatrimonio.Registro> registros) throws IOException {
        novaPagina();
        faixa();
        y = 108;
        canvas.drawText("Histórico do patrimônio", M, y + 14, paint(17, ROXO_ESCURO, true));
        y += 24;
        canvas.drawText("Fechamento de cada mês (máximo de " + HistoricoPatrimonio.LIMITE + " meses).", M, y + 9, pPequeno);
        y += 16;
        canvas.drawText("Relatório gerado em: " + formatarData(System.currentTimeMillis()), M, y + 9, pPequeno);
        y += 28;
        cabecalhoTabelaHistorico();

        boolean aproximado = false, comInicial = false;
        for (HistoricoPatrimonio.Registro r : registros) {
            int paginaAntes = numPagina;
            garantir(24);
            if (numPagina != paginaAntes) cabecalhoTabelaHistorico(); // repete o cabeçalho da tabela na página nova
            aproximado |= r.aproximado;
            comInicial |= r.temSaldoInicial();

            canvas.drawText(r.rotulo() + (r.aproximado ? " *" : "") + (r.temSaldoInicial() ? " †" : ""), M + 6, y + 15, pTexto);
            pValorNegrito.setColor(r.patrimonio < 0 ? VERMELHO : ROXO_ESCURO);
            canvas.drawText(money(r.patrimonio), COL_PATRIMONIO, y + 15, pValorNegrito);
            pValorNegrito.setColor(ROXO_ESCURO);
            canvas.drawText(money(r.banco), COL_BANCO, y + 15, pValor);
            canvas.drawText(money(r.dinheiro), COL_DINHEIRO, y + 15, pValor);
            y += 24;
            canvas.drawLine(M, y, W - M, y, pStroke);
        }

        if (aproximado) {
            StaticLayout nota = layout(HistoricoPatrimonio.NOTA_APROXIMADO, pPequeno, W - 2 * M - 12);
            garantir(nota.getHeight() + 14);
            y += 10;
            draw(nota, M + 6, y);
            y += nota.getHeight();
        }
        if (comInicial) {
            StaticLayout nota = layout(HistoricoPatrimonio.NOTA_SALDO_INICIAL, pPequeno, W - 2 * M - 12);
            garantir(nota.getHeight() + 14);
            y += 8;
            draw(nota, M + 6, y);
            y += nota.getHeight();
        }
        rodape();
        doc.finishPage(page);
        return gravar(act, "Historico_patrimonio.pdf");
    }

    private void cabecalhoTabelaHistorico() {
        pFill.setColor(LAVANDA);
        canvas.drawRect(M, y, W - M, y + 18, pFill);
        canvas.drawText("Mês", M + 6, y + 12.5f, pPequeno);
        TextPaint pv = paint(9, CINZA, false);
        pv.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("Patrimônio total", COL_PATRIMONIO, y + 12.5f, pv);
        canvas.drawText("Saldo bancário", COL_BANCO, y + 12.5f, pv);
        canvas.drawText("Dinheiro físico", COL_DINHEIRO, y + 12.5f, pv);
        y += 18;
    }

    private void novaPagina() {
        if (page != null) {
            rodape();
            doc.finishPage(page);
        }
        numPagina++;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, numPagina).create());
        canvas = page.getCanvas();
        y = M;
    }

    private void garantir(float altura) {
        if (y + altura > H - M - 14) novaPagina();
    }

    private void rodape() {
        canvas.drawText("OrganizaDin  •  Página " + numPagina, M, H - 24, pPequeno);
    }

    /** Faixa roxa do topo (logo em texto e "Relatório financeiro"), igual em todos os PDFs. */
    private void faixa() {
        pFill.setColor(ROXO_MEDIO);
        canvas.drawRect(0, 0, W, 78, pFill);
        TextPaint titulo = paint(22, 0xFFFFFFFF, true);
        canvas.drawText("OrganizaDin", M, 38, titulo);
        TextPaint sub = paint(11, 0xFFE9E4FB, false);
        canvas.drawText("Relatório financeiro", M, 58, sub);
    }

    private void cabecalho(String nome) {
        faixa();
        y = 108;

        TextPaint nomePaint = paint(17, ROXO_ESCURO, true);
        StaticLayout l = layout(nome, nomePaint, W - 2 * M);
        draw(l, M, y);
        y += l.getHeight() + 6;

        canvas.drawText("Planilha criada em: " + formatarData(criadaEm(planilha)), M, y + 9, pPequeno);
        y += 16;
        canvas.drawText("Relatório gerado em: " + formatarData(System.currentTimeMillis()), M, y + 9, pPequeno);
        y += 28;
    }

    private void secao(String titulo, JSONArray itens, int cor, String rotuloTotal, long total) {
        garantir(70);
        TextPaint pt = paint(14, cor, true);
        canvas.drawText(titulo, M, y + 12, pt);
        y += 22;

        pFill.setColor(LAVANDA);
        canvas.drawRect(M, y, W - M, y + 18, pFill);
        canvas.drawText("Descrição", M + 6, y + 12.5f, pPequeno);
        TextPaint pv = paint(9, CINZA, false);
        pv.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("Valor", W - M - 6, y + 12.5f, pv);
        y += 18;

        boolean vazio = true;
        int larguraDesc = W - 2 * M - 12 - 110;
        if (itens != null) {
            for (int i = 0; i < itens.length(); i++) {
                JSONObject it = itens.optJSONObject(i);
                if (it == null) continue;
                vazio = false;
                StaticLayout l = layout(it.optString("descricao"), pTexto, larguraDesc);
                String info = Categorias.info(it); // "Alimentação  •  12/11/2026"
                float h = l.getHeight() + (info.isEmpty() ? 10 : 22);
                garantir(h);
                draw(l, M + 6, y + 5);
                canvas.drawText(money(Dinheiro.centavos(it)), W - M - 6, y + 5 + l.getLineBaseline(0), pValor);
                if (!info.isEmpty()) canvas.drawText(info, M + 6, y + 5 + l.getHeight() + 9, pPequeno);
                y += h;
                canvas.drawLine(M, y, W - M, y, pStroke);
            }
        }
        if (vazio) {
            garantir(24);
            canvas.drawText("Nenhum item.", M + 6, y + 16, pPequeno);
            y += 24;
        }

        garantir(26);
        y += 4;
        canvas.drawText(rotuloTotal, M + 6, y + 15, pNegrito);
        pValorNegrito.setColor(cor);
        canvas.drawText(money(total), W - M - 6, y + 15, pValorNegrito);
        pValorNegrito.setColor(ROXO_ESCURO);
        y += 22;
    }

    /** Pizza dos gastos por categoria, com legenda ao lado. */
    private void graficoCategorias(JSONArray gastos, long total) {
        List<Categorias.Fatia> fatias = Categorias.agrupar(gastos);
        if (total <= 0 || fatias.isEmpty()) return;

        float r = 52;
        float altura = Math.max(2 * r + 20, fatias.size() * 18 + 30);
        garantir(altura + 26);
        canvas.drawText("Gastos por categoria", M, y + 12, paint(14, ROXO_MEDIO, true));
        y += 26;

        PizzaView.desenhar(canvas, M + r + 10, y + r + 4, r, fatias, total, pFill, 0xFFFFFFFF);

        float lx = M + 2 * r + 40, ly = y + 8;
        for (Categorias.Fatia f : fatias) {
            pFill.setColor(f.cor);
            canvas.drawRect(lx, ly, lx + 9, ly + 9, pFill);
            canvas.drawText(f.nome, lx + 15, ly + 8.5f, pTexto);
            canvas.drawText(money(f.centavos) + "  (" + Categorias.percentual(f.centavos, total) + ")",
                    W - M - 6, ly + 8.5f, pValor);
            ly += 18;
        }
        y += altura;
    }

    /** Transferências da planilha: entradas (+) e saídas (−), com o total líquido. */
    private void secaoTransferencias(JSONArray ganhosBrutos, JSONArray gastosBrutos, long liquido) {
        garantir(70);
        canvas.drawText("Transferências", M, y + 12, paint(14, ROXO_MEDIO, true));
        y += 22;

        pFill.setColor(LAVANDA);
        canvas.drawRect(M, y, W - M, y + 18, pFill);
        canvas.drawText("Descrição", M + 6, y + 12.5f, pPequeno);
        TextPaint pv = paint(9, CINZA, false);
        pv.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("Valor", W - M - 6, y + 12.5f, pv);
        y += 18;

        int larguraDesc = W - 2 * M - 12 - 110;
        for (int lado = 0; lado < 2; lado++) { // 0 = entradas (ganhos), 1 = saídas (gastos)
            JSONArray itens = lado == 0 ? ganhosBrutos : gastosBrutos;
            if (itens == null) continue;
            for (int i = 0; i < itens.length(); i++) {
                JSONObject it = itens.optJSONObject(i);
                if (!Dinheiro.ehTransferencia(it)) continue;
                StaticLayout l = layout(it.optString("descricao"), pTexto, larguraDesc);
                String info = Categorias.info(it);
                float h = l.getHeight() + (info.isEmpty() ? 10 : 22);
                garantir(h);
                draw(l, M + 6, y + 5);
                pValor.setColor(lado == 0 ? VERDE : VERMELHO);
                canvas.drawText((lado == 0 ? "+ " : "− ") + money(Dinheiro.centavos(it)), W - M - 6, y + 5 + l.getLineBaseline(0), pValor);
                pValor.setColor(ROXO_ESCURO);
                if (!info.isEmpty()) canvas.drawText(info, M + 6, y + 5 + l.getHeight() + 9, pPequeno);
                y += h;
                canvas.drawLine(M, y, W - M, y, pStroke);
            }
        }

        garantir(26);
        y += 4;
        canvas.drawText("Total líquido", M + 6, y + 15, pNegrito);
        pValorNegrito.setColor(liquido < 0 ? VERMELHO : VERDE);
        canvas.drawText((liquido < 0 ? "− " : "+ ") + money(Math.abs(liquido)), W - M - 6, y + 15, pValorNegrito);
        pValorNegrito.setColor(ROXO_ESCURO);
        y += 22;
    }

    private void resumo(long ganhos, long gastos, long saldo, long meta, boolean temTransf, long transf) {
        float t = temTransf ? 18 : 0;                // linha das transferências
        float extra = (meta > 0 ? 34 : 0) + t;       // + espaço da linha da meta
        garantir(112 + extra);
        pFill.setColor(LAVANDA);
        canvas.drawRoundRect(new RectF(M, y, W - M, y + 100 + extra), 10, 10, pFill);
        float x1 = M + 14, x2 = W - M - 14;

        canvas.drawText("Resumo", x1, y + 22, paint(13, ROXO_MEDIO, true));
        canvas.drawText("Total de ganhos", x1, y + 42, pTexto);
        pValor.setColor(VERDE);
        canvas.drawText(money(ganhos), x2, y + 42, pValor);
        canvas.drawText("Total de gastos", x1, y + 60, pTexto);
        pValor.setColor(VERMELHO);
        canvas.drawText(money(gastos), x2, y + 60, pValor);
        pValor.setColor(ROXO_ESCURO);
        if (temTransf) {
            canvas.drawText("Transferências (líquido)", x1, y + 78, pTexto);
            canvas.drawText((transf < 0 ? "− " : "+ ") + money(Math.abs(transf)), x2, y + 78, pValor);
        }

        canvas.drawLine(x1, y + 68 + t, x2, y + 68 + t, pStroke);
        TextPaint ps = paint(13, ROXO_ESCURO, true);
        canvas.drawText("Saldo final", x1, y + 87 + t, ps);
        pValorNegrito.setTextSize(13);
        pValorNegrito.setColor(saldo < 0 ? VERMELHO : ROXO_MEDIO);
        canvas.drawText(money(saldo), x2, y + 87 + t, pValorNegrito);
        pValorNegrito.setTextSize(11);
        pValorNegrito.setColor(ROXO_ESCURO);

        if (meta > 0) {
            canvas.drawLine(x1, y + 97 + t, x2, y + 97 + t, pStroke);
            canvas.drawText("Meta de saldo", x1, y + 114 + t, pTexto);
            canvas.drawText(money(meta), x2, y + 114 + t, pValor);
            boolean ok = saldo >= meta;
            String status = ok ? "Saldo dentro da meta (" + money(saldo - meta) + " acima)."
                    : "Saldo " + money(meta - saldo) + " abaixo da meta.";
            canvas.drawText(status, x1, y + 128 + t, paint(10, ok ? VERDE : VERMELHO, false));
        }
        y += 100 + extra;
    }

    // ---------------------------------------------------------------- utilitários

    private static StaticLayout layout(String texto, TextPaint p, int largura) {
        return StaticLayout.Builder.obtain(texto, 0, texto.length(), p, largura)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build();
    }

    private void draw(StaticLayout l, float x, float topo) {
        canvas.save();
        canvas.translate(x, topo);
        l.draw(canvas);
        canvas.restore();
    }

    private static long soma(JSONArray a) {
        return Dinheiro.soma(a);
    }

    private static String money(long centavos) {
        return Dinheiro.formatar(centavos);
    }
}
