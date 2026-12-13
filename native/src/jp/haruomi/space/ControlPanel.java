package jp.haruomi.space;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.net.*;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;
import static jp.haruomi.space.ControlGlass.*;

/** Shared icon-only sheet. Controls retain spoken labels and a long-press hint. */
final class ControlPanel extends FrameLayout {
    private final Context host;
    private final MainActivity home;
    private final Runnable close;
    private final AudioManager audio;
    private final ControlGrid card;
    private final ScrollView scroll;
    private final ControlGlass material;
    static final class Key extends ImageButton {
        final int tone;
        Key(Context context,int tone){super(context);this.tone=tone;}
    }
    private SeekBar level;
    private ImageButton play,previous,next;
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    static int icon(Context c,String key){
        return c.getResources().getIdentifier("cc_"+key,"drawable",c.getPackageName());
    }
    static Dialog show(MainActivity a){
        int theme=a.getResources().getIdentifier("HaruControls","style",a.getPackageName());
        Dialog d=new Dialog(a,theme);
        Window w=d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(Color.TRANSPARENT);
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        ControlGlass.blur(w);
        d.setContentView(new ControlPanel(a,d::dismiss));
        d.setOnDismissListener(dialog->a.bars());
        d.show();
        w.setLayout(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT);
        MainActivity.applyBars(w,a.flag("full",true));
        return d;
    }
    ControlPanel(Context activity,Runnable dismiss){
        super(activity);host=activity;close=dismiss;
        home=activity instanceof MainActivity?(MainActivity)activity:null;
        audio=host.getSystemService(AudioManager.class);
        material=new ControlGlass(this,home);
        setWillNotDraw(false);setBackgroundColor(0x8303060d);
        setOnClickListener(v->close.run());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setPadding(dp(12),dp(12),dp(12),dp(12));
        if(Build.VERSION.SDK_INT>=30)setOnApplyWindowInsetsListener((v,w)->{
            Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(dp(12)+i.left,dp(12)+i.top,dp(12)+i.right,dp(12)+i.bottom);
            return w;
        });
        scroll=new ScrollView(host){
            @Override protected void onMeasure(int width,int height){
                super.onMeasure(MeasureSpec.makeMeasureSpec(ControlGeometry.width(MeasureSpec.getSize(width),getResources().getDisplayMetrics().density),MeasureSpec.EXACTLY),height);
            }
        };
        scroll.setVerticalScrollBarEnabled(false);scroll.setClipToOutline(true);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->invalidate());
        scroll.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View v,Outline outline){
                outline.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(36));
            }
        });
        addView(scroll,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        card=new ControlGrid(host);
        scroll.addView(card,-1,-2);
        LinearLayout row=line();
        boolean online=false;
        try{
            ConnectivityManager net=host.getSystemService(ConnectivityManager.class);
            NetworkCapabilities caps=net.getNetworkCapabilities(net.getActiveNetwork());
            online=caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        }catch(RuntimeException ignored){}
        key(row,"wifi","Wi-Fi・インターネット",online?ON:CLEAR,()->go(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
        key(row,"bluetooth","Bluetooth",CLEAR,()->go(Settings.ACTION_BLUETOOTH_SETTINGS));
        key(row,"power","バッテリー",CLEAR,()->go(Settings.ACTION_BATTERY_SAVER_SETTINGS));
        key(row,"close","閉じる",CLEAR,close);
        row=line();
        key(row,"sun","端末の明るさ・画面",CLEAR,()->go(Settings.ACTION_DISPLAY_SETTINGS));
        key(row,"sound","端末の音量",CLEAR,()->go(Settings.Panel.ACTION_VOLUME));
        if(home!=null){
            key(row,"lock","ロック画面",CLEAR,()->{close.run();home.controller.showLock();});
            key(row,"controls","HaruomiOS の設定",CLEAR,()->{close.run();home.settings();});
        }else{
            key(row,"alarm","アラーム",CLEAR,()->go(AlarmClock.ACTION_SHOW_ALARMS));
            key(row,"controls","端末の設定",CLEAR,()->go(Settings.ACTION_SETTINGS));
        }
        row=line();
        previous=key(row,"prev","前の曲",CLEAR,()->media("prev",KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        play=key(row,home==null?"toggle":"play","再生／一時停止",PLAY,()->media("play",KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        next=key(row,"next","次の曲",CLEAR,()->media("next",KeyEvent.KEYCODE_MEDIA_NEXT));
        if(host instanceof Activity)key(row,"plus","クイック設定に追加",CLEAR,()->{close.run();ControlTile.offer((Activity)host);});
        else key(row,"home","ホームへ",CLEAR,()->{
            try{host.startActivity(new Intent(host,MainActivity.class).setAction(ExternalBar.HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));close.run();}
            catch(RuntimeException denied){hint("端末のホーム操作を使ってください");}
        });
        if(audio!=null){
            row=line();
            key(row,"sound","音量パネルを開く",CLEAR,()->go(Settings.Panel.ACTION_VOLUME));
            level=slider(row,"メディア音量",audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                audio.getStreamVolume(AudioManager.STREAM_MUSIC),n->{
                try{audio.setStreamVolume(AudioManager.STREAM_MUSIC,n,0);}
                catch(RuntimeException denied){go(Settings.Panel.ACTION_VOLUME);}
            });
            level.setEnabled(!audio.isVolumeFixed());
        }
        if(home!=null){
            row=line();
            key(row,"sun","画面設定を開く",CLEAR,()->go(Settings.ACTION_DISPLAY_SETTINGS));
            float current=home.getWindow().getAttributes().screenBrightness;
            int base=Settings.System.getInt(host.getContentResolver(),Settings.System.SCREEN_BRIGHTNESS,170);
            SeekBar light=slider(row,"HaruomiOS の明るさ",100,current<0?base*100/255:Math.round(current*100),
                n->setLight(Math.max(8,n)/100f));
            key(row,"reset","端末の明るさに戻す",CLEAR,()->{setLight(-1);light.setProgress(base*100/255);});
            row=line();
            key(row,"glass","ガラスアイコン切り替え",home.opt("icons",1)==1?ON:CLEAR,()->{
                close.run();home.num("icons",home.opt("icons",1)==1?0:1);home.showHome();
            });
            key(row,"alarm","時計",CLEAR,()->{close.run();home.open("clock");});
        }
        sync();
    }
    private void setLight(float amount){
        home.brightness(amount);
        Window window=home.panel==null?null:home.panel.getWindow();
        if(window!=null){
            WindowManager.LayoutParams lp=window.getAttributes();
            lp.screenBrightness=amount;window.setAttributes(lp);
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){
            if(e.getAction()==KeyEvent.ACTION_UP&&!e.isCanceled())close.run();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private void go(String action){
        try{
            Intent i=new Intent(action);
            if(!(host instanceof Activity))i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            host.startActivity(i);close.run();
        }
        catch(RuntimeException unavailable){hint("この端末では開けません");}
    }
    private void media(String action,int code){
        if(home!=null){home.open(action);sync();return;}
        if(audio==null)return;
        try{
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
        }catch(RuntimeException unavailable){hint("再生中のアプリで操作してください");}
    }
    private final Runnable update=new Runnable(){
        @Override public void run(){sync();postDelayed(this,650);}
    };
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);material.draw(c,scroll,card);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        material.touch(event);
        boolean consumed=super.dispatchTouchEvent(event);
        invalidate();return consumed;
    }
    private void syncMotion(){
        if(material!=null)material.resume(isAttachedToWindow()&&isShown()&&hasWindowFocus()&&getWindowVisibility()==VISIBLE);
    }
    @Override public void onWindowFocusChanged(boolean yes){super.onWindowFocusChanged(yes);syncMotion();}
    @Override public void onVisibilityAggregated(boolean visible){super.onVisibilityAggregated(visible);syncMotion();}
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();syncMotion();post(update);
        if(PageMotion.enabled(host)){
            scroll.setAlpha(.35f);scroll.setTranslationY(dp(18));
            scroll.animate().alpha(1).translationY(0).setDuration(240)
                .setInterpolator(new android.view.animation.PathInterpolator(.18f,.82f,.24f,1))
                .setUpdateListener(animation->invalidate()).start();
        }
    }
    @Override protected void onDetachedFromWindow(){
        scroll.animate().cancel();scroll.animate().setUpdateListener(null);
        material.resume(false);removeCallbacks(update);super.onDetachedFromWindow();
    }
    private void transportState(ImageButton button,String action){
        boolean enabled=!home.remoteMusic()||home.media.can(action);
        button.setEnabled(enabled);button.setAlpha(enabled?1f:.32f);
    }
    private void sync(){
        if(level!=null&&!level.isPressed()){
            int now=audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            if(now!=level.getProgress())level.setProgress(now);
        }
        if(home!=null){
            transportState(previous,"prev");transportState(play,"play");transportState(next,"next");
            boolean active=home.musicPlaying();
            if(!Boolean.valueOf(active).equals(play.getTag())){
                play.setTag(active);play.setImageResource(icon(host,active?"pause":"play"));
                play.setContentDescription(active?"一時停止":"再生");
            }
        }
    }
    private void hint(String label){Toast.makeText(host,label,Toast.LENGTH_SHORT).show();}
    private LinearLayout line(){
        LinearLayout row=new LinearLayout(host);row.setGravity(Gravity.CENTER);
        card.addView(row,-1,-2);return row;
    }
    private ImageButton key(LinearLayout row,String id,String label,int tone,Runnable click){
        Key button=new Key(host,tone);
        button.setImageResource(icon(host,id));button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(6),dp(6),dp(6),dp(6));button.setContentDescription(label);
        button.setColorFilter(tone==ON?0xff141519:Color.WHITE);button.setBackground(null);
        button.setOnClickListener(v->click.run());
        button.setOnLongClickListener(v->{hint(v.getContentDescription().toString());return true;});
        button.setOnFocusChangeListener((v,on)->invalidate());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
        lp.setMargins(dp(5),dp(5),dp(5),dp(5));row.addView(button,lp);return button;
    }
    private SeekBar slider(LinearLayout row,String desc,int max,int initial,IntConsumer change){
        SeekBar bar=new SeekBar(host);bar.setContentDescription(desc);
        // Native range and accessibility handling, glass thumb and track drawn by the parent.
        bar.setMax(max);bar.setProgress(initial);
        bar.setBackground(null);bar.setThumb(null);bar.setProgressDrawable(null);
        bar.setPadding(dp(23),0,dp(23),0);bar.setOnFocusChangeListener((v,on)->invalidate());
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar v,int n,boolean fromUser){invalidate();if(fromUser)change.accept(n);}
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
        });
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,3);
        lp.setMargins(dp(5),0,dp(5),0);row.addView(bar,lp);return bar;
    }
}
