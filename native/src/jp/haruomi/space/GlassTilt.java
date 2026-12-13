package jp.haruomi.space;

import android.hardware.*;
import android.view.*;

/** Relative to the first sample, so a tablet on a stand has a neutral highlight. */
final class GlassTilt implements SensorEventListener {
    private final View view;
    private final GlassMotion light;
    private final SensorManager manager;
    private boolean listening;
    private int rotation=-1;
    private float startX,startY,filteredX,filteredY;
    GlassTilt(View v,GlassMotion m){
        view=v;light=m;manager=v.getContext().getSystemService(SensorManager.class);
    }
    void listen(boolean on){
        if(!on){
            if(listening)manager.unregisterListener(this);
            listening=false;rotation=-1;
            if(light.tilt(0,0))view.invalidate();
        }else if(!listening&&manager!=null){
            Sensor s=manager.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if(s==null)s=manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if(s!=null)listening=manager.registerListener(this,s,40000);
        }
    }
    @Override public void onSensorChanged(SensorEvent e){
        Display screen=view.getDisplay();
        if(!listening||screen==null)return;
        float a=e.values[0],b=e.values[1],x,y;
        int next=screen.getRotation();
        switch(next){
            case Surface.ROTATION_90:x=-b;y=-a;break;
            case Surface.ROTATION_180:x=-a;y=b;break;
            case Surface.ROTATION_270:x=b;y=a;break;
            default:x=a;y=-b;
        }
        if(next!=rotation){
            rotation=next;startX=x;startY=y;filteredX=filteredY=0;
        }
        filteredX+=((x-startX)*.32f-filteredX)*.32f;
        filteredY+=((y-startY)*.32f-filteredY)*.32f;
        if(light.tilt(filteredX,filteredY))view.postInvalidateOnAnimation();
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
}
