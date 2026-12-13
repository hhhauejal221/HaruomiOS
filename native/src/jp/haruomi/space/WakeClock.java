package jp.haruomi.space;

import android.content.*;
import android.app.*;
import android.os.*;

/** Prepare at display-off. Never launch from user-present or activity resume. */
final class WakeClock extends BroadcastReceiver {
    private static final WakeCycle cycle=new WakeCycle();
    private final MainActivity a;
    private boolean visible,registered;
    WakeClock(MainActivity owner){
        a=owner;
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        if(Build.VERSION.SDK_INT>=33)a.registerReceiver(this,filter,Context.RECEIVER_NOT_EXPORTED);
        else a.registerReceiver(this,filter);
        registered=true;
    }
    void start(){
        visible=true;
        if(interactive(a)&&!locked(a))cycle.clear();
    }
    void pause(){
        if(!interactive(a))sleep();
    }
    void stop(){pause();visible=false;}
    void detach(){
        if(registered)a.unregisterReceiver(this);
        registered=false;
    }
    private static boolean interactive(Context c){
        PowerManager power=c.getSystemService(PowerManager.class);
        return power!=null&&power.isInteractive();
    }
    private static boolean locked(Context c){
        KeyguardManager guard=c.getSystemService(KeyguardManager.class);
        return guard!=null&&guard.isKeyguardLocked();
    }
    private static boolean enabled(Context c){
        return c.getSharedPreferences("haruomi",Context.MODE_PRIVATE).getBoolean("wakeClock",true);
    }
    private void sleep(){
        BarService.hideNow();
        if(a.isDestroyed()||a.isFinishing()||a.waitingOverlay)return;
        prepare(a,visible||BarService.session());
    }
    private static void prepare(Context c,boolean eligible){
        show(c,cycle.sleep(eligible&&enabled(c),LockActivity.visible));
    }
    private static void show(Context c,long token){
        if(token==0)return;
        try{
            c.startActivity(new Intent(c,LockActivity.class).putExtra("wake",true).putExtra("cycle",token)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                         |Intent.FLAG_ACTIVITY_NO_ANIMATION|Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }catch(RuntimeException denied){/* Android keeps its own lock screen. */}
    }
    static boolean claim(Context c,Intent i){
        // A queued request may arrive after authentication or after a later sleep cycle.
        if(!enabled(c)||LockActivity.visible||(interactive(c)&&!locked(c)))return false;
        return cycle.claim(i.getLongExtra("cycle",0));
    }
    static String status(){return cycle.status();}
    private static void wake(Context c,String action){
        if(Intent.ACTION_USER_PRESENT.equals(action))cycle.clear();
        else if(Intent.ACTION_SCREEN_ON.equals(action)&&interactive(c)){
            // Some devices defer activity starts while asleep. One attempt while still locked.
            show(c,cycle.wake(enabled(c),locked(c),LockActivity.visible));
        }
    }
    // The existing opt-in service can outlive the launcher Activity. No new service or permission.
    static void serviceDisplay(BarService service,String action){
        if(Intent.ACTION_SCREEN_OFF.equals(action)){
            if(!interactive(service))prepare(service,BarService.session()&&BarService.enabled(service));
        }else wake(service,action);
    }
    @Override public void onReceive(Context c,Intent i){
        String action=i.getAction();
        if(Intent.ACTION_SCREEN_OFF.equals(action)){
            if(!interactive(a))sleep();
        }else{
            wake(a,action);
            BarService.changed();
        }
    }
}
