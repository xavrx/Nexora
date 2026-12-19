package com.nexora.obby;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.*;

public class NexusActivity extends Activity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private TextView balance, status, history;
    private String base, token;
    private android.content.SharedPreferences accountPrefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff101a32);
        getWindow().setNavigationBarColor(0xff101a32);
        accountPrefs=getSharedPreferences("nexora_account",MODE_PRIVATE);
        base=accountPrefs.getString("api_base","");
        token=SecureSessionStore.read(this);
        build();
        refresh();
    }

    private void build() {
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22),dp(24),dp(22),dp(28));
        root.setBackgroundColor(0xff101a32);
        scroll.addView(root);
        TextView title=label("NEXUS CENTER",30,0xffffffff,true);
        title.setGravity(Gravity.CENTER); root.addView(title,params());
        TextView subtitle=label("Tu economía dentro de Nexora",15,0xff8cf5df,false);
        subtitle.setGravity(Gravity.CENTER); root.addView(subtitle,params());
        String username=accountPrefs.getString("account_username","jugador");
        TextView account=label("@"+username,15,0xffb8c9dc,false);
        account.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ap=params();ap.topMargin=dp(8);root.addView(account,ap);
        balance=label("Consultando saldo…",27,0xffffdf80,true);
        balance.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams bp=params();bp.topMargin=dp(24);bp.bottomMargin=dp(12);root.addView(balance,bp);
        Button market=button("EXPLORAR MARKETPLACE");root.addView(market,buttonParams());market.setOnClickListener(v->startActivity(new android.content.Intent(this,MarketplaceActivity.class)));
        Button donate=button("DONAR NEXUS");root.addView(donate,buttonParams());donate.setOnClickListener(v->donate());
        Button reload=button("ACTUALIZAR SALDO");root.addView(reload,buttonParams());reload.setOnClickListener(v->refresh());
        status=label("",13,0xffb8c9dc,false);status.setGravity(Gravity.CENTER);root.addView(status,params());
        TextView h=label("MOVIMIENTOS RECIENTES",19,0xff8cf5df,true);
        LinearLayout.LayoutParams hp=params();hp.topMargin=dp(24);root.addView(h,hp);
        history=label("Cargando historial…",14,0xffd8e6f5,false);
        LinearLayout.LayoutParams hist=params();hist.topMargin=dp(10);root.addView(history,hist);
        Button back=button("VOLVER A NEXORA");root.addView(back,buttonParams());back.setOnClickListener(v->finish());
        setContentView(scroll);
    }

    private void refresh() {
        if(base.isEmpty()||token.isEmpty()){
            status.setText("Inicia sesión para consultar tu cartera.");
            balance.setText("SALDO NO DISPONIBLE");history.setText("No hay sesión activa.");return;
        }
        status.setText("Sincronizando con el servidor…");
        io.execute(()->{
            try {
                JSONObject result=request(base+"/api/v1/economy/wallet","GET",null);
                JSONObject wallet=result.optJSONObject("wallet");
                boolean infinite=wallet!=null&&wallet.optBoolean("is_infinite",false);
                String amount=infinite?"∞":(wallet==null?"0":wallet.optString("balance_nx","0"));
                JSONArray entries=result.optJSONArray("recent_entries");
                StringBuilder list=new StringBuilder();
                if(entries!=null)for(int i=0;i<entries.length();i++){
                    JSONObject e=entries.getJSONObject(i);long delta=e.optLong("delta_nx",0);
                    String reason=e.optString("reason","movement");
                    String readable=reason.equals("player_transfer")?"Donación":reason.equals("game_purchase")?"Compra de juego":reason.equals("asset_purchase")?"Compra de objeto":reason;
                    list.append(delta>0?"+":"").append(delta).append(" NX  ·  ").append(readable).append("\n");
                }
                if(list.length()==0)list.append("Todavía no tienes movimientos.");
                main.post(()->{
                    balance.setText("∞".equals(amount)?"NEXUS ILIMITADOS":"NEXUS: "+amount);
                    history.setText(list.toString());status.setText("Cartera sincronizada.");
                });
            } catch(Exception e){main.post(()->status.setText("No se pudo actualizar: "+safe(e)));}
        });
    }

    private void donate() {
        if(base.isEmpty()||token.isEmpty()){status.setText("Inicia sesión para donar Nexus.");return;}
        LinearLayout form=new LinearLayout(this);
        form.setPadding(dp(16),dp(8),dp(16),0);form.setOrientation(LinearLayout.VERTICAL);
        EditText user=new EditText(this);user.setSingleLine(true);user.setHint("Usuario destinatario");form.addView(user);
        EditText amount=new EditText(this);amount.setSingleLine(true);amount.setHint("Cantidad de Nexus");
        amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);form.addView(amount);
        String pendingUser=accountPrefs.getString("pending_nx_recipient","");
        String pendingAmount=accountPrefs.getString("pending_nx_amount","");
        if(!pendingUser.isEmpty()&&!pendingAmount.isEmpty()){user.setText(pendingUser);amount.setText(pendingAmount);}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Donar Nexus")
                .setMessage("La transferencia no se puede deshacer.")
                .setView(form).setNegativeButton("Cancelar",null)
                .setPositiveButton("Confirmar",null).create();
        dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(b->{
            String recipient=user.getText().toString().trim();long nx;
            try{nx=Long.parseLong(amount.getText().toString().trim());}catch(Exception ex){nx=0;}
            if(recipient.length()<3||nx<1||nx>1000000){
                status.setText("Revisa el usuario y la cantidad (1–1.000.000).");return;
            }
            String oldUser=accountPrefs.getString("pending_nx_recipient","");
            String oldAmount=accountPrefs.getString("pending_nx_amount","");
            String key;
            if(recipient.equalsIgnoreCase(oldUser)&&String.valueOf(nx).equals(oldAmount)){
                key=accountPrefs.getString("pending_nx_key","");
                if(key.isEmpty())key=UUID.randomUUID().toString();
            }else key=UUID.randomUUID().toString();
            accountPrefs.edit().putString("pending_nx_recipient",recipient)
                    .putString("pending_nx_amount",String.valueOf(nx))
                    .putString("pending_nx_key",key).apply();
            dialog.dismiss();status.setText("Enviando donación…");
            final long send=nx;final String idempotencyKey=key;
            io.execute(()->{
                try{
                    JSONObject body=new JSONObject();body.put("recipient",recipient);body.put("amount",send);
                    request(base+"/api/v1/economy/transfers","POST",body,idempotencyKey);
                    accountPrefs.edit().remove("pending_nx_recipient").remove("pending_nx_amount").remove("pending_nx_key").apply();
                    main.post(()->{status.setText("Donaste "+send+" Nexus a "+recipient+".");refresh();});
                }catch(Exception ex){
                    main.post(()->status.setText("No se confirmó. Repite los mismos datos para evitar duplicar la transferencia. "+safe(ex)));
                }
            });
        }));
        dialog.show();
    }

    private JSONObject request(String address,String method,JSONObject body)throws Exception{
        return request(address,method,body,UUID.randomUUID().toString());
    }
    private JSONObject request(String address,String method,JSONObject body,String idempotencyKey)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        try{
            c.setRequestMethod(method);c.setConnectTimeout(12000);c.setReadTimeout(12000);
            c.setRequestProperty("Accept","application/json");
            c.setRequestProperty("Authorization","Bearer "+token);
            if(body!=null){
                c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                c.setRequestProperty("Idempotency-Key",idempotencyKey);
                try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            }
            int code=c.getResponseCode();InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            if(stream!=null){byte[] buf=new byte[4096];int n;while((n=stream.read(buf))!=-1)bytes.write(buf,0,n);}
            JSONObject json=bytes.size()==0?new JSONObject():new JSONObject(bytes.toString("UTF-8"));
            if(code<200||code>=300){
                JSONObject err=json.optJSONObject("error");
                throw new Exception(err==null?"HTTP "+code:err.optString("message","HTTP "+code));
            }
            return json;
        }finally{c.disconnect();}
    }
    private String safe(Exception e){return e.getMessage()==null?"Error de conexión":e.getMessage();}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(0xffffffff);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff287d83));return b;}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams params(){return new LinearLayout.LayoutParams(-1,-2);}
    private LinearLayout.LayoutParams buttonParams(){LinearLayout.LayoutParams p=params();p.topMargin=dp(10);p.height=dp(52);return p;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}
