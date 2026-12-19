package com.nexora.obby;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.*;
import android.view.*;
import android.widget.FrameLayout;

public class MainActivity extends Activity {
    private Game3DView game;
    private HudView hud;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        FrameLayout root = new FrameLayout(this);
        game = new Game3DView(this);
        hud = new HudView(this, game);
        root.addView(game);
        root.addView(hud);
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); if (game != null) game.onResume(); }
    @Override protected void onPause() { if (game != null) game.onPause(); super.onPause(); }

    static class HudView extends View {
        private final Paint p = new Paint(3);
        private final Game3DView game;
        private int screen = 0; // 0 menu, 1 game, 2 pause, 3 players, 4 won
        private float joyX, joyY;
        private boolean joystickHeld;
        private int joystickPointerId=-1;
        private long lastTap;
        private int tokens;
        private int selectedSkin;
        private int selectedHair,selectedPants,selectedShoes;
        private float lastCameraX,lastCameraY,lastPinchDistance;
        private boolean cameraGesture;
        private boolean rewardApplied;
        private boolean sprintToggle;
        private boolean cameraLocked;
        private final android.content.SharedPreferences wallet;
        private final android.content.SharedPreferences settings;
        private int graphicsQuality=1;
        private int settingsReturnScreen=0;
        private int secretLogoTaps=0;
        private long secretTapWindow=0L;
        private void showNexusDonationDialog() {
            android.widget.EditText recipient = new android.widget.EditText(getContext());
            recipient.setHint("Usuario destinatario");
            recipient.setSingleLine(true);
            android.widget.EditText amount = new android.widget.EditText(getContext());
            amount.setHint("Cantidad de Nexus");
            amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            amount.setSingleLine(true);
            android.widget.LinearLayout form = new android.widget.LinearLayout(getContext());
            form.setOrientation(android.widget.LinearLayout.VERTICAL);
            int pad = Math.round(18 * getResources().getDisplayMetrics().density);
            form.setPadding(pad,pad,pad,pad);
            form.addView(recipient);
            form.addView(amount);
            android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(getContext())
                    .setTitle("Donar Nexus")
                    .setMessage("Envía Nexus a otra cuenta de Nexora.")
                    .setView(form)
                    .setNegativeButton("Cancelar",null)
                    .setPositiveButton("Donar",null)
                    .create();
            dialog.setOnShowListener(v -> dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
                String to = recipient.getText().toString().trim();
                String value = amount.getText().toString().trim();
                if(to.isEmpty() || value.isEmpty()) {
                    android.widget.Toast.makeText(getContext(),"Completa el usuario y la cantidad.",android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                long nx;
                try { nx = Long.parseLong(value); } catch(Exception e) { nx = 0; }
                if(nx<1 || nx>1000000) {
                    android.widget.Toast.makeText(getContext(),"La cantidad debe ser de 1 a 1.000.000 Nexus.",android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                String base=getContext().getSharedPreferences("nexora_account",android.content.Context.MODE_PRIVATE).getString("api_base","");
                String token=SecureSessionStore.read(getContext());
                if(base.isEmpty() || token.isEmpty()) {
                    android.widget.Toast.makeText(getContext(),"Inicia sesión con el servidor Nexora primero.",android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                final long sendAmount=nx;
                dialog.dismiss();
                new Thread(() -> {
                    java.net.HttpURLConnection connection=null;
                    try {
                        org.json.JSONObject body=new org.json.JSONObject();
                        body.put("recipient",to);
                        body.put("amount",sendAmount);
                        connection=(java.net.HttpURLConnection)new java.net.URL(base+"/api/v1/economy/transfers").openConnection();
                        connection.setRequestMethod("POST");
                        connection.setConnectTimeout(12000);
                        connection.setReadTimeout(12000);
                        connection.setDoOutput(true);
                        connection.setRequestProperty("Authorization","Bearer "+token);
                        connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                        connection.setRequestProperty("Idempotency-Key",java.util.UUID.randomUUID().toString());
                        try(java.io.OutputStream out=connection.getOutputStream()) {
                            out.write(body.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        }
                        int code=connection.getResponseCode();
                        if(code<200 || code>=300) throw new Exception("El servidor rechazó la donación (HTTP "+code+").");
                        post(() -> android.widget.Toast.makeText(getContext(),"Donaste "+sendAmount+" Nexus a "+to+".",android.widget.Toast.LENGTH_LONG).show());
                    } catch(Exception e) {
                        String message=e.getMessage()==null?"No se pudo completar la donación.":e.getMessage();
                        post(() -> android.widget.Toast.makeText(getContext(),message,android.widget.Toast.LENGTH_LONG).show());
                    } finally { if(connection!=null) connection.disconnect(); }
                }).start();
            }));
            dialog.show();
        }

        private boolean isOwnerAdmin() {
            android.content.SharedPreferences account=getContext().getSharedPreferences("nexora_account",android.content.Context.MODE_PRIVATE);
            return "xavrx".equalsIgnoreCase(account.getString("account_username",""))
                    && "administrator".equals(account.getString("account_role","player"));
        }
        HudView(Activity c, Game3DView g) { super(c); game=g; wallet=c.getSharedPreferences("nexus_wallet",android.content.Context.MODE_PRIVATE); settings=c.getSharedPreferences("nexora_settings",android.content.Context.MODE_PRIVATE); graphicsQuality=settings.getInt("graphics_quality",1); game.setGraphicsQuality(graphicsQuality); tokens=wallet.getInt("tokens",0); selectedSkin=wallet.getInt("skin",0); selectedHair=wallet.getInt("hair",0);selectedPants=wallet.getInt("pants",0);selectedShoes=wallet.getInt("shoes",0);game.setSkin(selectedSkin);game.setHair(selectedHair);game.setPants(selectedPants);game.setShoes(selectedShoes); setLayerType(View.LAYER_TYPE_SOFTWARE,null); }

        private void fill(Canvas c,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);}
        private void text(Canvas c,String s,float x,float y,float size,int color){fill(c,color);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(size);c.drawText(s,x,y,p);}
        private void panel(Canvas c,float l,float t,float r,float b,int color){fill(c,color);c.drawRoundRect(l,t,r,b,22,22,p);}
        private void button(Canvas c,String s,float l,float t,float r,float b){panel(c,l,t,r,b,0xff287d83);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0xff8cf5df);c.drawRoundRect(l,t,r,b,22,22,p);p.setStyle(Paint.Style.FILL);p.setTextSize(23);p.setTypeface(Typeface.DEFAULT_BOLD);p.setColor(Color.WHITE);c.drawText(s,(l+r-p.measureText(s))/2,(t+b)/2+8,p);}

        @Override protected void onDraw(Canvas c){
            super.onDraw(c); float w=getWidth(),h=getHeight();
            if(screen==1&&game.isWon()){if(!rewardApplied){tokens+=5+(game.getMode()==5?game.getCrystalCount():0);wallet.edit().putInt("tokens",tokens).apply();rewardApplied=true;}screen=4;}
            if(screen==0){
                fill(c,0xff101a32);c.drawRect(0,0,w,h,p);
                fill(c,0xff1d3b59);for(int i=0;i<10;i++)c.drawCircle((i*193+40)%((int)w),h*.58f+(i%2)*35,74,p);
                text(c,"NEXORA",w*.07f,h*.14f,Math.min(76,w*.11f),Color.WHITE);
                text(c,"TU PRÓXIMA AVENTURA EMPIEZA AQUÍ",w*.07f,h*.22f,22,0xff70f0d1);
                String[] names={"OBBY 3D","LAVA RUSH","NEXORA DRIVE","SKY PARKOUR","NEON TOWER","CRYSTAL HUNT"};
                String[] desc={"Plataformas clásicas","Carrera sobre lava","Conduce y esquiva","Parkour en el cielo","Sube la torre","Recolecta cristales"};
                int[] colors={0xff28b99e,0xffff7048,0xff62a8ef,0xffaa65dc,0xff16c7a5,0xff398f9a};
                for(int i=0;i<6;i++){int col=i%2,row=i/2;float l=col==0?w*.045f:w*.515f,r=col==0?w*.485f:w*.955f,t=h*(.19f+row*.205f),b=t+h*.18f;panel(c,l,t,r,b,0xdd203752);fill(c,colors[i]);c.drawRoundRect(l+14,t+12,l+w*.075f,b-12,18,18,p);text(c,names[i],l+w*.10f,t+h*.085f,Math.min(25,w*.032f),Color.WHITE);text(c,desc[i],l+w*.10f,t+h*.135f,Math.min(17,w*.021f),0xffc6d9ed);}
                button(c,"PERSONALIZAR PERSONAJE",w*.31f,h*.82f,w*.69f,h*.92f);button(c,"NEXUS CENTER",w*.73f,h*.82f,w*.96f,h*.92f);text(c,"NEXUS: "+tokens,w*.06f,h*.96f,20,0xffffdf80);
                button(c,"AJUSTES",w*.79f,h*.045f,w*.96f,h*.14f);
                return;
            }
            if(screen==6){
                fill(c,0xff101a32);c.drawRect(0,0,w,h,p);
                text(c,"CONFIGURACIÓN",w*.29f,h*.15f,Math.min(48,w*.06f),Color.WHITE);
                text(c,"CALIDAD GRÁFICA",w*.12f,h*.31f,24,0xff8cf5df);
                String[] levels={"BAJO","MEDIO","ALTO"};
                String[] details={"Máximo rendimiento","Equilibrado","Más distancia y detalles"};
                for(int i=0;i<3;i++){
                    float l=w*(.10f+i*.275f),r=l+w*.25f;
                    panel(c,l,h*.39f,r,h*.68f,graphicsQuality==i?0xff287d83:0xff203752);
                    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(graphicsQuality==i?0xff8cf5df:0xff496783);c.drawRoundRect(l,h*.39f,r,h*.68f,22,22,p);p.setStyle(Paint.Style.FILL);
                    text(c,levels[i],l+w*.075f,h*.51f,26,Color.WHITE);
                    text(c,details[i],l+w*.025f,h*.59f,Math.min(15,w*.018f),0xffc6d9ed);
                    if(graphicsQuality==i)text(c,"ACTIVO",l+w*.075f,h*.64f,14,0xffffdf80);
                }
                text(c,"La selección se guarda automáticamente.",w*.29f,h*.77f,18,0xffc6d9ed);
                button(c,"VOLVER",w*.39f,h*.85f,w*.61f,h*.95f);
                return;
            }
            if(screen==7){
                fill(c,0xff101a32);c.drawRect(0,0,w,h,p);
                panel(c,w*.16f,h*.10f,w*.84f,h*.90f,0xff172943);
                text(c,"PANEL PRIVADO",w*.31f,h*.25f,Math.min(48,w*.06f),Color.WHITE);
                text(c,"XAVRX  ·  ADMINISTRADOR",w*.29f,h*.36f,24,0xff8cf5df);
                text(c,"Acceso reservado a la cuenta propietaria.",w*.25f,h*.47f,19,0xffc6d9ed);
                text(c,"SALDO NEXUS: ILIMITADO  ∞",w*.31f,h*.57f,22,0xffffd36e);
                button(c,"DONAR NEXUS",w*.32f,h*.64f,w*.68f,h*.75f);
                button(c,"VOLVER",w*.39f,h*.79f,w*.61f,h*.88f);
                return;
            }
            if(screen==5){fill(c,0xff101a32);c.drawRect(0,0,w,h,p);text(c,"TALLER DE PERSONAJE",w*.24f,h*.11f,Math.min(44,w*.055f),Color.WHITE);text(c,"Elige un estilo para cada parte",w*.30f,h*.18f,22,0xff8cf5df);String[] cats={"SKIN","PELO","PANTALÓN","ZAPATILLAS"};String[][] opts={{"Clásica","Roja","Azul","Verde"},{"Corto","Picos","Largo","Bob","Rizado","Cola","Flequillo","Moño"},{"Azul","Negro","Marrón","Verde","Morado"},{"Azul","Blancas","Rosa","Negras","Dorada"}};int[] vals={selectedSkin,selectedHair,selectedPants,selectedShoes};for(int row=0;row<4;row++){float yy=h*(.29f+row*.145f);panel(c,w*.045f,yy-38,w*.955f,yy+34,0xff203752);text(c,cats[row],w*.075f,yy+8,20,0xff8cf5df);for(int j=0;j<opts[row].length;j++){float xx=w*(row==1?.31f+j*.075f:.35f+j*.115f);boolean owned=row==0||j==0||wallet.getInt("owned_"+row+"_"+j,0)==1;if(j==vals[row])panel(c,xx-30,yy-24,xx+34,yy+20,0xff287d83);text(c,opts[row][j],xx-30,yy-2,row==1?14:15,owned?Color.WHITE:0xffffc66b);text(c,owned?"OK":(j*5+5)+" Nexus",xx-25,yy+19,12,owned?0xff8cf5df:0xffffdf80);}}button(c,"VOLVER",w*.39f,h*.87f,w*.61f,h*.96f);return;}
            if(screen==2 || screen==3){
                fill(c,0x9906111f);c.drawRect(0,0,w,h,p);
                panel(c,w*.20f,h*.08f,w*.80f,h*.92f,0xff172943);
                text(c,screen==3?"JUGADORES":"MENÚ",w*.35f,h*.20f,40,Color.WHITE);
                if(screen==3){
                    panel(c,w*.29f,h*.32f,w*.71f,h*.49f,0xff24445c);
                    text(c,"●  TÚ  ·  JUGADOR 1",w*.34f,h*.405f,25,0xff8cf5df);
                    text(c,"1 jugador en esta partida",w*.34f,h*.46f,19,0xffc4d5e8);
                    button(c,"VOLVER",w*.34f,h*.54f,w*.66f,h*.82f);
                } else {
                    button(c,"REANUDAR",w*.31f,h*.23f,w*.69f,h*.34f);
                    button(c,"REGENERAR",w*.31f,h*.37f,w*.69f,h*.48f);
                    button(c,"JUGADORES",w*.31f,h*.51f,w*.69f,h*.62f);
                    button(c,"AJUSTES",w*.31f,h*.65f,w*.69f,h*.76f);
                    button(c,"SALIR AL MENÚ",w*.31f,h*.79f,w*.69f,h*.90f);
                }
                return;
            }
            if(screen==4){
                fill(c,0x9906111f);c.drawRect(0,0,w,h,p);panel(c,w*.28f,h*.28f,w*.72f,h*.72f,0xff172943);panel(c,18,18,132,112,0xbb10233d);text(c,"☰",51,79,43,Color.WHITE);
                text(c,"¡HAS GANADO!",w*.36f,h*.40f,34,0xff8cf5df);
                text(c,"Recompensa: +5 Nexus",w*.34f,h*.51f,23,0xffffdf80);
                text(c,"Saldo: "+tokens+" Nexus",w*.40f,h*.60f,19,Color.WHITE);
                text(c,"Abre el menú ☰ para continuar",w*.34f,h*.69f,16,0xffc4d5e8);return;
            }
            // HUD de partida
            panel(c,18,18,132,112,0xbb10233d);text(c,"☰",51,79,43,Color.WHITE);
            text(c,new String[]{"NEXORA OBBY","LAVA RUSH","NEXORA DRIVE","SKY PARKOUR","NEON TOWER","CRYSTAL HUNT"}[game.getMode()],w*.34f,40,21,Color.WHITE);
            text(c,tokens+" NEXUS",w*.84f,38,18,0xffffdf80);button(c,cameraLocked?"CÁMARA BLOQUEADA":"BLOQ. CÁMARA",w*.77f,h*.105f,w*.97f,h*.17f);
            text(c,"META  •  "+game.getProgress()+"%",w*.43f,58,14,0xff8cf5df);if(game.getMode()==5)text(c,"CRISTALES: "+game.getCrystalCount(),w*.68f,58,14,0xff9dfff0);
            // Joystick
            float cx=w*.16f, cy=h*.77f, rad=Math.min(w,h)*.16f;
            fill(c,0x663b5875);c.drawCircle(cx,cy,rad,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0xff9db5d1);c.drawCircle(cx,cy,rad,p);p.setStyle(Paint.Style.FILL);
            fill(c,0xdda7c4d9);c.drawCircle(cx+joyX*rad*.48f,cy+joyY*rad*.48f,rad*.42f,p);
            // Jump button
            fill(c,0xaa1e8c80);c.drawCircle(w*.86f,h*.77f,rad*.96f,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(0xff8cf5df);c.drawCircle(w*.86f,h*.77f,rad*.96f,p);p.setStyle(Paint.Style.FILL);
            text(c,game.getMode()==2?(game.isAccelerating()?"Ⅱ":"▶"):"↑",w*.86f-20,h*.77f+18,54,Color.WHITE);text(c,game.getMode()==2?"ACELERAR":"SALTAR",w*.86f-48,h*.77f+rad*1.18f,17,Color.WHITE);
            if(game.getMode()!=2){fill(c,0xaa8c4bc4);c.drawCircle(w*.68f,h*.77f,rad*.72f,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);p.setColor(0xffe6c8ff);c.drawCircle(w*.68f,h*.77f,rad*.72f,p);p.setStyle(Paint.Style.FILL);text(c,"»",w*.68f-17,h*.77f+18,42,Color.WHITE);text(c,"CORRER",w*.68f-39,h*.77f+rad*.96f,15,Color.WHITE);}
            if(game.isDead()){panel(c,w*.37f,h*.39f,w*.63f,h*.59f,0xee172943);text(c,"¡OUCH!",w*.46f,h*.48f,25,0xffff8793);text(c,"Regenerando…",w*.42f,h*.54f,15,Color.WHITE);}
            if(screen==1)postInvalidateDelayed(100);
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            float w=getWidth(),h=getHeight();
            int action=e.getActionMasked(),index=e.getActionIndex();
            float x=e.getX(index),y=e.getY(index);
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
                if(screen==0&&action==MotionEvent.ACTION_DOWN){
                    if(x<w*.36f&&y<h*.20f){
                        if(isOwnerAdmin()){
                            long now=System.currentTimeMillis();
                            if(now-secretTapWindow>2500){secretLogoTaps=0;secretTapWindow=now;}
                            secretLogoTaps++;
                            if(secretLogoTaps>=7){secretLogoTaps=0;screen=7;}
                            invalidate();return true;
                        }
                    }
                    if(x>w*.75f&&y<h*.16f){settingsReturnScreen=0;screen=6;invalidate();return true;}
                    if(y>h*.81f&&x>w*.70f){getContext().startActivity(new android.content.Intent(getContext(),NexusActivity.class));return true;}if(y>h*.81f&&x>w*.29f&&x<w*.70f){screen=5;invalidate();return true;}int col=x<w*.5f?0:1;int row=y<h*.39f?0:(y<h*.595f?1:2);int mode=row*2+col;game.setMode(mode);screen=1;rewardApplied=false;game.startGame();invalidate();return true;
                }
                if(action==MotionEvent.ACTION_DOWN&&screen==5){if(y>h*.84f){screen=0;}else{int row=Math.max(0,Math.min(3,(int)((y/h-.22f)/.145f)));int chosen=row==1?Math.max(0,Math.min(7,(int)((x/w-.28f)/.075f))):Math.max(0,Math.min(4,(int)((x/w-.315f)/.115f)));if(row==0){selectedSkin=Math.min(3,chosen);wallet.edit().putInt("skin",selectedSkin).apply();game.setSkin(selectedSkin);}else{int cost=chosen*5+5;boolean owned=chosen==0||wallet.getInt("owned_"+row+"_"+chosen,0)==1;if(!owned&&tokens>=cost){tokens-=cost;wallet.edit().putInt("tokens",tokens).putInt("owned_"+row+"_"+chosen,1).apply();owned=true;}if(owned){if(row==1){selectedHair=chosen;wallet.edit().putInt("hair",chosen).apply();game.setHair(chosen);}else if(row==2){selectedPants=chosen;wallet.edit().putInt("pants",chosen).apply();game.setPants(chosen);}else{selectedShoes=chosen;wallet.edit().putInt("shoes",chosen).apply();game.setShoes(chosen);}}}}invalidate();return true;}
                if(action==MotionEvent.ACTION_DOWN&&screen==2){
                    if(y>h*.22f&&y<h*.35f){screen=1;game.setPaused(false);}
                    else if(y>h*.36f&&y<h*.49f){game.regenerate();screen=1;game.setPaused(false);}
                    else if(y>h*.50f&&y<h*.63f){screen=3;}
                    else if(y>h*.64f&&y<h*.77f){settingsReturnScreen=2;screen=6;}
                    else if(y>h*.78f){screen=0;game.setPaused(true);}
                    invalidate();return true;
                }
                if(action==MotionEvent.ACTION_DOWN&&screen==7){
                    if(y>h*.62f&&y<h*.77f){showNexusDonationDialog();return true;}
                    screen=0;invalidate();return true;
                }
                if(action==MotionEvent.ACTION_DOWN&&screen==6){
                    if(y>h*.84f){screen=settingsReturnScreen;}
                    else if(y>h*.36f&&y<h*.71f){
                        int selected=x<w*.36f?0:(x<w*.64f?1:2);
                        graphicsQuality=selected;
                        settings.edit().putInt("graphics_quality",graphicsQuality).apply();
                        game.setGraphicsQuality(graphicsQuality);
                    }
                    invalidate();return true;
                }
                if(action==MotionEvent.ACTION_DOWN&&screen==3){screen=2;invalidate();return true;}
                if(action==MotionEvent.ACTION_DOWN&&screen==4){if(x<150&&y<125){screen=2;game.setPaused(true);}invalidate();return true;}
                if(action==MotionEvent.ACTION_DOWN&&x<150&&y<125){screen=2;game.setPaused(true);invalidate();return true;}
                if(screen==1&&y>h*.095f&&y<h*.19f&&x>w*.75f){cameraLocked=!cameraLocked;invalidate();return true;}
                if(screen==1){
                    lastCameraX=x;lastCameraY=y;lastPinchDistance=-1;cameraGesture=false;
                    float cx=w*.16f,cy=h*.77f,rad=Math.min(w,h)*.19f;
                    if(Math.hypot(x-cx,y-cy)<rad&&joystickPointerId==-1){
                        joystickHeld=true;joystickPointerId=e.getPointerId(index);updateJoy(x,y,cx,cy,rad);
                    } else if(Math.hypot(x-w*.86f,y-h*.77f)<rad*1.05f){
                        if(game.getMode()==2){game.accelerate();invalidate();}else game.jump();
                    } else if(game.getMode()!=2&&Math.hypot(x-w*.68f,y-h*.77f)<rad*.78f){game.setSprint(true);}
                    invalidate();return true;
                }
                return true;
            }
            if(action==MotionEvent.ACTION_MOVE&&screen==1&&!joystickHeld){
                if(cameraLocked){lastCameraX=e.getX();lastCameraY=e.getY();return true;}
                if(e.getPointerCount()>=2){float dx=e.getX(0)-e.getX(1),dy=e.getY(0)-e.getY(1);float dist=(float)Math.hypot(dx,dy);if(lastPinchDistance>0)game.zoomCamera((lastPinchDistance-dist)*.012f);lastPinchDistance=dist;cameraGesture=true;}
                else {float dx=e.getX()-lastCameraX,dy=e.getY()-lastCameraY;game.rotateCamera(dx*.0025f,-dy*.0025f);lastCameraX=e.getX();lastCameraY=e.getY();cameraGesture=true;}invalidate();return true;}
            if(action==MotionEvent.ACTION_MOVE&&joystickHeld){
                int pi=e.findPointerIndex(joystickPointerId);
                if(pi>=0){float rad=Math.min(w,h)*.19f;updateJoy(e.getX(pi),e.getY(pi),w*.16f,h*.77f,rad);}
                return true;
            }
            if(action==MotionEvent.ACTION_POINTER_UP||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                int liftedId=e.getPointerId(index);
                if(liftedId==joystickPointerId||action==MotionEvent.ACTION_CANCEL){
                    joystickHeld=false;joystickPointerId=-1;joyX=joyY=0;game.move(0,0);
                }
                
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP||action==MotionEvent.ACTION_CANCEL){game.setSprint(false);lastPinchDistance=-1;}
                invalidate();return true;
            }
            return true;
        }
        private void updateJoy(float x,float y,float cx,float cy,float r){float dx=x-cx,dy=y-cy,d=(float)Math.hypot(dx,dy);if(d>r){dx*=r/d;dy*=r/d;}joyX=dx/r;joyY=dy/r;game.move(joyX,joyY);invalidate();}
    }
}

// Nexora APK build trigger
