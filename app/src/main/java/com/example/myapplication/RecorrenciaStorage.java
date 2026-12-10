package com.example.myapplication;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Calendar;

/**
 * Armazena modelos de ganhos e despesas recorrentes e gera uma ocorrência por planilha/mês.
 * O modelo tem "tipo": "ganho" ou "despesa". Modelos antigos (sem tipo) são despesas.
 * Só existe na área bancária: o dinheiro físico nunca recebe recorrências.
 */
public final class RecorrenciaStorage {
    private static final String PREF="organiza_din_dados", KEY="recorrencias";
    public static final String GANHO="ganho", DESPESA="despesa";
    private RecorrenciaStorage(){}

    public static boolean ehGanho(JSONObject r){
        return GANHO.equals(r.optString("tipo",DESPESA)); // sem tipo = despesa (retrocompatível)
    }

    /** Em qual lista da planilha as ocorrências deste modelo ficam. */
    private static String chave(JSONObject r){
        return ehGanho(r)?"ganhos":"gastos";
    }

    public static JSONArray listar(Context c){
        try{return new JSONArray(c.getSharedPreferences(PREF,0).getString(KEY,"[]"));}
        catch(Exception e){return new JSONArray();}
    }

    private static void gravar(Context c,JSONArray a){c.getSharedPreferences(PREF,0).edit().putString(KEY,a.toString()).apply();}

