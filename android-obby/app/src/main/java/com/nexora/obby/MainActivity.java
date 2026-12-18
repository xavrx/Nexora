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
        private long lastTap;
        private int robux;
        private boolean rewardApplied;
        private final android.content.SharedPreferences wallet;
        HudView(Activity c, Game3DView g) { super(c); game=g; wallet=c.getSharedPreferences("nexora_wallet",android.content.Context.MODE_PRIVATE); robux=wallet.getInt("robux",0); setLayerType(View.LAYER_TYPE_SOFTWARE,null); }

        private void fill(Canvas c,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);}
        private void text(Canvas c,String s,float x,float y,float size,int color){fill(c,color);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(size);c.drawText(s,x,y,p);}
        private void panel(Canvas c,float l,float t,float r,float b,int color){fill(c,color);c.drawRoundRect(l,t,r,b,22,22,p);}
        private void button(Canvas c,String s,float l,float t,float r,float b){panel(c,l,t,r,b,0xff287d83);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0xff8cf5df);c.drawRoundRect(l,t,r,b,22,22,p);p.setStyle(Paint.Style.FILL);p.setTextSize(23);p.setTypeface(Typeface.DEFAULT_BOLD);p.setColor(Color.WHITE);c.drawText(s,(l+r-p.measureText(s))/2,(t+b)/2+8,p);}

        @Override protected void onDraw(Canvas c){
            super.onDraw(c); float w=getWidth(),h=getHeight();
            if(screen==1&&game.isWon()){if(!rewardApplied){robux+=5;wallet.edit().putInt("robux",robux).apply();rewardApplied=true;}screen=4;}
            if(screen==0){
                fill(c,0xff101a32);c.drawRect(0,0,w,h,p);
                fill(c,0xff1d3b59);for(int i=0;i<8;i++)c.drawCircle((i*193+40)%((int)w),h*.72f+(i%2)*35,70,p);
                text(c,"NEXORA",w*.08f,h*.22f,Math.min(76,w*.11f),Color.WHITE);
                text(c,"OBBY 3D",w*.09f,h*.31f,30,0xff70f0d1);
                panel(c,w*.56f,h*.25f,w*.92f,h*.77f,0xdd192d49);
                fill(c,0xff43d7b5);c.drawRoundRect(w*.64f,h*.34f,w*.84f,h*.65f,24,24,p);
                fill(c,0xfff5d36a);c.drawCircle(w*.74f,h*.31f,24,p);
                text(c,"TU SALDO: "+robux+" R$",w*.62f,h*.64f,17,0xffffdf80);
                button(c,"JUGAR",w*.62f,h*.68f,w*.86f,h*.80f);
                text(c,"1 EXPERIENCIA  •  PARKOUR",w*.08f,h*.84f,18,0xffc3d6ed);
                return;
            }
            if(screen==2 || screen==3){
                fill(c,0x9906111f);c.drawRect(0,0,w,h,p);
                panel(c,w*.29f,h*.12f,w*.71f,h*.88f,0xff172943);
                text(c,screen==3?"JUGADORES":"MENÚ",w*.38f,h*.23f,32,Color.WHITE);
                if(screen==3){text(c,"●  Tú  (Jugador 1)",w*.36f,h*.42f,23,0xff8cf5df);text(c,"Solo hay 1 jugador en esta partida.",w*.36f,h*.51f,16,0xffc4d5e8);button(c,"VOLVER",w*.39f,h*.68f,w*.61f,h*.79f);}
                else {button(c,"REANUDAR",w*.37f,h*.30f,w*.63f,h*.41f);button(c,"REGENERAR",w*.37f,h*.45f,w*.63f,h*.56f);button(c,"JUGADORES",w*.37f,h*.60f,w*.63f,h*.71f);button(c,"SALIR AL MENÚ",w*.37f,h*.75f,w*.63f,h*.86f);}
                return;
            }
            if(screen==4){
                fill(c,0x9906111f);c.drawRect(0,0,w,h,p);panel(c,w*.28f,h*.28f,w*.72f,h*.72f,0xff172943);panel(c,18,18,94,78,0xbb10233d);text(c,"☰",43,59,31,Color.WHITE);
                text(c,"¡HAS GANADO!",w*.36f,h*.40f,34,0xff8cf5df);
                text(c,"Tu recompensa: +5 Robux",w*.34f,h*.51f,23,0xffffdf80);
                text(c,"Saldo: "+robux+" Robux",w*.40f,h*.60f,19,Color.WHITE);
                text(c,"Abre el menú ☰ para continuar",w*.34f,h*.69f,16,0xffc4d5e8);return;
            }
            // HUD de partida
            panel(c,18,18,94,78,0xbb10233d);text(c,"☰",43,59,31,Color.WHITE);
            text(c,"NEXORA OBBY",w*.38f,35,17,Color.WHITE);
            text(c,robux+" R$",w*.84f,38,18,0xffffdf80);
            text(c,"META  •  "+game.getProgress()+"%",w*.43f,58,14,0xff8cf5df);
            // Joystick
            float cx=w*.14f, cy=h*.78f, rad=Math.min(w,h)*.105f;
            fill(c,0x663b5875);c.drawCircle(cx,cy,rad,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0xff9db5d1);c.drawCircle(cx,cy,rad,p);p.setStyle(Paint.Style.FILL);
            fill(c,0xdda7c4d9);c.drawCircle(cx+joyX*rad*.48f,cy+joyY*rad*.48f,rad*.38f,p);
            // Jump button
            fill(c,0xaa1e8c80);c.drawCircle(w*.88f,h*.79f,rad*.82f,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);p.setColor(0xff8cf5df);c.drawCircle(w*.88f,h*.79f,rad*.82f,p);p.setStyle(Paint.Style.FILL);
            text(c,"↑",w*.88f-15,h*.80f+13,40,Color.WHITE);text(c,"SALTAR",w*.88f-36,h*.79f+rad*.98f,13,Color.WHITE);
            if(game.isDead()){panel(c,w*.37f,h*.39f,w*.63f,h*.59f,0xee172943);text(c,"¡OUCH!",w*.46f,h*.48f,25,0xffff8793);text(c,"Regenerando…",w*.42f,h*.54f,15,Color.WHITE);}
            if(screen==1)postInvalidateDelayed(100);
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            float x=e.getX(),y=e.getY(),w=getWidth(),h=getHeight();
            if(e.getAction()==MotionEvent.ACTION_DOWN){
                if(screen==0){screen=1;rewardApplied=false;game.startGame();invalidate();return true;}
                if(screen==2){
                    if(y>h*.29f&&y<h*.43f){screen=1;game.setPaused(false);}
                    else if(y>h*.44f&&y<h*.58f){game.regenerate();screen=1;game.setPaused(false);}
                    else if(y>h*.59f&&y<h*.72f){screen=3;}
                    else if(y>h*.74f){screen=0;game.setPaused(true);}
                    invalidate();return true;
                }
                if(screen==3){screen=2;invalidate();return true;}
                if(screen==4){if(x<115&&y<100){screen=2;game.setPaused(true);}invalidate();return true;}
                if(x<115&&y<100){screen=2;game.setPaused(true);invalidate();return true;}
                float cx=w*.14f,cy=h*.78f,rad=Math.min(w,h)*.13f;
                if(Math.hypot(x-cx,y-cy)<rad){joystickHeld=true;updateJoy(x,y,cx,cy,rad);}
                else if(x>w*.76f&&y>h*.57f){game.jump();}
                invalidate();return true;
            }
            if(e.getAction()==MotionEvent.ACTION_MOVE&&joystickHeld){float rad=Math.min(w,h)*.13f;updateJoy(x,y,w*.14f,h*.78f,rad);return true;}
            if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){joystickHeld=false;joyX=joyY=0;game.move(0,0);invalidate();return true;}
            return true;
        }
        private void updateJoy(float x,float y,float cx,float cy,float r){float dx=x-cx,dy=y-cy,d=(float)Math.hypot(dx,dy);if(d>r){dx*=r/d;dy*=r/d;}joyX=dx/r;joyY=dy/r;game.move(joyX,joyY);invalidate();}
    }
}
