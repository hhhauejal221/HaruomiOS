package jp.haruomi.space;

import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Bitmap;
import android.content.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/** Runs in a separate SDK instrumentation APK, never packaged with the launcher. */
public final class HomeCheck extends Instrumentation {
    MainActivity a;
    @Override public void onCreate(Bundle b){super.onCreate(b);start();}
    void progress(String note){Bundle b=new Bundle();b.putString("step",note);sendStatus(1,b);}
    void until(BooleanSupplier test,String what){
        long end=SystemClock.uptimeMillis()+100000;
        boolean[] pass={false};
        do{
            runOnMainSync(()->pass[0]=test.getAsBoolean());
            if(pass[0]){progress(what);return;}SystemClock.sleep(240);
        }while(SystemClock.uptimeMillis()<end);
        throw new AssertionError("Timeout: "+what);
    }
    void emit(View v,int action,float x,float y,long down,long now){
        MotionEvent e=MotionEvent.obtain(down,now,action,x,y,0);
        v.dispatchTouchEvent(e);e.recycle();
    }
    void swipe(View v){
        long t=SystemClock.uptimeMillis()-210;float x=v.getWidth()*.5f,y=v.getHeight()*.65f;
        emit(v,0,x,y,t,t);emit(v,2,x,y-a.dp(55),t,t+105);emit(v,1,x,y-a.dp(120),t,t+210);
    }
    void doubleTap(View v){
        long t=SystemClock.uptimeMillis()-220;float x=v.getWidth()*.5f,y=v.getHeight()*.46f;
        emit(v,0,x,y,t,t);emit(v,1,x,y,t,t+30);
        emit(v,0,x,y,t+135,t+135);emit(v,1,x,y,t+135,t+184);
    }
    View find(View root,Class<?> cl){
        if(cl.isInstance(root))return root;
        if(root instanceof ViewGroup){
            ViewGroup g=(ViewGroup)root;
            for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),cl);if(r!=null)return r;}
        }
        return null;
    }
    void shot(Activity target,String name)throws Exception{
        SystemClock.sleep(2400);
        Bitmap bit=Bitmap.createBitmap(target.getWindow().getDecorView().getWidth(),target.getWindow().getDecorView().getHeight(),Bitmap.Config.ARGB_8888);
        CountDownLatch latch=new CountDownLatch(1);AtomicInteger result=new AtomicInteger(-1);
        runOnMainSync(()->PixelCopy.request(target.getWindow(),bit,n->{result.set(n);latch.countDown();},new Handler(Looper.getMainLooper())));
        if(latch.await(25,TimeUnit.SECONDS)&&result.get()==PixelCopy.SUCCESS){
            try(FileOutputStream f=new FileOutputStream(new File(a.getExternalFilesDir(null),name+".png"))){
                bit.compress(Bitmap.CompressFormat.PNG,100,f);
            }
            progress(name+" screenshot");
        }else progress("PixelCopy skipped "+result.get());
    }
    @Override public void onStart(){
        Bundle report=new Bundle();
        try{
            Intent i=Intent.makeMainActivity(new ComponentName(getTargetContext(),MainActivity.class));
            a=(MainActivity)startActivitySync(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            until(()->a.resumed&&a.loaded&&a.home.getWidth()>0,"Home and Android apps loaded");
            until(()->a.handle.isShown(),"Bottom bar visible");
            shot(a,"Home");
            runOnMainSync(()->a.open("settings"));
            until(()->a.current.equals("settings")&&a.page.getWidth()>0,"Settings visible");
            shot(a,"Settings");
            runOnMainSync(()->swipe(a.handle));
            until(()->a.current.isEmpty()&&a.home.isShown(),"Swipe bar to home");
            ActivityMonitor m=addMonitor(LockActivity.class.getName(),null,false);
            runOnMainSync(()->doubleTap(a.home));
            Activity lock=waitForMonitorWithTimeout(m,75000);
            removeMonitor(m);
            if(lock==null)throw new AssertionError("No lock screen");
            until(()->lock.getWindow().getDecorView().getWidth()>0,"Double-tap lock");
            shot(lock,"Lock");
            runOnMainSync(()->swipe(find(lock.getWindow().getDecorView(),LockFace.class)));
            until(()->a.resumed&&a.current.isEmpty(),"Swipe lock to home");
            runOnMainSync(()->a.handle.performLongClick());
            until(()->a.current.equals("history"),"Bar long press opens history");
            runOnMainSync(()->a.showHome());
            runOnMainSync(()->swipe(a.home));
            until(()->a.current.equals("drawer")&&a.results.getChildCount()>0,"App drawer");
            runOnMainSync(()->a.onBackPressed());
            until(()->a.current.isEmpty(),"Drawer back");
            runOnMainSync(()->a.open("calc"));
            runOnMainSync(()->a.onNewIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)));
            until(()->a.current.isEmpty()&&a.home.isShown(),"HOME closes internal pages");
            report.putString("result","PASS");
            finish(Activity.RESULT_OK,report);
        }catch(Throwable ex){
            report.putString("result",android.util.Log.getStackTraceString(ex));
            finish(Activity.RESULT_CANCELED,report);
        }
    }
}
