package com.nexora.obby;

import android.app.Activity;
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

public class MarketplaceActivity extends Activity {
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
    private LinearLayout list;
    private TextView status;
    private String base,token;
    private boolean assetsTab=false;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff101a32);
        getWindow().setNavigationBarColor(0xff101a32);
        base=getSharedPreferences("nexora_account",MODE_PRIVATE).getString("api_base","");
        token=SecureSessionStore.read(this);
        build();
        load();
    }

    private void build(){
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(18),dp(18),dp(18));root.setBackgroundColor(0xff101a32);
        TextView title=label("NEXORA MARKETPLACE",25,0xffffffff,true);title.setGravity(Gravity.CENTER);root.addView(title,params());
        TextView subtitle=label("Juegos y objetos creados por la comunidad",14,0xff8cf5df,false);subtitle.setGravity(Gravity.CENTER);root.addView(subtitle,params());
        LinearLayout tabs=new LinearLayout(this);tabs.setOrientation(LinearLayout.HORIZONTAL);
        Button games=button("JUEGOS"),assets=button("OBJETOS");
        tabs.addView(games,new LinearLayout.LayoutParams(0,dp(48),1));tabs.addView(assets,new LinearLayout.LayoutParams(0,dp(48),1));
        root.addView(tabs,params());
        games.setOnClickListener(v->{assetsTab=false;load();});
        assets.setOnClickListener(v->{assetsTab=true;load();});
        status=label("Cargando catálogo…",14,0xffb8c9dc,false);status.setGravity(Gravity.CENTER);root.addView(status,params());
        ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);
        LinearLayout.LayoutParams sp=params();sp.weight=1;sp.height=0;root.addView(scroll,sp);
        Button back=button("VOLVER");root.addView(back,buttonParams());back.setOnClickListener(v->finish());
        setContentView(root);
    }

    private void load(){
        if(base.isEmpty()){status.setText("Configura el servidor Nexora en tu cuenta.");return;}
        status.setText(assetsTab?"Cargando objetos…":"Cargando juegos…");list.removeAllViews();
        final boolean showAssets=assetsTab;
        io.execute(()->{
            try{
                JSONObject result=request(base+(showAssets?"/api/v1/marketplace/assets?limit=50":"/api/v1/catalog/games?limit=50"),"GET",null,null);
                JSONArray items=result.optJSONArray("items");
                main.post(()->{
                    list.removeAllViews();
                    if(items==null||items.length()==0){status.setText("Todavía no hay "+(showAssets?"objetos":"juegos")+" publicados.");return;}
                    status.setText(items.length()+" resultados");
                    for(int i=0;i<items.length();i++){
                        JSONObject item=items.optJSONObject(i);if(item!=null)addItem(item,showAssets);
                    }
                });
            }catch(Exception e){main.post(()->status.setText("No se pudo cargar: "+safe(e)));}
        });
    }

    private void addItem(JSONObject item,boolean asset){
        String id=item.optString("id"),name=item.optString("title","Sin título");
        String creator=item.optString("creator","creador");
        long price=item.optLong("price_nx",0);
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackgroundColor(0xff203752);
        LinearLayout.LayoutParams cp=params();cp.topMargin=dp(9);list.addView(card,cp);
        TextView title=label(name,18,0xffffffff,true);card.addView(title,params());
        TextView by=label("@"+creator+"  ·  "+(price==0?"GRATIS":price+" Nexus"),14,0xffffdf80,false);card.addView(by,params());
        String description=item.optString("description","");
        if(!description.isEmpty()){TextView desc=label(description,13,0xffc6d9ed,false);card.addView(desc,params());}
        if(price>0){
            Button buy=button("COMPRAR · "+price+" NEXUS");card.addView(buy,buttonParams());
            buy.setOnClickListener(v->purchase(id,asset,buy));
        }else{
            TextView free=label("Disponible gratis",13,0xff8cf5df,false);card.addView(free,params());
            if(!asset){Button download=button("DESCARGAR JUEGO");card.addView(download,buttonParams());download.setOnClickListener(v->download(id,false,download));}
        }
    }

    private void download(String id,boolean asset,Button button){
        if(token.isEmpty()){status.setText("Inicia sesión para descargar.");return;}
        button.setEnabled(false);status.setText("Preparando descarga segura…");
        String endpoint=base+(asset?"/api/v1/marketplace/assets/":"/api/v1/catalog/games/")+id+"/download";
        io.execute(()->{
            try{
                JSONObject result=request(endpoint,"GET",null,null);
                String url=result.optString("download_url","");
                if(url.isEmpty())throw new Exception("El servidor no devolvió el enlace de descarga.");
                main.post(()->{
                    button.setEnabled(true);
                    try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}
                    catch(Exception e){status.setText("No se pudo abrir el enlace de descarga.");}
                });
            }catch(Exception e){main.post(()->{button.setEnabled(true);status.setText("Descarga no disponible: "+safe(e));});}
        });
    }

    private void purchase(String id,boolean asset,Button button){
        if(token.isEmpty()){status.setText("Inicia sesión para comprar.");return;}
        button.setEnabled(false);status.setText("Procesando compra segura…");
        String endpoint=base+(asset?"/api/v1/marketplace/assets/":"/api/v1/catalog/games/")+id+"/purchase";
        io.execute(()->{
            try{
                JSONObject result=request(endpoint,"POST",new JSONObject(),UUID.randomUUID().toString());
                main.post(()->{
                    button.setText("COMPRADO · DESCARGAR");
                    status.setText(result.optBoolean("already_purchased")?"Este contenido ya estaba en tu cuenta.":"Compra confirmada. El creador recibió el pago.");
                    button.setEnabled(true);
                    button.setOnClickListener(v->download(id,asset,button));
                });
            }catch(Exception e){main.post(()->{button.setEnabled(true);status.setText("Compra no completada: "+safe(e));});}
        });
    }

    private JSONObject request(String address,String method,JSONObject body,String key)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        try{
            c.setRequestMethod(method);c.setConnectTimeout(12000);c.setReadTimeout(12000);
            c.setRequestProperty("Accept","application/json");
            if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
            if(body!=null){
                c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                if(key!=null)c.setRequestProperty("Idempotency-Key",key);
                try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            }
            int code=c.getResponseCode();InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            if(stream!=null){byte[] buffer=new byte[4096];int n;while((n=stream.read(buffer))!=-1)bytes.write(buffer,0,n);}
            JSONObject json=bytes.size()==0?new JSONObject():new JSONObject(bytes.toString("UTF-8"));
            if(code<200||code>=300){JSONObject err=json.optJSONObject("error");throw new Exception(err==null?"HTTP "+code:err.optString("message","HTTP "+code));}
            return json;
        }finally{c.disconnect();}
    }

    private String safe(Exception e){return e.getMessage()==null?"Error de conexión":e.getMessage();}
    private Button button(String text){Button b=new Button(this);b.setText(text);b.setTextColor(0xffffffff);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff287d83));return b;}
    private TextView label(String text,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout.LayoutParams params(){return new LinearLayout.LayoutParams(-1,-2);}
    private LinearLayout.LayoutParams buttonParams(){LinearLayout.LayoutParams p=params();p.topMargin=dp(8);p.height=dp(48);return p;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}
