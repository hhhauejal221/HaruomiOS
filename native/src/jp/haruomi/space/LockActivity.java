package jp.haruomi.space;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.os.*;
import android.view.*;

/** A manual clock preview. Android alone owns screen wake and authentication. */
public final class LockActivity extends Activity {
    private LockFace face;
    private boolean full;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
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
    private boolean unavailable(){
        PowerManager power=getSystemService(PowerManager.class);
        KeyguardManager guard=getSystemService(KeyguardManager.class);
        return power==null||!power.isInteractive()||guard==null||guard.isKeyguardLocked();
    }
    @Override protected void onResume(){
        super.onResume();
        if(unavailable()){finish();return;}
        face.start();
    }
    @Override protected void onPause(){
        face.stop();
        if(!isFinishing()&&unavailable())finish();
        super.onPause();
    }
    @Override protected void onStop(){
        // Also close if the display turned off after onPause or this task went to the background.
        if(!isFinishing()&&!isChangingConfigurations())finish();
        super.onStop();
    }
    void leave(String shortcut){
        if(isDestroyed()||isFinishing())return;
        if(!unavailable())setResult(RESULT_OK,new Intent().putExtra("shortcut",shortcut));
        finish();
    }
}
