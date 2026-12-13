package jp.haruomi.space;

import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.*;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.widget.Toast;
import java.util.*;
import static android.media.session.PlaybackState.*;
import static android.media.MediaMetadata.*;

/** A foreground-only view of players publishing Android MediaSessions.
 * No notification text, network requests, file access or persisted track history. */
final class MusicSessions {
    private final Context context;
    private final SharedPreferences prefs;
    private final ComponentName listener;
    private final MediaSessionManager manager;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable changed;
    private boolean watching;
    private final List<MediaController> players=new ArrayList<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions=this::replace;
    private final MediaController.Callback events=new MediaController.Callback(){
        @Override public void onMetadataChanged(MediaMetadata metadata){choose();}
        @Override public void onPlaybackStateChanged(PlaybackState state){choose();}
        @Override public void onSessionDestroyed(){refresh();}
    };
    private MediaController current;
    String title="",artist="",app="";
    Bitmap artwork;
    boolean playing;
    private long actions;

    MusicSessions(Context c,Runnable onChange){
        context=c;changed=onChange;prefs=c.getSharedPreferences("haruomi",0);
        listener=new ComponentName(c,LockNotifications.class);
        manager=c.getSystemService(MediaSessionManager.class);
    }
    boolean active(){return current!=null;}
    private boolean permitted(){
        try{
            if(!prefs.getBoolean("mediaSessions",false))return false;
            KeyguardManager keyguard=context.getSystemService(KeyguardManager.class);
            return manager!=null&&LockNotifications.allowed(context)
                &&!LockActivity.visible&&keyguard!=null&&!keyguard.isKeyguardLocked()&&!keyguard.isDeviceLocked()
                &&context.getSystemService(PowerManager.class).isInteractive();
        }catch(RuntimeException denied){return false;}
    }
    private final Runnable guard=new Runnable(){
        @Override public void run(){
            if(!watching)return;
            if(!permitted())stop();else main.postDelayed(this,2500);
        }
    };
    void start(){
        if(!permitted()){stop();return;}
        if(!watching){
            try{
                manager.addOnActiveSessionsChangedListener(sessions,listener,main);
                watching=true;main.postDelayed(guard,2500);
            }catch(RuntimeException unavailable){stop();return;}
        }
        refresh();
    }
    private void refresh(){
        if(!watching)return;
        try{replace(manager.getActiveSessions(listener));}catch(RuntimeException denied){stop();}
    }
    private void detach(){
        for(MediaController p:players)try{p.unregisterCallback(events);}catch(RuntimeException ignored){}
        players.clear();
    }
    void stop(){
        main.removeCallbacks(guard);
        if(watching)try{manager.removeOnActiveSessionsChangedListener(sessions);}catch(RuntimeException ignored){}
        watching=false;detach();clear();
    }
    private void clear(){
        if(current==null)return;
        current=null;playing=false;actions=0;artwork=null;title=artist=app="";changed.run();
    }
    private boolean hidden(MediaController p){
        return prefs.getStringSet("hidden",Collections.emptySet()).contains("@"+p.getPackageName());
    }
    private void replace(List<MediaController> incoming){
        if(!watching)return;
        if(!permitted()){stop();return;}
        detach();
        if(incoming!=null)for(MediaController p:incoming)try{
            if(p!=null&&!hidden(p)){p.registerCallback(events,main);players.add(p);}
        }catch(RuntimeException ignored){}
        choose();
    }
    private static String first(MediaMetadata m,String...keys){
        if(m!=null)for(String key:keys){
            CharSequence v=m.getText(key);
            if(v!=null&&!v.toString().trim().isEmpty())return v.toString().trim();
        }
        return "";
    }
    private static Bitmap cover(MediaMetadata m){
        if(m!=null)for(String key:new String[]{METADATA_KEY_ALBUM_ART,METADATA_KEY_ART,METADATA_KEY_DISPLAY_ICON}){
            Bitmap b=m.getBitmap(key);
            if(b!=null&&!b.isRecycled()&&b.getByteCount()<16000000)return b;
        }
        return null;
    }
    private String label(String pkg){
        if("com.apple.android.music".equals(pkg))return "Apple Music";
        try{return context.getPackageManager().getApplicationLabel(context.getPackageManager().getApplicationInfo(pkg,0)).toString();}
        catch(Exception ignored){return pkg;}
    }
    private void choose(){
        if(!watching)return;
        if(!permitted()){stop();return;}
        MediaController best=null;PlaybackState state=null;int priority=0;
        // Preserve Android's session order for ties. A paused player must not mask playback.
        for(MediaController p:players)try{
            if(hidden(p))continue;
            PlaybackState s=p.getPlaybackState();if(s==null)continue;
            int score=rank(s.getState());
            if(score>priority){priority=score;best=p;state=s;}
        }catch(RuntimeException ignored){}
        if(best==null){clear();return;}
        try{
            MediaMetadata m=best.getMetadata();
            app=label(best.getPackageName());
            title=first(m,METADATA_KEY_TITLE,METADATA_KEY_DISPLAY_TITLE);
            artist=first(m,METADATA_KEY_ARTIST,METADATA_KEY_ALBUM_ARTIST,METADATA_KEY_DISPLAY_SUBTITLE);
            if(title.isEmpty())title=app;
            artwork=cover(m);current=best;playing=priority>1;actions=state.getActions();
            changed.run();
        }catch(RuntimeException unavailable){clear();}
    }
    static int rank(int state){
        switch(state){
            case STATE_PLAYING:case STATE_FAST_FORWARDING:case STATE_REWINDING:return 3;
            case STATE_BUFFERING:case STATE_CONNECTING:case STATE_SKIPPING_TO_NEXT:
            case STATE_SKIPPING_TO_PREVIOUS:case STATE_SKIPPING_TO_QUEUE_ITEM:return 2;
            case STATE_PAUSED:return 1;
            default:return 0;
        }
    }
    static boolean supports(String key,boolean playing,long actions){
        long mask;
        switch(key){
            case "next":mask=ACTION_SKIP_TO_NEXT;break;
            case "prev":mask=ACTION_SKIP_TO_PREVIOUS;break;
            case "play":mask=ACTION_PLAY_PAUSE|(playing?ACTION_PAUSE:ACTION_PLAY);break;
            default:return false;
        }
        return (actions&mask)!=0;
    }
    boolean can(String key){return active()&&supports(key,playing,actions);}
    void command(String key){
        if(!can(key))return;
        if(!permitted()||hidden(current)){stop();return;}
        try{
            MediaController.TransportControls t=current.getTransportControls();
            if("prev".equals(key))t.skipToPrevious();
            else if("next".equals(key))t.skipToNext();
            else if(playing)t.pause();else t.play();
        }catch(RuntimeException gone){refresh();}
    }
    void open(){
        if(!active()||!permitted()||hidden(current))return;
        try{
            String pkg=current.getPackageName();
            PendingIntent target=current.getSessionActivity();
            if(Build.VERSION.SDK_INT>=31&&target!=null&&target.isActivity()&&pkg.equals(target.getCreatorPackage())){target.send();return;}
            Intent i=context.getPackageManager().getLaunchIntentForPackage(pkg);
            if(i!=null){context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return;}
        }catch(Exception ignored){}
        Toast.makeText(context,"音楽アプリを直接開いてください",Toast.LENGTH_SHORT).show();
    }
}
