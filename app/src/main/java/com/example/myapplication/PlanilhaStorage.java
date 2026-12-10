package com.example.myapplication;
import android.content.Context;
import org.json.JSONArray; import org.json.JSONException; import org.json.JSONObject;
import java.util.Collections; import java.util.List;
public class PlanilhaStorage {
 private static final String PREFS="organiza_din_dados", KEY="planilhas";
 public static JSONArray listar(Context c){
   try{
     return new JSONArray(c.getSharedPreferences(PREFS,0).getString(KEY,"[]"));
   }
     catch(JSONException e){
       return new JSONArray();
     }
 }

 public static void salvar(Context c,JSONObject p){
   JSONArray old=listar(c),out=new JSONArray();
   boolean found=false;
     for(int i=0;i<old.length();i++){
       JSONObject x=old.optJSONObject(i);
         if(x!=null&&x.optLong("id")==p.optLong("id")){
           out.put(p);found=true;
         }else if(x!=null)out.put(x);
     }
     if(!found)out.put(p);gravar(c,out);
 }

 public static void excluir(Context c,long id){
   JSONArray old=listar(c),out=new JSONArray();
      for(int i=0;i<old.length();i++){
        JSONObject x=old.optJSONObject(i);
          if(x!=null&&x.optLong("id")!=id)out.put(x);
      }
      gravar(c,out);
 }

 /** Cria uma cópia da planilha (mesmos ganhos e gastos, com a data de hoje) e já salva. */
 public static JSONObject duplicar(Context c,JSONObject p) throws JSONException{
   long agora=System.currentTimeMillis(),novoId=agora;
   JSONArray todas=listar(c);
   boolean repetido=true;
   while(repetido){
     repetido=false;
     for(int i=0;i<todas.length();i++){
       JSONObject x=todas.optJSONObject(i);
       if(x!=null&&x.optLong("id")==novoId){
         novoId++;
         repetido=true;
         break;
       }
     }
   }
   JSONObject copia=new JSONObject(p.toString());
   copia.put("id",novoId);
   copia.put("criada",agora);
   copia.put("updated",agora);
   copia.remove("fixada"); // a cópia nasce desafixada
   copia.remove("fixadaEm");
   copia.put("nome",p.optString("nome","Minha planilha")+" (cópia)");
   // a cópia é do mês seguinte; as despesas recorrentes saem e voltam sozinhas (pendentes) se valerem para o novo mês
   int mes=copia.optInt("mesReferencia",0);
   if(mes>0){
     int ano=copia.optInt("anoReferencia",0);
     if(++mes>12){
       mes=1;
       ano++;
     }
     copia.put("mesReferencia",mes);
     copia.put("anoReferencia",ano);
   }
   tirarRecorrentes(copia);
   tirarTransferencias(copia); // transferências não são copiadas (duplicariam o dinheiro)
   atualizarDatas(copia.optJSONArray("ganhos"),agora);
   atualizarDatas(copia.optJSONArray("gastos"),agora);
   salvar(c,copia);
   return copia;
 }

 /** Fixa ou desafixa a planilha. Devolve true se ela ficou fixada. */
 public static boolean alternarFixada(Context c,JSONObject p) throws JSONException{
   boolean fixar=!p.optBoolean("fixada",false);
   if(fixar){
     p.put("fixada",true);
     p.put("fixadaEm",System.currentTimeMillis());
   }
   else{
     p.remove("fixada");
     p.remove("fixadaEm");
   }
   salvar(c,p);
   return fixar;
 }

 /** A que foi fixada por último fica primeiro. */
 public static void ordenarFixadas(List<JSONObject> fixadas){
   Collections.sort(fixadas,(x,y)->Long.compare(y.optLong("fixadaEm",0),x.optLong("fixadaEm",0)));
 }

 private static void tirarTransferencias(JSONObject p) throws JSONException{
   for(String chave:new String[]{"ganhos","gastos"}){
     JSONArray a=p.optJSONArray(chave);
     if(a==null)continue;
     JSONArray ok=new JSONArray();
     for(int i=0;i<a.length();i++){
       JSONObject x=a.optJSONObject(i);
       if(x!=null&&!Dinheiro.ehTransferencia(x))ok.put(x);
     }
     p.put(chave,ok);
   }
 }

 private static void tirarRecorrentes(JSONObject p) throws JSONException{
   for(String chave:new String[]{"ganhos","gastos"}){ // ganhos e despesas recorrentes voltam sozinhos, conforme o novo mês
     JSONArray itens=p.optJSONArray(chave);
     if(itens==null)continue;
     JSONArray fixos=new JSONArray();
     for(int i=0;i<itens.length();i++){
       JSONObject x=itens.optJSONObject(i);
       if(x!=null&&!x.optBoolean("recorrente",false))fixos.put(x);
     }
     p.put(chave,fixos);
   }
 }

 private static void atualizarDatas(JSONArray a,long t) throws JSONException{
   if(a==null)return;
   for(int i=0;i<a.length();i++){
     JSONObject x=a.optJSONObject(i);
     if(x!=null)x.put("data",t);
   }
 }

 private static void gravar(Context c,JSONArray a){
   c.getSharedPreferences(PREFS,0).edit().putString(KEY,a.toString()).apply();
 }

}