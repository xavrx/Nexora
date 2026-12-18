package com.nexora.obby;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.opengl.GLES20;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class Game3DView extends GLSurfaceView implements GLSurfaceView.Renderer {
    private final float[] projection=new float[16], view=new float[16], vp=new float[16], model=new float[16], mvp=new float[16];
    private int program, posHandle, colorHandle, mvpHandle;
    private FloatBuffer cube;
    private final float[] vertices={
        -0.5f,-0.5f, 0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f,
        0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f,
        0.5f,-0.5f,0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f,
        -0.5f,0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f
    };
    private volatile float moveX,moveY;
    private volatile boolean jumpQueued=false;
    private long jumpQueuedAt=0;
    private int gameMode=0;
    private float px=0, py=0.60f, pz=5, vy=0;
    private boolean paused=true, started=false, dead=false, won=false;
    private int progress=0;
    private long last=System.nanoTime(),deadAt=0;
    private static final String VS="attribute vec4 aPosition; uniform mat4 uMVP; void main(){ gl_Position=uMVP*aPosition; }";
    private static final String FS="precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }";

    public Game3DView(Context c){super(c);setEGLContextClientVersion(2);setRenderer(this);setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);}
    public void move(float x,float y){moveX=x;moveY=y;}
    public void jump(){if(!paused&&!dead){jumpQueued=true;jumpQueuedAt=System.currentTimeMillis();}}
    public void setPaused(boolean v){paused=v;move(0,0);}
    public void startGame(){started=true;paused=false;dead=false;won=false;progress=0;jumpQueued=false;resetPosition();}
    public void setMode(int mode){gameMode=mode==1?1:0;}
    public void regenerate(){dead=false;jumpQueued=false;respawnAtCheckpoint();paused=false;}
    private void resetPosition(){px=0;py=.60f;pz=5;vy=0;}
    public int getProgress(){return progress;}
    public int getMode(){return gameMode;}
    public boolean isDead(){return dead;}
    public boolean isWon(){return won;}

    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        GLES20.glClearColor(.30f,.62f,.86f,1);GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        int v=shader(GLES20.GL_VERTEX_SHADER,VS),f=shader(GLES20.GL_FRAGMENT_SHADER,FS);
        program=GLES20.glCreateProgram();GLES20.glAttachShader(program,v);GLES20.glAttachShader(program,f);GLES20.glLinkProgram(program);
        posHandle=GLES20.glGetAttribLocation(program,"aPosition");colorHandle=GLES20.glGetUniformLocation(program,"uColor");mvpHandle=GLES20.glGetUniformLocation(program,"uMVP");
        ByteBuffer bb=ByteBuffer.allocateDirect(vertices.length*4).order(ByteOrder.nativeOrder());cube=bb.asFloatBuffer();cube.put(vertices).position(0);
    }
    private int shader(int type,String src){int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,src);GLES20.glCompileShader(s);return s;}
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){GLES20.glViewport(0,0,w,h);Matrix.perspectiveM(projection,0,55f,(float)w/Math.max(1,h),.1f,100f);}
    @Override public void onDrawFrame(GL10 gl){
        long now=System.nanoTime();float dt=Math.min(.04f,(now-last)/1e9f);last=now;
        if(!paused&&started&&!won)update(dt);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
        float camZ=pz+8.5f;
        Matrix.setLookAtM(view,0,px,py+5.5f,camZ,px*.35f,0,pz-5.0f,0,1,0);
        Matrix.multiplyMM(vp,0,projection,0,view,0);
        GLES20.glUseProgram(program);cube.position(0);GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,0,cube);GLES20.glEnableVertexAttribArray(posHandle);
        if(gameMode==0){
            draw(0,-.42f,5,5,.55f,8,0xff233d5b);
            for(int i=0;i<10;i++){
                float z=1-i*4.6f,x=(float)Math.sin(i*1.18f)*1.5f;
                draw(x,-.28f,z,2.65f,.45f,3.15f,(i%2==0)?0xff28b99e:0xff357cc4);
                draw(x,-.02f,z-1.35f,2.65f,.08f,.12f,0xff9bffe7);
                if(i==2||i==5||i==7){draw(x,.02f,z,2.25f,.22f,.30f,0xfff04458);draw(x,-.105f,z,2.25f,.055f,.34f,0xffffc3c9);}
                if(i==3||i==6||i==8){draw(x,.10f,z,2.30f,.20f,.26f,0xffffa52e);draw(x,.23f,z,2.30f,.045f,.29f,0xffffe3a1);}
                if(i%2==0)draw(x+1.95f,-.35f,z-1.7f,.75f,.35f,.85f,0xff526b9a);
            }
            draw(0,-.6f,-43,5,.5f,5,0xffffcf65);
        } else {
            draw(0,-.92f,-18,22,.18f,60,0xffd94b35);
            for(int i=0;i<11;i++){
                float z=5-i*4.5f;
                draw(0,-.28f,z,4.15f,.48f,3.75f,(i%2==0)?0xffe0a64c:0xffd6dce8);
                draw(-2.35f,-.35f,z,.35f,.48f,3.75f,0xffa83332);
                draw(2.35f,-.35f,z,.35f,.48f,3.75f,0xffa83332);
                if(i==2||i==4||i==7||i==9){draw(0,.10f,z,3.9f,.18f,.34f,0xffff493f);draw(0,.22f,z,3.9f,.045f,.38f,0xffffc66b);}
                if(i==3||i==6||i==8){draw(-1.25f,.10f,z,1.0f,.38f,.75f,0xff9b4bdb);draw(1.25f,.10f,z,1.0f,.38f,.75f,0xff9b4bdb);}
            }
            draw(0,-.60f,-44,4.4f,.5f,5,0xff8cf5df);
        }
        // distant scenery
        for(int i=0;i<12;i++){float z=-i*7f-4;draw(-6.2f,1.1f,z,2.0f,2.2f,2.0f,0xff397b68);draw(6.2f,1.6f,z,2.3f,3.2f,2.3f,0xff397b68);draw(-8.0f,2.2f,z-2,2.8f,4.4f,2.8f,0xff5b9b80);draw(8.0f,2.4f,z-2,3.0f,4.8f,3.0f,0xff5b9b80);}
        draw(px,py+.62f,pz,.34f,.34f,.34f,0xffffd18a);
        draw(px,py+.82f,pz,.38f,.16f,.38f,0xff4b2c20);draw(px,py+.72f,pz-.16f,.34f,.13f,.18f,0xff4b2c20);
        draw(px,py+.12f,pz,.36f,.62f,.25f,0xffe84b75);
        draw(px-.25f,py+.13f,pz,.15f,.52f,.15f,0xfff0b9a8);
        draw(px+.25f,py+.13f,pz,.15f,.52f,.15f,0xfff0b9a8);
        draw(px-.11f,py-.34f,pz,.16f,.48f,.17f,0xff315da8);
        draw(px+.11f,py-.34f,pz,.16f,.48f,.17f,0xff315da8);
        draw(px-.11f,py-.58f,pz-.05f,.23f,.12f,.34f,0xff263c61);
        draw(px+.11f,py-.58f,pz-.05f,.23f,.12f,.34f,0xff263c61);
        // distant scenery
        for(int i=0;i<12;i++){float z=-i*7f-4;draw(-6.2f,1.1f,z,2.0f,2.2f,2.0f,0xff397b68);draw(6.2f,1.6f,z,2.3f,3.2f,2.3f,0xff397b68);draw(-8.0f,2.2f,z-2,2.8f,4.4f,2.8f,0xff5b9b80);draw(8.0f,2.4f,z-2,3.0f,4.8f,3.0f,0xff5b9b80);}
    }
    private void update(float dt){
        long nowMs=System.currentTimeMillis();
        if(dead){if(nowMs-deadAt>650){dead=false;respawnAtCheckpoint();}return;}
        px+=moveX*4.0f*dt;pz+=moveY*4.4f*dt;
        px=Math.max(-2.8f,Math.min(2.8f,px));
        boolean grounded=py<=.68f&&vy<=0&&isSupported();
        if(jumpQueued){
            if(grounded&&nowMs-jumpQueuedAt<260){vy=7.2f;jumpQueued=false;grounded=false;}
            else if(nowMs-jumpQueuedAt>=260)jumpQueued=false;
        }
        vy-=18f*dt;py+=vy*dt;
        if(vy<=0&&py<=.60f&&isSupported()){py=.60f;vy=0;}
        if(py<-.85f||Math.abs(px)>3.1f){die();return;}
        if(gameMode==0){
            for(int i=2;i<10;i+=3){float z=1-i*4.6f,x=(float)Math.sin(i*1.18f)*1.5f;if(Math.abs(pz-z)<.43f&&Math.abs(px-x)<1.18f&&py<1.35f){die();return;}}
        } else {
            for(int i=2;i<11;i++){float z=5-i*4.5f;
                if((i==2||i==4||i==7||i==9)&&Math.abs(pz-z)<.48f&&Math.abs(px)<2.0f&&py<1.10f){die();return;}
                if((i==3||i==6||i==8)&&Math.abs(pz-z)<.62f&&Math.abs(px)>.72f&&Math.abs(px)<1.78f&&py<1.1f){die();return;}
            }
        }
        progress=Math.min(100,Math.max(0,(int)((5-pz)/48f*100)));
        if(pz<-39){won=true;paused=true;move(0,0);}
    }
    private void respawnAtCheckpoint(){
        if(gameMode==1){int idx=Math.max(1,Math.min(10,Math.round((5-pz)/4.5f)));int target=idx-1;if(target==2||target==4||target==7||target==9)target--;px=0;py=.60f;pz=5-target*4.5f;}
        else {int idx=Math.max(0,Math.min(9,Math.round((1f-(5-progress*.48f))/4.6f)));float center=(float)Math.sin(idx*1.18f)*1.5f;px=center+((idx==2||idx==5||idx==7)?1.28f:0f);py=.60f;pz=1-idx*4.6f;}
        vy=0;jumpQueued=false;
    }
    private boolean isSupported(){
        if(gameMode==1){for(int i=0;i<11;i++){float z=5-i*4.5f;if(Math.abs(pz-z)<=1.88f&&Math.abs(px)<=2.05f)return true;}return false;}
        if(pz>=1.0f&&pz<=9.0f&&Math.abs(px)<=2.75f)return true;
        for(int i=0;i<10;i++){float z=1-i*4.6f,x=(float)Math.sin(i*1.18f)*1.5f;if(Math.abs(pz-z)<=1.56f&&Math.abs(px-x)<=1.38f)return true;}
        return pz<=-40.5f&&pz>=-45.5f&&Math.abs(px)<=2.75f;
    }
    private void die(){dead=true;deadAt=System.currentTimeMillis();jumpQueued=false;move(0,0);}
    private void draw(float x,float y,float z,float sx,float sy,float sz,int color){
        Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);Matrix.scaleM(model,0,sx,sy,sz);Matrix.multiplyMM(mvp,0,vp,0,model,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);
        GLES20.glUniform4f(colorHandle,((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,1f);
        cube.position(0);GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,0,cube);GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36);
    }
}
