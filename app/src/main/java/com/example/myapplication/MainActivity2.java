package com.example.myapplication;
import android.content.Intent; import android.net.Uri; import android.os.Bundle; import android.text.Editable; import android.text.TextWatcher; import android.view.Gravity; import android.view.View; import android.widget.*; import androidx.activity.result.ActivityResultLauncher; import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.*; import androidx.activity.EdgeToEdge; import org.json.*; import java.text.Collator; import java.text.Normalizer; import java.util.ArrayList; import java.util.Collections; import java.util.List; import java.util.Locale;
public class MainActivity2 extends AppCompatActivity {
 private boolean dinheiro=false;          // true = tela do dinheiro físico (sem mês e sem recorrência)
 private String modo=Locais.BANCO;
 private LinearLayout lista;
 private EditText busca;
 private Spinner ordenar;
  private static final String[] ORDEM={"Mais recentes","Mais antigas","Nome (A-Z)","Nome (Z-A)"};

 // seletor de arquivo para importar o backup
 private final ActivityResultLauncher<String[]> escolherArquivo=registerForActivityResult(
     new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)importar(uri);});

 @Override protected void onCreate(Bundle b){
   super.onCreate(b);
   EdgeToEdge.enable(this);
   setContentView(R.layout.minhas_planilhas);
   VisualHelper.aplicarBarrasSistema(findViewById(R.id.main));
   VisualHelper.instalarToque(findViewById(R.id.main));
   VisualHelper.animarEntrada(findViewById(R.id.imageView4), 80);
   VisualHelper.animarEntrada(findViewById(R.id.textView8), 140);
   lista=findViewById(R.id.listaPlanilhas);
   dinheiro=Locais.DINHEIRO.equals(getIntent().getStringExtra("modo"));
   modo=dinheiro?Locais.DINHEIRO:Locais.BANCO;
   if(dinheiro){
     ((TextView)findViewById(R.id.textView17)).setText("Dinheiro físico");
     ((TextView)findViewById(R.id.txtApoioLista)).setText("Controle o dinheiro que você tem em mãos.");
   }
   busca=findViewById(R.id.edtBusca);
   ordenar=findViewById(R.id.spnOrdenar);
   findViewById(R.id.btnNovaPlanilha).setOnClickListener(v->{startActivity(new Intent(this,MainActivity5.class).putExtra("modo",modo)); overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out);});
   TextView sair=findViewById(R.id.textView8);
   if(sair!=null)sair.setOnClickListener(v->finish());

   ordenar.setAdapter(Tema.adaptador(this,ORDEM));
   ordenar.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
     @Override public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){carregar();}
     @Override public void onNothingSelected(AdapterView<?> parent){}
   });
   busca.addTextChangedListener(new TextWatcher(){
     @Override public void beforeTextChanged(CharSequence s,int a,int c,int d){}
     @Override public void onTextChanged(CharSequence s,int a,int c,int d){}
     @Override public void afterTextChanged(Editable s){carregar();}
   });
   findViewById(R.id.btnResumoGeral).setOnClickListener(v->{startActivity(new Intent(this,ResumoActivity.class).putExtra("modo",modo)); overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out);});
   findViewById(R.id.btnExportar).setOnClickListener(v->menuExportar());
   findViewById(R.id.btnImportar).setOnClickListener(v->escolherArquivo.launch(new String[]{"*/*"}));
 }
 @Override protected void onResume(){super.onResume();if(!dinheiro)RecorrenciaStorage.aplicarTodas(this);carregar();}

 private void carregar(){
   lista.removeAllViews();
   JSONArray a=Locais.filtrar(PlanilhaStorage.listar(this),modo);
   if(a.length()==0){
     mensagem(dinheiro?"Você ainda não tem planilhas de dinheiro físico.\nToque em Nova planilha para começar!":"Você ainda não tem planilhas.\nToque em Nova planilha para começar!");
     return;
   }
   String termo=normalizar(busca.getText().toString().trim());
   List<JSONObject> itens=new ArrayList<>();
   for(int i=0;i<a.length();i++){
     JSONObject p=a.optJSONObject(i);
     if(p!=null&&normalizar(p.optString("nome","")).contains(termo))itens.add(p);
   }
   ordenarLista(itens);
   // planilhas fixadas ficam sempre no topo (a fixada por último primeiro)
   List<JSONObject> fixadas=new ArrayList<>(),demais=new ArrayList<>();
   for(JSONObject p:itens){
     if(p.optBoolean("fixada",false))fixadas.add(p);
     else demais.add(p);
   }
   PlanilhaStorage.ordenarFixadas(fixadas);
   itens.clear();
   itens.addAll(fixadas);
   itens.addAll(demais);
   if(itens.isEmpty()){
     mensagem("Nenhuma planilha encontrada.");
     return;
   }
   // com planilhas fixadas, separa em "Fixadas" e "Outras planilhas"
   if(!fixadas.isEmpty())secao("📌  FIXADAS");
   for(JSONObject p:fixadas)cartao(p);
   if(!fixadas.isEmpty()&&!demais.isEmpty())secao("OUTRAS PLANILHAS");
   for(JSONObject p:demais)cartao(p);
 }

 private void secao(String titulo){
   TextView t=new TextView(this);
   t.setText(titulo);
   t.setTextColor(getColor(R.color.texto_suave));
   t.setTextSize(11);
   t.setTypeface(null,1);
   t.setLetterSpacing(0.08f);
   t.setPadding(dp(4),dp(4),0,dp(8));
   lista.addView(t);
 }

 private void mensagem(String texto){
   TextView t=new TextView(this);
   t.setText(texto);
   t.setTextColor(getColor(R.color.texto_suave));
   t.setTextSize(14);
   t.setGravity(Gravity.CENTER);
   t.setPadding(20,50,20,50);
   lista.addView(t);
 }

 // busca sem diferenciar maiúsculas e acentos ("cafe" encontra "Café")
 private String normalizar(String s){
   return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
 }

 private void ordenarLista(List<JSONObject> itens){
   final Collator col=Collator.getInstance(new Locale("pt","BR"));
   col.setStrength(Collator.PRIMARY);
   final int modo=ordenar.getSelectedItemPosition();
   Collections.sort(itens,(x,y)->{
     switch(modo){
       case 1: return Long.compare(RelatorioPdf.criadaEm(x),RelatorioPdf.criadaEm(y));
       case 2: return col.compare(x.optString("nome",""),y.optString("nome",""));
       case 3: return col.compare(y.optString("nome",""),x.optString("nome",""));
       default: return Long.compare(RelatorioPdf.criadaEm(y),RelatorioPdf.criadaEm(x));
     }
   });
 }

 // soma de TODAS as planilhas (a busca não altera o resumo)
 // ---------------------------------------------------------------- exportar / importar

 private void menuExportar(){
   if(PlanilhaStorage.listar(this).length()==0){
     Toast.makeText(this,"Não há planilhas para exportar.",Toast.LENGTH_SHORT).show();
     return;
   }
   new AlertDialog.Builder(this)
       .setTitle("Exportar")
       .setItems(new String[]{"Backup completo (.json)","Planilha para Excel (.csv)"},(d,qual)->{
         try{
           if(qual==0)Backup.compartilhar(this,Backup.exportarJson(this),"application/json");
           else Backup.compartilhar(this,Backup.exportarCsv(this),"text/csv");
         }
         catch(Exception e){
           Toast.makeText(this,"Não foi possível exportar.",Toast.LENGTH_LONG).show();
         }
       })
       .setNegativeButton("Cancelar",null)
       .show();
 }

 private void importar(Uri uri){
   try{
     final String texto=Backup.lerTexto(this,uri);
     final Backup.Analise an=Backup.analisar(this,texto); // valida o arquivo e vê o que seria substituído
     if(an.sobrescreve()){
       confirmarSubstituicao(texto,an);
       return;
     }
     int n=an.total;
     new AlertDialog.Builder(this)
         .setTitle("Importar backup")
         .setMessage("Encontrei "+n+(n==1?" planilha":" planilhas")+" no arquivo. Nada que já existe neste aparelho será substituído. Continuar?")
         .setNegativeButton("Cancelar",null)
         .setPositiveButton("Importar",(d,w)->aplicarImportacao(texto)).show();
   }
   catch(Exception e){
     Toast.makeText(this,"Arquivo inválido. Use um backup (.json) do OrganizaDin.",Toast.LENGTH_LONG).show();
   }
 }

 // Há dados no aparelho que o arquivo vai sobrescrever: aviso em destaque e confirmação explícita
 private void confirmarSubstituicao(String texto,Backup.Analise an){
   java.util.List<String> itens=new java.util.ArrayList<>();
   if(an.substituidas>0)itens.add(an.substituidas+(an.substituidas==1?" planilha":" planilhas")+" deste aparelho (mesmo código)");
   if(an.recorrenciasSubstituidas>0)itens.add(an.recorrenciasSubstituidas+(an.recorrenciasSubstituidas==1?" recorrência":" recorrências"));
   if(an.saldoInicialSubstituido)itens.add("o saldo inicial atual");
   StringBuilder lista=new StringBuilder();   // "a, b e c" (sem String.join, que só existe a partir do Android 8)
   for(int i=0;i<itens.size();i++){
     if(i>0)lista.append(i==itens.size()-1?" e ":", ");
     lista.append(itens.get(i));
   }

   android.text.SpannableStringBuilder msg=new android.text.SpannableStringBuilder("O arquivo tem "+an.total+(an.total==1?" planilha.":" planilhas."));
   int ini=msg.length();
   msg.append("\n\n⚠ Atenção: ao importar, "+lista+" será"+(itens.size()>1||an.substituidas>1||an.recorrenciasSubstituidas>1?"ão":"")+" SUBSTITUÍDO"+(itens.size()>1||an.substituidas>1||an.recorrenciasSubstituidas>1?"S":"")+" pelos dados do arquivo. Isso não pode ser desfeito.");
   msg.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.vermelho)),ini,msg.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
   msg.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),ini,msg.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
   msg.append("\n\nO restante dos dados deste aparelho continua como está"+(an.novas>0?" e "+an.novas+(an.novas==1?" planilha nova será adicionada.":" planilhas novas serão adicionadas."):"."));
   msg.append("\n\nRecomendamos exportar um backup dos dados atuais antes de continuar (botão Exportar).");

   new AlertDialog.Builder(this)
       .setTitle("Substituir dados atuais?")
       .setMessage(msg)
       .setNegativeButton("Cancelar",null)
       .setPositiveButton("Confirmar importação",(d,w)->aplicarImportacao(texto))
       .show();
 }

 private void aplicarImportacao(String texto){
   try{
     int k=Backup.importar(this,texto);
     carregar();
     Toast.makeText(this,k+(k==1?" planilha importada.":" planilhas importadas."),Toast.LENGTH_LONG).show();
   }
   catch(JSONException e){
     Toast.makeText(this,"Não foi possível importar.",Toast.LENGTH_LONG).show();
   }
 }

 private void cartao(JSONObject p){
   long id=p.optLong("id");
   String nome=p.optString("nome","Minha planilha");
   Saldo sd=Saldo.da(p); // já considera as transferências no saldo
   long ganhosTotal=sd.ganhos,pagos=sd.pagos,gastosTotal=sd.pagos+sd.pendentes;
   long saldo=sd.atual(),pendentes=sd.pendentes,previsto=sd.previsto();
   LinearLayout c=new LinearLayout(this);
   c.setGravity(Gravity.CENTER_VERTICAL);
   c.setPadding(dp(12),dp(12),dp(12),dp(12));
   c.setBackgroundResource(p.optBoolean("fixada",false)?R.drawable.bg_card_fixada:R.drawable.bg_card);
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);
   cp.bottomMargin=dp(12);
   c.setLayoutParams(cp);

   TextView ico=new TextView(this);
   ico.setText("▤");
   ico.setTextSize(28);
   ico.setTextColor(getColor(R.color.icone));
   ico.setGravity(Gravity.CENTER);
   ico.setBackgroundResource(R.drawable.bg_icone);
   c.addView(ico,new LinearLayout.LayoutParams(dp(58),dp(58)));

   LinearLayout col=new LinearLayout(this);
   col.setOrientation(1);
   col.setPadding(dp(12),0,dp(4),0);
   c.addView(col,new LinearLayout.LayoutParams(0,-2,1));
   if(p.optBoolean("fixada",false)){
     TextView pin=new TextView(this);
     pin.setText("📌 Fixada");
     pin.setTextColor(getColor(R.color.destaque));
     pin.setTextSize(10);
     pin.setTypeface(null,1);
     col.addView(pin);
   }
   TextView title=new TextView(this);
   title.setText(nome);
   title.setTextColor(getColor(R.color.texto));
   title.setTextSize(14);
   title.setTypeface(null,1);
   col.addView(title);
   TextView sub=new TextView(this);
   sub.setText("Saldo: "+money(saldo));
   sub.setTextColor(getColor(R.color.texto_suave));
   sub.setTextSize(11);
   col.addView(sub);
   if(pendentes>0){
     TextView pend=new TextView(this);
     pend.setText("A pagar: "+money(pendentes));
     pend.setTextColor(getColor(R.color.aviso));
     pend.setTextSize(10);
     col.addView(pend);
   }
   if(sd.aReceber>0){
     TextView receber=new TextView(this);
     receber.setText("A receber: "+money(sd.aReceber));
     receber.setTextColor(getColor(R.color.verde));
     receber.setTextSize(10);
     col.addView(receber);
   }
   long meta=p.optLong("metaCentavos",0);
   if(meta>0){
     int sit=Meta.situacao(previsto,meta);
     TextView alerta=new TextView(this);
     alerta.setText(Meta.mensagem(previsto,meta,pendentes>0||sd.aReceber>0));
     alerta.setTextColor(getColor(sit==Meta.ABAIXO?R.color.vermelho:sit==Meta.ATENCAO?R.color.aviso:R.color.verde));
     alerta.setTextSize(10);
     col.addView(alerta);
   }
   TextView periodo=new TextView(this);periodo.setText(p.optInt("mesReferencia",0)>0?String.format(java.util.Locale.ROOT,"%02d/%d",p.optInt("mesReferencia"),p.optInt("anoReferencia")):"");periodo.setTextColor(getColor(R.color.texto_suave));periodo.setTextSize(10);col.addView(periodo);
   TextView data=new TextView(this);
   data.setText("Criada em "+RelatorioPdf.formatarData(RelatorioPdf.criadaEm(p)));
   data.setTextColor(getColor(R.color.texto_suave));
   data.setTextSize(10);
   col.addView(data);

   TextView pdf=new TextView(this);
   pdf.setText("PDF");
   pdf.setTextColor(getColor(R.color.icone));
   pdf.setTypeface(null,1);
   pdf.setGravity(Gravity.END);
   pdf.setPadding(dp(10),dp(4),dp(4),dp(4));
   TextView fix=new TextView(this);
   fix.setText(p.optBoolean("fixada",false)?"Desafixar":"Fixar");
   fix.setTextColor(getColor(R.color.icone));
   fix.setGravity(Gravity.END);
   fix.setPadding(dp(10),dp(4),dp(4),dp(4));
   TextView dup=new TextView(this);
   dup.setText("Duplicar");
   dup.setTextColor(getColor(R.color.icone));
   dup.setGravity(Gravity.END);
   dup.setPadding(dp(10),dp(4),dp(4),dp(4));
   TextView del=new TextView(this);
   del.setText("Excluir");
   del.setTextColor(getColor(R.color.destaque));
   del.setGravity(Gravity.END);
   del.setPadding(dp(10),dp(4),dp(4),dp(4));
   LinearLayout acoes=new LinearLayout(this);
   acoes.setOrientation(1);
   acoes.setGravity(Gravity.END);
   acoes.addView(pdf);
   acoes.addView(fix);
   acoes.addView(dup);
   acoes.addView(del);
   c.addView(acoes);
   pdf.setOnClickListener(v->RelatorioPdf.gerarEMostrar(this,p));
   fix.setOnClickListener(v->{
     try{
       boolean agora=PlanilhaStorage.alternarFixada(this,p);
       carregar();
       Toast.makeText(this,agora?"Planilha fixada no topo.":"Planilha desafixada.",Toast.LENGTH_SHORT).show();
     }
     catch(JSONException e){
       Toast.makeText(this,"Não foi possível fixar.",Toast.LENGTH_SHORT).show();
     }
   });
   dup.setOnClickListener(v->{
     try{
       PlanilhaStorage.duplicar(this,p);
       RecorrenciaStorage.aplicarTodas(this); // coloca as despesas recorrentes do novo mês (pendentes)
       carregar();
       Toast.makeText(this,dinheiro?"Planilha duplicada! Toque nela para ajustar os valores.":"Planilha duplicada para o mês seguinte! Toque nela para ajustar os valores.",Toast.LENGTH_LONG).show();
     }
     catch(JSONException e){
       Toast.makeText(this,"Não foi possível duplicar.",Toast.LENGTH_SHORT).show();
     }
   });
   c.setOnClickListener(v->{Intent in=new Intent(this,MainActivity5.class);
    in.putExtra("planilha_json",p.toString());
    in.putExtra("modo",modo);
    startActivity(in);});
   del.setOnClickListener(v->confirmarExclusao(p,id,nome));lista.addView(c);
 }
 // Excluir planilha. No dinheiro físico, avisa em destaque se há movimentações registradas.
 private void confirmarExclusao(JSONObject p,long id,String nome){
   int movimentos=Transferencia.contarMovimentos(p),transferencias=Transferencia.contarTransferencias(p);
   String outroLado=dinheiro?"no saldo bancário":"no dinheiro físico";
   String trans=transferencias==1?"1 transferência":transferencias+" transferências";
   android.text.SpannableStringBuilder msg=new android.text.SpannableStringBuilder("Deseja excluir \""+nome+"\"? Esta ação não pode ser desfeita.");
   if(dinheiro&&movimentos>0){
     int ini=msg.length();
     msg.append("\n\n⚠ Atenção: esta planilha tem "+movimentos+(movimentos==1?" movimentação registrada":" movimentações registradas")+", que serão apagadas junto com ela.");
     if(transferencias>0)msg.append(" Ela inclui "+trans+"; o lançamento correspondente "+outroLado+" também será desfeito.");
     msg.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.vermelho)),ini,msg.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
     msg.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),ini,msg.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
   }
   else if(transferencias>0){
     msg.append("\n\nEla contém "+trans+"; o lançamento correspondente "+outroLado+" também será desfeito.");
   }
   new AlertDialog.Builder(this)
       .setTitle("Excluir planilha")
       .setMessage(msg)
       .setNegativeButton("Cancelar",null)
       .setPositiveButton("Excluir",(d,w)->{
         PlanilhaStorage.excluir(this,id);
         Transferencia.desfazerDaPlanilha(this,p); // desfaz o outro lado das transferências
         carregar();
         Toast.makeText(this,"Planilha excluída.",Toast.LENGTH_SHORT).show();
       }).show();
 }

 private long soma(JSONArray a){
   return Dinheiro.soma(a);
 }
 private String money(long centavos){
   return Dinheiro.formatar(centavos);
 }
 private int dp(int n){
   return (int)(n*getResources().getDisplayMetrics().density+.5f);
 }

}