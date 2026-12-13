package jp.haruomi.space;

import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Bitmap;
import android.content.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/** Runs in a separate SDK instrumentation APK, never packaged with the launcher. */
public final class HomeCheck extends Instrumentation {
    MainActivity a;
    private boolean screenshots,overlayOnly,featuresOnly,positionOnly;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        screenshots=b!=null&&Boolean.parseBoolean(b.getString("screenshots"));
        overlayOnly=b!=null&&"true".equals(b.getString("overlay"));
        positionOnly=b!=null&&"true".equals(b.getString("position"));
        featuresOnly=b!=null&&"true".equals(b.getString("features"));
        start();
    }
    void progress(String note){Bundle b=new Bundle();b.putString("step",note);sendStatus(1,b);}
    void until(BooleanSupplier test,String what){
        long end=SystemClock.uptimeMillis()+100000;
        boolean[] pass={false};
        do{
            runOnMainSync(()->pass[0]=test.getAsBoolean());
            if(pass[0]){progress(what);return;}SystemClock.sleep(240);
        }while(SystemClock.uptimeMillis()<end);
        throw new AssertionError("Timeout: "+what);
    }
    void emit(View v,int action,float x,float y,long down,long now){
        MotionEvent e=MotionEvent.obtain(down,now,action,x,y,0);
        v.dispatchTouchEvent(e);e.recycle();
    }
    void swipe(View v){
        long t=SystemClock.uptimeMillis()-210;float x=v.getWidth()*.5f,y=v.getHeight()*.65f;
        emit(v,0,x,y,t,t);emit(v,2,x,y-a.dp(55),t,t+105);emit(v,1,x,y-a.dp(120),t,t+210);
    }
    // Start at the actual white line, going through the root so other views can intercept the touch.
    void useBar(boolean swipe){
        float x=a.handle.getLeft()+a.handle.getWidth()*.5f;
        float y=a.handle.getTop()+a.handle.getHeight()*.5f;
        long t=SystemClock.uptimeMillis()-210;
        emit(a.root,MotionEvent.ACTION_DOWN,x,y,t,t);
        if(swipe)emit(a.root,MotionEvent.ACTION_MOVE,x,y-a.dp(55),t,t+105);
        emit(a.root,MotionEvent.ACTION_UP,x,swipe?y-a.dp(120):y,t,t+210);
    }
    void controlsFromBar(){
        long t=SystemClock.uptimeMillis()-160;
        float x=a.handle.getLeft()+a.handle.getWidth()/2f,y=a.handle.getTop()+a.handle.getHeight()/2f;
        emit(a.root,0,x,y,t,t);emit(a.root,2,x,y+a.dp(14),t,t+80);emit(a.root,1,x,y+a.dp(26),t,t+160);
    }
    boolean labeledIcons(View root){
        if(root instanceof TextView)return false;
        if(root instanceof ImageButton){
            ImageButton b=(ImageButton)root;
            return b.getDrawable()!=null&&b.getContentDescription()!=null&&b.isLongClickable();
        }
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++)if(!labeledIcons(group.getChildAt(i)))return false;
        }
        return true;
    }
    boolean barReady(){
        return a.handle.isShown()&&a.handle.getHeight()==a.dp(48)&&!a.handle.isLayoutRequested()
            &&a.root.getHeight()-a.handle.getBottom()>=GestureBar.systemEdge(a.root.getRootWindowInsets());
    }
    void doubleTap(View v){
        long t=SystemClock.uptimeMillis()-220;float x=v.getWidth()*.5f,y=v.getHeight()*.46f;
        emit(v,0,x,y,t,t);emit(v,1,x,y,t,t+30);
        emit(v,0,x,y,t+135,t+135);emit(v,1,x,y,t+135,t+184);
    }
    View find(View root,Class<?> cl){
        if(cl.isInstance(root))return root;
        if(root instanceof ViewGroup){
            ViewGroup g=(ViewGroup)root;
            for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),cl);if(r!=null)return r;}
        }
        return null;
    }
    void shot(Activity target,String name)throws Exception{
        if(!screenshots)return;
        SystemClock.sleep(2400);
        Bitmap bit=Bitmap.createBitmap(target.getWindow().getDecorView().getWidth(),target.getWindow().getDecorView().getHeight(),Bitmap.Config.ARGB_8888);
        CountDownLatch latch=new CountDownLatch(1);AtomicInteger result=new AtomicInteger(-1);
        runOnMainSync(()->PixelCopy.request(target.getWindow(),bit,n->{result.set(n);latch.countDown();},new Handler(Looper.getMainLooper())));
        if(latch.await(25,TimeUnit.SECONDS)&&result.get()==PixelCopy.SUCCESS){
            // Screenshots are optional. Removable storage can be unavailable during emulator boot.
            File dir=a.getExternalFilesDir(null);
            if(dir==null){progress(name+" screenshot skipped (storage not mounted)");return;}
            try(FileOutputStream f=new FileOutputStream(new File(dir,name+".png"))){
                if(bit.compress(Bitmap.CompressFormat.PNG,100,f))progress(name+" screenshot");
                else progress(name+" screenshot skipped (encoder)");
            }catch(IOException|SecurityException e){progress(name+" screenshot skipped: "+e);}
        }else progress("PixelCopy skipped "+result.get());
    }
    private static Object field(Class<?> type,Object target,String name){
        try{
            java.lang.reflect.Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(target);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    private View overlay(String name){
        Object service=field(BarService.class,null,"active");
        if(service==null)return null;
        Object bar=field(BarService.class,service,"overlay");
        return (View)field(ExternalBar.class,bar,name);
    }
    private void checkFeatures(){
        runOnMainSync(()->a.open("web"));
        until(()->"web".equals(a.current)&&find(a.page,EditText.class)!=null&&barReady(),"Browser address and navigation bar");
        runOnMainSync(()->findButton(a.page,"タブ一覧  1 件").performLongClick());
        until(()->findButton(a.page,"タブ一覧  2 件")!=null,"New tab");
        runOnMainSync(()->findButton(a.page,"ホームに戻る").performClick());
        until(()->a.home.isShown()&&a.page==null&&field(PageMotion.class,a.motion,"outgoing")==null,"Closing animation removed page");
        runOnMainSync(()->a.open("web"));
        until(()->findButton(a.page,"タブ一覧  2 件")!=null,"Browser keeps tabs on return");
        runOnMainSync(()->{a.showHome();a.open("gallery");});
        until(()->"gallery".equals(a.current)&&a.body!=null&&field(PageMotion.class,a.motion,"outgoing")==null,"Fast navigation to photos");
        runOnMainSync(()->a.cloudPhotos.settings());
        until(()->"photoLink".equals(a.current)&&a.body.getChildCount()>4,"Photo linking options");
        runOnMainSync(()->{a.showHome();a.open("calc");a.showHome();});
        until(()->a.home.isShown()&&field(PageMotion.class,a.motion,"outgoing")==null&&barReady(),"Fast app switch back home");
    }
    private void checkOverlay(){
        if(!BarService.allowed(a))throw new AssertionError("Grant overlay access to the test launcher on a disposable emulator first");
        boolean original=a.flag("externalBar",false);
        try{
            runOnMainSync(()->{
                a.sp.edit().putBoolean("externalBar",true).apply();
                BarService.enable(a,true);
            });
            until(()->BarService.attached()&&overlay("view")!=null,"Service can attach real preview window");
            runOnMainSync(()->{
                Intent app=a.getPackageManager().getLaunchIntentForPackage("com.android.deskclock");
                if(app==null)app=new Intent(android.provider.Settings.ACTION_SETTINGS);
                a.launch(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            });
            until(()->!a.resumed&&BarService.session()&&overlay("view")!=null&&overlay("view").isAttachedToWindow(),
                "Launcher paused and service attached on another task");
            runOnMainSync(()->find(overlay("view"),ImageButton.class).performClick());
            until(()->!a.resumed&&overlay("panel") instanceof ControlPanel&&overlay("panel").isAttachedToWindow()
                &&labeledIcons(overlay("panel")),"Service controls without background activity start");
            runOnMainSync(()->findButton(overlay("panel"),"閉じる").performClick());
            until(()->overlay("panel")==null&&overlay("view")!=null&&overlay("view").isAttachedToWindow(),"Overlay bar restored");
            runOnMainSync(()->((ViewGroup)overlay("view")).getChildAt(0).performClick());
            until(()->a.resumed&&!BarService.attached(),"Bar reopens launcher and removes overlay");
        }finally{
            runOnMainSync(()->{if(!original)BarService.disable(a);});
        }
    }
    private View findButton(View v,String label){
        if(label.equals(v.getContentDescription())||v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){View b=findButton(g.getChildAt(i),label);if(b!=null)return b;}
        }
        return null;
    }
    private void checkPosition() throws Exception {
        until(this::barReady,"Bottom bar above system gestures");
        boolean wide=GestureBar.landscape(a);
        String kx=BarPlacement.xKey(wide),ky=BarPlacement.liftKey(wide);
        int oldX=a.sp.getInt(kx,-1),oldLift=a.sp.getInt(ky,-100);
        int otherX=GestureBar.savedX(a.sp,!wide),otherLift=GestureBar.savedLift(a.sp,!wide);
        int baseTop=a.handle.getTop(),baseLeft=a.handle.getLeft();
        try{
            runOnMainSync(()->{
                a.sp.edit().putInt(kx,BarPlacement.CENTER).putInt(ky,0).apply();
                a.open("settings");
            });
            until(()->barReady()&&findButton(a.page,"下のバーの位置")!=null,"Bar position in settings");
            int startTop=a.handle.getTop(),startLeft=a.handle.getLeft();
            int move=Math.min(startLeft,a.dp(60));
            int lift=Math.min(36,a.barArea(a.root.getWidth(),a.root.getHeight()-a.root.getPaddingBottom()).maxLift);
            runOnMainSync(()->findButton(a.page,"下のバーの位置").performClick());
            until(()->a.barEditor!=null&&a.barEditor.getHeight()>0&&findButton(a.barEditor,"保存").isShown(),"Bar editor visible");
            shot(a,"Position");
            runOnMainSync(()->{
                long t=SystemClock.uptimeMillis()-180;
                float x=startLeft+a.handle.getWidth()*.5f,y=startTop+a.handle.getHeight()*.5f;
                emit(a.root,0,x,y,t,t);
                emit(a.root,2,x+move,y-a.dp(lift),t,t+90);
                emit(a.root,1,x+move,y-a.dp(lift),t,t+180);
                if(a.sp.getInt(kx,-1)!=BarPlacement.CENTER||a.sp.getInt(ky,-1)!=0)throw new AssertionError("Unsaved drag changed prefs");
                findButton(a.barEditor,"保存").performClick();
            });
            until(()->barReady()&&a.barEditor==null&&a.handle.getTop()==startTop-a.dp(lift)
                &&Math.abs(a.handle.getLeft()-startLeft-move)<=2&&a.page.getPaddingBottom()==a.handleSpace(),
                "Drag, save, hit area and page padding");
            int dragX=a.handle.getLeft(),dragY=a.handle.getTop();
            runOnMainSync(()->findButton(a.page,"下のバーの位置").performClick());
            until(()->a.barEditor!=null&&a.barEditor.getHeight()>0,"Reopen position editor");
            runOnMainSync(()->{
                findButton(a.barEditor,"この向きを初期位置に戻す").performClick();
                a.onBackPressed();
            });
            until(()->barReady()&&a.handle.getLeft()==dragX&&a.handle.getTop()==dragY&&a.barEditor==null,
                "Cancel discards reset");
            runOnMainSync(()->useBar(true));
            until(()->barReady()&&a.home.isShown()&&a.current.isEmpty()&&a.handle.getLeft()==dragX
                &&a.handle.getTop()==dragY,"Gesture works at saved position on return home");
            if(GestureBar.savedX(a.sp,!wide)!=otherX||GestureBar.savedLift(a.sp,!wide)!=otherLift)
                throw new AssertionError("Other orientation changed");
        }finally{
            runOnMainSync(()->{
                SharedPreferences.Editor write=a.sp.edit();
                if(oldX<0)write.remove(kx);else write.putInt(kx,oldX);
                if(oldLift< -16)write.remove(ky);else write.putInt(ky,oldLift);
                write.apply();a.closeBarEditor();a.syncBar();a.home.invalidate();
            });
        }
        until(()->barReady()&&a.handle.getTop()==baseTop&&a.handle.getLeft()==baseLeft,"Bar restored");
    }
    @Override public void onStart(){
        Bundle report=new Bundle();
        try{
            Intent i=Intent.makeMainActivity(new ComponentName(getTargetContext(),MainActivity.class));
            a=(MainActivity)startActivitySync(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            until(()->a.resumed&&a.loaded&&a.home.readyForInput(),"Home and Android apps loaded");
            if(featuresOnly){checkFeatures();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(overlayOnly){checkOverlay();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            checkPosition();
            if(positionOnly){report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            shot(a,"Home");
            runOnMainSync(this::controlsFromBar);
            until(()->a.panel!=null&&a.panel.isShowing()&&find(a.panel.getWindow().getDecorView(),ControlPanel.class)!=null,"Bar opens controls");
            until(()->labeledIcons(find(a.panel.getWindow().getDecorView(),ControlPanel.class)),"Icon-only controls with hints");
            runOnMainSync(a::dismissPanel);
            until(()->a.resumed&&a.home.isShown()&&barReady(),"Return from controls");
            runOnMainSync(()->a.open("weather"));
            until(()->a.current.equals("weather")&&a.weatherLabel!=null,"Weather details");
            runOnMainSync(a::showHome);
            until(()->a.musicNames.size()>=6&&a.tracks.size()==a.musicNames.size(),"Built-in tracks");
            runOnMainSync(()->a.open("settings"));
            until(()->a.current.equals("settings")&&a.page.getWidth()>0,"Settings visible");
            shot(a,"Settings");
            until(()->barReady()&&a.page.getPaddingBottom()==a.handleSpace(),"Settings clear of bar");
            runOnMainSync(()->useBar(true));
            until(()->a.current.isEmpty()&&a.home.isShown()&&barReady(),"Swipe bar to home");
            runOnMainSync(()->useBar(false));
            until(()->a.current.equals("drawer")&&a.page.getWidth()>0&&barReady(),"Tap bar for app drawer");
            runOnMainSync(()->useBar(false));
            until(()->a.current.isEmpty()&&a.home.isShown()&&a.resumed,"Tap bar to home");
            ActivityMonitor m=addMonitor(LockActivity.class.getName(),null,false);
            runOnMainSync(()->doubleTap(a.home));
            Activity lock=waitForMonitorWithTimeout(m,75000);
            removeMonitor(m);
            if(lock==null)throw new AssertionError("No lock screen");
            until(()->lock.getWindow().getDecorView().getWidth()>0,"Double-tap lock");
            shot(lock,"Lock");
            runOnMainSync(()->swipe(find(lock.getWindow().getDecorView(),LockFace.class)));
            until(()->a.resumed&&a.current.isEmpty(),"Swipe lock to home");
            runOnMainSync(()->a.handle.performLongClick());
            until(()->a.current.equals("history"),"Bar long press opens history");
            runOnMainSync(()->a.showHome());
            runOnMainSync(()->swipe(a.home));
            until(()->a.current.equals("drawer")&&a.results.getChildCount()>0,"App drawer");
            runOnMainSync(()->a.onBackPressed());
            until(()->a.current.isEmpty(),"Drawer back");
            runOnMainSync(()->a.open("calc"));
            runOnMainSync(()->a.onNewIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)));
            until(()->a.current.isEmpty()&&a.home.isShown(),"HOME closes internal pages");
            report.putString("result","PASS");
            finish(Activity.RESULT_OK,report);
        }catch(Throwable ex){
            report.putString("result",android.util.Log.getStackTraceString(ex));
            finish(Activity.RESULT_CANCELED,report);
        }
    }
}
