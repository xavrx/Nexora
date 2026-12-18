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
        private final android.content.SharedPreferences wallet;
        HudView(Activity c, Game3DView g) { super(c); game=g; wallet=c.getSharedPreferences("nexus_wallet",android.content.Context.MODE_PRIVATE); tokens=wallet.getInt("tokens",0); selectedSkin=wallet.getInt("skin",0); selectedHair=wallet.getInt("hair",0);selectedPants=wallet.getInt("pants",0);selectedShoes=wallet.getInt("shoes",0);game.setSkin(selectedSkin);game.setHair(selectedHair);game.setPants(selectedPants);game.setShoes(selectedShoes); setLayerType(View.LAYER_TYPE_SOFTWARE,null); }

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
                panel(c,w*.035f,h*.25f,w*.225f,h*.58f,0xdd192d49);panel(c,w*.275f,h*.25f,w*.465f,h*.58f,0xdd38283f);panel(c,w*.515f,h*.25f,w*.705f,h*.58f,0xdd243b38);panel(c,w*.755f,h*.25f,w*.965f,h*.58f,0xdd34274d);
                fill(c,0xff43d7b5);c.drawRoundRect(w*.075f,h*.30f,w*.185f,h*.43f,24,24,p);fill(c,0xffff7048);c.drawRoundRect(w*.315f,h*.30f,w*.425f,h*.43f,24,24,p);fill(c,0xff62a8ef);c.drawRoundRect(w*.555f,h*.30f,w*.665f,h*.43f,24,24,p);fill(c,0xffaa65dc);c.drawRoundRect(w*.795f,h*.30f,w*.905f,h*.43f,24,24,p);
                text(c,"OBBY 3D",w*.075f,h*.49f,20,Color.WHITE);text(c,"LAVA RUSH",w*.305f,h*.49f,19,Color.WHITE);text(c,"NEXORA DRIVE",w*.535f,h*.49f,18,Color.WHITE);text(c,"SKY PARKOUR",w*.775f,h*.49f,18,Color.WHITE);
                text(c,"Plataformas",w*.075f,h*.54f,14,0xffc3d6ed);text(c,"Carrera",w*.305f,h*.54f,14,0xffffd2bd);text(c,"Conducción",w*.535f,h*.54f,14,0xffc8e4ff);text(c,"Ciudad aérea",w*.775f,h*.54f,14,0xffe4c9ff);
                panel(c,w*.34f,h*.60f,w*.66f,h*.72f,0xdd153e54);text(c,"NEON TOWER",w*.405f,h*.65f,19,Color.WHITE);text(c,"Torre de obstáculos",w*.385f,h*.69f,14,0xff8cf5df);
                button(c,"PERSONALIZAR PERSONAJE",w*.31f,h*.80f,w*.69f,h*.90f);panel(c,w*.35f,h*.735f,w*.65f,h*.79f,0xdd153e54);text(c,"CRYSTAL HUNT",w*.405f,h*.77f,17,Color.WHITE);button(c,"PERSONALIZAR PERSONAJE",w*.31f,h*.82f,w*.69f,h*.92f);text(c,"NEXUS: "+tokens,w*.06f,h*.95f,18,0xffffdf80);
                return;
            }
            if(screen==5){fill(c,0xff101a32);c.drawRect(0,0,w,h,p);text(c,"TALLER DE PERSONAJE",w*.27f,h*.12f,36,Color.WHITE);text(c,"Elige un estilo para cada parte",w*.31f,h*.19f,18,0xff8cf5df);String[] cats={"SKIN","PELO","PANTALÓN","ZAPATILLAS"};String[][] opts={{"Clásica","Roja","Azul","Verde"},{"Corto","Picos","Largo","Bob","Rizado","Cola","Flequillo","Moño"},{"Azul","Negro","Marrón","Verde","Morado"},{"Azul","Blancas","Rosa","Negras","Dorada"}};int[] vals={selectedSkin,selectedHair,selectedPants,selectedShoes};for(int row=0;row<4;row++){float yy=h*(.30f+row*.135f);panel(c,w*.07f,yy-34,w*.93f,yy+28,0xff203752);text(c,cats[row],w*.10f,yy+7,17,0xff8cf5df);for(int j=0;j<opts[row].length;j++){float xx=w*(row==1?.31f+j*.075f:.35f+j*.115f);boolean owned=row==0||j==0||wallet.getInt("owned_"+row+"_"+j,0)==1;if(j==vals[row])panel(c,xx-30,yy-24,xx+34,yy+20,0xff287d83);text(c,opts[row][j],xx-27,yy-2,row==1?10:12,owned?Color.WHITE:0xffffc66b);text(c,owned?"OK":(j*5+5)+"N",xx-19,yy+16,10,owned?0xff8cf5df:0xffffdf80);}}button(c,"VOLVER",w*.39f,h*.87f,w*.61f,h*.96f);return;}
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
                    button(c,"REANUDAR",w*.31f,h*.27f,w*.69f,h*.39f);
                    button(c,"REGENERAR",w*.31f,h*.43f,w*.69f,h*.55f);
                    button(c,"JUGADORES",w*.31f,h*.59f,w*.69f,h*.71f);
                    button(c,"SALIR AL MENÚ",w*.31f,h*.75f,w*.69f,h*.87f);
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
            text(c,tokens+" NEXUS",w*.84f,38,18,0xffffdf80);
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
                    if(y>h*.81f){screen=5;invalidate();return true;}int mode=(y>h*.73f&&y<h*.80f)?5:(y>h*.59f&&y<h*.72f)?4:(x<w*.255f?0:(x<w*.495f?1:(x<w*.735f?2:3)));game.setMode(mode);screen=1;rewardApplied=false;game.startGame();invalidate();return true;
                }
                if(action==MotionEvent.ACTION_DOWN&&screen==5){if(y>h*.84f){screen=0;}else{int row=Math.max(0,Math.min(3,(int)((y/h-.235f)/.135f)));int chosen=row==1?Math.max(0,Math.min(7,(int)((x/w-.28f)/.075f))):Math.max(0,Math.min(4,(int)((x/w-.315f)/.115f)));if(row==0){selectedSkin=Math.min(3,chosen);wallet.edit().putInt("skin",selectedSkin).apply();game.setSkin(selectedSkin);}else{int cost=chosen*5+5;boolean owned=chosen==0||wallet.getInt("owned_"+row+"_"+chosen,0)==1;if(!owned&&tokens>=cost){tokens-=cost;wallet.edit().putInt("tokens",tokens).putInt("owned_"+row+"_"+chosen,1).apply();owned=true;}if(owned){if(row==1){selectedHair=chosen;wallet.edit().putInt("hair",chosen).apply();game.setHair(chosen);}else if(row==2){selectedPants=chosen;wallet.edit().putInt("pants",chosen).apply();game.setPants(chosen);}else{selectedShoes=chosen;wallet.edit().putInt("shoes",chosen).apply();game.setShoes(chosen);}}}}invalidate();return true;}
                if(action==MotionEvent.ACTION_DOWN&&screen==2){
                    if(y>h*.25f&&y<h*.41f){screen=1;game.setPaused(false);}
                    else if(y>h*.42f&&y<h*.57f){game.regenerate();screen=1;game.setPaused(false);}
                    else if(y>h*.58f&&y<h*.73f){screen=3;}
                    else if(y>h*.74f){screen=0;game.setPaused(true);}
                    invalidate();return true;
                }
                if(action==MotionEvent.ACTION_DOWN&&screen==3){screen=2;invalidate();return true;}
                if(action==MotionEvent.ACTION_DOWN&&screen==4){if(x<150&&y<125){screen=2;game.setPaused(true);}invalidate();return true;}
                if(action==MotionEvent.ACTION_DOWN&&x<150&&y<125){screen=2;game.setPaused(true);invalidate();return true;}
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
