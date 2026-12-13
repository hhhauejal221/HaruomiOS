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

/** Read on demand while the clock is visible. Never read extras, launch actions or persist events. */
public final class LockNotifications extends NotificationListenerService {
    private static WeakReference<LockNotifications> service=new WeakReference<>(null);
    private static WeakReference<LockFace> view=new WeakReference<>(null);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable update=this::render;

    static boolean allowed(Context c){
        try{
            return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(
                new ComponentName(c,LockNotifications.class));
        }catch(RuntimeException denied){return false;}
    }
    static void attach(LockFace face){
        Context c=face.getContext();
        if(!c.getSharedPreferences("haruomi",MODE_PRIVATE).getBoolean("lockAlerts",false)||!allowed(c))return;
        view=new WeakReference<>(face);
        LockNotifications s=service.get();
        if(s!=null)s.changed();
        else try{requestRebind(new ComponentName(c,LockNotifications.class));}catch(RuntimeException ignored){}
    }
    static void detach(LockFace face){
        if(view.get()==face)view.clear();
        face.setNotices(Collections.emptyList());
    }
    @Override public void onListenerConnected(){service=new WeakReference<>(this);changed();}
    @Override public void onListenerDisconnected(){clear();}
    @Override public void onDestroy(){clear();super.onDestroy();}
    private void clear(){
        handler.removeCallbacks(update);
        if(service.get()!=this)return;
        service.clear();
        LockFace face=view.get();if(face!=null)face.setNotices(Collections.emptyList());
    }
    private void changed(){
        if(view.get()!=null&&!handler.hasCallbacks(update))handler.postDelayed(update,140);
    }
    @Override public void onNotificationPosted(StatusBarNotification item){changed();}
    @Override public void onNotificationRemoved(StatusBarNotification item){changed();}
    @Override public void onNotificationRankingUpdate(RankingMap ranks){changed();}
    @Override public void onInterruptionFilterChanged(int filter){changed();}
    private void render(){
        LockFace face=view.get();
        if(face==null||service.get()!=this)return;
        try{face.setNotices(readCounts());}
        catch(RuntimeException revoked){face.setNotices(Collections.emptyList());}
    }
    private List<String> readCounts(){
        SharedPreferences prefs=getSharedPreferences("haruomi",MODE_PRIVATE);
        if(!prefs.getBoolean("lockAlerts",false)||!allowed(this))return Collections.emptyList();
        DevicePolicyManager policy=getSystemService(DevicePolicyManager.class);
        if(policy!=null&&(policy.getKeyguardDisabledFeatures(null)&DevicePolicyManager.KEYGUARD_DISABLE_SECURE_NOTIFICATIONS)!=0)
            return Collections.emptyList();
        if(Settings.Secure.getInt(getContentResolver(),"lock_screen_show_notifications",1)==0)
            return Collections.emptyList();
        RankingMap ranks=getCurrentRanking();
        StatusBarNotification[] items=getActiveNotifications();
        if(items==null||ranks==null)return Collections.emptyList();
        Arrays.sort(items,(a,b)->Long.compare(b.getPostTime(),a.getPostTime()));
        NoticeCounts counts=new NoticeCounts(prefs.getStringSet("hidden",Collections.emptySet()));
        for(StatusBarNotification item:items){
            Notification n=item.getNotification();
            Ranking rank=new Ranking();
            if(n==null||!ranks.getRanking(item.getKey(),rank))continue;
            boolean blocked=n.visibility==Notification.VISIBILITY_SECRET||rank.isSuspended()
                ||rank.getLockscreenVisibilityOverride()==Notification.VISIBILITY_SECRET
                ||(rank.getChannel()!=null&&rank.getChannel().getLockscreenVisibility()==Notification.VISIBILITY_SECRET)
                ||rank.getImportance()==NotificationManager.IMPORTANCE_NONE||rank.getSuppressedVisualEffects()!=0;
            counts.add(item.getPackageName(),android.os.Process.myUserHandle().equals(item.getUser()),blocked,
                (n.flags&Notification.FLAG_GROUP_SUMMARY)!=0);
        }
        List<String> lines=new ArrayList<>();
        PackageManager pm=getPackageManager();
        for(String pkg:counts.entries()){
            String name="通知";
            if(lines.size()<3)try{
                name=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString()
                    .replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
            }catch(PackageManager.NameNotFoundException ignored){}
            lines.add(name+"   ·   "+counts.count(pkg)+"件");
        }
        return lines;
    }
}
