package jp.haruomi.space;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.view.*;

/** The compact bar and its on-demand control sheet belong to the foreground service. */
final class ExternalBar {
    static final String HOME="jp.haruomi.space.RETURN_HOME", HISTORY="jp.haruomi.space.RECENT";
    private final BarService service;
    private WindowManager wm;
    private View view,panel;
    private MusicSessions music;
    private HaruIsland island;
    private void detachIsland(){
        MusicSessions old=music;music=null;
        remove(island);island=null;
        if(old!=null)old.stop();
    }
    private void updateIsland(){
        if(music==null||!music.active()||view==null||!available()){
            remove(island);island=null;return;
        }
        if(island!=null){island.update();return;}
        try{
            island=new HaruIsland(ui,null,music,this);island.update();
            int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(-2,-2,TYPE,flags,PixelFormat.TRANSLUCENT);
            p.gravity=Gravity.TOP|Gravity.LEFT;p.y=dp(4);p.setTitle("Haru Island");
            wm.addView(island,p);
        }catch(RuntimeException denied){remove(island);island=null;}
    }
    private Context ui;
    private static final int TYPE=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    ExternalBar(BarService host){service=host;}
    boolean attached(){return (view!=null&&view.isAttachedToWindow())||(panel!=null&&panel.isAttachedToWindow());}
    private int dp(float n){return Math.round(n*service.getResources().getDisplayMetrics().density);}
    private void notice(String s){android.widget.Toast.makeText(service,s,android.widget.Toast.LENGTH_LONG).show();}
    private void remove(View target){
        if(target!=null&&wm!=null)try{wm.removeViewImmediate(target);}catch(RuntimeException ignored){}
    }
    void hide(){
        detachIsland();remove(panel);remove(view);panel=null;view=null;wm=null;ui=null;
    }
    private boolean available(){
        KeyguardManager guard=service.getSystemService(KeyguardManager.class);
        return guard!=null&&!guard.isKeyguardLocked()&&BarService.enabled(service)&&!LockActivity.visible;
    }
    void moveIsland(HaruIsland target,int left,int top){
        if(target!=island||wm==null||!target.isAttachedToWindow())return;
        WindowManager.LayoutParams p=(WindowManager.LayoutParams)target.getLayoutParams();
        if(p.x==left&&p.y==top)return;
        p.x=left;p.y=top;
        try{wm.updateViewLayout(target,p);}catch(RuntimeException detached){/* Service is stopping. */}
    }
    BarPlacement placement(){
        android.util.DisplayMetrics display=ui.getResources().getDisplayMetrics();
        int width=display.widthPixels,height=display.heightPixels;
        if(Build.VERSION.SDK_INT>=30){
            try{
                WindowMetrics metrics=wm.getCurrentWindowMetrics();
                Rect bounds=metrics.getBounds();
                Insets safe=metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                width=bounds.width()-safe.left-safe.right;
                height=bounds.height()-safe.top-safe.bottom;
            }catch(RuntimeException ignored){} // Use display metrics on older vendor implementations.
        }
        return new BarPlacement(width,height,display.density,0,true);
    }
    void show(){
        if(panel!=null||view!=null&&view.isAttachedToWindow())return;
        try{
            Context context=service;
            if(Build.VERSION.SDK_INT>=30){
                Display screen=service.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
                if(screen==null)return;
                context=service.createDisplayContext(screen).createWindowContext(TYPE,null);
            }
            wm=context.getSystemService(WindowManager.class);
            ui=new ContextThemeWrapper(context,android.R.style.Theme_Material_NoActionBar);
            int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(dp(182),dp(46),TYPE,flags,PixelFormat.TRANSLUCENT);
            p.gravity=Gravity.LEFT|Gravity.BOTTOM;p.setTitle("HaruomiOS - Home bar");
            SharedPreferences prefs=service.getSharedPreferences("haruomi",0);
            boolean wide=GestureBar.landscape(ui);
            BarPlacement area=placement();
            // Preserve the system taskbar inset and align the white line, not the whole window.
            int lineCenter=(p.width-dp(44)-dp(6))/2;
            p.x=area.overlayLeft(GestureBar.savedX(prefs,wide),p.width,lineCenter);
            p.y=area.bottom(GestureBar.savedLift(prefs,wide));
            android.widget.LinearLayout line=new android.widget.LinearLayout(ui);
            line.setGravity(Gravity.CENTER);line.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            line.addView(new Handle(ui),dp(130),dp(38));
            android.widget.ImageButton button=new android.widget.ImageButton(ui);
            button.setImageResource(ControlPanel.icon(ui,"controls"));button.setColorFilter(0xffffffff);
            button.setContentDescription("コントロールセンター");button.setPadding(dp(9),dp(9),dp(9),dp(9));
            android.graphics.drawable.GradientDrawable face=new android.graphics.drawable.GradientDrawable();
            face.setShape(android.graphics.drawable.GradientDrawable.OVAL);face.setColor(0xd9262629);face.setStroke(dp(1),0x90ffffff);
            button.setBackground(face);button.setOnClickListener(v->controls());
            android.widget.LinearLayout.LayoutParams slot=new android.widget.LinearLayout.LayoutParams(dp(44),dp(44));
            slot.leftMargin=dp(6);line.addView(button,slot);
            if(BarKeyboard.enabled(prefs))BarKeyboard.watchOverlay(line,wm,p);
            wm.addView(line,p);view=line;
            if(prefs.getBoolean("island",true)&&prefs.getBoolean("floatingIsland",false)
                    &&prefs.getBoolean("mediaSessions",false)){
                music=new MusicSessions(ui,this::updateIsland);music.start();
            }
        }catch(RuntimeException denied){
            hide();notice("バーを表示できません。端末で「他のアプリの上に表示」を確認してください");
        }
    }
    private void controls(){
        if(!available()||wm==null||panel!=null)return;
        try{
            // Open directly in the service window. No background activity launch is needed.
            ControlPanel sheet=new ControlPanel(ui,service::closePanel);
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(-1,-1,TYPE,0,PixelFormat.TRANSLUCENT);
            p.flags|=WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
            ControlGlass.blur(ui,p);
            p.setTitle("HaruomiOS - Controls");
            wm.addView(sheet,p);panel=sheet;detachIsland();remove(view);view=null;
        }catch(RuntimeException unavailable){
            try{service.startActivity(ControlActivity.intent(service));}
            catch(RuntimeException denied){notice("端末のクイック設定から HaruomiOS を開いてください");}
        }
    }
    private void go(String action){
        if(!available()){hide();return;}
        try{
            Intent i=new Intent(service,MainActivity.class).setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if(PageMotion.enabled(service)){
                int enter=service.getResources().getIdentifier("home_in","anim",service.getPackageName());
                int exit=service.getResources().getIdentifier("app_out","anim",service.getPackageName());
                service.startActivity(i,android.app.ActivityOptions.makeCustomAnimation(service,enter,exit).toBundle());
            }else service.startActivity(i);
        }catch(RuntimeException ex){notice("端末のホーム操作で戻ってください");}
    }
    private final class Handle extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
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
            float x=getWidth()*.5f,y=getHeight()*.5f,r=dp(2),d=dp(53);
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
                    if(dy>dp(17)&&dy>Math.abs(dx)){
                        controls();return true;
                    }
                    if(Math.abs(dx)>dp(36)&&Math.abs(dx)>Math.abs(dy)){service.mute();return true;}
                    if((-dy>dp(20)&&-dy>Math.abs(dx))||Math.hypot(dx,dy)<slop*2)performClick();
                    break;
            }
            return true;
        }
    }
}
