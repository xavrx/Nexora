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
    private volatile boolean throttle=false;
    private volatile boolean sprint=false;
    private volatile float cameraYaw=0f, cameraPitch=0.24f, cameraDistance=8.5f;
    private volatile boolean cameraLocked=false;
    private volatile int graphicsQuality=1;
    private int surfaceWidth=0,surfaceHeight=0;
    private float playerYaw=0f;
    private volatile int skin=0, hair=0, pants=0, shoes=0;
    private float checkpointX=0,checkpointZ=5;
    private float px=0, py=0.60f, pz=5, vy=0;
    private boolean paused=true, started=false, dead=false, won=false;
    private int progress=0;
    private final boolean[] crystalsCollected=new boolean[12];
    private int crystalCount=0;
    private long last=System.nanoTime(),deadAt=0;
    private static final String VS="attribute vec4 aPosition; uniform mat4 uMVP; void main(){ gl_Position=uMVP*aPosition; }";
    private static final String FS="precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }";

    public Game3DView(Context c){super(c);setEGLContextClientVersion(2);setRenderer(this);setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);}
    public void move(float x,float y){moveX=x;moveY=y;}
    public void jump(){if(!paused&&!dead){jumpQueued=true;jumpQueuedAt=System.currentTimeMillis();}}
    public void setPaused(boolean v){paused=v;move(0,0);}
    public void startGame(){started=true;paused=false;dead=false;won=false;progress=0;jumpQueued=false;crystalCount=0;java.util.Arrays.fill(crystalsCollected,false);resetPosition();}
    public void setMode(int mode){gameMode=Math.max(0,Math.min(5,mode));}
    public void setSkin(int value){skin=Math.max(0,Math.min(3,value));}
    public void setHair(int value){hair=Math.max(0,Math.min(7,value));}
    public void setPants(int value){pants=Math.max(0,Math.min(4,value));}
    public void setShoes(int value){shoes=Math.max(0,Math.min(4,value));}
    public void setSprint(boolean value){sprint=value;}
    public void rotateCamera(float dx,float dy){if(!cameraLocked){cameraYaw+=dx;cameraPitch=Math.max(-0.42f,Math.min(0.92f,cameraPitch+dy));}}
    public void toggleCameraLock(){cameraLocked=!cameraLocked;}
    public boolean isCameraLocked(){return cameraLocked;}
    public void zoomCamera(float delta){cameraDistance=Math.max(0.48f,Math.min(12.0f,cameraDistance+delta));}
    public void resetCamera(){cameraYaw=0f;cameraPitch=.24f;cameraDistance=8.5f;}
    public void setGraphicsQuality(int value){
        graphicsQuality=Math.max(0,Math.min(2,value));
        queueEvent(()->{
            if(graphicsQuality==0)GLES20.glDisable(GLES20.GL_DITHER);else GLES20.glEnable(GLES20.GL_DITHER);
            if(surfaceWidth>0&&surfaceHeight>0){
                float far=graphicsQuality==0?75f:(graphicsQuality==1?100f:150f);
                Matrix.perspectiveM(projection,0,55f,(float)surfaceWidth/Math.max(1,surfaceHeight),.1f,far);
            }
        });
        requestRender();
    }
    public void accelerate(){throttle=!throttle;}
    public boolean isAccelerating(){return throttle;}
    public void stopAccelerate(){throttle=false;}
    public void regenerate(){dead=false;jumpQueued=false;respawnAtCheckpoint();paused=false;}
    private void resetPosition(){px=(gameMode==4||gameMode==5)?1.75f:0f;py=.60f;pz=5;vy=0;checkpointX=px;checkpointZ=5;cameraYaw=0f;}
    public int getProgress(){return progress;}
    public int getCrystalCount(){return crystalCount;}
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
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){
        surfaceWidth=w;surfaceHeight=h;GLES20.glViewport(0,0,w,h);
        float far=graphicsQuality==0?75f:(graphicsQuality==1?100f:150f);
        Matrix.perspectiveM(projection,0,55f,(float)w/Math.max(1,h),.1f,far);
        if(graphicsQuality==0)GLES20.glDisable(GLES20.GL_DITHER);else GLES20.glEnable(GLES20.GL_DITHER);
    }
    @Override public void onDrawFrame(GL10 gl){
        long now=System.nanoTime();float dt=Math.min(.04f,(now-last)/1e9f);last=now;
        if(!paused&&started&&!won)update(dt);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
        float camZ=pz+(float)Math.cos(cameraYaw)*cameraDistance;
        float camX=px+(float)Math.sin(cameraYaw)*cameraDistance;
        float camY=py+1.35f+(float)Math.sin(cameraPitch)*cameraDistance;
        Matrix.setLookAtM(view,0,camX,camY,camZ,px,py+.42f,pz,0,1,0);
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
        } else if(gameMode==1) {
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
        } else if(gameMode==2) {
            draw(0,-.95f,-18,18,.2f,65,0xff34485c);
            for(int i=0;i<13;i++){float z=5-i*5f;draw(0,-.78f,z,10,.18f,4.6f,0xff596d7c);draw(-5.2f,.15f,z,1.2f,1.8f,1.2f,0xff3c9667);draw(5.2f,.15f,z-2,1.2f,1.8f,1.2f,0xff3c9667);if(i%2==0){float ox=(i%4==0)?-1.7f:1.7f;draw(ox,-.42f,z-2.3f,.9f,.8f,.8f,0xffe5a23b);}}
            draw(px,py-.08f,pz,.92f,.35f,1.65f,0xff28a9d8);draw(px,py+.20f,pz-.12f,.58f,.32f,.68f,0xffb7e8ff);
            draw(px-.36f,py-.28f,pz-.48f,.18f,.18f,.30f,0xff111827);draw(px+.36f,py-.28f,pz-.48f,.18f,.18f,.30f,0xff111827);draw(px-.36f,py-.28f,pz+.48f,.18f,.18f,.30f,0xff111827);draw(px+.36f,py-.28f,pz+.48f,.18f,.18f,.30f,0xff111827);
        } else {
            draw(0,-.92f,-18,22,.18f,60,0xff17243e);
            for(int i=0;i<12;i++){float z=5-i*4.8f,x=gameMode>=4?(float)Math.cos(i*1.15f)*1.75f:(float)Math.sin(i*.82f)*1.7f;draw(x,-.28f,z,2.8f,.42f,3.0f,gameMode==5?((i%2==0)?0xff216f75:0xff398f9a):((i%2==0)?(gameMode==4?0xff16c7a5:0xff6c45c7):(gameMode==4?0xff2776db:0xff168eaa)));draw(x,.02f,z-1.25f,2.8f,.06f,.12f,gameMode==5?0xff9dfff0:0xfff15bd5);if(i%3==1&&gameMode!=5)draw(x,.18f,z,1.9f,.24f,.25f,0xffff4f86);if(gameMode==5&&!crystalsCollected[i]){float cx=x+((i%2==0)?.55f:-.55f);draw(cx,.38f,z,.22f,.42f,.22f,0xff8cf5df);draw(cx,.39f,z,.11f,.48f,.11f,0xffe7ffff);}}
            draw(0,-.6f,-49,5,.5f,5,0xffffd65c);
        }
        // distant scenery
        int sceneryCount=graphicsQuality==0?2:(graphicsQuality==1?5:9);
        for(int i=0;i<sceneryCount;i++){float z=pz-9-i*7f;draw(-7.0f,1.1f,z,2.0f,2.2f,2.0f,0xff397b68);draw(7.0f,1.6f,z,2.3f,3.2f,2.3f,0xff397b68);}
        if(graphicsQuality==2){
            for(int i=0;i<6;i++){float z=pz-12-i*8f;draw(-5.2f,.35f,z,.55f,1.0f,.55f,0xff5a9d86);draw(5.2f,.45f,z-3f,.65f,1.2f,.65f,0xff5a9d86);}
        }
        if(gameMode!=2){
        boolean firstPerson=cameraDistance<.82f;
        if(!firstPerson){
        float walkPhase=(float)Math.sin(System.nanoTime()/1.0e8);
        float moving=Math.abs(moveX)+Math.abs(moveY)>0.12f?1f:0f;
        float airborne=vy>0.15f||py>.68f?1f:0f;
        float stride=moving*walkPhase*.16f+airborne*.10f;
        float armSwing=-moving*walkPhase*.18f+airborne*.12f;
        int bodyColor=0xffffd18a;
        draw(px,py+.62f,pz,.34f,.34f,.34f,bodyColor);
        int[] hairColors={0xff4b2c20,0xff171717,0xffd9a441,0xffd64c35,0xff6b42a8,0xff4b2c20,0xff171717,0xffd9a441};
        drawPlayer(px,py+.82f,pz,.38f,.16f,.38f,hairColors[hair]);
        if(hair==0||hair==2||hair==5)drawPlayer(px,py+.72f,pz-.16f,.34f,.13f,.18f,hairColors[hair]);
        if(hair==1||hair==3||hair==6){drawPlayer(px,py+.76f,pz+.12f,.34f,.25f,.16f,hairColors[hair]);drawPlayer(px-.16f,py+.69f,pz,.08f,.20f,.30f,hairColors[hair]);drawPlayer(px+.16f,py+.69f,pz,.08f,.20f,.30f,hairColors[hair]);}
        if(hair==4||hair==7){drawPlayer(px,py+.68f,pz-.18f,.36f,.22f,.14f,hairColors[hair]);drawPlayer(px,py+.63f,pz+.13f,.30f,.16f,.12f,hairColors[hair]);}
        drawPlayer(px-.105f,py+.64f,pz-.178f,.045f,.055f,.025f,0xff202538);drawPlayer(px+.105f,py+.64f,pz-.178f,.045f,.055f,.025f,0xff202538);drawPlayer(px,py+.535f,pz-.184f,.105f,.025f,.025f,0xff9d3e50);
        drawPlayer(px,py+.12f,pz,.36f,.62f,.25f,new int[]{0xffe84b75,0xffe74c3c,0xff3478db,0xff2ebd85}[skin]);
        drawPlayer(px-.25f,py+.13f,pz+armSwing,.15f,.52f,.15f,bodyColor);
        drawPlayer(px+.25f,py+.13f,pz-armSwing,.15f,.52f,.15f,bodyColor);
        int[] pantsColors={0xff315da8,0xff252b3a,0xff7b4b32,0xff287b65,0xff7046a8};int[] shoeColors={0xff263c61,0xffeeeeee,0xffe84b75,0xff252525,0xffffb52e};
        drawPlayer(px-.11f,py-.34f,pz+stride,.16f,.48f,.17f,pantsColors[pants]);drawPlayer(px+.11f,py-.34f,pz-stride,.16f,.48f,.17f,pantsColors[pants]);
        drawPlayer(px-.11f,py-.58f,pz+stride-.05f,.23f,.12f,.34f,shoeColors[shoes]);drawPlayer(px+.11f,py-.58f,pz-stride-.05f,.23f,.12f,.34f,shoeColors[shoes]);
        }
        }
    }
    private void update(float dt){
        long nowMs=System.currentTimeMillis();
        if(dead){if(nowMs-deadAt>650){dead=false;respawnAtCheckpoint();}return;}
        if(gameMode==2){px+=moveX*5.2f*dt;pz-=(throttle?9.0f:4.5f)*dt;}else{float speed=sprint?6.5f:4.0f;px+=moveX*speed*dt;pz+=moveY*(sprint?6.8f:4.4f)*dt;}
        if(Math.abs(moveX)+Math.abs(moveY)>.08f){float target=(float)Math.atan2(-moveX,-moveY);float diff=(float)Math.atan2(Math.sin(target-playerYaw),Math.cos(target-playerYaw));playerYaw+=diff*Math.min(1f,dt*10f);}
        px=Math.max(gameMode==2?-4.0f:-2.8f,Math.min(gameMode==2?4.0f:2.8f,px));
        if(gameMode==2){py=.60f;vy=0;}
        boolean grounded=py<=.68f&&vy<=0&&isSupported();
        if(jumpQueued){
            if(grounded&&nowMs-jumpQueuedAt<260){vy=7.2f;jumpQueued=false;grounded=false;}
            else if(nowMs-jumpQueuedAt>=260)jumpQueued=false;
        }
        vy-=18f*dt;py+=vy*dt;
        if(vy<=0&&py<=.60f&&isSupported()){py=.60f;vy=0;}
        if(py<-.85f||Math.abs(px)>(gameMode==2?4.5f:3.1f)){die();return;}
        if(gameMode==2){for(int i=0;i<13;i+=2){float z=5-i*5f-2.3f;float ox=(i%4==0)?-1.7f:1.7f;if(Math.abs(pz-z)<.72f&&Math.abs(px-ox)<1.15f){die();return;}}}
        else if(gameMode==0){
            for(int i=2;i<10;i+=3){float z=1-i*4.6f,x=(float)Math.sin(i*1.18f)*1.5f;if(Math.abs(pz-z)<.43f&&Math.abs(px-x)<1.18f&&py<1.35f){die();return;}}
        } else if(gameMode==3||gameMode==4){
            for(int i=1;i<12;i+=3){float z=5-i*4.8f,x=gameMode==4?(float)Math.cos(i*1.15f)*1.75f:(float)Math.sin(i*.82f)*1.7f;if(Math.abs(pz-z)<.48f&&Math.abs(px-x)<1.18f&&py<1.35f){die();return;}}
        } else if(gameMode==5){
            for(int i=0;i<12;i++){float z=5-i*4.8f,x=(float)Math.cos(i*1.15f)*1.75f,cx=x+((i%2==0)?.55f:-.55f);if(!crystalsCollected[i]&&Math.abs(pz-z)<.72f&&Math.abs(px-cx)<.72f&&py<1.8f){crystalsCollected[i]=true;crystalCount++;}}
        } else {
            for(int i=2;i<11;i++){float z=5-i*4.5f;
                if((i==2||i==4||i==7||i==9)&&Math.abs(pz-z)<.48f&&Math.abs(px)<2.0f&&py<1.10f){die();return;}
                if((i==3||i==6||i==8)&&Math.abs(pz-z)<.62f&&Math.abs(px)>.72f&&Math.abs(px)<1.78f&&py<1.1f){die();return;}
            }
        }
        progress=Math.min(100,Math.max(0,(int)((5-pz)/60f*100)));
        if(gameMode==2){if(pz<checkpointZ-4.5f){checkpointZ=(float)Math.floor((5-pz)/5f)*-5f+5f;checkpointX=0;}}else if(isSupported()&&pz<checkpointZ-3.0f){checkpointZ=pz;checkpointX=px;}
        if(pz<(gameMode==2?-54:((gameMode==3||gameMode==4||gameMode==5)?-48:-39))){won=true;paused=true;move(0,0);throttle=false;}
    }
    private void respawnAtCheckpoint(){
        if(gameMode==2){px=checkpointX;py=.60f;pz=checkpointZ+1.0f;}
        else if(gameMode==1){int idx=Math.max(1,Math.min(10,Math.round((5-pz)/4.5f)));int target=idx-1;if(target==2||target==4||target==7||target==9)target--;px=0;py=.60f;pz=5-target*4.5f;}
        else {px=checkpointX;py=.60f;pz=checkpointZ;}
        vy=0;jumpQueued=false;
    }
    private boolean isSupported(){
        if(gameMode==2)return true;
        if(gameMode==1){for(int i=0;i<11;i++){float z=5-i*4.5f;if(Math.abs(pz-z)<=1.88f&&Math.abs(px)<=2.05f)return true;}return false;}
        if(gameMode==3||gameMode==4||gameMode==5){for(int i=0;i<12;i++){float z=5-i*4.8f,x=gameMode>=4?(float)Math.cos(i*1.15f)*1.75f:(float)Math.sin(i*.82f)*1.7f;if(Math.abs(pz-z)<=1.5f&&Math.abs(px-x)<=1.45f)return true;}return pz<=-48&&pz>=-51&&Math.abs(px)<=2.75f;}
        if(pz>=1.0f&&pz<=9.0f&&Math.abs(px)<=2.75f)return true;
        for(int i=0;i<10;i++){float z=1-i*4.6f,x=(float)Math.sin(i*1.18f)*1.5f;if(Math.abs(pz-z)<=1.56f&&Math.abs(px-x)<=1.38f)return true;}
        return pz<=-40.5f&&pz>=-45.5f&&Math.abs(px)<=2.75f;
    }
    private void die(){dead=true;deadAt=System.currentTimeMillis();jumpQueued=false;throttle=false;move(0,0);}
    private void drawPlayer(float x,float y,float z,float sx,float sy,float sz,int color){
        Matrix.setIdentityM(model,0);
        Matrix.translateM(model,0,px,py,pz);
        Matrix.rotateM(model,0,(float)Math.toDegrees(playerYaw),0,1,0);
        Matrix.translateM(model,0,x-px,y-py,z-pz);
        Matrix.scaleM(model,0,sx,sy,sz);
        Matrix.multiplyMM(mvp,0,vp,0,model,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);
        GLES20.glUniform4f(colorHandle,((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,1f);
        cube.position(0);GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,0,cube);GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36);
    }
    private void draw(float x,float y,float z,float sx,float sy,float sz,int color){
        Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);Matrix.scaleM(model,0,sx,sy,sz);Matrix.multiplyMM(mvp,0,vp,0,model,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);
        GLES20.glUniform4f(colorHandle,((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,1f);
        cube.position(0);GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,0,cube);GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36);
    }
}
