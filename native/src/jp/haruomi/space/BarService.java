package jp.haruomi.space;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.os.*;
import android.provider.Settings;
import android.widget.Toast;

/** A user-enabled foreground service owns both overlay windows, never a launcher Activity. */
public final class BarService extends Service {
    private static final String STOP="jp.haruomi.space.STOP_BAR", TEST="jp.haruomi.space.TEST_BAR";
    private static final String CHANNEL="gesture_bar";
    private static final int ID=416;
    private static BarService active;
    private static boolean atHome;
    private static boolean suspended;
    private static boolean muted;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable repaint=this::sync;
    private final Runnable endTest=()->{testing=false;sync();};
    private ExternalBar overlay;
    private boolean testing,registered,off;
    private final BroadcastReceiver display=new BroadcastReceiver(){
        @Override public void onReceive(Context ctx,Intent i){
            off=Intent.ACTION_SCREEN_OFF.equals(i.getAction());
            if(off){testing=false;overlay.hide();}else{sync();queue(350);}
            WakeClock.serviceDisplay(BarService.this,i.getAction());
        }
    };
    private final AppOpsManager.OnOpChangedListener ops=(op,pkg)->main.post(()->{
        if(active==this&&!allowed(this))disable(this);
    });
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("haruomi",MODE_PRIVATE);}
    static boolean allowed(Context c){return Settings.canDrawOverlays(c);}
    static boolean enabled(Context c){return prefs(c).getBoolean("externalBar",false)&&allowed(c);}
    static boolean running(){return active!=null;}
    static boolean session(){return active!=null&&!atHome&&!suspended&&!muted;}
    static boolean attached(){return active!=null&&active.overlay.attached();}
    static void disable(Context c){
        prefs(c).edit().putBoolean("externalBar",false).apply();
        if(active!=null)active.overlay.hide();
        c.stopService(new Intent(c,BarService.class));
    }
    static void enable(Activity a,boolean test){
        if(!enabled(a))return;
        if(active!=null&&!test){active.sync();return;}
        try{
            Intent start=new Intent(a,BarService.class);
            if(test)start.setAction(TEST);
            a.startForegroundService(start);
        }catch(RuntimeException denied){
            Toast.makeText(a,"バーを起動できません。設定からもう一度お試しください",Toast.LENGTH_LONG).show();
        }
    }
    static void resume(MainActivity a){
        atHome=true;suspended=false;muted=false;
        if(active!=null){active.testing=false;active.overlay.hide();}
        if(enabled(a))enable(a,false);
        else if(active!=null)disable(a);
    }
    static void leave(boolean quiet){
        atHome=false;suspended=quiet;
        if(active!=null){
            if(active.testing)active.overlay.hide();
            active.testing=false;active.queue(160);
        }
    }
    static void changed(){if(active!=null)active.queue(90);}
    static void stopPreview(){
        if(active==null||!active.testing)return;
        active.main.removeCallbacks(active.endTest);
        active.testing=false;active.overlay.hide();
    }
    static void hideNow(){if(active!=null)active.overlay.hide();}
    void mute(){muted=true;testing=false;sync();}
    private void queue(long delay){
        main.removeCallbacks(repaint);main.postDelayed(repaint,delay);
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onCreate(){
        super.onCreate();
        overlay=new ExternalBar(this);
    }
    private Notification status(){
        NotificationManager manager=getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"下のバーとコントロールセンター",NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);manager.createNotificationChannel(ch);
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open=PendingIntent.getActivity(this,20,ControlActivity.intent(this),flags);
        PendingIntent stop=PendingIntent.getService(this,21,new Intent(this,BarService.class).setAction(STOP),flags);
        return new Notification.Builder(this,CHANNEL)
            .setSmallIcon(ControlPanel.icon(this,"controls")).setContentTitle("HaruomiOS  •  下のバー")
            .setContentText("タップでコントロールセンターを開く")
            .setCategory(Notification.CATEGORY_SERVICE).setVisibility(Notification.VISIBILITY_SECRET)
            .setOnlyAlertOnce(true).setOngoing(true).setContentIntent(open)
            .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"バーを停止",stop).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        String action=intent==null?null:intent.getAction();
        if(STOP.equals(action)||!enabled(this)){disable(this);stopSelf();return START_NOT_STICKY;}
        if(!registered){
            try{
                startForeground(ID,status());
                IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);
                f.addAction(Intent.ACTION_USER_PRESENT);
                if(Build.VERSION.SDK_INT>=33)registerReceiver(display,f,Context.RECEIVER_NOT_EXPORTED);
                else registerReceiver(display,f);
                registered=true;
                try{getSystemService(AppOpsManager.class).startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,getPackageName(),ops);}
                catch(RuntimeException ignored){}
                active=this;
            }catch(RuntimeException unavailable){
                Toast.makeText(this,"バーの常時表示を開始できませんでした",Toast.LENGTH_LONG).show();
                disable(this);stopSelf();return START_NOT_STICKY;
            }
        }
        if(TEST.equals(action)){
            testing=true;muted=false;main.removeCallbacks(endTest);main.postDelayed(endTest,12000);
        }
        sync();
        return START_STICKY;
    }
    private void sync(){
        if(active!=this)return;
        if(!enabled(this)){disable(this);return;}
        PowerManager power=getSystemService(PowerManager.class);
        KeyguardManager lock=getSystemService(KeyguardManager.class);
        if(off||power==null||!power.isInteractive()||lock==null||lock.isKeyguardLocked()||
            LockActivity.visible||ControlActivity.visible||(!testing&&!session())){
            overlay.hide();return;
        }
        overlay.show();
    }
    void closePanel(){
        overlay.hide();queue(100);
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);overlay.hide();queue(170);
    }
    @Override public void onDestroy(){
        if(active==this)active=null;
        main.removeCallbacksAndMessages(null);overlay.hide();
        if(registered){
            unregisterReceiver(display);
            try{getSystemService(AppOpsManager.class).stopWatchingMode(ops);}catch(RuntimeException ignored){}
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
