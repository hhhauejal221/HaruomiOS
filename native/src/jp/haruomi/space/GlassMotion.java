package jp.haruomi.space;

/** Lights move independently of layout. Times are monotonic milliseconds. */
final class GlassMotion {
    private long last=-1;
    private float previous,tx,ty,aimX,aimY,strength;
    private boolean held;
    float x,y,flow,focusX,focusY,press;

    static float unit(float v){return Math.max(-1,Math.min(1,v));}
    private static float ease(float now,float to,float rate){
        return Math.abs(to-now)<.002f?to:now+(to-now)*rate;
    }
    void touch(float x,float y,boolean down){
        held=down;
        if(down){aimX=unit(x);aimY=unit(y);}
    }
    boolean tilt(float horizontal,float vertical){
        float nx=unit(horizontal),ny=unit(vertical);
        if(Math.abs(nx-tx)+Math.abs(ny-ty)<.035f)return false;
        tx=nx;ty=ny;return true;
    }
    void reset(){
        last=-1;held=false;aimX=aimY=tx=ty=x=y=flow=focusX=focusY=press=strength=0;
    }
    boolean frame(long now,float position){
        long ms=last<0?16:Math.max(1,now-last);
        // A stationary finger should not keep invalidating the launcher.
        float velocity=last<0?0:unit((previous-position)*275/Math.min(ms,70));
        previous=position;last=now;
        float rate=1-(float)Math.exp(-Math.min(ms,50)/58.);
        if(held&&press==0){focusX=aimX;focusY=aimY;}
        focusX=ease(focusX,aimX,rate);focusY=ease(focusY,aimY,rate);
        press=ease(press,held?1:0,rate);
        x=ease(x,tx,rate);y=ease(y,ty,rate);
        flow=ease(flow,velocity,rate);
        strength=ease(strength,Math.abs(velocity),rate);
        return velocity!=0||flow!=0||strength!=0||press!=(held?1:0)||focusX!=aimX||focusY!=aimY||x!=tx||y!=ty;
    }
    float stretch(){return strength*.064f;}
}
