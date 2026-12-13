package jp.haruomi.space;

import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.service.notification.*;
import java.lang.ref.WeakReference;
import java.util.*;

/** One listener for two opt-in surfaces. The lock screen receives counts only. */
public final class LockNotifications extends NotificationListenerService {
    private static WeakReference<LockNotifications> service=new WeakReference<>(null);
    private static WeakReference<LockFace> view=new WeakReference<>(null);
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final Runnable update=LockNotifications::render;
    private static final int[] RETRIES={650,1800,4500};
    private static int attempts;
    private static WeakReference<Runnable> homeListener=new WeakReference<>(null);
    static void listen(Runnable callback){homeListener=new WeakReference<>(callback);}
    static void unlisten(Runnable callback){if(homeListener.get()==callback)homeListener.clear();}
    private static void homeChanged(){Runnable r=homeListener.get();if(r!=null)r.run();}
    static boolean connected(){return service.get()!=null;}
    static void reconnect(Context c){
        if(allowed(c)&&!connected())try{requestRebind(new ComponentName(c,LockNotifications.class));}
        catch(RuntimeException ignored){}
    }
    static List<StatusBarNotification> forHome(Context c){
        LockNotifications s=service.get();
        if(s==null||!allowed(c)||!c.getSharedPreferences("haruomi",MODE_PRIVATE).getBoolean("homeNotices",false))return null;
        try{
            KeyguardManager lock=c.getSystemService(KeyguardManager.class);
            PowerManager power=c.getSystemService(PowerManager.class);
            if(lock==null||lock.isDeviceLocked()||lock.isKeyguardLocked()||power==null||!power.isInteractive())return null;
            return s.eligible();
        }catch(RuntimeException denied){return null;}
    }

