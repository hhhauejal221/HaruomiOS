package jp.haruomi.space;

import android.app.*;
import android.os.Bundle;
import android.content.*;

/** A transient surface above the current task. It never opts into showing over the keyguard. */
public final class ControlActivity extends Activity {
    static boolean visible;
    static Intent intent(Context c){
        return new Intent(c,ControlActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|
            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS|Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        ControlGlass.blur(getWindow());
        setContentView(new ControlPanel(this,this::finish));
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)MainActivity.applyBars(getWindow(),getSharedPreferences("haruomi",MODE_PRIVATE).getBoolean("full",true));
    }
    @Override protected void onStart(){super.onStart();visible=true;BarService.hideNow();}
    @Override protected void onStop(){
        visible=false;BarService.changed();
        if(!isChangingConfigurations()&&!isFinishing())finish();
        super.onStop();
    }
}
