package com.example.myapplication;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONException;

/** Transferência entre saldo bancário e dinheiro físico. */
public class TransferenciaActivity extends AppCompatActivity {

    // posição 0 = banco, posição 1 = dinheiro físico
    private static final String[] LADOS = {"Saldo bancário", "Saldo de dinheiro físico"};

    private Spinner origem, destino;
    private EditText valor;
    private TextView disponivel, erro;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.transferencia);
        VisualHelper.aplicarBarrasSistema(findViewById(R.id.rootTransferencia));
        VisualHelper.instalarToque(findViewById(R.id.rootTransferencia));

        origem = findViewById(R.id.spnOrigem);
        destino = findViewById(R.id.spnDestino);
        valor = findViewById(R.id.edtValorTransferencia);
        disponivel = findViewById(R.id.txtDisponivel);
        erro = findViewById(R.id.txtErroTransferencia);

        origem.setAdapter(Tema.adaptador(this, LADOS));
        destino.setAdapter(Tema.adaptador(this, LADOS));
        origem.setSelection(1);  // dinheiro físico -> saldo bancário
        destino.setSelection(0);

        // com só dois saldos, mudar um lado inverte o outro (origem e destino nunca ficam iguais)
        origem.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (destino.getSelectedItemPosition() == pos) destino.setSelection(1 - pos);
                atualizarDisponivel();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
        destino.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (origem.getSelectedItemPosition() == pos) origem.setSelection(1 - pos);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        valor.addTextChangedListener(new MascaraDinheiro(valor, () -> erro.setVisibility(View.GONE)));
        findViewById(R.id.btnVoltarTransf).setOnClickListener(v -> finish());
        findViewById(R.id.btnConfirmarTransferencia).setOnClickListener(v -> transferir());

        ViewGroup conteudo = findViewById(R.id.conteudoTransferencia);
        if (conteudo != null) VisualHelper.animarFilhos(conteudo);
    }

    @Override
    protected void onResume() {
        super.onResume();
        atualizarDisponivel();
    }

    private String tipo(Spinner s) {
        return s.getSelectedItemPosition() == 0 ? Locais.BANCO : Locais.DINHEIRO;
    }

    private void atualizarDisponivel() {
        long disp = Locais.saldoTotal(this, PlanilhaStorage.listar(this), tipo(origem));
        disponivel.setText("Disponível na origem: " + Dinheiro.formatar(disp));
    }

    private void mostrarErro(String texto) {
        erro.setText(texto);
        erro.setVisibility(View.VISIBLE);
    }

    private void transferir() {
        erro.setVisibility(View.GONE);
        long centavos;
        try {
            centavos = Dinheiro.parse(valor.getText().toString().trim());
        } catch (Exception e) {
            mostrarErro("Informe um valor válido. Ex.: 50,00");
            return;
        }
        if (centavos <= 0) {
            mostrarErro("Use um valor maior que zero.");
            return;
        }
        String de = tipo(origem), para = tipo(destino);
        if (de.equals(para)) {
            mostrarErro("Origem e destino precisam ser diferentes.");
            return;
        }
        long disp = Locais.saldoTotal(this, PlanilhaStorage.listar(this), de);
        if (centavos > disp) {
            mostrarErro("Saldo insuficiente na origem. Disponível: " + Dinheiro.formatar(disp) + ".");
            return;
        }
        try {
            Transferencia.transferir(this, de, para, centavos);
            Toast.makeText(this, "Transferência realizada!", Toast.LENGTH_SHORT).show();
            finish();
        } catch (JSONException e) {
            mostrarErro("Não foi possível realizar a transferência.");
        }
    }
}
