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
    private boolean full,automatic,awaiting;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        automatic=getIntent().getBooleanExtra("wake",false);
        setShowWhenLocked(automatic);
        visible=true;
        android.content.SharedPreferences prefs=getSharedPreferences("haruomi",MODE_PRIVATE);
        full=prefs.getBoolean("full",true);
        face=new LockFace(this,prefs);
        setContentView(face);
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
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);face.requestLayout();face.invalidate();bars();}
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
        if(!automatic&&!interactive()&&!isFinishing())finish();
        super.onPause();
    }
    @Override protected void onStop(){
        if(!isFinishing()&&!isChangingConfigurations()&&!awaiting&&(!automatic||interactive()))finish();
        super.onStop();
    }
    @Override protected void onDestroy(){
        visible=false;
        super.onDestroy();
    }
    private void done(String shortcut){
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
        finish();
    }
    void leave(String shortcut){
        if(isFinishing()||isDestroyed()||awaiting||!interactive())return;
        KeyguardManager km=getSystemService(KeyguardManager.class);
        if(km==null){finish();return;}
        if(!km.isKeyguardLocked()){done(shortcut);return;}
        // Only Android decides whether device authentication is needed.
        awaiting=true;
        try{
            km.requestDismissKeyguard(this,new KeyguardManager.KeyguardDismissCallback(){
                @Override public void onDismissSucceeded(){done(shortcut);}
                @Override public void onDismissCancelled(){awaiting=false;face.reset();}
                @Override public void onDismissError(){finish();}
            });
        }catch(RuntimeException refused){finish();}
    }
}
