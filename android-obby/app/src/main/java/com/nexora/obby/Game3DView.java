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
    private float px=0, py=0.95f, pz=5, vy=0;
    private boolean paused=true, started=false, dead=false, won=false;
    private int progress=0;
    private long last=System.nanoTime(),deadAt=0;
    private static final String VS="attribute vec4 aPosition; uniform mat4 uMVP; void main(){ gl_Position=uMVP*aPosition; }";
    private static final String FS="precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }";

    public Game3DView(Context c){super(c);setEGLContextClientVersion(2);setRenderer(this);setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);}
    public void move(float x,float y){moveX=x;moveY=y;}
    public void jump(){if(!paused&&!dead&&py<=1.03f)vy=7.2f;}
    public void setPaused(boolean v){paused=v;move(0,0);}
    public void startGame(){started=true;paused=false;dead=false;won=false;progress=0;resetPosition();}
    public void regenerate(){dead=false;px=0;py=.95f;pz=Math.max(-34,5-progress*.48f);vy=0;paused=false;}
    private void resetPosition(){px=0;py=.95f;pz=5;vy=0;}
    public int getProgress(){return progress;}
    public boolean isDead(){return dead;}\n    public boolean isWon(){return won;}

    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        GLES20.glClearColor(.035f,.075f,.14f,1);GLES20.glEnable(GLES20.GL_DEPTH_TEST);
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
        // Neon obby route: staggered floating platforms, side rails and hazards.
        draw(0,-.42f,5,5,.55f,8,0xff233d5b);
        for(int i=0;i<10;i++){
            float z=1-i*4.6f, x=(float)Math.sin(i*1.18)*1.5f;
            draw(x,-.28f,z,2.65f,.45f,3.15f,(i%2==0)?0xff28b99e:0xff357cc4);
            draw(x,-.02f,z-1.35f,2.65f,.08f,.12f,0xff9bffe7);
            if(i==2||i==5||i==7){float hx=x+(i%2==0?.72f:-.72f);draw(hx,.18f,z, .42f,.38f,.42f,0xffff536d);}
            if(i==3||i==6||i==8){draw(x-.95f,.30f,z-.45f,.22f,.62f,.22f,0xffffb44d);draw(x+.95f,.30f,z+.45f,.22f,.62f,.22f,0xffffb44d);}
            // Floating stepping stones
            if(i%2==0)draw(x+1.95f,-.35f,z-1.7f,.75f,.35f,.85f,0xff526b9a);
        }
        draw(0,-.6f,-43,5,.5f,5,0xffffcf65);
        // Player: stylized low-poly stick figure (head, torso, arms, legs).
        draw(px,py+.62f,pz,.34f,.34f,.34f,0xffffd18a);
        draw(px,py+.12f,pz,.30f,.62f,.22f,0xfff3f7ff);
        draw(px-.25f,py+.13f,pz,.13f,.52f,.13f,0xff67e4d0);
        draw(px+.25f,py+.13f,pz,.13f,.52f,.13f,0xff67e4d0);
        draw(px-.11f,py-.34f,pz,.14f,.48f,.16f,0xff4f8edb);
        draw(px+.11f,py-.34f,pz,.14f,.48f,.16f,0xff4f8edb);
        draw(px-.11f,py-.58f,pz-.05f,.23f,.12f,.34f,0xff263c61);
        draw(px+.11f,py-.58f,pz-.05f,.23f,.12f,.34f,0xff263c61);
        // distant scenery
        for(int i=0;i<8;i++){float z=-i*6f-4;draw(-5.4f,1.0f,z,1.2f,2.0f,1.2f,0xff1a3453);draw(5.4f,1.6f,z,1.2f,3.2f,1.2f,0xff1a3453);}
    }
    private void update(float dt){
        px+=moveX*4.0f*dt;pz+=moveY*4.4f*dt;
        px=Math.max(-2.8f,Math.min(2.8f,px));
        float old=py;vy-=18f*dt;py+=vy*dt;
        if(py<.95f&&vy<0){py=.95f;vy=0;}
        // Fall, hit a red hazard, or reach the finish.
        if(py<-.7f||Math.abs(px)>3.1f){die();return;}
        for(int i=2;i<10;i+=3){float z=1-i*4.6f,x=(float)Math.sin(i*1.18)*1.5f+(i%2==0?.72f:-.72f);if(Math.abs(pz-z)<.48f&&Math.abs(px-x)<.48f&&py<1.5f){die();return;}}
        progress=Math.min(100,Math.max(0,(int)((5-pz)/48f*100)));
        if(pz<-39){won=true;paused=true;move(0,0);}
        // Auto-respawn after a short fall; route progress is retained.
        if(dead&&System.currentTimeMillis()-deadAt>850){dead=false;px=0;py=.95f;pz=Math.max(-34,5-progress*.48f);vy=0;}
    }
    private void die(){dead=true;deadAt=System.currentTimeMillis();move(0,0);}
    private void draw(float x,float y,float z,float sx,float sy,float sz,int color){
        Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);Matrix.scaleM(model,0,sx,sy,sz);Matrix.multiplyMM(mvp,0,vp,0,model,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);
        GLES20.glUniform4f(colorHandle,((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,1f);
        cube.position(0);GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,0,cube);GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36);
    }
}
