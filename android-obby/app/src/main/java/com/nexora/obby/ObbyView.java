package com.nexora.obby;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public class ObbyView extends View {
    private final Paint p = new Paint(3);
    private float x=90, y=270, vy=0;
    private boolean left=false, right=false, jump=false, grounded=false, won=false;
    private int coins=0;
    private long last=System.nanoTime();
    private final RectF player=new RectF();
    private final float[][] platforms={{0,390,800,450},{180,320,330,338},{390,260,520,278},{585,205,720,223}};
    private final float[][] coinSpots={{250,285},{455,225},{650,170}};
    public ObbyView(Context c){ super(c); setFocusable(true); }
    private void paint(Canvas c,int color){ p.setColor(color); p.setStyle(Paint.Style.FILL); }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float sx=getWidth()/800f, sy=getHeight()/450f;
        c.save(); c.scale(sx,sy);
        paint(c,0xff101a35); c.drawColor(0xff101a35);
        paint(c,0xff1d3157); c.drawCircle(690,65,90,p); c.drawCircle(90,90,55,p);
        paint(c,0xff2b4169); for(int i=0;i<7;i++) c.drawCircle(i*145+20,390-(i%3)*35,55,p);
        for(float[] a:platforms){ paint(c,0xff45d6b0); c.drawRoundRect(a[0],a[1],a[2],a[3],8,8,p); paint(c,0xffa2ffe3); c.drawRect(a[0],a[1],a[2],a[1]+5,p); }
        paint(c,0xffff637d); c.drawRoundRect(520,370,610,390,8,8,p);
        for(int i=coins;i<coinSpots.length;i++){ paint(c,0xffffd45c); c.drawCircle(coinSpots[i][0],coinSpots[i][1],9,p); }
        paint(c,0xfff5f7ff); c.drawRoundRect(x,y,x+28,y+34,7,7,p);
        paint(c,0xff15213d); c.drawCircle(x+19,y+11,3,p);
        paint(c,0xfff5f7ff); p.setTextSize(20); c.drawText("NEXORA OBBY",24,34,p); p.setTextSize(15); c.drawText("Monedas: "+coins+"/3",24,58,p);
        button(c,40,370,130,430,"◀"); button(c,150,370,240,430,"▶"); button(c,650,350,770,430,"SALTAR");
        if(won){ paint(c,0xcc07101f); c.drawRect(0,0,800,450,p); paint(c,0xffffffff); p.setTextSize(38); c.drawText("¡NIVEL COMPLETADO!",205,220,p); p.setTextSize(18); c.drawText("Toca para volver a jugar",300,255,p); }
        c.restore();
        long now=System.nanoTime(); float dt=Math.min(.04f,(now-last)/1e9f); last=now;
        if(!won) update(dt);
        postInvalidateDelayed(16);
    }
    private void button(Canvas c,float l,float t,float r,float b,String s){ paint(c,0x994b6b9b); c.drawRoundRect(l,t,r,b,14,14,p); paint(c,0xffffffff); p.setTextSize(s.length()>2?17:30); c.drawText(s,l+((r-l)-p.measureText(s))/2,t+((b-t)+p.getTextSize())/2-5,p); }
    private void update(float dt){
        float oldY=y;
        if(left)x-=190*dt; if(right)x+=190*dt; x=Math.max(0,Math.min(772,x));
        if(jump&&grounded){vy=-440; grounded=false;} jump=false;
        vy+=1050*dt; y+=vy*dt; grounded=false;
        for(float[] a:platforms){ if(x+28>a[0]&&x<a[2]&&oldY+34<=a[1]+8&&y+34>=a[1]&&vy>=0){y=a[1]-34;vy=0;grounded=true;} }
        if(y>470){x=90;y=270;vy=0;}
        for(int i=coins;i<coinSpots.length;i++){ if(Math.abs((x+14)-coinSpots[i][0])<20&&Math.abs((y+17)-coinSpots[i][1])<24)coins++;else break; }
        if(x+28>520&&x<610&&y+34>350&&y<390){x=90;y=270;vy=0;}
        if(x>735&&y<205)won=true;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        float tx=e.getX()*800/getWidth(), ty=e.getY()*450/getHeight();
        if(e.getAction()==MotionEvent.ACTION_DOWN||e.getAction()==MotionEvent.ACTION_MOVE){
            if(won){won=false;x=90;y=270;vy=0;coins=0;return true;}
            left=tx<140&&ty>340; right=tx>=140&&tx<250&&ty>340; if(tx>630&&ty>330)jump=true;
            return true;
        }
        if(e.getAction()==MotionEvent.ACTION_UP){left=false;right=false;return true;}
        return true;
    }
}