    static boolean allowed(Context c){
        try{
            return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(
                new ComponentName(c,LockNotifications.class));
        }catch(RuntimeException denied){return false;}
    }
    private static boolean enabled(Context c){
        return c.getSharedPreferences("haruomi",MODE_PRIVATE).getBoolean("lockAlerts",false);
    }
    // All access and device restrictions are checked BEFORE reading the active list.
    private static String blocked(Context c){
        if(!allowed(c))return "「通知へのアクセス」で HaruomiOS を許可してください";
        try{
            DevicePolicyManager policy=c.getSystemService(DevicePolicyManager.class);
            if(policy!=null&&(policy.getKeyguardDisabledFeatures(null)&DevicePolicyManager.KEYGUARD_DISABLE_SECURE_NOTIFICATIONS)!=0)
                return "端末の管理設定で通知が制限されています";
            if(Settings.Secure.getInt(c.getContentResolver(),"lock_screen_show_notifications",1)==0)
                return "端末のロック画面の通知がオフです";
            return null;
        }catch(RuntimeException denied){return "端末の通知設定を確認できません";}
    }
    static String status(Context c){
        if(!enabled(c))return "オフです。オンにすると時計の下にアプリ名と件数を表示します。";
        String reason=blocked(c);
        if(reason!=null)return reason;
        return service.get()==null?"端末の通知に接続していません。ロック画面を開くと再接続します。":
            "通知に接続済み。「ロック画面を開く」で現在の通知を確認できます。";
    }
    static void attach(LockFace face){
        main.removeCallbacks(update);view=new WeakReference<>(face);
        attempts=0;render();
    }
    static void detach(LockFace face){
        if(view.get()==face){view.clear();main.removeCallbacks(update);}
        face.setNotices(Collections.emptyList());
    }
    @Override public void onListenerConnected(){
        service=new WeakReference<>(this);homeChanged();
        if(view.get()!=null){main.removeCallbacks(update);attempts=0;main.post(update);}
    }
    @Override public void onListenerDisconnected(){clear();}
    @Override public void onDestroy(){clear();super.onDestroy();}
    private void clear(){
        if(service.get()!=this)return;
        service.clear();homeChanged();
        LockFace face=view.get();
        if(face==null)return;
        face.setNotices(Collections.emptyList());
        main.removeCallbacks(update);attempts=0;main.post(update);
    }
    private void changed(){
        if(service.get()==this)homeChanged();
        LockFace face=view.get();
        if(service.get()!=this||face==null||!enabled(face.getContext()))return;
        // Do not leave a newly delivered notification waiting behind a reconnect timer.
        if(attempts>0){main.removeCallbacks(update);attempts=0;}
        if(!main.hasCallbacks(update))main.postDelayed(update,100);
    }
    @Override public void onNotificationPosted(StatusBarNotification item){changed();}
    @Override public void onNotificationRemoved(StatusBarNotification item){changed();}
    @Override public void onNotificationRankingUpdate(RankingMap ranks){changed();}
    @Override public void onInterruptionFilterChanged(int filter){changed();}
    private static void retry(LockFace face,String failure){
        if(attempts>=RETRIES.length){face.noticeStatus(failure);return;}
        face.noticeStatus("通知を確認中…");
        main.postDelayed(update,RETRIES[attempts++]);
    }
    private static void render(){
        LockFace face=view.get();
        if(face==null)return;
        Context c=face.getContext();
        if(!enabled(c)){face.setNotices(Collections.emptyList());return;}
        String reason=blocked(c);
        if(reason!=null){face.noticeStatus(reason);return;}
        LockNotifications s=service.get();
        if(s==null){
            if(attempts==0||attempts==2)try{
                requestRebind(new ComponentName(c,LockNotifications.class));
            }catch(RuntimeException ignored){}
            retry(face,"通知に未接続です。設定で通知へのアクセスを確認してください");
            return;
        }
        try{
            List<String> lines=s.readCounts();
            if(lines==null){retry(face,"通知を取得できません。通知へのアクセスを確認してください");return;}
            attempts=0;
            if(lines.isEmpty())face.noticeStatus("表示できる通知はありません");
            else face.setNotices(lines);
        }catch(RuntimeException revoked){retry(face,"通知を取得できません。通知へのアクセスを確認してください");}
    }
    private List<StatusBarNotification> eligible(){
        SharedPreferences prefs=getSharedPreferences("haruomi",MODE_PRIVATE);
        StatusBarNotification[] items=getActiveNotifications();
        RankingMap ranks=getCurrentRanking();
        if(items==null||ranks==null)return null;
        Arrays.sort(items,(a,b)->Long.compare(b.getPostTime(),a.getPostTime()));
        Set<String> hidden=prefs.getStringSet("hidden",Collections.emptySet());
        List<StatusBarNotification> result=new ArrayList<>();
        boolean incomplete=false;
        for(StatusBarNotification item:items){
            Notification n=item.getNotification();
            Ranking rank=new Ranking();
            if(n==null)continue;
            if(!ranks.getRanking(item.getKey(),rank)){incomplete=true;continue;}
            boolean blocked=n.visibility==Notification.VISIBILITY_SECRET||rank.isSuspended()
                ||rank.getLockscreenVisibilityOverride()==Notification.VISIBILITY_SECRET
                ||(rank.getChannel()!=null&&rank.getChannel().getLockscreenVisibility()==Notification.VISIBILITY_SECRET)
                ||rank.getImportance()==NotificationManager.IMPORTANCE_NONE||!NoticeCounts.listAllowed(
                    rank.getSuppressedVisualEffects(),NotificationManager.Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST);
            if(NoticeCounts.include(hidden,item.getPackageName(),android.os.Process.myUserHandle().equals(item.getUser()),
                blocked,(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0))result.add(item);
        }
        return incomplete&&result.isEmpty()?null:result;
    }
    private List<String> readCounts(){
        List<StatusBarNotification> filtered=eligible();
        if(filtered==null)return null;
        NoticeCounts counts=new NoticeCounts(Collections.emptySet());
        for(StatusBarNotification item:filtered)counts.add(item.getPackageName(),true,false,false);
        List<String> lines=new ArrayList<>();
        PackageManager pm=getPackageManager();
        for(String pkg:counts.entries()){
            String name="通知";
            if(lines.size()<3)try{
                name=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString()
                    .replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
            }catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
            lines.add(name+"   ·   "+counts.count(pkg)+"件");
        }
        return lines;
    }
}