    public static void salvar(Context c,JSONObject r){
        JSONArray a=listar(c), out=new JSONArray(); boolean achou=false;
        for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i); if(x==null)continue;
            if(x.optLong("id")==r.optLong("id")){out.put(r);achou=true;}else out.put(x);}
        if(!achou)out.put(r);gravar(c,out);
    }

    private static int mesAtual(){
        Calendar hoje=Calendar.getInstance();
        return hoje.get(Calendar.YEAR)*12+hoje.get(Calendar.MONTH)+1;
    }

    /** Encerra o modelo. Meses futuros ainda em aberto (despesas pendentes / ganhos a receber) saem; o que já passou ou já foi pago/recebido fica. */
    public static void encerrar(Context c,long id){
        JSONArray modelos=listar(c);
        boolean ganho=false;
        for(int i=0;i<modelos.length();i++){
            JSONObject x=modelos.optJSONObject(i);
            if(x!=null&&x.optLong("id")==id){
                ganho=ehGanho(x);
                try{x.put("ativa",false);}catch(Exception ignored){}
            }
        }
        gravar(c,modelos);
        String chave=ganho?"ganhos":"gastos";
        int mesAtual=mesAtual();
        JSONArray planilhas=PlanilhaStorage.listar(c);
        for(int i=0;i<planilhas.length();i++){
            JSONObject p=planilhas.optJSONObject(i);if(p==null)continue;
            int periodo=p.optInt("anoReferencia")*12+p.optInt("mesReferencia");
            if(periodo<=mesAtual)continue;
            JSONArray itens=p.optJSONArray(chave), novos=new JSONArray();boolean mudou=false;
            if(itens!=null)for(int j=0;j<itens.length();j++){
                JSONObject item=itens.optJSONObject(j);
                if(item!=null&&item.optLong("recorrenciaId",-1)==id&&(ganho?!Dinheiro.recebido(item):!item.optBoolean("pago",false))){mudou=true;continue;}
                if(item!=null)novos.put(item);
            }
            if(mudou)try{p.put(chave,novos);PlanilhaStorage.salvar(c,p);}catch(Exception ignored){}
        }
    }

    /**
     * Edita um modelo (mesmo id). As ocorrências do mês atual em diante que ainda estão "abertas"
     * (ganhos a receber, ou despesas ainda não pagas) acompanham a mudança; meses passados e itens já recebidos/pagos ficam como estão.
     */
    public static void editar(Context c,JSONObject novo){
        salvar(c,novo);
        String chave=chave(novo);
        int mesAtual=mesAtual();
        JSONArray planilhas=PlanilhaStorage.listar(c);
        for(int i=0;i<planilhas.length();i++){
            JSONObject p=planilhas.optJSONObject(i);if(p==null)continue;
            int mes=p.optInt("mesReferencia"), periodo=p.optInt("anoReferencia")*12+mes;
            if(mes<1||periodo<mesAtual)continue;
            JSONArray itens=p.optJSONArray(chave);if(itens==null)continue;
            JSONArray novos=atualizarItens(itens,novo,periodo);
            if(!novos.toString().equals(itens.toString()))try{p.put(chave,novos);PlanilhaStorage.salvar(c,p);}catch(Exception ignored){}
        }
    }

    /** Aplica a edição do modelo nos itens de UMA planilha (do período dado). Devolve uma lista nova. */
    public static JSONArray atualizarItens(JSONArray itens,JSONObject modelo,int periodoPlanilha){
        boolean ganho=ehGanho(modelo);
        long rid=modelo.optLong("id");
        int desloc=periodoPlanilha-(modelo.optInt("anoInicio")*12+modelo.optInt("mesInicio"));
        boolean alemDoFim=desloc>=modelo.optInt("quantidadeMeses",0); // a quantidade de meses diminuiu
        JSONArray out=new JSONArray();
        if(itens==null)return out;
        for(int i=0;i<itens.length();i++){
            JSONObject item=itens.optJSONObject(i);
            boolean aberto=item!=null&&item.optLong("recorrenciaId",-1)==rid&&!item.optBoolean("excluida",false)
                    &&(ganho?!Dinheiro.recebido(item):!item.optBoolean("pago",false)); // recebidos e pagos ficam como estão
            if(!aberto){out.put(itens.opt(i));continue;}
            if(alemDoFim)continue;
            try{
                JSONObject copia=new JSONObject(item.toString()); // não altera o original: assim dá para saber se algo mudou
                copia.put("descricao",modelo.optString("descricao"));
                copia.put("centavos",modelo.optLong("centavos"));
                copia.put("categoria",modelo.optString("categoria","Outros"));
                out.put(copia);
            }catch(JSONException e){out.put(item);}
        }
        return out;
    }

    /** Coloca na planilha os ganhos e despesas recorrentes do mês. Devolve true se algo foi adicionado. */
    public static boolean aplicar(Context c,JSONObject p){
        if(Locais.DINHEIRO.equals(Locais.tipoDe(p)))return false; // dinheiro físico não tem recorrências
        int mes=p.optInt("mesReferencia",0), ano=p.optInt("anoReferencia",0); if(mes<1||mes>12||ano<2000)return false;
        JSONArray ganhos=p.optJSONArray("ganhos");if(ganhos==null)ganhos=new JSONArray();
        JSONArray gastos=p.optJSONArray("gastos");if(gastos==null)gastos=new JSONArray();
        boolean mudouGanhos=false, mudouGastos=false;
        JSONArray modelos=listar(c);
        for(int i=0;i<modelos.length();i++){
            JSONObject r=modelos.optJSONObject(i);if(r==null||!r.optBoolean("ativa",true))continue;
            int inicio=r.optInt("anoInicio")*12+r.optInt("mesInicio"); int atual=ano*12+mes; int desloc=atual-inicio;
            if(desloc<0||desloc>=r.optInt("quantidadeMeses",0))continue;
            boolean ganho=ehGanho(r);
            JSONArray alvo=ganho?ganhos:gastos;
            long rid=r.optLong("id"); boolean existe=false;
            // quem já tem a ocorrência (mesmo apagada pelo usuário) não recebe outra: nunca duplica no mês
            for(int j=0;j<alvo.length();j++){JSONObject item=alvo.optJSONObject(j);if(item!=null&&item.optLong("recorrenciaId",-1)==rid){existe=true;break;}}
            if(existe)continue;
            try{
                JSONObject item=new JSONObject();
                item.put("descricao",r.optString("descricao"));
                item.put("centavos",r.optLong("centavos"));
                item.put("categoria",r.optString("categoria","Outros"));
                item.put("data",inicioDoMes(ano,mes));
                if(ganho)item.put("recebido",false); // ganho nasce "a receber" e só conta no saldo depois de marcado
                else item.put("pago",false);         // despesa nasce pendente
                item.put("recorrente",true);
                item.put("recorrenciaId",rid);
                alvo.put(item);
                if(ganho)mudouGanhos=true; else mudouGastos=true;
            }catch(JSONException ignored){}
        }
        try{
            if(mudouGanhos)p.put("ganhos",ganhos);
            if(mudouGastos)p.put("gastos",gastos);
        }catch(Exception ignored){}
        return mudouGanhos||mudouGastos;
    }

    public static void aplicarTodas(Context c){JSONArray a=PlanilhaStorage.listar(c);for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p!=null&&aplicar(c,p))PlanilhaStorage.salvar(c,p);}}
    private static long inicioDoMes(int ano,int mes){Calendar c=Calendar.getInstance();c.clear();c.set(ano,mes-1,1,12,0,0);return c.getTimeInMillis();}
}
