package jp.haruomi.space;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;

/** Only the small visible handle receives input. Keep this window separate from the activity's decor. */
final class ExternalBar {
    static final String HOME="jp.haruomi.space.RETURN_HOME", HISTORY="jp.haruomi.space.RECENT";
    private final MainActivity a;
    private WindowManager wm;
    private View view;
    private boolean away;
    ExternalBar(MainActivity host){a=host;}
    boolean allowed(){return Settings.canDrawOverlays(a);}
    boolean enabled(){return a.handleEnabled()&&a.flag("externalBar",false)&&allowed();}
    boolean session(){return away&&enabled();}
    boolean visible(){return view!=null&&view.isAttachedToWindow();}
    void begin(){away=enabled();restore();}
    void end(){away=false;hide();}
    void hide(){
        if(view!=null){
            try{wm.removeViewImmediate(view);}catch(IllegalArgumentException ignored){}
            view=null;wm=null;
        }
    }
    void restore(){
        if(view!=null||!session()||a.isDestroyed()||a.isFinishing()||a.resumed||LockActivity.visible||ControlActivity.visible)return;
        KeyguardManager kg=a.getSystemService(KeyguardManager.class);
        PowerManager power=a.getSystemService(PowerManager.class);
        if(kg==null||kg.isKeyguardLocked()||power==null||!power.isInteractive())return;
        try{
            Context context=a.getApplicationContext();
            int type=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
            if(Build.VERSION.SDK_INT>=30){
                Display display=context.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
                if(display==null)return;
                context=context.createDisplayContext(display).createWindowContext(type,null);
            }
            wm=context.getSystemService(WindowManager.class);
            int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(a.dp(130),a.dp(30),type,flags,PixelFormat.TRANSLUCENT);
            p.gravity=Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM;
            p.setTitle("HaruomiOS - Home bar");
            int lift=a.flag("highBar",false)?a.dp(24):0;
            p.y=a.dp(36)+lift;
            if(Build.VERSION.SDK_INT>=30){
                p.setFitInsetsTypes(WindowInsets.Type.displayCutout());
                int edge=GestureBar.systemEdge(wm.getCurrentWindowMetrics().getWindowInsets());
                p.y=Math.max(a.dp(28),edge)+a.dp(9)+lift;
            }
            View line=new Handle(context);
            wm.addView(line,p);
            view=line;
        }catch(RuntimeException denied){
            end();
            a.notice("バーを表示できませんでした。HaruomiOS の設定から表示の許可を確認してください");
        }
    }
    private void go(String action){
        KeyguardManager kg=a.getSystemService(KeyguardManager.class);
        if(!session()||kg==null||kg.isKeyguardLocked()){hide();return;}
        try{
            a.startActivity(new Intent(a,MainActivity.class).setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
            // onResume removes the bar only after the system actually returns to Home.
        }catch(RuntimeException ex){a.notice("端末のホーム操作で戻ってください");}
    }
    private final class Handle extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int slop=ViewConfiguration.get(a).getScaledTouchSlop();
        float startX,startY;
        boolean held;
        final Runnable hold=()->{held=true;performLongClick();};
        Handle(Context c){
            super(c);
            setContentDescription("HaruomiOS ホーム。長押しで最近使ったアプリ。下に払うとコントロールセンター。横に払うと一時的に隠す");
            setOnClickListener(v->go(HOME));
            setOnLongClickListener(v->{go(HISTORY);return true;});
        }
        @Override protected void onDraw(Canvas c){
            float x=getWidth()*.5f,y=getHeight()*.5f,r=a.dp(2),d=a.dp(53);
            paint.setColor(0x85000000);
            c.drawRoundRect(0,0,getWidth(),getHeight(),y,y,paint);
            paint.setColor(0xfaffffff);
            c.drawRoundRect(x-d,y-r,x+d,y+r,r,r,paint);
        }
        @Override protected void onDetachedFromWindow(){removeCallbacks(hold);super.onDetachedFromWindow();}
        @Override public boolean onTouchEvent(MotionEvent e){
            float dx=e.getRawX()-startX,dy=e.getRawY()-startY;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    startX=e.getRawX();startY=e.getRawY();held=false;
                    postDelayed(hold,ViewConfiguration.getLongPressTimeout());return true;
                case MotionEvent.ACTION_MOVE:
                    if(Math.hypot(dx,dy)>slop)removeCallbacks(hold);
                    break;
                case MotionEvent.ACTION_CANCEL:removeCallbacks(hold);break;
                case MotionEvent.ACTION_UP:
                    removeCallbacks(hold);
                    if(held)break;
                    if(dy>a.dp(17)&&dy>Math.abs(dx)){
                        KeyguardManager guard=a.getSystemService(KeyguardManager.class);
                        if(session()&&guard!=null&&!guard.isKeyguardLocked())try{
                            a.startActivity(ControlActivity.intent(a));
                        }catch(RuntimeException denied){a.notice("端末のクイック設定から開いてください");}
                        return true;
                    }
                    if(Math.abs(dx)>a.dp(36)&&Math.abs(dx)>Math.abs(dy)){end();return true;}
                    if((-dy>a.dp(20)&&-dy>Math.abs(dx))||Math.hypot(dx,dy)<slop*2)performClick();
                    break;
            }
            return true;
        }
    }
}
