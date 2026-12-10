package com.example.myapplication;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.EdgeToEdge;
import org.json.*;
import java.util.Calendar;
public class MainActivity5 extends AppCompatActivity {
 private EditText nome,dG,vG,dD,vD,anoRef,metaRef;
 private Spinner mesRef; private TextView avisoMeta;
 private static final String[] MESES={"Janeiro","Fevereiro","Março","Abril","Maio","Junho","Julho","Agosto","Setembro","Outubro","Novembro","Dezembro"};
 private TextView dataG,dataD;
 private Spinner catG,catD;
 private Button btnG,btnD;
 private PizzaView pizza;
 private LinearLayout listG,listD;
 private TextView totalG,totalD,resG,resD,saldo,resPend,saldoPrev;
 private View rowPend,rowTransf,rowReceb;
 private TextView resTransf,resReceb;
 private boolean dinheiro=false;   // true = planilha do dinheiro físico (sem mês e sem recorrência)
 private JSONArray ganhos=new JSONArray(),gastos=new JSONArray();
 private long id=System.currentTimeMillis();
 private long criada=0;private boolean edit=false;
 private boolean fixada=false;private long fixadaEm=0;
 // data escolhida para o próximo lançamento e posição do item que está sendo editado (-1 = nenhum)
 private long diaG=System.currentTimeMillis(),diaD=System.currentTimeMillis();
 private int editG=-1,editD=-1;

 @Override protected void onCreate(Bundle b){
   super.onCreate(b);
   EdgeToEdge.enable(this);
   setContentView(R.layout.activity_main5);
   VisualHelper.aplicarBarrasSistema(findViewById(R.id.main));
   VisualHelper.instalarToque(findViewById(R.id.main));

   nome=findViewById(R.id.edtNomePlanilha);
   mesRef=findViewById(R.id.spnMesReferencia); anoRef=findViewById(R.id.edtAnoReferencia); metaRef=findViewById(R.id.edtMetaSaldo); avisoMeta=findViewById(R.id.txtAvisoMeta);
   mesRef.setAdapter(Tema.adaptador(this,MESES));
   Calendar hoje=Calendar.getInstance(); mesRef.setSelection(hoje.get(Calendar.MONTH)); anoRef.setText(String.valueOf(hoje.get(Calendar.YEAR)));
   metaRef.addTextChangedListener(new MascaraDinheiro(metaRef,this::totals));
   dG=findViewById(R.id.edtDescricaoGanho);
   vG=findViewById(R.id.edtValorGanho);
   dD=findViewById(R.id.edtDescricaoGasto);
   vD=findViewById(R.id.edtValorGasto);
   dataG=findViewById(R.id.txtDataGanho);
   dataD=findViewById(R.id.txtDataGasto);
   catG=findViewById(R.id.spnCategoriaGanho);
   catD=findViewById(R.id.spnCategoriaGasto);
   btnG=findViewById(R.id.btnAdicionarGanho);
   btnD=findViewById(R.id.btnAdicionarGasto);
   pizza=findViewById(R.id.pizzaGastos);
   listG=findViewById(R.id.listaGanhos);
   listD=findViewById(R.id.listaGastos);
   totalG=findViewById(R.id.txtTotalGanhos);
   totalD=findViewById(R.id.txtTotalGastos);
   resG=findViewById(R.id.txtResumoGanhos);
   resD=findViewById(R.id.txtResumoGastos);
   saldo=findViewById(R.id.txtSaldoFinal);
   resPend=findViewById(R.id.txtResumoPendentes);
   rowPend=findViewById(R.id.rowResumoPendentes);
   rowTransf=findViewById(R.id.rowResumoTransf);
   resTransf=findViewById(R.id.txtResumoTransf);
   rowReceb=findViewById(R.id.rowResumoReceber);
   resReceb=findViewById(R.id.txtResumoReceber);
   saldoPrev=findViewById(R.id.txtSaldoPrevisto);

 vG.addTextChangedListener(new MascaraDinheiro(vG));
 vD.addTextChangedListener(new MascaraDinheiro(vD));
 preparar(catG,Categorias.GANHOS);
 preparar(catD,Categorias.GASTOS);
 setDia(true,diaG);
 setDia(false,diaD);
 dataG.setOnClickListener(v->escolherData(true));
 dataD.setOnClickListener(v->escolherData(false));
 btnG.setOnClickListener(v->add(true));
 btnD.setOnClickListener(v->add(false));
 findViewById(R.id.btnCriarPlanilha).setOnClickListener(v->save());
 findViewById(R.id.btnCancelarPlanilha).setOnClickListener(v->finish());
   findViewById(R.id.btnDespesaRecorrente).setOnClickListener(v->dialogRecorrente(false));
   findViewById(R.id.btnGanhoRecorrente).setOnClickListener(v->dialogRecorrente(true));
   findViewById(R.id.btnGerenciarGanhoRecorrente).setOnClickListener(v->dialogGerenciarRecorrencia(true));
   findViewById(R.id.btnEncerrarRecorrencia).setOnClickListener(v->dialogGerenciarRecorrencia(false));
   if(Locais.DINHEIRO.equals(getIntent().getStringExtra("modo")))aplicarModoDinheiro();
 String old=getIntent().getStringExtra("planilha_json");
 if(old!=null)load(old);
 totals();}

