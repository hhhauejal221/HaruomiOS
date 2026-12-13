package jp.haruomi.space;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.net.*;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** Shared icon-only sheet. Controls retain spoken labels and a long-press hint. */
final class ControlPanel extends FrameLayout {
    private final Context host;
    private final MainActivity home;
    private final Runnable close;
    private final AudioManager audio;
    private final LinearLayout card;
    private final int white=0xfffafafa,grey=0xff343437,red=0xffff4137;
    private SeekBar level;
    private ImageButton play,previous,next;
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    static int icon(Context c,String key){
        return c.getResources().getIdentifier("cc_"+key,"drawable",c.getPackageName());
    }
    static Dialog show(MainActivity a){
        Dialog d=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        Window w=d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(Color.TRANSPARENT);
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        d.setContentView(new ControlPanel(a,d::dismiss));
        d.setOnDismissListener(dialog->a.bars());
        d.show();
        w.setLayout(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT);
        return d;
    }
    ControlPanel(Context activity,Runnable dismiss){
        super(activity);host=activity;close=dismiss;
        home=activity instanceof MainActivity?(MainActivity)activity:null;
        audio=host.getSystemService(AudioManager.class);
        setBackgroundColor(0x72000000);
        setOnClickListener(v->close.run());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setPadding(dp(12),dp(12),dp(12),dp(12));
        if(Build.VERSION.SDK_INT>=30)setOnApplyWindowInsetsListener((v,w)->{
            Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(dp(12)+i.left,dp(12)+i.top,dp(12)+i.right,dp(12)+i.bottom);
            return w;
        });
        ScrollView scroll=new ScrollView(host){
            @Override protected void onMeasure(int width,int height){
                super.onMeasure(MeasureSpec.makeMeasureSpec(Math.min(dp(446),MeasureSpec.getSize(width)),MeasureSpec.EXACTLY),height);
            }
        };
        scroll.setVerticalScrollBarEnabled(false);scroll.setClipToOutline(true);
        scroll.setBackground(surface(0xf5323236,0xfc121214,34));
        addView(scroll,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        card=new LinearLayout(host);card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);card.setPadding(dp(14),dp(14),dp(14),dp(14));
        scroll.addView(card,-1,-2);
        LinearLayout row=line(72);
        boolean online=false;
        try{
            ConnectivityManager net=host.getSystemService(ConnectivityManager.class);
            NetworkCapabilities caps=net.getNetworkCapabilities(net.getActiveNetwork());
            online=caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        }catch(RuntimeException ignored){}
        key(row,"wifi","Wi-Fi・インターネット",online?white:grey,()->go(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
        key(row,"bluetooth","Bluetooth",grey,()->go(Settings.ACTION_BLUETOOTH_SETTINGS));
        key(row,"power","バッテリー",grey,()->go(Settings.ACTION_BATTERY_SAVER_SETTINGS));
        key(row,"close","閉じる",grey,close);
        row=line(68);
        key(row,"sun","端末の明るさ・画面",grey,()->go(Settings.ACTION_DISPLAY_SETTINGS));
        key(row,"sound","端末の音量",grey,()->go(Settings.Panel.ACTION_VOLUME));
        if(home!=null){
            key(row,"lock","ロック画面",grey,()->{close.run();home.controller.showLock();});
            key(row,"controls","HaruomiOS の設定",grey,()->{close.run();home.settings();});
        }else{
            key(row,"alarm","アラーム",grey,()->go(AlarmClock.ACTION_SHOW_ALARMS));
            key(row,"controls","端末の設定",grey,()->go(Settings.ACTION_SETTINGS));
        }
        row=line(62);
        previous=key(row,"prev","前の曲",grey,()->media("prev",KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        play=key(row,home==null?"toggle":"play","再生／一時停止",red,()->media("play",KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        next=key(row,"next","次の曲",grey,()->media("next",KeyEvent.KEYCODE_MEDIA_NEXT));
        if(host instanceof Activity)key(row,"plus","クイック設定に追加",grey,()->{close.run();ControlTile.offer((Activity)host);});
        else key(row,"home","ホームへ",grey,()->{
            try{host.startActivity(new Intent(host,MainActivity.class).setAction(ExternalBar.HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));close.run();}
            catch(RuntimeException denied){hint("端末のホーム操作を使ってください");}
        });
        if(audio!=null){
            row=line(58);
            key(row,"sound","メディア音量",grey,()->go(Settings.Panel.ACTION_VOLUME));
            level=slider(row,"メディア音量",audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                audio.getStreamVolume(AudioManager.STREAM_MUSIC),n->{
                try{audio.setStreamVolume(AudioManager.STREAM_MUSIC,n,0);}
                catch(RuntimeException denied){go(Settings.Panel.ACTION_VOLUME);}
            });
            level.setEnabled(!audio.isVolumeFixed());
        }
        if(home!=null){
            row=line(58);
            key(row,"sun","HaruomiOS の明るさ",grey,()->go(Settings.ACTION_DISPLAY_SETTINGS));
            float current=home.getWindow().getAttributes().screenBrightness;
            int base=Settings.System.getInt(host.getContentResolver(),Settings.System.SCREEN_BRIGHTNESS,170);
            SeekBar light=slider(row,"HaruomiOS の明るさ",100,current<0?base*100/255:Math.round(current*100),
                n->setLight(Math.max(8,n)/100f));
            key(row,"reset","端末の明るさに戻す",grey,()->{setLight(-1);light.setProgress(base*100/255);});
            row=line(56);
            key(row,"glass","ガラスアイコン切り替え",grey,()->{
                close.run();home.num("icons",home.opt("icons",0)==1?0:1);home.showHome();
            });
            key(row,"alarm","時計",grey,()->{close.run();home.open("clock");});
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
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();post(update);}
    @Override protected void onDetachedFromWindow(){removeCallbacks(update);super.onDetachedFromWindow();}
    private void transportState(ImageButton button,String action){
        boolean enabled=!home.remoteMusic()||home.media.can(action);
        button.setEnabled(enabled);button.setAlpha(enabled?1f:.32f);
    }
    private void sync(){
        if(level!=null&&!level.isPressed())level.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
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
    private GradientDrawable surface(int a,int b,float radius){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});
        g.setCornerRadius(dp(radius));g.setStroke(Math.max(1,dp(.8f)),0x33ffffff);return g;
    }
    private LinearLayout line(int height){
        LinearLayout row=new LinearLayout(host);row.setGravity(Gravity.CENTER);
        card.addView(row,-1,dp(height));return row;
    }
    private ImageButton key(LinearLayout row,String id,String label,int color,Runnable click){
        ImageButton button=new ImageButton(host);
        button.setImageResource(icon(host,id));button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(7),dp(7),dp(7),dp(7));button.setContentDescription(label);
        button.setColorFilter(color==white?0xff16161a:Color.WHITE);
        GradientDrawable background=surface(color,color==grey?0xff232327:color,32);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x46aaaaaa),background,null));
        button.setOnClickListener(v->click.run());
        button.setOnLongClickListener(v->{hint(v.getContentDescription().toString());return true;});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(button,lp);return button;
    }
    private SeekBar slider(LinearLayout row,String desc,int max,int initial,IntConsumer change){
        SeekBar bar=new SeekBar(host);bar.setContentDescription(desc);
        bar.setMax(max);bar.setProgress(initial);bar.setProgressTintList(ColorStateList.valueOf(white));
        bar.setThumbTintList(ColorStateList.valueOf(red));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar v,int n,boolean fromUser){if(fromUser)change.accept(n);}
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
        });
        row.addView(bar,new LinearLayout.LayoutParams(0,-1,3));return bar;
    }
}
