package jp.haruomi.space;

import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.provider.Settings;

/** The Android chooser, never the app itself, changes the default home. */
final class LauncherController {
    static final int HOME_REQUEST=80, FACE_REQUEST=81;
    private final MainActivity a;
    private final PowerManager power;
    private final LauncherApps apps;
    private boolean registered, watching, visible, showingClock, pending, fromHome;
    boolean active;
    private final Runnable reload;

    LauncherController(MainActivity activity) {
        a=activity;
        power=a.getSystemService(PowerManager.class);
        apps=a.getSystemService(LauncherApps.class);
        reload=a::scanApps;
        fromHome=isHomeIntent(a.getIntent());
        active=ownsHome();
    }
    static boolean isHomeIntent(Intent intent){
        return intent!=null&&Intent.ACTION_MAIN.equals(intent.getAction())&&intent.hasCategory(Intent.CATEGORY_HOME);
    }
    private boolean ownsHome(){
        try{
            RoleManager mgr=a.getSystemService(RoleManager.class);
            if(mgr!=null&&mgr.isRoleAvailable(RoleManager.ROLE_HOME)&&mgr.isRoleHeld(RoleManager.ROLE_HOME))return true;
        }catch(RuntimeException ignored){}
        try{
            ResolveInfo ri=a.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
            return ri!=null&&ri.activityInfo!=null&&a.getPackageName().equals(ri.activityInfo.packageName);
        }catch(RuntimeException ignored){return false;}
    }
    void selectHome(){
        if(!ownsHome()){
            try{
                RoleManager mgr=a.getSystemService(RoleManager.class);
                if(mgr!=null&&mgr.isRoleAvailable(RoleManager.ROLE_HOME)){
                    a.startActivityForResult(mgr.createRequestRoleIntent(RoleManager.ROLE_HOME),HOME_REQUEST);
                    return;
                }
            }catch(RuntimeException ignored){}
        }
        homeSettings();
    }
    void homeSettings(){
        for(String action:new String[]{Settings.ACTION_HOME_SETTINGS,Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,Settings.ACTION_SETTINGS}){
            try{
                a.startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                if(!Settings.ACTION_HOME_SETTINGS.equals(action))a.notice("端末の設定で「ホームアプリ」を検索してください");
                return;
            }catch(ActivityNotFoundException | SecurityException ignored){}
        }
        a.notice("端末の設定からホームアプリを選んでください");
    }
    void result(int code,int result,Intent data){
        if(code==HOME_REQUEST){
            if(result==MainActivity.RESULT_OK){
                active=ownsHome();a.showHome();
                if(active)a.notice("HaruomiOS を標準ホームに設定しました");
            }else if(!ownsHome()){
                a.notice("変更しない場合は、そのままアプリとして使えます");
            }
        }else if(code==FACE_REQUEST){
            showingClock=false;
            if(result==MainActivity.RESULT_OK&&data!=null){
                String shortcut=data.getStringExtra("shortcut");
                if("camera".equals(shortcut)||"clock".equals(shortcut))a.open(shortcut);
            }
        }
    }
    boolean keepHome(){return active||fromHome;}
    void newIntent(Intent i){
        fromHome=isHomeIntent(i);
        if(fromHome){
            if(!pending)showingClock=false;
            a.dismissPanel();a.showHome();
        }
    }
    void start(){visible=true;}
    void resume(){
        boolean was=active;
        active=ownsHome();
        if(was!=active){
            if("settings".equals(a.current))a.settings();
            else if("quick".equals(a.current))a.quick();
            else if("about".equals(a.current))a.about();
            a.bars();
        }
        if(!watching&&apps!=null)try{apps.registerCallback(callback,a.handler);watching=true;}catch(RuntimeException ignored){}
        maybeShow();
    }
    private boolean canShow(){
        return visible&&!showingClock&&a.current.isEmpty()&&a.flag("wakeFace",true);
    }
    private void rememberScreenOff(){
        if(canShow())pending=true;
    }
    void pause(){
        if(power!=null&&!power.isInteractive())rememberScreenOff();
    }
    void stop(){pause();visible=false;}
    void maybeShow(){
        if(!pending||!a.resumed||!visible||power!=null&&!power.isInteractive())return;
        pending=false;
        if(canShow())showLock();
    }
    void showLock(){
        if(showingClock||a.isFinishing()||a.isDestroyed())return;
        pending=false;showingClock=true;
        try{a.startActivityForResult(new Intent(a,LockActivity.class),FACE_REQUEST);}
        catch(RuntimeException ex){showingClock=false;a.notice("ロック画面を開けませんでした");}
    }
    // No background launch. Only remember a display transition while Home is visible.
    private final BroadcastReceiver display=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))rememberScreenOff();
            else maybeShow();
        }
    };
    private void changed(){
        if(a.isDestroyed())return;
        a.iconCache.evictAll();
        a.handler.removeCallbacks(reload);
        a.handler.postDelayed(reload,350);
    }
    private final LauncherApps.Callback callback=new LauncherApps.Callback(){
        public void onPackageAdded(String name,UserHandle u){changed();}
        public void onPackageRemoved(String name,UserHandle u){changed();}
        public void onPackageChanged(String name,UserHandle u){changed();}
        public void onPackagesAvailable(String[] names,UserHandle u,boolean replacing){changed();}
        public void onPackagesUnavailable(String[] names,UserHandle u,boolean replacing){changed();}
    };
    void attach(){
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_USER_PRESENT);
        try{
            if(Build.VERSION.SDK_INT>=33)a.registerReceiver(display,f,Context.RECEIVER_NOT_EXPORTED);
            else a.registerReceiver(display,f);
            registered=true;
        }catch(RuntimeException ignored){}
    }
    void detach(){
        if(watching)try{apps.unregisterCallback(callback);}catch(RuntimeException ignored){}
        if(registered)try{a.unregisterReceiver(display);}catch(RuntimeException ignored){}
        a.handler.removeCallbacks(reload);
    }
}
