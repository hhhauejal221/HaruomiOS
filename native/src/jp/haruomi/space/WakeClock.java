package jp.haruomi.space;

import android.content.*;
import android.app.*;
import android.os.*;

/** Prepare once at display-off. Unlock and activity resume must never launch a second clock. */
final class WakeClock extends BroadcastReceiver {
    private final MainActivity a;
    private boolean visible,consumed,registered;
    WakeClock(MainActivity owner){
        a=owner;
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        if(Build.VERSION.SDK_INT>=33)a.registerReceiver(this,filter,Context.RECEIVER_NOT_EXPORTED);
        else a.registerReceiver(this,filter);
        registered=true;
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
    }
    private void sleep(){
        BarService.hideNow();
        if(consumed)return;
        consumed=true;
        if(!a.flag("wakeClock",true)||LockActivity.visible||a.isDestroyed()||a.isFinishing())return;
        if(!visible&&!BarService.session())return;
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
            BarService.changed();
        }
    }
}
