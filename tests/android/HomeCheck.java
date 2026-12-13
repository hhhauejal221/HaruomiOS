package jp.haruomi.space;

import android.app.*;
import android.media.MediaMetadata;
import android.media.session.*;
import static android.media.session.PlaybackState.*;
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
    private String wakeTest;
    private boolean controlsOnly,glassOnly,motionOnly,settingsOnly,screenshots,overlayOnly,featuresOnly,positionOnly,keyboardOnly;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        wakeTest=b==null?null:b.getString("wake");
        controlsOnly=b!=null&&"true".equals(b.getString("controls"));
        glassOnly=b!=null&&"true".equals(b.getString("glass"));
        motionOnly=b!=null&&"true".equals(b.getString("motion"));
        settingsOnly=b!=null&&"true".equals(b.getString("settings"));
        screenshots=b!=null&&Boolean.parseBoolean(b.getString("screenshots"));
        overlayOnly=b!=null&&"true".equals(b.getString("overlay"));
        keyboardOnly=b!=null&&"true".equals(b.getString("keyboard"));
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
    // A dialog and its wallpaper belong to different windows. Only use this capture on a test AVD.
    private void panelShot(String name){
        if(!screenshots||!"ranchu".equals(Build.HARDWARE))return;
        SystemClock.sleep(1900);
        Bitmap bit=getUiAutomation().takeScreenshot();
        File dir=a.getExternalFilesDir(null);
        if(bit==null||dir==null)return;
        try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){
            bit.compress(Bitmap.CompressFormat.PNG,100,out);progress(name+" screenshot");
        }catch(IOException error){progress("Panel screenshot unavailable");}
        finally{bit.recycle();}
    }
    private void checkControls(){
        until(this::barReady,"Handle ready");
        runOnMainSync(this::controlsFromBar);
        until(()->a.panel!=null&&a.panel.isShowing()&&find(a.panel.getWindow().getDecorView(),ControlPanel.class)!=null,"Dialog launched by handle");
        ControlPanel panel=(ControlPanel)find(a.panel.getWindow().getDecorView(),ControlPanel.class);
        ControlGlass glass=(ControlGlass)field(ControlPanel.class,panel,"material");
        until(()->panel.getWidth()>0&&panel.isAttachedToWindow(),"Control surface attached");
        panelShot("ControlCenter");
        runOnMainSync(()->progress("Focus "+panel.hasWindowFocus()+", labels "+labeledIcons(panel)+", home "+a.home.isShown()
            +", source "+(a.home.controlTexture()!=null)+", wallpaper "+field(ControlGlass.class,glass,"wallpaper")
            +", height "+find(panel,ControlGrid.class).getHeight()));
        until(()->labeledIcons(panel),"Every icon has a name and a hint");
        until(()->Boolean.TRUE.equals(field(ControlGlass.class,glass,"wallpaper")),"Glass follows home wallpaper");
        until(panel::hasWindowFocus,"Panel receives input");
        if(Build.VERSION.SDK_INT>=30&&a.flag("full",true)){
            until(()->panel.getRootWindowInsets()!=null
                &&!panel.getRootWindowInsets().isVisible(WindowInsets.Type.navigationBars()),"Full-screen panel retains hidden navigation");
        }
        LiquidGlass lens=(LiquidGlass)field(ControlGlass.class,glass,"lens");
        if(Build.VERSION.SDK_INT>=33&&panel.isHardwareAccelerated()&&field(LiquidGlass.class,lens,"optics")==null)
            throw new AssertionError("Hardware control lens unavailable");
        ControlGrid grid=(ControlGrid)find(panel,ControlGrid.class);
        if(grid.getChildCount()!=6)throw new AssertionError("Missing row");
        View first=grid.getChildAt(0),last=grid.getChildAt(5);
        if(ControlGeometry.split(grid.getWidth(),a.scale)!=(first.getLeft()!=last.getLeft()))
            throw new AssertionError("Wrong column count");
        SeekBar brightness=(SeekBar)findButton(panel,"HaruomiOS の明るさ");
        if(brightness==null||brightness.getWidth()<=2*a.dp(23))throw new AssertionError("Brightness not reachable");
        float prior=a.getWindow().getAttributes().screenBrightness;
        int[] loc=new int[2],base=new int[2];long down=SystemClock.uptimeMillis()-250;
        runOnMainSync(()->{
            brightness.getLocationOnScreen(loc);panel.getLocationOnScreen(base);
            loc[0]-=base[0];loc[1]+=brightness.getHeight()/2-base[1];
            emit(panel,0,loc[0]+brightness.getWidth()*.24f,loc[1],down,down);
            emit(panel,2,loc[0]+brightness.getWidth()*.74f,loc[1],down,down+190);
        });
        until(()->brightness.isPressed()&&brightness.getProgress()>60&&a.getWindow().getAttributes().screenBrightness>.6f,
            "Native slider follows glass thumb");
        panelShot("ControlDrag");
        runOnMainSync(()->{
            emit(panel,1,loc[0]+brightness.getWidth()*.74f,loc[1],down,SystemClock.uptimeMillis());
            findButton(panel,"端末の明るさに戻す").performClick();
        });
        until(()->!brightness.isPressed()&&a.getWindow().getAttributes().screenBrightness<0,"Slider release and reset");
        runOnMainSync(()->{findButton(panel,"閉じる").performClick();a.brightness(prior);});
        until(()->!panel.isAttachedToWindow()&&a.home.hasWindowFocus(),"Dismiss returns focus");
        GlassTilt sensor=(GlassTilt)field(ControlGlass.class,glass,"tilt");
        if(Boolean.TRUE.equals(field(GlassTilt.class,sensor,"listening")))throw new AssertionError("Sensor leak");
        ActivityMonitor monitor=addMonitor(ControlActivity.class.getName(),null,false);
        runOnMainSync(()->a.startActivity(ControlActivity.intent(a)));
        Activity tile=waitForMonitorWithTimeout(monitor,60000);removeMonitor(monitor);
        if(tile==null)throw new AssertionError("Quick settings surface did not open");
        View root=tile.getWindow().getDecorView();
        until(()->tile.hasWindowFocus()&&find(root,ControlPanel.class)!=null&&findButton(root,"アラーム")!=null,
            "Quick settings controls with no launcher wallpaper");
        runOnMainSync(()->findButton(root,"閉じる").performClick());
        until(()->a.resumed&&a.home.hasWindowFocus(),"Tile closes");
    }
    // Driver sends a physical display-off/on cycle after "Ready for sleep".
    // A disposable emulator is required. Do not change a user's lock or authentication settings.
    private void checkWake(boolean serviceOnly){
        KeyguardManager keyguard=a.getSystemService(KeyguardManager.class);
        PowerManager power=a.getSystemService(PowerManager.class);
        if(!"ranchu".equals(Build.HARDWARE)||keyguard.isDeviceSecure()||!a.flag("wakeClock",true))
            throw new AssertionError("Use a fresh test AVD with swipe lock");
        if(serviceOnly&&(!BarService.allowed(a)||a.flag("externalBar",false)))
            throw new AssertionError("Use a fresh test AVD with overlay permission");
        ActivityMonitor monitor=addMonitor(LockActivity.class.getName(),null,false);
        try{
            if(serviceOnly){
                runOnMainSync(()->{
                    a.sp.edit().putBoolean("externalBar",true).apply();
                    BarService.enable(a,false);
                });
                until(BarService::running,"Service running");
                runOnMainSync(()->{
                    a.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    a.finish();
                });
                until(()->a.isDestroyed()&&BarService.session()&&BarService.attached(),"Service without launcher Activity");
            }else until(()->a.hasWindowFocus()&&!BarService.running(),"Foreground launcher alone");
            progress("Ready for sleep");
            LockActivity clock=(LockActivity)waitForMonitorWithTimeout(monitor,70000);
            if(clock==null)throw new AssertionError("No clock on display cycle: "+WakeClock.status());
            until(()->power.isInteractive()&&clock.hasWindowFocus()&&LockActivity.visible
                 &&clock.getIntent().getBooleanExtra("wake",false)&&keyguard.isKeyguardLocked(),
                 "Clock focused above live Android keyguard");
            panelShot(serviceOnly?"WakeService":"WakeHome");
            runOnMainSync(()->clock.leave("home"));
            until(()->!keyguard.isKeyguardLocked()&&!LockActivity.visible&&clock.isDestroyed(),"Android dismissed its swipe lock");
            SystemClock.sleep(1600);
            if(monitor.getHits()!=1)throw new AssertionError("Duplicate wake launch");
            progress("Only one clock, no relaunch");
        }finally{
            removeMonitor(monitor);
            if(serviceOnly)runOnMainSync(()->BarService.disable(a));
        }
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
            panelShot("ControlOverlay");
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
    private void checkKeyboard(){
        until(this::barReady,"Bottom bar visible");
        int top=a.handle.getTop(),left=a.handle.getLeft();
        boolean saved=a.sp.contains(BarKeyboard.PREF),auto=BarKeyboard.enabled(a.sp);
        try{
            runOnMainSync(()->{
                a.sp.edit().putBoolean(BarKeyboard.PREF,true).apply();
                a.open("drawer");
            });
            until(()->a.filter!=null&&a.filter.isShown()&&a.filter.hasWindowFocus(),"App search ready");
            runOnMainSync(()->{
                a.filter.requestFocus();
                a.getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(a.filter,0);
            });
            until(()->a.keyboardUp&&a.handle.getVisibility()==View.GONE&&a.handleSpace()==0
                &&a.page.getPaddingBottom()==0,"Keyboard removes bar and reserved space");
            runOnMainSync(()->{a.sp.edit().putBoolean(BarKeyboard.PREF,false).apply();a.syncBar();});
            until(()->a.keyboardUp&&a.handle.isShown()&&a.handleSpace()==a.dp(48),"Auto-hide opt-out");
            runOnMainSync(()->{a.sp.edit().putBoolean(BarKeyboard.PREF,true).apply();a.syncBar();a.hideKeys();});
            until(()->!a.keyboardUp&&barReady()&&a.handle.getTop()==top&&a.handle.getLeft()==left
                &&a.page.getPaddingBottom()==a.handleSpace(),"Keyboard dismiss restores saved position");
        }finally{
            runOnMainSync(()->{
                SharedPreferences.Editor write=a.sp.edit();
                if(saved)write.putBoolean(BarKeyboard.PREF,auto);else write.remove(BarKeyboard.PREF);
                write.apply();a.showHome();
            });
        }
    }
    private void checkPaging(){
        HomeSlots original=a.slots;
        int page=a.home.page();
        HomeSwipe swipe=(HomeSwipe)field(HomeView.class,a.home,"swipe");
        try{
            runOnMainSync(()->{
                a.slots=new HomeSlots(java.util.Arrays.asList(HomeSlots.DEFAULTS));
                a.slots.add("about");a.home.focusSlot(0);
                float x=a.home.getWidth()*.8f,y=a.home.getHeight()*.48f;
                long t=SystemClock.uptimeMillis()-300;
                emit(a.home,0,x,y,t,t);emit(a.home,2,x*.6f,y,t,t+140);
                if(PageMotion.enabled(a)&&Math.abs(swipe.position()-.32f)>.02f)throw new AssertionError("Drag did not track finger");
                emit(a.home,1,x*.4f,y,t,t+300);
            });
            until(()->a.home.page()==1&&swipe.position()==1&&a.current.isEmpty(),"Settle on second page");
            runOnMainSync(()->{
                float x=a.home.getWidth()*.25f,y=a.home.getHeight()*.48f;
                long t=SystemClock.uptimeMillis()-200;
                emit(a.home,0,x,y,t,t);emit(a.home,2,x*2,y,t,t+120);
                emit(a.home,MotionEvent.ACTION_CANCEL,x*2,y,t,t+200);
            });
            until(()->a.home.page()==1&&swipe.position()==1&&a.current.isEmpty(),"Cancelled swipe snaps back");
        }finally{
            runOnMainSync(()->{a.slots=original;a.home.focusSlot(HomeSlots.slotForCell(page*HomeSlots.PAGE_SIZE));});
        }
    }
    private void checkEditorAndBell(){
        int oldStyle=a.opt("faceStyle",0);
        String oldOrder=a.get("clockWidgets","");
        runOnMainSync(()->a.open("face"));
        until(()->findButton(a.page,"時計とウィジェットを編集")!=null,"Lock customization entry");
        runOnMainSync(()->findButton(a.page,"時計とウィジェットを編集").performClick());
        until(()->"lockEdit".equals(a.current)&&find(a.page,LockFace.class)!=null
            &&find(a.page,LockFace.class).getWidth()>0,"Live lock preview");
        runOnMainSync(()->{
            findButton(a.page,"時計とウィジェットを初期設定に戻す").performClick();
            findButton(a.page,"アナログ").performClick();
            findButton(a.page,"＋  電池残量").performClick();
            findButton(a.page,"＋  世界時計").performClick();
            if(findButton(a.page,"2   世界時計")==null)throw new AssertionError("Widget order");
            findButton(a.page,"キャンセル").performClick();
        });
        until(()->a.settingsPanel!=null&&a.settingsPanel.selected()==SettingsIndex.Section.LOCK&&oldStyle==a.opt("faceStyle",0)&&oldOrder.equals(a.get("clockWidgets","")),
            "Cancel preserves saved clock and widgets");
        runOnMainSync(a::showHome);
        until(()->a.home.isShown()&&a.home.readyForInput(),"Back to home for notifications");
        runOnMainSync(()->{
            long t=SystemClock.uptimeMillis()-260;
            float x=a.home.getWidth()*.20f,y=a.home.getHeight()*.12f;
            emit(a.home,0,x,y,t,t);emit(a.home,2,x,y+a.dp(40),t,t+120);emit(a.home,1,x,y+a.dp(100),t,t+260);
        });
        until(()->"notices".equals(a.current)&&a.body.getChildCount()>0,"Open notifications from upper left");
        runOnMainSync(a::onBackPressed);
        until(()->a.home.isShown()&&a.current.isEmpty(),"Leave notifications");
    }
    private boolean addClear(){
        android.graphics.RectF pill=new android.graphics.RectF(a.island.getLeft(),a.island.getTop(),a.island.getRight(),a.island.getBottom());
        for(Object hit:(java.util.List<?>)field(HomeView.class,a.home,"hits")){
            if(!"add".equals(field(hit.getClass(),hit,"id")))continue;
            android.graphics.RectF area=new android.graphics.RectF((android.graphics.RectF)field(hit.getClass(),hit,"box"));
            area.offset(a.home.getLeft(),a.home.getTop());return !android.graphics.RectF.intersects(area,pill);
        }
        return false;
    }
    private void checkSettings() throws Exception {
        final Throwable[] error={null};
        runOnMainSync(()->{
            try{a.open("settings");}catch(Throwable t){error[0]=t;}
        });
        if(error[0]!=null)throw new AssertionError("Opening settings",error[0]);
        until(()->a.settingsPanel!=null&&a.settingsPanel.getWidth()>0&&findButton(a.page,"下のバーの位置")!=null,"Settings shortcuts");
        shot(a,"Settings054");
        runOnMainSync(()->a.settingsPanel.search.setText("文字入力"));
        until(()->findButton(a.page,SettingsIndex.Item.KEYBOARD.title)!=null,"Search alias for keyboard");
        runOnMainSync(()->findButton(a.page,SettingsIndex.Item.KEYBOARD.title).performClick());
        until(()->a.settingsPanel.selected()==SettingsIndex.Section.BAR&&a.settingsPanel.search.length()==0,"Search selects bar settings");
        runOnMainSync(()->{a.onBackPressed();a.settingsPanel.search.setText("applemusic");});
        until(()->findButton(a.page,SettingsIndex.Item.MEDIA.title)!=null,"Search for Apple Music");
        runOnMainSync(()->findButton(a.page,SettingsIndex.Item.MEDIA.title).performClick());
        until(()->a.settingsPanel.selected()==SettingsIndex.Section.ALERTS&&findButton(a.page,SettingsIndex.Item.ISLAND_POSITION.title)!=null,"Music permission entry");
        shot(a,"Alerts054");
        for(SettingsIndex.Section section:SettingsIndex.Section.values()){
            runOnMainSync(()->a.settingsPanel.show(section));
            until(()->a.settingsPanel.selected()==section&&a.body.getChildCount()>0,"Rendered settings "+section);
        }
        runOnMainSync(()->{a.showHome();a.timerLeft=240;a.timerEnd=SystemClock.elapsedRealtime()+240000;a.island.update();});
        until(()->a.island.isShown()&&a.island.getWidth()>0&&addClear(),"Timer and home do not overlap");
        runOnMainSync(()->a.island.getChildAt(0).performClick());
        until(()->findButton(a.island,"折りたたむ").isShown(),"Timer expands");
        runOnMainSync(()->{a.onBackPressed();a.timerEnd=0;a.timerLeft=300;a.island.update();});
        until(()->!a.island.isShown()&&a.home.getTop()==a.root.getPaddingTop(),"Inactive island releases space");
        if(MusicSessions.rank(STATE_PAUSED)>=MusicSessions.rank(STATE_PLAYING)||MusicSessions.rank(STATE_STOPPED)!=0||
            MusicSessions.supports("next",true,ACTION_PLAY_PAUSE)||!MusicSessions.supports("play",false,ACTION_PLAY)||
            MusicSessions.supports("play",true,ACTION_PLAY))throw new AssertionError("Transport capabilities");
        progress("Media state and capability checks");
        if(LockNotifications.allowed(a))checkSession();else progress("No listener permission, skipping live session");
    }
    private PlaybackState state(int value){
        return new PlaybackState.Builder().setActions(ACTION_PLAY|ACTION_PAUSE|ACTION_SKIP_TO_NEXT)
            .setState(value,0,value==STATE_PLAYING?1f:0f).build();
    }
    private void checkSession() throws Exception {
        boolean prior=a.flag("mediaSessions",false);
        MediaSession session=new MediaSession(a,"HaruomiOS integration test");
        try{
            runOnMainSync(()->{
                session.setCallback(new MediaSession.Callback(){
                    @Override public void onPause(){session.setPlaybackState(state(STATE_PAUSED));}
                    @Override public void onPlay(){session.setPlaybackState(state(STATE_PLAYING));}
                    @Override public void onSkipToNext(){
                        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE,"Track 2").build());
                    }
                });
                session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,"Orbit")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST,"Haruomi").build());
                session.setPlaybackState(state(STATE_PLAYING));session.setActive(true);
                a.sp.edit().putBoolean("mediaSessions",true).apply();a.refreshIsland();
            });
            until(()->a.remoteMusic()&&a.musicPlaying()&&"Orbit".equals(a.media.title)&&"Haruomi".equals(a.media.artist)&&a.island.isShown(),
                "Session title, artist and playing state");
            shot(a,"Compact054");
            runOnMainSync(()->a.island.getChildAt(0).performClick());
            until(()->findButton(a.island,"一時停止")!=null&&findButton(a.island,"一時停止").isShown()
                &&!findButton(a.island,"前の曲").isEnabled(),"Expanded player and disabled previous");
            shot(a,"Player054");
            runOnMainSync(()->findButton(a.island,"一時停止").performClick());
            until(()->a.remoteMusic()&&!a.musicPlaying(),"Pause from island");
            runOnMainSync(()->a.open("play"));
            until(a::musicPlaying,"Resume from home");
            runOnMainSync(()->a.open("next"));
            until(()->"Track 2".equals(a.media.title),"Next track and metadata fallback");
            runOnMainSync(()->{a.sp.edit().putBoolean("mediaSessions",false).apply();a.refreshIsland();});
            until(()->!a.remoteMusic()&&a.media.title.isEmpty()&&!a.island.isShown(),"Disconnect clears metadata");
        }finally{
            session.release();
            runOnMainSync(()->{a.sp.edit().putBoolean("mediaSessions",prior).apply();a.refreshIsland();});
        }
    }
    private void checkMotion() throws Exception {
        String id="@jp.haruomi.space.testfixture";
        HomeSlots before=a.slots;
        boolean motion=a.flag("motion",true);
        try{
            runOnMainSync(()->{
                a.sp.edit().putBoolean("motion",true).apply();
                a.slots=new HomeSlots(java.util.Collections.emptyList());
                a.slots.place(0,id);
                a.pinned.put(id,new android.graphics.drawable.ColorDrawable(0xffcc5544));
                a.home.focusSlot(0);a.home.invalidate();
            });
            until(()->a.home.pinnedBounds(id)!=null,"External icon has a live destination");
            final boolean[] checks=new boolean[3];
            runOnMainSync(()->{
                a.motion.returnHome(id);
                checks[0]=!PageMotion.enabled(a)||(a.home.getScaleX()>1&&a.home.getAlpha()==1
                    &&field(PageMotion.class,a.motion,"returnIcon")!=null);
                a.motion.cancelReturn();
                checks[1]=a.home.getScaleX()==1&&field(PageMotion.class,a.motion,"returnIcon")==null;
                a.sp.edit().putBoolean("motion",false).apply();a.motion.returnHome(id);
                checks[2]=a.home.getScaleX()==1&&field(PageMotion.class,a.motion,"returnIcon")==null;
                a.sp.edit().putBoolean("motion",true).apply();a.motion.returnHome(id);
            });
            for(boolean ok:checks)if(!ok)throw new AssertionError("Return, cancellation or motion toggle");
            until(()->a.home.getScaleX()==1&&a.home.getAlpha()==1&&field(PageMotion.class,a.motion,"returnIcon")==null,
                "External return settles and releases overlay");
            runOnMainSync(()->{a.motion.returnHome(null);a.open("calc");});
            until(()->"calc".equals(a.current)&&a.home.getScaleX()==1,"Fast switch cancels return");
            runOnMainSync(a::showHome);
            until(()->a.home.isShown()&&field(PageMotion.class,a.motion,"outgoing")==null,"Internal close still completes");
            ActivityMonitor monitor=addMonitor(LockActivity.class.getName(),null,false);
            runOnMainSync(a.controller::showLock);
            Activity lock=waitForMonitorWithTimeout(monitor,75000);removeMonitor(monitor);
            if(lock==null)throw new AssertionError("Missing clock activity");
            View decor=lock.getWindow().getDecorView();
            until(()->find(decor,LockFace.class)!=null&&find(decor,LockFace.class).getHeight()>0,"Lock view ready");
            LockFace face=(LockFace)find(decor,LockFace.class);
            runOnMainSync(()->{
                float x=face.getWidth()/2f,y=face.getHeight()*.65f;
                long t=SystemClock.uptimeMillis()-200;
                emit(face,0,x,y,t,t);emit(face,2,x,y-a.dp(30),t,t+100);
                checks[0]=!PageMotion.enabled(a)||face.getTranslationY()<0;
                emit(face,3,x,y-a.dp(30),t,t+180);
            });
            if(!checks[0])throw new AssertionError("Clock did not follow drag");
            until(()->face.getTranslationY()==0&&face.getAlpha()==1&&!lock.isFinishing(),"Cancel restores clock");
            runOnMainSync(()->{
                swipe(face);
                checks[1]=!PageMotion.enabled(a)||face.getTranslationY()<0;
            });
            if(!checks[1])throw new AssertionError("Clock snapped back on release");
            until(()->a.resumed&&a.current.isEmpty()&&a.home.getScaleX()==1,"Unlock returns home without duplicate zoom");
        }finally{
            runOnMainSync(()->{
                a.motion.cancelReturn();a.slots=before;a.pinned.remove(id);
                a.sp.edit().putBoolean("motion",motion).apply();a.home.invalidate();
            });
        }
    }
    private void checkGlass() throws Exception {
        boolean wide=GestureBar.landscape(a);
        String kx=IslandPlacement.xKey(wide),ky=IslandPlacement.yKey(wide);
        String[] keys={kx,ky,"icons","glass","motion","island","homeWidgets","shownWidget"};
        java.util.Map<String,?> original=a.sp.getAll();
        HomeSlots slots=a.slots;
        HomeWidgets shelf=a.home.widgets;
        if(!shelf.stack.entries.isEmpty())throw new AssertionError("Use a fresh test profile");
        try{
            runOnMainSync(()->{
                a.sp.edit().putInt("icons",1).putInt("glass",80).putBoolean("motion",true)
                    .putBoolean("island",true).remove(kx).remove(ky).apply();
                a.slots=new HomeSlots(java.util.Collections.emptyList());a.slots.add("about");
                a.home.focusSlot(0);a.home.syncGlass();
            });
            LiquidGlass glass=(LiquidGlass)field(HomeView.class,a.home,"glass");
            until(()->a.home.getWidth()>0&&a.home.hasWindowFocus()&&field(LiquidGlass.class,glass,"source")!=null,"Wallpaper texture");
            shot(a,"GlassHome");
            if(Build.VERSION.SDK_INT>=33&&a.home.isHardwareAccelerated()){
                if(field(LiquidGlass.class,glass,"optics")==null)throw new AssertionError("Hardware lens failed");
                progress("AGSL hardware lens active");
            }
            float x=a.home.getWidth()*.84f,y=a.home.getHeight()*.64f;
            long t=SystemClock.uptimeMillis()-150;
            runOnMainSync(()->{emit(a.home,0,x,y,t,t);emit(a.home,2,x*.55f,y,t,t+125);});
            HomeSwipe swipe=(HomeSwipe)field(HomeView.class,a.home,"swipe");
            until(()->!PageMotion.enabled(a)||swipe.position()>.25f&&swipe.position()<.6f,"Partial page drag");
            shot(a,"GlassSwipe");
            runOnMainSync(()->emit(a.home,3,x*.55f,y,t,SystemClock.uptimeMillis()));
            until(()->swipe.position()==0,"Swipe cancellation settles");
            runOnMainSync(()->{a.open("settings");a.settingsPanel.show(SettingsIndex.Section.LOOK);});
            until(()->find(a.page,GlassPreview.class)!=null&&find(a.page,GlassPreview.class).getWidth()>0,"Live material preview");
            shot(a,"GlassLook");
            runOnMainSync(()->{a.showHome();a.timerEnd=SystemClock.elapsedRealtime()+180000;a.timerLeft=180;a.island.update();});
            until(()->a.island.isShown()&&a.island.getWidth()>0&&addClear(),"Timer capsule visible");
            runOnMainSync(()->{
                View header=a.island.getChildAt(0);
                long when=SystemClock.uptimeMillis()-230;
                float dx=a.home.getWidth()*.31f,dy=a.home.getHeight()*.37f;
                emit(header,0,18,15,when,when);emit(header,2,18+dx,15+dy,when,when+120);
                emit(header,1,18+dx,15+dy,when,when+225);
            });
            until(()->a.opt(kx,0)>IslandPlacement.CENTER&&a.opt(ky,0)>0&&a.island.getY()>a.dp(60)
                &&!findButton(a.island,"折りたたむ").isShown(),"Island drag persisted without opening");
            runOnMainSync(()->a.island.getChildAt(0).performClick());
            until(()->findButton(a.island,"折りたたむ").isShown()&&a.island.getX()>=0
                &&a.island.getX()+a.island.getWidth()<=a.root.getWidth(),"Island expands inside viewport");
            runOnMainSync(a.island::collapse);
            shot(a,"GlassIsland");
            runOnMainSync(a.island::resetPosition);
            until(()->!a.sp.contains(kx)&&!a.sp.contains(ky)&&Math.abs(a.island.getTranslationX())<2,"Island reset");
            runOnMainSync(()->{a.timerEnd=0;a.island.update();a.open("add");});
            until(()->findButton(a.page,"＋  ウィジェットを追加・管理")!=null,"Home add menu");
            runOnMainSync(()->findButton(a.page,"＋  ウィジェットを追加・管理").performClick());
            until(()->"widgets".equals(a.current)&&findButton(a.page,"＋  カレンダー")!=null,"Widget picker");
            shot(a,"GlassWidgets");
            runOnMainSync(()->findButton(a.page,"＋  カレンダー").performClick());
            until(()->shelf.isShown()&&shelf.getHeight()>0&&"calendar".equals(a.get("shownWidget","")),"Calendar on home");
            runOnMainSync(()->shelf.choose("power"));
            until(()->shelf.stack.entries.size()==2&&shelf.getChildCount()==2,"Second widget added");
            runOnMainSync(()->shelf.getChildAt(1).performClick());
            until(()->"calendar".equals(shelf.stack.current)&&a.slots.pages()==2,"Switcher and grid coexist");
            shot(a,"GlassCalendar");
            runOnMainSync(()->{shelf.stack.remove("power");shelf.stack.remove("calendar");shelf.choose("");});
            until(()->!shelf.isShown()&&a.home.readyForInput(),"Original home restored");
        }finally{
            runOnMainSync(()->{
                a.slots=slots;a.timerEnd=0;a.timerLeft=300;
                shelf.stack.entries.clear();shelf.choose("");
                SharedPreferences.Editor write=a.sp.edit();
                for(String key:keys){
                    Object old=original.get(key);
                    if(old instanceof Integer)write.putInt(key,(Integer)old);
                    else if(old instanceof String)write.putString(key,(String)old);
                    else if(old instanceof Boolean)write.putBoolean(key,(Boolean)old);
                    else write.remove(key);
                }
                write.apply();a.home.focusSlot(0);a.home.syncGlass();a.island.update();
            });
        }
        checkMotion();
    }
    @Override public void onStart(){
        Bundle report=new Bundle();
        try{
            Intent i=Intent.makeMainActivity(new ComponentName(getTargetContext(),MainActivity.class));
            a=(MainActivity)startActivitySync(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            until(()->a.resumed&&a.loaded&&a.home.readyForInput(),"Home and Android apps loaded");
            if(wakeTest!=null){checkWake("service".equals(wakeTest));report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(controlsOnly){checkControls();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(glassOnly){checkGlass();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(motionOnly){checkMotion();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(settingsOnly){checkSettings();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(keyboardOnly){checkKeyboard();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(featuresOnly){checkFeatures();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            if(overlayOnly){checkOverlay();report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            checkPosition();
            if(positionOnly){report.putString("result","PASS");finish(Activity.RESULT_OK,report);return;}
            checkPaging();checkEditorAndBell();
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
