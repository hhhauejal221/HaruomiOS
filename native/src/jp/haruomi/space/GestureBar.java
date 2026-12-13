package jp.haruomi.space;

import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.view.*;
import android.os.Build;

/** A launcher-local gesture area. It never intercepts Android system gestures in other apps. */
final class GestureBar extends View {
    private final MainActivity a;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float x,y;
    private boolean held,tracking;
    private final int slop;
    private final Runnable hold;
    GestureBar(MainActivity activity){
        super(activity);a=activity;slop=ViewConfiguration.get(a).getScaledTouchSlop();
        setContentDescription("タップか上にスワイプでホームへ。ホームではアプリ一覧。下にスワイプでコントロールセンター。長押しで最近使ったアプリ");
        setClickable(true);setFocusable(true);setLongClickable(true);
        setOnClickListener(v->navigate());
        setOnLongClickListener(v->{a.tap();a.parentPage="";a.open("history");return true;});
        hold=()->{if(tracking){held=true;performLongClick();}};
    }
    static boolean landscape(Context c){
        return c.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
    }
    static int savedX(SharedPreferences prefs,boolean wide){
        return prefs.getInt(BarPlacement.xKey(wide),BarPlacement.CENTER);
    }
    static int savedLift(SharedPreferences prefs,boolean wide){
        return prefs.getInt(BarPlacement.liftKey(wide),prefs.getBoolean("highBar",false)?24:0);
    }
    // Use the hidden bar's stable size as well, so a transient reveal won't move the dock.
    static int systemEdge(WindowInsets insets){
        if(Build.VERSION.SDK_INT>=30){
            int mask=WindowInsets.Type.mandatorySystemGestures()|WindowInsets.Type.systemGestures()
                |WindowInsets.Type.navigationBars();
            return insets.getInsetsIgnoringVisibility(mask).bottom;
        }
        return Math.max(insets.getStableInsetBottom(),insets.getSystemGestureInsets().bottom);
    }
    private void navigate(){
        a.tap();
        if(a.current.isEmpty())a.open("drawer");else a.showHome();
    }
    @Override protected void onDraw(Canvas c){
        float cx=getWidth()/2f,cy=getHeight()/2f;
        float len=Math.min(getWidth()*.70f,a.dp(isPressed()?122:110))*.5f;
        float r=a.dp(isPressed()?3:2);
        paint.setColor(0x48000000);c.drawRoundRect(cx-len-1,cy-r-1,cx+len+1,cy+r+2,r+1,r+1,paint);
        paint.setColor(isPressed()?0xffffffff:0xe5ffffff);
        c.drawRoundRect(cx-len,cy-r,cx+len,cy+r,r,r,paint);
    }
    private void reset(){
        tracking=false;removeCallbacks(hold);setPressed(false);invalidate();
    }
    @Override protected void onVisibilityChanged(View changed,int visibility){
        super.onVisibilityChanged(changed,visibility);
        if(visibility!=VISIBLE&&hold!=null){reset();setTranslationX(0);}
    }
    @Override protected void onDetachedFromWindow(){reset();super.onDetachedFromWindow();}
    @Override public boolean onTouchEvent(MotionEvent e){
        float dx=e.getX()-x,dy=e.getY()-y;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                x=e.getX();y=e.getY();held=false;tracking=true;
                setPressed(true);invalidate();postDelayed(hold,ViewConfiguration.getLongPressTimeout());return true;
            case MotionEvent.ACTION_MOVE:
                if(Math.hypot(dx,dy)>slop)removeCallbacks(hold);
                if(!held)setTranslationX(Math.max(-a.dp(20),Math.min(a.dp(20),dx*.12f)));
                break;
            case MotionEvent.ACTION_UP:
                reset();setTranslationX(0);
                if(held)break;
                if(dy>a.dp(17)&&dy>Math.abs(dx)){a.tap();a.open("quick");break;}
                if(-dy>a.dp(23)&&Math.abs(dy)>Math.abs(dx)){navigate();break;}
                if(Math.abs(dx)>a.dp(40)&&Math.abs(dx)>Math.abs(dy)){
                    for(String k:new java.util.ArrayList<>(a.recent)){
                        if(!k.equals(a.current)){a.tap();a.parentPage="";a.open(k);return true;}
                    }
                    a.open("history");break;
                }
                if(Math.hypot(dx,dy)<slop*2)performClick();
                break;
            case MotionEvent.ACTION_CANCEL:reset();setTranslationX(0);break;
        }
        return true;
    }
}
