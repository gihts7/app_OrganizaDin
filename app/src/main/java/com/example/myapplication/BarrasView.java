package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Gráfico de barras: ganhos (verde) e gastos (vermelho) de cada mês. */
public class BarrasView extends View {

    private List<Estatisticas.Mes> meses = new ArrayList<>();
    private final Paint barra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public BarrasView(Context context) {
        this(context, null);
    }

    public BarrasView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setDados(List<Estatisticas.Mes> meses) {
        this.meses = meses;
        requestLayout();
        invalidate();
    }

    private float dp(float n) {
        return n * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (int) (meses.isEmpty() ? dp(80) : dp(200)));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        texto.setTextAlign(Paint.Align.CENTER);

        if (meses.isEmpty()) {
            texto.setTextSize(dp(12));
            texto.setColor(getContext().getColor(R.color.texto_suave));
            canvas.drawText("Informe o mês de referência nas planilhas", w / 2, dp(34), texto);
            canvas.drawText("para ver este gráfico.", w / 2, dp(52), texto);
            return;
        }

        long max = 1;
        for (Estatisticas.Mes m : meses) max = Math.max(max, Math.max(m.ganhos, m.gastos));

        float pad = dp(4), topo = dp(20), base = h - dp(26);
        float altura = base - topo, grupo = (w - 2 * pad) / meses.size();
        float larg = Math.min(dp(22), grupo / 2 - dp(3));

        for (int i = 0; i < meses.size(); i++) {
            Estatisticas.Mes m = meses.get(i);
            float cx = pad + grupo * i + grupo / 2;
            desenharBarra(canvas, cx - larg - dp(1), larg, base, altura, m.ganhos, max, getContext().getColor(R.color.verde));
            desenharBarra(canvas, cx + dp(1), larg, base, altura, m.gastos, max, getContext().getColor(R.color.vermelho));

            texto.setTextSize(dp(10));
            texto.setColor(getContext().getColor(R.color.texto_suave));
            canvas.drawText(m.rotulo(), cx, h - dp(8), texto);
        }

        barra.setColor(getContext().getColor(R.color.borda));
        barra.setStrokeWidth(dp(1));
        canvas.drawLine(pad, base, w - pad, base, barra);
    }

    private void desenharBarra(Canvas c, float esquerda, float larg, float base, float altura,
                               long valor, long max, int cor) {
        if (valor <= 0) return;
        float alturaBarra = Math.max(dp(2), altura * valor / max);
        barra.setStyle(Paint.Style.FILL);
        barra.setColor(cor);
        c.drawRoundRect(new RectF(esquerda, base - alturaBarra, esquerda + larg, base), dp(3), dp(3), barra);

        texto.setTextSize(dp(8.5f));
        texto.setColor(getContext().getColor(R.color.texto));
        c.drawText(Dinheiro.compacto(valor), esquerda + larg / 2, base - alturaBarra - dp(3), texto);
    }
}