 private void load(String s){
   try{
     JSONObject p=new JSONObject(s);
     id=p.optLong("id",id);
     criada=RelatorioPdf.criadaEm(p);
     if(Locais.DINHEIRO.equals(Locais.tipoDe(p)))aplicarModoDinheiro();
     fixada=p.optBoolean("fixada",false);
     fixadaEm=p.optLong("fixadaEm",0);
     edit=true;
     nome.setText(p.optString("nome"));
     int mr=p.optInt("mesReferencia",Calendar.getInstance().get(Calendar.MONTH)+1); if(mr>=1&&mr<=12)mesRef.setSelection(mr-1);
     anoRef.setText(String.valueOf(p.optInt("anoReferencia",Calendar.getInstance().get(Calendar.YEAR))));
     long meta=p.optLong("metaCentavos",0); if(meta>0)metaRef.setText(Dinheiro.paraCampo(meta));
     ganhos=p.optJSONArray("ganhos");
     gastos=p.optJSONArray("gastos");
     if(ganhos==null)ganhos=new JSONArray();
     if(gastos==null)gastos=new JSONArray();
     render(true);render(false);
   }
   catch(JSONException e){
     Toast.makeText(this,"Erro ao abrir planilha",0).show();
   }
 }

 // ---------------------------------------------------------------- data e categoria

 private void preparar(Spinner sp,String[] opcoes){
   sp.setAdapter(Tema.adaptador(this,opcoes));
 }

 private void selecionar(Spinner sp,String[] opcoes,String valor){
   int pos=opcoes.length-1; // "Outros"
   for(int i=0;i<opcoes.length;i++){
     if(opcoes[i].equalsIgnoreCase(valor)){
       pos=i;
       break;
     }
   }
   sp.setSelection(pos);
 }

