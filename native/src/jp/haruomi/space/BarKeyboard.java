package jp.haruomi.space;

import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Build;
import android.view.*;
import java.util.function.Consumer;

/** Observe the software keyboard only. No focus, text or accessibility access is needed. */
final class BarKeyboard {
    static final String PREF="hideBarWithKeyboard";
    private BarKeyboard(){}
    static boolean enabled(SharedPreferences prefs){return prefs.getBoolean(PREF,true);}

    static boolean visible(View host,WindowInsets insets,boolean overlay){
        if(Build.VERSION.SDK_INT>=30)return insets!=null&&insets.isVisible(WindowInsets.Type.ime());
        // Android 10 has no IME visibility bit. Ignore the persistent navigation area.
        int threshold=Math.round(80*host.getResources().getDisplayMetrics().density);
        if(insets!=null&&insets.getSystemWindowInsetBottom()-insets.getStableInsetBottom()>threshold)return true;
        Rect frame=new Rect();
        host.getWindowVisibleDisplayFrame(frame);
        if(frame.isEmpty())return false;
        int bottom;
        if(overlay)bottom=host.getResources().getDisplayMetrics().heightPixels;
        else{
            View decor=host.getRootView();
            int[] origin=new int[2];decor.getLocationOnScreen(origin);
            bottom=origin[1]+decor.getHeight();
        }
        return bottom-frame.bottom>threshold;
    }
    static void watchLegacy(View view,boolean overlay,Consumer<Boolean> changed){
        if(Build.VERSION.SDK_INT>=30)return;
        view.getViewTreeObserver().addOnGlobalLayoutListener(()->{
            if(view.isAttachedToWindow())changed.accept(visible(view,view.getRootWindowInsets(),overlay));
        });
    }

    static void watchOverlay(View host,WindowManager wm,WindowManager.LayoutParams params){
        // With NOT_FOCUSABLE this also puts the window below the keyboard on systems
        // that don't forward IME changes to third-party application overlays.
        params.flags|=WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        params.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
            |WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        final int noTouch=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        // Keep the window attached for the IME-close event. A transparent AND
        // non-touchable window leaves the old handle/button area available to the app.
        class Update implements Runnable {
            boolean hide;
            void request(boolean keyboard){
                if(hide==keyboard)return;
                hide=keyboard;
                host.removeCallbacks(this);
                host.post(this);
            }
            @Override public void run(){
                if(!host.isAttachedToWindow()||hide==((params.flags&noTouch)!=0))return;
                int oldFlags=params.flags;
                float oldAlpha=params.alpha;
                params.flags=hide?oldFlags|noTouch:oldFlags&~noTouch;
                params.alpha=hide?0f:1f;
                try{
                    wm.updateViewLayout(host,params);
                    host.setImportantForAccessibility(hide?View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:
                        View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                }catch(RuntimeException detached){
                    params.flags=oldFlags;params.alpha=oldAlpha;
                    hide=(oldFlags&noTouch)!=0;
                }
            }
        }
        Update update=new Update();
        host.setOnApplyWindowInsetsListener((v,insets)->{
            update.request(visible(v,insets,true));
            return insets;
        });
        watchLegacy(host,true,update::request);
    }
}
