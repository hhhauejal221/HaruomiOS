package jp.haruomi.space;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.*;
import android.service.notification.StatusBarNotification;
import android.view.*;
import android.widget.*;
import java.util.*;
import static jp.haruomi.space.MainActivity.*;

/** Foreground, unlocked notification view. Do not cache notifications or retain their intents. */
final class NotificationCenter {
    private final MainActivity a;
    private final Runnable refresh=this::render;
    private final Runnable changed=this::schedule;
    private boolean addedSecure;
    private int retries;
    NotificationCenter(MainActivity activity){a=activity;}
    private boolean current(){return "notices".equals(a.current);}
    private boolean unlocked(){
        KeyguardManager km=a.getSystemService(KeyguardManager.class);
        PowerManager pm=a.getSystemService(PowerManager.class);
        return a.resumed&&a.hasWindowFocus()&&km!=null&&!km.isDeviceLocked()&&!km.isKeyguardLocked()
            &&pm!=null&&pm.isInteractive();
    }
    void open(){
        a.screen("notices","通知センター");
        int secure=WindowManager.LayoutParams.FLAG_SECURE;
        addedSecure=(a.getWindow().getAttributes().flags&secure)==0;
        if(addedSecure)a.getWindow().addFlags(secure);
        resume();
    }
    void resume(){
        if(!current())return;
        retries=0;
        LockNotifications.listen(changed);
        render();
    }
    void pause(){
        if(!current())return;
        LockNotifications.unlisten(changed);
        a.handler.removeCallbacks(refresh);
        if(a.body!=null)a.body.removeAllViews();
    }
    void leave(){
        if(!current())return;
        pause();
        if(addedSecure)a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        addedSecure=false;
    }
    private void schedule(){
        if(!current()||!a.resumed)return;
        retries=0;a.handler.removeCallbacks(refresh);a.handler.postDelayed(refresh,160);
    }
    private void render(){
        a.handler.removeCallbacks(refresh);
        if(!current()||a.body==null)return;
        int scrollY=a.scroll.getScrollY();
        a.body.removeAllViews();
        if(!unlocked())return;
        if(!a.flag("homeNotices",false)){
            a.heading("NOTIFICATIONS");
            a.add(a.txt("今届いている通知をホームから確認できます。最初はアプリ名と時刻だけを表示します。",17,WHITE));
            a.add(a.action("ホームの通知をオンにする",WHITE,()->a.confirm(
                "Android の通知へのアクセスを許可すると、アプリに通知の内容を読める権限が付きます。通知履歴は保存・送信しません。本文は別にオンにできます。",()->{
                    a.sp.edit().putBoolean("homeNotices",true).putBoolean("homeBodies",false).apply();
                    if(!LockNotifications.allowed(a))a.notificationAccess();
                    schedule();
                })));
            a.add(a.txt("ロック画面の通知は別の設定です。非表示アプリの通知はここにも表示しません。",14,MID));
            return;
        }
        boolean body=a.flag("homeBodies",false);
        a.add(a.row(a.action("本文　"+(body?"ON":"OFF"),body?WHITE:CARD,()->{
            if(body){a.sp.edit().putBoolean("homeBodies",false).apply();render();}
            else a.confirm("ロック解除後、この一覧に通知のタイトルと本文を表示しますか？ ロック画面には表示しません。",()->{
                a.sp.edit().putBoolean("homeBodies",true).apply();schedule();
            });
        }),a.button("更新",()->{retries=0;render();})));
        if(!LockNotifications.allowed(a)){
            a.add(a.txt("「通知へのアクセス」で HaruomiOS を許可してください。",16,WHITE));
            a.add(a.button("通知へのアクセスを開く",a::notificationAccess));
        }else{
            List<StatusBarNotification> active=LockNotifications.forHome(a);
            if(active==null){
                if(retries<3){
                    if(retries==0)LockNotifications.reconnect(a);
                    a.handler.postDelayed(refresh,600L<<retries++);
                    a.add(a.txt("通知を確認中…",16,MID));
                }else{
                    a.add(a.txt("通知に接続できません。通知へのアクセスを確認して「更新」を押してください。",15,MID));
                    a.add(a.button("通知へのアクセスを管理",a::notificationAccess));
                }
            }else{
                a.heading("通知　"+active.size()+" 件");
                if(active.isEmpty())a.add(a.txt("今表示できる通知はありません。",17,WHITE));
                for(StatusBarNotification n:active)card(n,body);
            }
        }
        a.add(a.button("ホームの通知をオフにする",()->{
            a.sp.edit().remove("homeNotices").remove("homeBodies").apply();render();
        }));
        a.add(a.txt("通知をタップすると元のアプリを開きます。通知へのアクセスは端末の設定から取り消せます。",13,MID));
        ScrollView list=a.scroll;
        list.post(()->{if(list.isAttachedToWindow())list.scrollTo(0,scrollY);});
    }
    private String plain(Notification n,String key){
        try{
            CharSequence raw=n.extras.getCharSequence(key);
            if(raw==null)return "";
            return raw.subSequence(0,Math.min(240,raw.length())).toString()
                .replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
        }catch(RuntimeException malformed){return "";}
    }
    private void card(StatusBarNotification item,boolean details){
        String pkg=item.getPackageName(),name=pkg;
        PackageManager pm=a.getPackageManager();
        try{name=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();}
        catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
        LinearLayout card=a.box(false);card.setBackground(a.shape(CARD,22));
        card.setPadding(a.dp(15),a.dp(11),a.dp(15),a.dp(11));
        LinearLayout header=a.box(true);
        TextView app=a.txt(name,16,WHITE);app.setTypeface(Typeface.DEFAULT_BOLD);app.setMaxLines(1);
        header.addView(app,new LinearLayout.LayoutParams(0,WRAP,1));
        String time=android.text.format.DateUtils.getRelativeTimeSpanString(item.getPostTime(),System.currentTimeMillis(),
            android.text.format.DateUtils.MINUTE_IN_MILLIS).toString();
        header.addView(a.txt(time,13,MID));card.addView(header,MATCH,WRAP);
        if(details){
            Notification n=item.getNotification();
            String title=plain(n,Notification.EXTRA_TITLE),text=plain(n,Notification.EXTRA_TEXT);
            if(text.isEmpty())text=plain(n,Notification.EXTRA_BIG_TEXT);
            if(!title.isEmpty()&&!title.equals(name)){
                TextView t=a.txt(title,16,WHITE);t.setMaxLines(2);card.addView(t,MATCH,WRAP);
            }
            if(!text.isEmpty()&&!text.equals(title)){
                TextView t=a.txt(text,15,0xffd1d1d6);t.setMaxLines(4);card.addView(t,MATCH,WRAP);
            }
        }
        String key=item.getKey();
        card.setFocusable(true);card.setOnClickListener(v->openItem(key,pkg));a.add(card);
    }
    private void openItem(String key,String pkg){
        if(!unlocked()||!current())return;
        List<StatusBarNotification> items=LockNotifications.forHome(a);
        if(items!=null)for(StatusBarNotification n:items){
            if(!key.equals(n.getKey())||!pkg.equals(n.getPackageName()))continue;
            PendingIntent tap=n.getNotification().contentIntent;
            if(tap!=null&&tap.isActivity()&&pkg.equals(tap.getCreatorPackage()))try{
                tap.send();return;
            }catch(PendingIntent.CanceledException|RuntimeException ignored){}
            Intent app=a.getPackageManager().getLaunchIntentForPackage(pkg);
            if(app!=null)a.launch(app);else a.notice("この通知のアプリを開けません");
            return;
        }
        render();
    }
}
