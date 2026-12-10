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

/** Gráfico de pizza dos gastos por categoria (com legenda). Também é usado pelo PDF. */
public class PizzaView extends View {

    private List<Categorias.Fatia> fatias = new ArrayList<>();
    private long total = 0;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint texto = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public PizzaView(Context context) {
        this(context, null);
    }

    public PizzaView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setDados(List<Categorias.Fatia> fatias, long total) {
        this.fatias = fatias;
        this.total = total;
        requestLayout();
        invalidate();
    }

    private float dp(float n) {
        return n * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        float h = (fatias.isEmpty() || total <= 0) ? dp(70) : dp(170) + fatias.size() * dp(24);
        setMeasuredDimension(w, (int) h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        texto.setTextSize(dp(12));
        if (fatias.isEmpty() || total <= 0) {
            texto.setColor(getContext().getColor(R.color.texto_suave));
            texto.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Adicione gastos para ver o gráfico.", w / 2, dp(40), texto);
            return;
        }

        desenhar(canvas, w / 2, dp(80), dp(70), fatias, total, paint, getContext().getColor(R.color.bg_cartao));

        float y = dp(176);
        for (Categorias.Fatia f : fatias) {
            paint.setColor(f.cor);
            canvas.drawRect(dp(4), y - dp(10), dp(16), y + dp(2), paint);

            texto.setColor(getContext().getColor(R.color.texto));
            texto.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(f.nome, dp(24), y, texto);

            texto.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(Dinheiro.formatar(f.centavos) + "  (" + Categorias.percentual(f.centavos, total) + ")",
                    w - dp(4), y, texto);
            y += dp(24);
        }
    }

    /** Desenha só a pizza (sem legenda). Usado na tela e no PDF. "separador" é a cor da linha entre as fatias. */
    public static void desenhar(Canvas c, float cx, float cy, float r,
                                List<Categorias.Fatia> fatias, long total, Paint p, int separador) {
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
        float inicio = -90;
        for (Categorias.Fatia f : fatias) {
            float angulo = 360f * f.centavos / total;
            p.setStyle(Paint.Style.FILL);
            p.setColor(f.cor);
            c.drawArc(oval, inicio, angulo, true, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, r / 50f));
            p.setColor(separador);
            c.drawArc(oval, inicio, angulo, true, p);
            inicio += angulo;
        }
        p.setStyle(Paint.Style.FILL);
    }
}
