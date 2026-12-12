package jp.haruomi.space;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.os.*;
import android.view.*;
import android.widget.Toast;

/**
 * Lockscreen artwork lives in its own non-exported activity. Only this activity may be
 * visible over Keyguard, without access to the launcher's photos, notes or notifications.
 */
public final class LockActivity extends Activity {
    private LockFace face;
    private boolean awaiting;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        face=new LockFace(this,getSharedPreferences("haruomi",MODE_PRIVATE));
        setContentView(face);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            face.setOnApplyWindowInsetsListener((v,insets)->{
                Insets edge=insets.getInsets(WindowInsets.Type.displayCutout());
                v.setPadding(edge.left,edge.top,edge.right,edge.bottom);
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
                c.hide(WindowInsets.Type.systemBars());
            }
        }else getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);face.requestLayout();face.invalidate();bars();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)bars();}
    @Override protected void onResume(){super.onResume();face.start();}
    @Override protected void onPause(){face.stop();super.onPause();}
    @Override public void onBackPressed(){
        // Returning to Android is always possible. MainActivity cannot appear over Keyguard.
        setResult(RESULT_CANCELED);finish();
    }
    private void complete(String shortcut){
        if(isDestroyed()||isFinishing())return;
        setResult(RESULT_OK,new Intent().putExtra("shortcut",shortcut));finish();
    }
    void leave(String shortcut){
        if(awaiting||isFinishing())return;
        KeyguardManager km=getSystemService(KeyguardManager.class);
        if(km==null){onBackPressed();return;}
        if(!km.isKeyguardLocked()){complete(shortcut);return;}
        awaiting=true;
        try{
            km.requestDismissKeyguard(this,new KeyguardManager.KeyguardDismissCallback(){
                @Override public void onDismissSucceeded(){complete(shortcut);}
                @Override public void onDismissCancelled(){awaiting=false;face.reset();}
                @Override public void onDismissError(){fallback();}
            });
        }catch(RuntimeException unavailable){fallback();}
    }
    private void fallback(){
        if(isFinishing()||isDestroyed())return;
        awaiting=false;
        Toast.makeText(this,"Android のロック画面で解除してください",Toast.LENGTH_SHORT).show();
        onBackPressed();
    }
}
