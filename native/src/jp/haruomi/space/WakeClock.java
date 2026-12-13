package jp.haruomi.space;

import android.content.*;
import android.app.*;
import android.os.*;

/** Prepare once at display-off. Unlock and activity resume must never launch a second clock. */
final class WakeClock extends BroadcastReceiver {
    private final MainActivity a;
    private boolean visible,consumed,registered;
    private final Application.ActivityLifecycleCallbacks lifecycle=new Application.ActivityLifecycleCallbacks(){
        public void onActivityCreated(Activity act,Bundle b){}
        public void onActivityStarted(Activity act){if(act instanceof ControlActivity)a.externalBar.hide();}
        public void onActivityResumed(Activity act){}
        public void onActivityPaused(Activity act){}
        public void onActivityStopped(Activity act){}
        public void onActivitySaveInstanceState(Activity act,Bundle b){}
        public void onActivityDestroyed(Activity act){
            if(act instanceof LockActivity||act instanceof ControlActivity)a.handler.post(a.externalBar::restore);
        }
    };
    WakeClock(MainActivity owner){
        a=owner;
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        if(Build.VERSION.SDK_INT>=33)a.registerReceiver(this,filter,Context.RECEIVER_NOT_EXPORTED);
        else a.registerReceiver(this,filter);
        registered=true;
        a.getApplication().registerActivityLifecycleCallbacks(lifecycle);
    }
    void start(){visible=true;}
    void pause(){
        PowerManager power=a.getSystemService(PowerManager.class);
        if(power!=null&&!power.isInteractive())sleep();
    }
    void stop(){pause();visible=false;}
    void detach(){
        if(registered)a.unregisterReceiver(this);
        registered=false;
        a.getApplication().unregisterActivityLifecycleCallbacks(lifecycle);
    }
    private void sleep(){
        a.externalBar.hide();
        if(consumed)return;
        consumed=true;
        if(!a.flag("wakeClock",true)||LockActivity.visible||a.isDestroyed()||a.isFinishing())return;
        if(!visible&&!a.externalBar.session())return;
        if(a.waitingOverlay)return;
        try{
            // The isolated task returns to the prior app. It cannot expose any launcher content.
            a.startActivity(new Intent(a,LockActivity.class).putExtra("wake",true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                         |Intent.FLAG_ACTIVITY_NO_ANIMATION|Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }catch(RuntimeException denied){/* Android keeps its own lock screen. */}
    }
    @Override public void onReceive(Context c,Intent i){
        String action=i.getAction();
        if(Intent.ACTION_SCREEN_OFF.equals(action))sleep();
        else if(Intent.ACTION_SCREEN_ON.equals(action)||Intent.ACTION_USER_PRESENT.equals(action)){
            consumed=false;
            a.externalBar.restore();
        }
    }
}
