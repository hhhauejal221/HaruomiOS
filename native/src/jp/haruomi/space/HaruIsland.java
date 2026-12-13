package jp.haruomi.space;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import static jp.haruomi.space.MainActivity.*;

/** One small, content-sized surface. Only the foreground launcher reserves space for it. */
final class HaruIsland extends LinearLayout {
    private final MainActivity home;
    private final MusicSessions media;
    private final IslandDrag drag;
    private final LinearLayout header,copy,controls;
    private final ImageView cover;
    private final TextView name,artist,time;
    private final ImageButton prev,toggle,next,close;
    private final Levels levels;
    private final GradientDrawable capsule=new GradientDrawable();
    private boolean expanded,remote,hasMusic;
    private long previewUntil;
    private final Runnable dismiss=this::collapse;
    private final Runnable previewEnd=()->{previewUntil=0;update();};
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    HaruIsland(Context context,MainActivity a){this(context,a,a.media,null);}
    HaruIsland(Context context,MainActivity a,MusicSessions source,ExternalBar overlay){
        super(context);home=a;media=source;
        setOrientation(VERTICAL);setGravity(Gravity.CENTER);setVisibility(GONE);
        setPadding(dp(10),dp(2),dp(10),dp(2));setElevation(dp(3));
        capsule.setColor(0xff060607);capsule.setCornerRadius(dp(24));capsule.setStroke(dp(1),0xff38383c);
        setBackground(capsule);
        header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);header.setMinimumHeight(dp(44));
        addView(header,MATCH,WRAP);
        drag=new IslandDrag(this,a,overlay);header.setOnTouchListener(drag);
        cover=new ImageView(context);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable art=new GradientDrawable();art.setCornerRadius(dp(8));art.setColor(0xff2b2b2e);
        cover.setBackground(art);cover.setClipToOutline(true);header.addView(cover,dp(28),dp(28));
        copy=new LinearLayout(context);copy.setOrientation(VERTICAL);
        copy.setPadding(dp(10),0,dp(10),0);
        name=label(14,WHITE);name.setTypeface(Typeface.DEFAULT_BOLD);
        artist=label(13,0xffbfbfc4);copy.addView(name);copy.addView(artist);
        header.addView(copy,new LayoutParams(WRAP,WRAP,1));
        levels=new Levels(context);header.addView(levels,dp(24),dp(28));
        close=button(header,"close","折りたたむ",()->collapse());
        header.setOnClickListener(v->{
            if(!expanded){expand();return;}
            collapse();
            if(remote)media.open();
            else if(hasMusic)home.open("music");
            else if(home!=null&&home.timerEnd!=0){home.tab=0;home.open("clock");}
        });
        controls=new LinearLayout(context);controls.setGravity(Gravity.CENTER);
        prev=button(controls,"prev","前の曲",()->command("prev"));
        toggle=button(controls,"play","再生",()->command("play"));
        next=button(controls,"next","次の曲",()->command("next"));
        addView(controls,MATCH,dp(54));
        time=label(15,0xffffa493);time.setGravity(Gravity.CENTER);time.setTypeface(Typeface.MONOSPACE);
        time.setOnClickListener(v->{collapse();if(home!=null&&home.timerEnd!=0){home.tab=0;home.open("clock");}});
        addView(time,MATCH,dp(46));
    }
    private TextView label(int size,int color){
        TextView t=new TextView(getContext());t.setTextColor(color);t.setTextSize(size);
        t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    private ImageButton button(LinearLayout row,String key,String label,Runnable run){
        ImageButton b=new ImageButton(getContext());b.setContentDescription(label);
        b.setImageResource(ControlPanel.icon(getContext(),key));b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setColorFilter("play".equals(key)?0xffff6459:Color.WHITE);
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setOnClickListener(v->run.run());
        row.addView(b,dp(row==header?46:70),dp(48));return b;
    }
    private void command(String key){
        if(remote)media.command(key);else if(home!=null)home.open(key);
        if(expanded)resetDismiss();
    }
    private void resetDismiss(){removeCallbacks(dismiss);postDelayed(dismiss,8500);}
    private void expand(){
        expanded=true;update();resetDismiss();
        if(PageMotion.enabled(getContext())){
            animate().cancel();setPivotY(getY()>getResources().getDisplayMetrics().heightPixels*.5f?getHeight():0);setScaleX(.82f);setScaleY(.58f);setAlpha(.8f);
            animate().scaleX(1).scaleY(1).alpha(1).setDuration(240).setInterpolator(new DecelerateInterpolator(2)).start();
        }
    }
    boolean collapse(){
        if(!expanded)return false;
        expanded=false;removeCallbacks(dismiss);animate().cancel();setScaleX(1);setScaleY(1);setAlpha(1);
        update();return true;
    }
    void resetPosition(){drag.reset();preview();}
    void moved(){
        if(expanded)resetDismiss();
        if(previewUntil>0)preview();
    }
    void preview(){
        previewUntil=SystemClock.elapsedRealtime()+12000;
        removeCallbacks(previewEnd);postDelayed(previewEnd,12000);update();
    }
    @Override protected void onDetachedFromWindow(){
        drag.cancel();removeCallbacks(dismiss);removeCallbacks(previewEnd);previewUntil=0;super.onDetachedFromWindow();
    }
    private void availability(ImageButton b,String key){
        boolean ok=!remote||media.can(key);
        b.setEnabled(ok);b.setAlpha(ok?1f:.32f);
    }
    private String last="";
    private Bitmap lastArt;
    void update(){
        remote=home==null?media.active():home.remoteMusic();
        boolean local=home!=null&&home.mp!=null&&home.prepared;
        hasMusic=remote||local;
        boolean timer=home!=null&&home.timerEnd!=0;
        boolean demo=home!=null&&!hasMusic&&!timer&&previewUntil>SystemClock.elapsedRealtime();
        boolean visible=(hasMusic||timer||demo)&&(home==null||home.resumed&&home.flag("island",true)
            &&!home.keyboardUp&&home.barEditor==null&&!"lockEdit".equals(home.current)&&!LockActivity.visible);
        if(home!=null)home.islandSpace(visible);
        if(!visible){
            if(getVisibility()!=GONE){
                drag.cancel();setVisibility(GONE);expanded=false;removeCallbacks(dismiss);last="";lastArt=null;
                name.setText("");artist.setText("");header.setContentDescription(null);cover.setImageDrawable(null);
                animate().cancel();setScaleX(1);setScaleY(1);setAlpha(1);
            }
            return;
        }
        boolean playing=remote?media.playing:local&&home.playing();
        String countdown=timer?home.duration(home.timerLeft):"";
        String title=remote?media.title:local?home.songName():timer?countdown:"Haru Island";
        String by=remote?(media.artist.isEmpty()?media.app:media.artist+"  ·  "+media.app)
            :local?"HaruomiOS":timer?"タイマー":"プレビュー";
        Bitmap art=remote?media.artwork:null;
        String key=title+"\n"+by+"\n"+countdown+expanded+playing+remote+getResources().getConfiguration().screenWidthDp;
        if(remote&&expanded){availability(prev,"prev");availability(next,"next");availability(toggle,"play");}
        if(last.equals(key)&&art==lastArt){drag.sync();return;}
        last=key;lastArt=art;setVisibility(VISIBLE);
        int wide=Math.min(dp(354),getResources().getDisplayMetrics().widthPixels-dp(24));
        setMinimumWidth(expanded?wide:0);
        name.setMaxWidth(expanded?Math.max(dp(80),wide-dp(145)):dp(162));
        name.setText(title);artist.setText(by);artist.setVisibility(expanded?VISIBLE:GONE);
        header.setContentDescription((expanded?"開く":"Haru Island を展開")+"、"+title+"、"+by+"。ドラッグで位置を変更");
        header.setPadding(0,expanded?dp(5):0,0,0);
        close.setVisibility(expanded?VISIBLE:GONE);levels.setVisibility(expanded?GONE:VISIBLE);
        levels.active=playing;levels.invalidate();
        int size=dp(expanded?44:28);
        if(cover.getLayoutParams().width!=size)cover.setLayoutParams(new LayoutParams(size,size));
        if(art!=null&&!art.isRecycled()){
            cover.setPadding(0,0,0,0);cover.clearColorFilter();cover.setImageBitmap(art);
        }else{
            int pad=dp(expanded?10:5);cover.setPadding(pad,pad,pad,pad);
            cover.setImageResource(ControlPanel.icon(getContext(),hasMusic?"sound":timer?"alarm":"controls"));
            cover.setColorFilter(WHITE);
        }
        controls.setVisibility(expanded&&hasMusic?VISIBLE:GONE);
        if(expanded&&hasMusic){
            toggle.setImageResource(ControlPanel.icon(getContext(),playing?"pause":"play"));
            toggle.setContentDescription(playing?"一時停止":"再生");
            availability(prev,"prev");availability(next,"next");availability(toggle,"play");
        }
        time.setVisibility(expanded&&timer&&hasMusic?VISIBLE:GONE);
        time.setText("タイマー   "+countdown);drag.sync();
    }
    private static final class Levels extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean active;
        Levels(Context c){super(c);paint.setColor(0xffff554d);}
        @Override protected void onDraw(Canvas c){
            boolean moving=active&&PageMotion.enabled(getContext());
            float u=getWidth()/9f,cy=getHeight()*.5f;
            for(int i=0;i<4;i++){
                float h=active?(float)(cy*(.45+.28*Math.sin((moving?SystemClock.uptimeMillis()/145.:0)+i*1.8))):u*.65f;
                float x=(1+i*2)*u;c.drawRoundRect(x-u*.55f,cy-h,x+u*.55f,cy+h,u,u,paint);
            }
            if(moving)postInvalidateDelayed(65);
        }
    }
}
