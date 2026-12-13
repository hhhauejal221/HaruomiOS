package jp.haruomi.space;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.os.*;
import android.view.*;

/** Clock and opt-in notification counts only. Credentials stay with Android. */
public final class LockActivity extends Activity {
    private LockFace face;
    static boolean visible;
    private boolean full,automatic,awaiting,departing;
    // A system UI restart can drop the keyguard callback. Closing our artwork leaves
    // Android's lock intact. A timeout must never open a shortcut or imply success.
    private final Runnable handBack=()->{
        if(awaiting&&!isFinishing()&&!isDestroyed()){awaiting=false;finish();}
    };
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        automatic=getIntent().getBooleanExtra("wake",false);
        if(automatic&&!WakeClock.claim(this,getIntent())){
            setShowWhenLocked(false);finish();return;
        }
        setShowWhenLocked(automatic);
        visible=true;BarService.hideNow();
        android.content.SharedPreferences prefs=getSharedPreferences("haruomi",MODE_PRIVATE);
        full=prefs.getBoolean("full",true);
        face=new LockFace(this,prefs);
        setContentView(face.surface());
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            face.setOnApplyWindowInsetsListener((v,insets)->{
                int mask=WindowInsets.Type.displayCutout();
                if(!full)mask|=WindowInsets.Type.navigationBars();
                Insets edge=insets.getInsets(mask);
                int pad=full?Math.max(edge.bottom,GestureBar.systemEdge(insets)):edge.bottom;
                v.setPadding(edge.left,edge.top,edge.right,pad);
                return insets;
            });
        }
        bars();
    }
    private void bars(){
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(full?WindowInsets.Type.systemBars():WindowInsets.Type.statusBars());
            }
        }else getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|(full?View.SYSTEM_UI_FLAG_HIDE_NAVIGATION:0));
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(!awaiting&&!departing)face.interrupt();face.requestLayout();face.invalidate();bars();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)bars();}
    private boolean interactive(){
        PowerManager power=getSystemService(PowerManager.class);
        return power!=null&&power.isInteractive();
    }
    @Override protected void onResume(){
        super.onResume();
        if(!automatic&&!interactive()){finish();return;}
        face.start();
    }
    @Override protected void onPause(){
        face.stop();
        if(!isFinishing()&&!awaiting){
            departing=false;face.interrupt();
        }
        if(!automatic&&!interactive()&&!isFinishing())finish();
        super.onPause();
    }
    @Override protected void onStop(){
        if(!isFinishing()&&!isChangingConfigurations()&&!awaiting&&(!automatic||interactive()))finish();
        super.onStop();
    }
    @Override protected void onDestroy(){
        if(face!=null){
            visible=false;BarService.changed();
            face.removeCallbacks(handBack);face.interrupt();
        }
        super.onDestroy();
    }
    private void done(String shortcut){
        if(isFinishing()||isDestroyed()||departing)return;
        KeyguardManager km=getSystemService(KeyguardManager.class);
        if(km==null||km.isKeyguardLocked()||!interactive()){finish();return;}
        departing=true;
        face.depart(()->complete(shortcut));
    }
    private void complete(String shortcut){
        if(isFinishing()||isDestroyed())return;
        KeyguardManager km=getSystemService(KeyguardManager.class);
        if(km!=null&&!km.isKeyguardLocked()&&interactive()){
            if(!automatic)setResult(RESULT_OK,new Intent().putExtra("shortcut",shortcut));
            else if("camera".equals(shortcut)||"clock".equals(shortcut)){
                try{
                    startActivity(new Intent(this,MainActivity.class).setAction("jp.haruomi.space.CLOCK_SHORTCUT")
                        .putExtra("shortcut",shortcut).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));
                }catch(RuntimeException ignored){}
            }
        }
        // Android has already dismissed keyguard. This transition is only
        // for the clock window and can be replaced by system task animations.
        int enter=0,exit=0;
        if(PageMotion.enabled(this)){
            enter=getResources().getIdentifier("unlock_in","anim",getPackageName());
            exit=getResources().getIdentifier("unlock_out","anim",getPackageName());
        }
        if(Build.VERSION.SDK_INT>=34)overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE,enter,exit);
        finish();
        if(Build.VERSION.SDK_INT<34)overridePendingTransition(enter,exit);
    }
    @Override public void onBackPressed(){
        if(awaiting||departing)return;
        if(automatic)super.onBackPressed();else leave("home");
    }
    void leave(String shortcut){
        if(isFinishing()||isDestroyed()||awaiting||departing)return;
        if(!interactive()){face.interrupt();return;}
        KeyguardManager km=getSystemService(KeyguardManager.class);
        if(km==null){finish();return;}
        // The manually opened preview never goes over keyguard and must not wait for it.
        if(!automatic||!km.isKeyguardLocked()){done(shortcut);return;}
        // Only Android decides whether device authentication is needed.
        awaiting=true;
        face.postDelayed(handBack,6000);
        try{
            km.requestDismissKeyguard(this,new KeyguardManager.KeyguardDismissCallback(){
                @Override public void onDismissSucceeded(){
                    if(!awaiting)return;
                    awaiting=false;face.removeCallbacks(handBack);done(shortcut);
                }
                @Override public void onDismissCancelled(){
                    awaiting=false;face.removeCallbacks(handBack);face.reset();
                }
                @Override public void onDismissError(){finish();}
            });
        }catch(RuntimeException refused){finish();}
    }
}