 private void escolherData(boolean gain){
   Calendar c=Calendar.getInstance();
   c.setTimeInMillis(gain?diaG:diaD);
   new DatePickerDialog(this,(view,ano,mes,dia)->{
     Calendar n=Calendar.getInstance();
     n.set(ano,mes,dia,12,0,0);
     setDia(gain,n.getTimeInMillis());
   },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();
 }

 private void setDia(boolean gain,long t){
   if(gain){
     diaG=t;
     dataG.setText(Categorias.formatarDia(t));
   }
   else{
     diaD=t;
     dataD.setText(Categorias.formatarDia(t));
   }
 }

 // ---------------------------------------------------------------- adicionar / editar item

 private void add(boolean gain){
   EditText desc=gain?dG:dD,val=gain?vG:vD;
   String n=desc.getText().toString().trim(),raw=val.getText().toString().trim();
   if(n.isEmpty()){
     desc.setError("Informe a descrição");
     return;
   }
   if(raw.isEmpty()){
     val.setError("Informe o valor");
     return;
   }
   long amount;
   try{
     amount=Dinheiro.parse(raw);
   }
   catch(Exception e){
     val.setError("Valor inválido. Ex.: 1.234,56");
     return;
   }
   if(amount<=0){
     val.setError("Use um valor maior que zero");
     return;
   }
   JSONArray lista=gain?ganhos:gastos;
   int pos=gain?editG:editD;
   try{
     JSONObject item=new JSONObject();
     item.put("descricao",n);
     item.put("centavos",amount);
     item.put("data",gain?diaG:diaD);
     item.put("categoria",String.valueOf((gain?catG:catD).getSelectedItem()));
     if(!gain)item.put("pago",true);
     if(pos>=0&&pos<lista.length())lista.put(pos,item); // editando: troca o item
     else lista.put(item);                              // novo item
   }
   catch(JSONException ignored){
   }
   cancelarEdicao(gain);
   render(gain);
   totals();
 }

 // toque num item da lista: carrega nos campos para editar (tocar de novo cancela)
 private void editar(boolean gain,int index){
   if((gain?editG:editD)==index){
     cancelarEdicao(gain);
     render(gain);
     return;
   }
   JSONObject item=(gain?ganhos:gastos).optJSONObject(index);
   if(item==null)return;
   EditText desc=gain?dG:dD,val=gain?vG:vD;
   desc.setText(item.optString("descricao"));
   val.setText(Dinheiro.paraCampo(Dinheiro.centavos(item)));
   long d=item.optLong("data",0);
   setDia(gain,d>0?d:System.currentTimeMillis());
   selecionar(gain?catG:catD,gain?Categorias.GANHOS:Categorias.GASTOS,Categorias.doItem(item));
   if(gain)editG=index;
   else editD=index;
   (gain?btnG:btnD).setText("✓ Salvar alteração");
   render(gain);
   desc.requestFocus();
   desc.setSelection(desc.length());
   Toast.makeText(this,"Editando item. Toque nele de novo para cancelar.",Toast.LENGTH_SHORT).show();
 }

 // limpa os campos e volta o botão para "Adicionar"
 private void cancelarEdicao(boolean gain){
   if(gain)editG=-1;
   else editD=-1;
   (gain?dG:dD).setText("");
   (gain?vG:vD).setText("");
   (gain?btnG:btnD).setText(gain?"+ Adicionar ganho":"+ Adicionar gasto");
 }

 private void render(boolean gain){
   LinearLayout box=gain?listG:listD;
   JSONArray data=gain?ganhos:gastos;
   int emEdicao=gain?editG:editD;
   box.removeAllViews();
   for(int i=0;i<data.length();i++){
     final int index=i;
     JSONObject item=data.optJSONObject(i);
     if(item==null || item.optBoolean("excluida",false))continue;
     LinearLayout row=new LinearLayout(this);
     row.setGravity(Gravity.CENTER_VERTICAL);
     row.setPadding(dp(4),dp(6),dp(4),dp(6));
     if(index==emEdicao)row.setBackgroundColor(getColor(R.color.lavanda));
     if(!item.optBoolean("recorrente",false) && !Dinheiro.ehTransferencia(item)) row.setOnClickListener(v->editar(gain,index));

     LinearLayout textos=new LinearLayout(this);
     textos.setOrientation(1);
     TextView desc=new TextView(this);
     desc.setText(item.optString("descricao"));
     desc.setTextColor(getColor(R.color.texto));
     desc.setTextSize(12);
     textos.addView(desc);
     String info=Categorias.info(item);
     if(gain && item.optBoolean("recorrente",false))info=info.isEmpty()?"Recorrente":info+"  •  Recorrente";
     if(!info.isEmpty()){
       TextView sub=new TextView(this);
       sub.setText(info);
       sub.setTextColor(getColor(R.color.texto_suave));
       sub.setTextSize(10);
       textos.addView(sub);
     }
     if(item.optBoolean("recorrente",false)){
       // mesmo botão de status das despesas ("pago") também nos ganhos ("recebido")
       final String campo=gain?"recebido":"pago";
       boolean feito=gain?Dinheiro.recebido(item):item.optBoolean("pago",false);
       TextView status=new TextView(this);
       status.setText(gain?(feito?"✓ RECEBIDO  ·  DESFAZER":"◷  A RECEBER  ·  MARCAR COMO RECEBIDO")
                          :(feito?"✓ PAGO  ·  DESFAZER":"◷  PENDENTE  ·  MARCAR COMO PAGO"));
       status.setTextSize(10); status.setTypeface(null,1);
       status.setTextColor(getColor(feito?R.color.verde:R.color.destaque));
       status.setGravity(Gravity.CENTER); status.setPadding(dp(10),dp(7),dp(10),dp(7));
       status.setBackgroundResource(R.drawable.bg_status_recorrencia);
       LinearLayout.LayoutParams statusLp=new LinearLayout.LayoutParams(-2,-2); statusLp.topMargin=dp(6);
       status.setMinHeight(dp(34)); status.setClickable(true); status.setFocusable(true);
       status.setOnClickListener(v->{
         boolean agora=gain?Dinheiro.recebido(item):item.optBoolean("pago",false);
         try{item.put(campo,!agora);}catch(Exception ignored){}
         render(gain); totals(); persistirStatusSeExistente();
       });
       textos.addView(status,statusLp);
     }
     row.addView(textos,new LinearLayout.LayoutParams(0,-2,1));

     TextView val=new TextView(this);
     val.setText(money(Dinheiro.centavos(item)));
     val.setTextColor(gain?getColor(R.color.verde):getColor(R.color.vermelho));
     val.setTextSize(12);row.addView(val);
     TextView remove=new TextView(this);
     remove.setText("  ×");
     remove.setTextSize(20);
     remove.setTextColor(getColor(R.color.destaque));
     remove.setPadding(dp(8),0,dp(4),0);
     remove.setOnClickListener(v->{
       if(Dinheiro.ehTransferencia(item)){
         confirmarDesfazerTransferencia(item.optLong("transferenciaId"));
         return;
       }
       if(item.optBoolean("recorrente",false)){
         try{item.put("excluida",true);}catch(Exception ignored){}  // fica marcada como excluída: a recorrência não recria no mesmo mês
       }else{
         JSONArray filtered=new JSONArray();
         for(int k=0;k<data.length();k++) if(k!=index)filtered.put(data.opt(k));
         if(gain)ganhos=filtered; else gastos=filtered;
       }
       if((gain?editG:editD)>=0)cancelarEdicao(gain);
       render(gain);totals();});
     row.addView(remove);
     box.addView(row);
   }
 }

 private void totals(){
   long g=Dinheiro.somaGanhos(ganhos),aReceber=Dinheiro.somaAReceber(ganhos),d=sum(gastos),pagos=Dinheiro.somaPagos(gastos);
   long t=Dinheiro.somaTransferencias(ganhos,gastos); // transferências: movem o saldo, mas não são ganho/gasto
   long pendentes=d-pagos,atual=g-pagos+t,previsto=g-d+t+aReceber; // ganho recorrente só conta no saldo depois de recebido
   totalG.setText(money(g));
   totalD.setText(money(pagos));
   resG.setText(money(g));
   resD.setText(money(pagos));
   // o que falta pagar e o saldo previsto só aparecem quando há despesa pendente
   rowPend.setVisibility(pendentes>0?View.VISIBLE:View.GONE);
   rowReceb.setVisibility(aReceber>0?View.VISIBLE:View.GONE);
   resReceb.setText(money(aReceber));
   rowTransf.setVisibility(t!=0?View.VISIBLE:View.GONE);
   resTransf.setText((t>0?"+ ":"− ")+money(Math.abs(t)));
   resPend.setText(money(pendentes));
   saldo.setText(money(atual));
   saldo.setTextColor(atual<0?getColor(R.color.vermelho):getColor(R.color.destaque));
   saldoPrev.setVisibility(pendentes>0||aReceber>0?View.VISIBLE:View.GONE);
   saldoPrev.setText("Saldo previsto depois de pagar e receber tudo: "+money(previsto));
   saldoPrev.setTextColor(previsto<0?getColor(R.color.vermelho):getColor(R.color.texto_suave));
   JSONArray gastosAtivos=new JSONArray(); for(int i=0;i<gastos.length();i++){JSONObject it=gastos.optJSONObject(i);if(it!=null&&!it.optBoolean("excluida",false))gastosAtivos.put(it);}
   pizza.setDados(Categorias.agrupar(gastosAtivos),Dinheiro.soma(gastosAtivos));
   // aviso da meta: usa o saldo PREVISTO (ganhos menos todos os gastos, inclusive os pendentes)
   long meta=0; try{if(!metaRef.getText().toString().trim().isEmpty())meta=Dinheiro.parse(metaRef.getText().toString());}catch(Exception ignored){}
   if(meta>0){
     int sit=Meta.situacao(previsto,meta);
     avisoMeta.setVisibility(View.VISIBLE);
     avisoMeta.setText(Meta.mensagem(previsto,meta,pendentes>0||aReceber>0));
     avisoMeta.setTextColor(getColor(sit==Meta.ABAIXO?R.color.vermelho:sit==Meta.ATENCAO?R.color.aviso:R.color.verde));
   }
   else avisoMeta.setVisibility(View.GONE);
 }

 // Dinheiro físico é um saldo contínuo: sem mês de referência e sem despesas recorrentes
 private void aplicarModoDinheiro(){
   dinheiro=true;
   findViewById(R.id.boxMesReferencia).setVisibility(View.GONE);
   anoRef.setVisibility(View.GONE);
   findViewById(R.id.btnDespesaRecorrente).setVisibility(View.GONE);
   findViewById(R.id.btnGanhoRecorrente).setVisibility(View.GONE);
   findViewById(R.id.btnGerenciarGanhoRecorrente).setVisibility(View.GONE);
   findViewById(R.id.btnEncerrarRecorrencia).setVisibility(View.GONE);
   ((TextView)findViewById(R.id.txtTituloPeriodo)).setText("Meta de saldo");
 }

 // Remover uma transferência desfaz o par inteiro (o outro lado fica em outra planilha)
 private void confirmarDesfazerTransferencia(long transferenciaId){
   new androidx.appcompat.app.AlertDialog.Builder(this)
       .setTitle("Desfazer transferência")
       .setMessage("Esta transferência também tem um lançamento no outro saldo. Os dois serão removidos para os saldos continuarem corretos.")
       .setNegativeButton("Cancelar",null)
       .setPositiveButton("Desfazer",(d,w)->{
         Transferencia.desfazer(this,transferenciaId);
         ganhos=semTransferencia(ganhos,transferenciaId);
         gastos=semTransferencia(gastos,transferenciaId);
         if(editG>=0)cancelarEdicao(true);
         if(editD>=0)cancelarEdicao(false);
         render(true);render(false);totals();
       }).show();
 }

 private JSONArray semTransferencia(JSONArray a,long transferenciaId){
   JSONArray r=new JSONArray();
   for(int i=0;i<a.length();i++){
     JSONObject x=a.optJSONObject(i);
     if(!(Dinheiro.ehTransferencia(x)&&x.optLong("transferenciaId")==transferenciaId))r.put(a.opt(i));
   }
   return r;
 }

 private void persistirStatusSeExistente(){
   if(!edit)return;
   try{
     JSONObject p=new JSONObject();
     p.put("id",id); p.put("criada",criada>0?criada:id);
     if(fixada){p.put("fixada",true);p.put("fixadaEm",fixadaEm);}
     p.put("nome",nome.getText().toString().trim());
     if(dinheiro)p.put("tipo",Locais.DINHEIRO);
     else{
       p.put("mesReferencia",mesRef.getSelectedItemPosition()+1);
       p.put("anoReferencia",Integer.parseInt(anoRef.getText().toString().trim()));
     }
     p.put("metaCentavos",metaRef.getText().toString().trim().isEmpty()?0:Dinheiro.parse(metaRef.getText().toString()));
     p.put("ganhos",ganhos); p.put("gastos",gastos); p.put("updated",System.currentTimeMillis());
     PlanilhaStorage.salvar(this,p);
   }catch(Exception ignored){}
 }

 private void save(){
   String n=nome.getText().toString().trim();
   if(n.isEmpty()){
     nome.setError("Informe o nome da planilha");
     return;
   }
   try{
     JSONObject p=new JSONObject();
     p.put("id",id);
     p.put("criada",criada>0?criada:id);
     if(fixada){
       p.put("fixada",true);
       p.put("fixadaEm",fixadaEm);
     }
     p.put("nome",n);
     if(dinheiro)p.put("tipo",Locais.DINHEIRO); // dinheiro físico: saldo contínuo, sem mês de referência
     else{
       int ano=Integer.parseInt(anoRef.getText().toString().trim()); if(ano<2000||ano>2100)throw new Exception("Ano inválido");
       p.put("mesReferencia",mesRef.getSelectedItemPosition()+1); p.put("anoReferencia",ano);
     }
     p.put("metaCentavos",metaRef.getText().toString().trim().isEmpty()?0:Dinheiro.parse(metaRef.getText().toString()));
     p.put("ganhos",ganhos);
     p.put("gastos",gastos);
     p.put("updated",System.currentTimeMillis());
     RecorrenciaStorage.aplicar(this,p);
     PlanilhaStorage.salvar(this,p);
     Toast.makeText(this,edit?"Planilha atualizada!":"Planilha salva!",Toast.LENGTH_SHORT).show();
     finish();
   }
   catch(Exception e){
     Toast.makeText(this,"Não foi possível salvar. Confira o ano e os valores.",Toast.LENGTH_SHORT).show();
   }
 }

 private EditText campoDialog(String dica){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(dica);e.setTextSize(13);e.setPadding(dp(12),dp(8),dp(12),dp(8));e.setBackgroundResource(R.drawable.bg_campo);return e;}
 // ---------------------------------------------------------------- recorrências (ganhos e despesas: mesmo fluxo)

 /** Cadastro de ganho ou despesa recorrente. */
 private void dialogRecorrente(boolean ganho){
   LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(18),dp(8),dp(18),0);
   EditText desc=campoDialog(ganho?"Nome do ganho":"Nome da despesa");EditText valor=campoDialog("Valor mensal (R$)");valor.setInputType(8194);
   EditText mes=campoDialog("Mês inicial (1 a 12)");mes.setInputType(2);mes.setText(String.valueOf(mesRef.getSelectedItemPosition()+1));
   EditText ano=campoDialog("Ano inicial");ano.setInputType(2);ano.setText(anoRef.getText().toString());
   EditText qtd=campoDialog("Quantidade de meses");qtd.setInputType(2);
   Spinner categoria=new Spinner(this);categoria.setAdapter(Tema.adaptador(this,ganho?Categorias.GANHOS:Categorias.GASTOS));
   for(View v:new View[]{desc,valor,categoria,mes,ano,qtd}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(46));lp.bottomMargin=dp(8);box.addView(v,lp);}
   valor.addTextChangedListener(new MascaraDinheiro(valor));
   new androidx.appcompat.app.AlertDialog.Builder(this).setTitle(ganho?"Novo ganho recorrente":"Nova despesa recorrente").setView(box)
    .setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,w)->{
      try{
        String nomeRec=desc.getText().toString().trim();long cent=Dinheiro.parse(valor.getText().toString());
        int m=Integer.parseInt(mes.getText().toString()),a=Integer.parseInt(ano.getText().toString()),n=Integer.parseInt(qtd.getText().toString());
        if(nomeRec.isEmpty()||cent<=0||m<1||m>12||a<2000||a>2100||n<1||n>120)throw new Exception();
        JSONObject r=new JSONObject();
        r.put("id",System.currentTimeMillis());
        r.put("tipo",ganho?RecorrenciaStorage.GANHO:RecorrenciaStorage.DESPESA);
        r.put("descricao",nomeRec);r.put("centavos",cent);r.put("categoria",categoria.getSelectedItem().toString());
        r.put("mesInicio",m);r.put("anoInicio",a);r.put("quantidadeMeses",n);r.put("ativa",true);
        RecorrenciaStorage.salvar(this,r);
        aplicarNaPlanilhaAberta();
        Toast.makeText(this,ganho?"Ganho programado para os meses selecionados.":"Despesa programada para os meses selecionados.",Toast.LENGTH_LONG).show();
      }catch(Exception ex){Toast.makeText(this,"Confira os dados da recorrência.",Toast.LENGTH_LONG).show();}
    }).show();
 }

 // Coloca as recorrências do mês na planilha que está aberta no editor (a planilha só é salva ao tocar em Salvar)
 private void aplicarNaPlanilhaAberta() throws Exception{
   JSONObject atual=new JSONObject();
   atual.put("id",id);atual.put("nome",nome.getText().toString().trim());atual.put("criada",criada>0?criada:id);
   atual.put("mesReferencia",mesRef.getSelectedItemPosition()+1);
   atual.put("anoReferencia",Integer.parseInt(anoRef.getText().toString()));
   atual.put("metaCentavos",metaRef.getText().toString().trim().isEmpty()?0:Dinheiro.parse(metaRef.getText().toString()));
   atual.put("ganhos",ganhos);atual.put("gastos",gastos);
   RecorrenciaStorage.aplicar(this,atual);
   ganhos=atual.optJSONArray("ganhos");if(ganhos==null)ganhos=new JSONArray();
   gastos=atual.optJSONArray("gastos");if(gastos==null)gastos=new JSONArray();
   render(true);render(false);totals();
 }

 // período (ano*12+mês) da planilha aberta no editor; 0 se o ano ainda não é válido
 private int periodoAberto(){
   try{return Integer.parseInt(anoRef.getText().toString().trim())*12+(mesRef.getSelectedItemPosition()+1);}
   catch(Exception e){return 0;}
 }

 private int periodoAtual(){
   Calendar hoje=Calendar.getInstance();
   return hoje.get(Calendar.YEAR)*12+hoje.get(Calendar.MONTH)+1;
 }

 /** Lista as recorrências ativas do tipo (ganho ou despesa) para editar ou encerrar. */
 private void dialogGerenciarRecorrencia(boolean ganho){
   JSONArray a=RecorrenciaStorage.listar(this);
   java.util.ArrayList<JSONObject> ativas=new java.util.ArrayList<>();
   for(int i=0;i<a.length();i++){
     JSONObject r=a.optJSONObject(i);
     if(r!=null&&r.optBoolean("ativa",true)&&RecorrenciaStorage.ehGanho(r)==ganho)ativas.add(r);
   }
   if(ativas.isEmpty()){
     Toast.makeText(this,"Não há recorrências ativas.",Toast.LENGTH_SHORT).show();
     return;
   }
   LinearLayout lista=new LinearLayout(this);
   lista.setOrientation(LinearLayout.VERTICAL);
   lista.setPadding(dp(20),dp(8),dp(20),dp(4));
   final androidx.appcompat.app.AlertDialog dialog=new androidx.appcompat.app.AlertDialog.Builder(this)
       .setTitle(ganho?"Ganhos recorrentes":"Despesas recorrentes")
       .setView(lista)
       .setNegativeButton("Fechar",null)
       .create();
   for(JSONObject recorrencia:ativas){
     LinearLayout opcao=new LinearLayout(this);
     opcao.setGravity(Gravity.CENTER_VERTICAL);
     opcao.setPadding(dp(14),dp(12),dp(8),dp(12));
     opcao.setBackgroundResource(R.drawable.bg_opcao_recorrencia);

     LinearLayout textos=new LinearLayout(this);
     textos.setOrientation(LinearLayout.VERTICAL);
     TextView nomeOpcao=new TextView(this);
     nomeOpcao.setText(recorrencia.optString("descricao",ganho?"Ganho recorrente":"Despesa recorrente"));
     nomeOpcao.setTextColor(getColor(R.color.texto));
     nomeOpcao.setTextSize(14); nomeOpcao.setTypeface(null,1);
     textos.addView(nomeOpcao);
     int qm=recorrencia.optInt("quantidadeMeses",0);
     TextView detalhe=new TextView(this);
     detalhe.setText(money(recorrencia.optLong("centavos"))+"  •  desde "+String.format(java.util.Locale.ROOT,"%02d/%d",recorrencia.optInt("mesInicio"),recorrencia.optInt("anoInicio"))+"  •  "+qm+(qm==1?" mês":" meses"));
     detalhe.setTextColor(getColor(R.color.texto_suave));
     detalhe.setTextSize(11);
     textos.addView(detalhe);
     opcao.addView(textos,new LinearLayout.LayoutParams(0,-2,1));

     TextView editar=acaoRecorrencia("Editar");
     TextView encerrar=acaoRecorrencia("Encerrar");
     opcao.addView(editar);
     opcao.addView(encerrar);
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
     lp.bottomMargin=dp(9); lista.addView(opcao,lp);

     editar.setOnClickListener(v->{
       dialog.dismiss();
       dialogEditarRecorrencia(recorrencia);
     });
     encerrar.setOnClickListener(v->confirmarEncerramento(ganho,recorrencia,dialog));
   }
   dialog.show();
 }

 // Sim / Não antes de encerrar uma recorrência (ganho ou despesa)
 private void confirmarEncerramento(boolean ganho,JSONObject recorrencia,androidx.appcompat.app.AlertDialog dialogPai){
   String nomeRec=recorrencia.optString("descricao",ganho?"este ganho recorrente":"esta despesa recorrente");
   new androidx.appcompat.app.AlertDialog.Builder(this)
       .setTitle("Encerrar recorrência")
       .setMessage("Tem certeza de que deseja encerrar \""+nomeRec+"\"?\n\nO mês atual, os meses anteriores e os lançamentos já "+(ganho?"recebidos":"pagos")+" são mantidos. Só os meses futuros ainda em aberto deixam de existir.")
       .setNegativeButton("Não",null)   // cancela: nada é alterado e a lista de recorrências continua aberta
       .setPositiveButton("Sim",(d,w)->{
         encerrarRecorrencia(ganho,recorrencia);
         dialogPai.dismiss();
       })
       .show();
 }

 // Aplica o encerramento (mesma lógica de antes) e atualiza a planilha que ainda pode estar aberta no editor
 private void encerrarRecorrencia(boolean ganho,JSONObject recorrencia){
   long recorrenciaId=recorrencia.optLong("id");
   RecorrenciaStorage.encerrar(this,recorrenciaId);
   JSONArray atuais=ganho?ganhos:gastos, novos=new JSONArray();
   for(int i=0;i<atuais.length();i++){
     JSONObject item=atuais.optJSONObject(i);
     if(item==null)continue;
     boolean futura=false;
     // só sai o que ainda está em aberto (ganho a receber / despesa pendente) em meses futuros
     if(item.optLong("recorrenciaId",-1)==recorrenciaId&&(ganho?!Dinheiro.recebido(item):!item.optBoolean("pago",false))){
       futura=periodoAberto()>periodoAtual();
     }
     if(!futura)novos.put(item);
   }
   if(ganho)ganhos=novos; else gastos=novos;
   render(ganho); totals();
   Toast.makeText(this,"Recorrência encerrada. Os lançamentos anteriores foram mantidos.",Toast.LENGTH_LONG).show();
 }

 private TextView acaoRecorrencia(String texto){
   TextView t=new TextView(this);
   t.setText(texto);
   t.setTextColor(getColor(R.color.destaque));
   t.setTextSize(11); t.setTypeface(null,1);
   t.setPadding(dp(10),dp(8),dp(10),dp(8));
   t.setClickable(true); t.setFocusable(true);
   return t;
 }

 /** Edita nome, valor, categoria e quantidade de meses. O mês de início não muda. */
 private void dialogEditarRecorrencia(JSONObject r){
   final boolean ganho=RecorrenciaStorage.ehGanho(r);
   LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(18),dp(8),dp(18),0);
   EditText desc=campoDialog(ganho?"Nome do ganho":"Nome da despesa");desc.setText(r.optString("descricao"));
   EditText valor=campoDialog("Valor mensal (R$)");valor.setInputType(8194);
   valor.addTextChangedListener(new MascaraDinheiro(valor));
   valor.setText(Dinheiro.paraCampo(r.optLong("centavos")));
   String[] opcoes=ganho?Categorias.GANHOS:Categorias.GASTOS;
   Spinner categoria=new Spinner(this);categoria.setAdapter(Tema.adaptador(this,opcoes));
   selecionar(categoria,opcoes,r.optString("categoria","Outros"));
   EditText qtd=campoDialog("Quantidade de meses");qtd.setInputType(2);qtd.setText(String.valueOf(r.optInt("quantidadeMeses")));
   for(View v:new View[]{desc,valor,categoria,qtd}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(46));lp.bottomMargin=dp(8);box.addView(v,lp);}
   TextView aviso=new TextView(this);
   aviso.setText("Início: "+String.format(java.util.Locale.ROOT,"%02d/%d",r.optInt("mesInicio"),r.optInt("anoInicio"))
       +". A mudança vale do mês atual em diante"+(ganho?".":" (despesas já pagas não mudam)."));
   aviso.setTextColor(getColor(R.color.texto_suave));aviso.setTextSize(11);
   box.addView(aviso);
   new androidx.appcompat.app.AlertDialog.Builder(this).setTitle(ganho?"Editar ganho recorrente":"Editar despesa recorrente").setView(box)
    .setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,w)->{
      try{
        String nomeRec=desc.getText().toString().trim();long cent=Dinheiro.parse(valor.getText().toString());
        int n=Integer.parseInt(qtd.getText().toString());
        if(nomeRec.isEmpty()||cent<=0||n<1||n>120)throw new Exception();
        JSONObject novo=new JSONObject(r.toString());
        novo.put("descricao",nomeRec);novo.put("centavos",cent);
        novo.put("categoria",categoria.getSelectedItem().toString());novo.put("quantidadeMeses",n);
        RecorrenciaStorage.editar(this,novo);
        // a planilha aberta no editor também acompanha (do mês atual em diante)
        if(periodoAberto()>=periodoAtual()){
          if(ganho)ganhos=RecorrenciaStorage.atualizarItens(ganhos,novo,periodoAberto());
          else gastos=RecorrenciaStorage.atualizarItens(gastos,novo,periodoAberto());
        }
        aplicarNaPlanilhaAberta(); // se a quantidade de meses aumentou, gera as ocorrências que faltam
        Toast.makeText(this,"Recorrência atualizada.",Toast.LENGTH_LONG).show();
      }catch(Exception ex){Toast.makeText(this,"Confira os dados da recorrência.",Toast.LENGTH_LONG).show();}
    }).show();
 }

 private long sum(JSONArray a){
   return Dinheiro.soma(a);
 }
 private String money(long centavos){
   return Dinheiro.formatar(centavos);
 }
 private int dp(int n){
   return (int)(n*getResources().getDisplayMetrics().density+.5f);
 }

}
