package jp.haruomi.space;

/** Shared on the main thread. Home and the optional bar see the same display broadcasts. */
final class WakeCycle {
    private long serial,pending;
    private boolean asleep,retried;
    private String status="";

    // Zero means no start. A second receiver must not consume the eligible one's request.
    long sleep(boolean eligible,boolean showing){
        if(asleep||!eligible)return 0;
        asleep=true;retried=false;
        pending=showing?0:++serial;
        status=showing?"時計を表示中です":"消灯を検知しました";
        return pending;
    }
    long wake(boolean enabled,boolean stillLocked,boolean showing){
        if(!asleep)return 0;
        asleep=false;
        if(pending==0)return 0;
        if(!enabled||!stillLocked||showing){
            clear();return 0;
        }
        retried=true;
        status="点灯時に時計の表示を再試行しました";
        return pending;
    }
    boolean claim(long token){
        if(token==0||pending!=token)return false;
        pending=0;
        status=retried?"点灯時に時計を起動しました":"消灯時に時計を準備しました";
        return true;
    }
    void clear(){
        if(pending!=0)status="時計の起動を確認できませんでした";
        pending=0;asleep=false;
    }
    String status(){return status;}
}
