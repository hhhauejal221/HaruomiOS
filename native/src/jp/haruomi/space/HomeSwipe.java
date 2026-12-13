package jp.haruomi.space;

import android.animation.*;
import android.view.*;
import android.view.animation.PathInterpolator;

/** Own just the home grid's horizontal gesture. Taps and vertical gestures stay with HomeView. */
final class HomeSwipe {
    private final MainActivity activity;
    private final HomeView home;
    private final PathInterpolator ease=new PathInterpolator(.19f,.74f,.22f,1);
    private final int slop;
    private ValueAnimator animation;
    private VelocityTracker velocity;
    private boolean dragging,vertical,interrupted,animate;
    private float startX,startY,origin,position;
    private int selected;

    HomeSwipe(MainActivity owner,HomeView view){
        activity=owner;home=view;
        slop=ViewConfiguration.get(owner).getScaledTouchSlop();
    }
    int page(){return HomePaging.bound(selected,activity.slots.pages());}
    float position(){
        if(animation==null&&!dragging&&!interrupted)position=selected=page();
        return position;
    }
    void focus(int slot){
        if(!HomeSlots.dock(slot))selected=HomeSlots.cellForSlot(slot)/HomeSlots.PAGE_SIZE;
        reset();
    }
    private void stopAnimation(){
        ValueAnimator old=animation;animation=null;
        if(old!=null)old.cancel();
    }
    private void endTouch(){
        if(velocity!=null){velocity.recycle();velocity=null;}
        dragging=vertical=interrupted=false;
    }
    void reset(){
        stopAnimation();endTouch();position=selected=page();home.invalidate();
    }
    private void settle(int destination,float speed){
        int previous=page();
        selected=HomePaging.bound(destination,activity.slots.pages());
        if(selected!=previous){
            activity.tap();home.announceForAccessibility((selected+1)+" ページ目");
        }
        if(!animate||Math.abs(position-selected)<.0005f){
            position=selected;home.invalidate();return;
        }
        ValueAnimator slide=ValueAnimator.ofFloat(position,selected);
        animation=slide;slide.setInterpolator(ease);
        slide.setDuration(HomePaging.duration(selected-position,speed));
        slide.addUpdateListener(v->{position=(float)v.getAnimatedValue();home.invalidate();});
        slide.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animator){
                if(animation!=animator)return;
                animation=null;position=selected=page();home.invalidate();
            }
        });
        slide.start();
    }
    boolean touch(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            endTouch();
            origin=position();interrupted=animation!=null;stopAnimation();
            startX=event.getX();startY=event.getY();
            animate=PageMotion.enabled(activity);
            velocity=VelocityTracker.obtain();velocity.addMovement(event);
            return interrupted;
        }
        if(velocity==null)return true;
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
            if(!dragging&&!interrupted)home.cancelGesture(event);
            endTouch();settle(page(),0);return true;
        }
        velocity.addMovement(event);
        float distance=startX-event.getX(),dy=event.getY()-startY;
        if(!dragging&&!vertical&&Math.max(Math.abs(distance),Math.abs(dy))>slop){
            vertical=Math.abs(dy)>=Math.abs(distance);
            if(!vertical){
                dragging=true;
                if(!interrupted)home.cancelGesture(event);
            }
        }
        if(dragging){
            int width=home.getWidth(),count=activity.slots.pages();
            if(animate){
                position=HomePaging.drag(origin,distance,width,count);
                home.postInvalidateOnAnimation();
            }
            if(action==MotionEvent.ACTION_UP){
                velocity.computeCurrentVelocity(1000);
                float density=activity.scale,speed=-velocity.getXVelocity()/density;
                int target=HomePaging.release(origin,distance/density,speed,width/density,count);
                endTouch();settle(target,speed);
            }
            return true;
        }
        boolean captured=interrupted;
        if(action==MotionEvent.ACTION_UP){
            endTouch();
            if(captured)settle(page(),0);
        }
        return captured;
    }
}
