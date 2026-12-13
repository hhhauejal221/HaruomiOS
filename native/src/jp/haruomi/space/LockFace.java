package jp.haruomi.space;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** Clock artwork for a manual preview or the screen-off task. */
final class LockFace extends View {
    private static final int BASE=0xff09090b, WHITE=0xfffafafa;
    private static final String[] DAYS={"日","月","火","水","木","金","土"};
    private static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final LockActivity owner;
    private final SharedPreferences settings;
    private final LockDesign design;
    private final LockWidgets widgets;
    private final boolean preview,buttons,vibrate,motion;
    private final HashMap<Character,int[]> font=new HashMap<>();
    private final RectF unlock=new RectF(),clockButton=new RectF(),cameraButton=new RectF();
    private final ColorMatrixColorFilter silver;
    private final RectF imageBox=new RectF();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Bitmap eclipse,wall;
    private final int wallID;
    private float density,w,h,startX,startY,baseLift,speed;
    private boolean committed;
    private View backdrop,controlLayer;
    private final LiquidGlass glass=new LiquidGlass();
    private final GlassMotion reflection=new GlassMotion();
    private final RectF glassCrop=new RectF();
    private float controlY,controlRadius;
    private final android.view.animation.PathInterpolator settle=
        new android.view.animation.PathInterpolator(.2f,.72f,.18f,1f);
    private int pressed;
    private String charge="";
    private List<String> notices=Collections.emptyList();
    private String noticeHint="";
    private final android.text.TextPaint caption=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF chip=new RectF();
    private boolean live;
    private int shownMinute=-1;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(!live)return;
            long time=System.currentTimeMillis();
            int minute=(int)(time/60000);
            if(shownMinute!=minute){
                shownMinute=minute;
                if(!preview)Weather.refresh(settings,false);
                try{
                    int n=getContext().getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                    charge=n>=0&&n<=100?n+"%":"";
                }catch(RuntimeException ignored){}
            }
            invalidate();int period=design.style==LockDesign.BLACK&&!preview?60000:1000;
            handler.postDelayed(this,period-(time%period)+10);
        }
    };
    static LockDesign readDesign(SharedPreferences prefs){
        return new LockDesign(prefs.getInt("faceStyle",0),prefs.getInt("clockScale",100),
            prefs.getBoolean("dots",true),prefs.getInt("clockAccent",0),prefs.getInt("clockZone",0),
            prefs.getString("clockWidgets",""));
    }
    LockFace(LockActivity a,SharedPreferences pref){this(a,pref,readDesign(pref));}
    LockFace(android.app.Activity a,SharedPreferences pref,LockDesign draft){
        super(a);owner=a instanceof LockActivity?(LockActivity)a:null;settings=pref;
        preview=owner==null;design=draft;widgets=new LockWidgets(pref,design);
        wallID=pref.getInt("clockWall",-1);
        buttons=pref.getBoolean("shortcuts",true);
        vibrate=pref.getBoolean("vibrate",true);motion=PageMotion.enabled(a);
        ColorMatrix m=new ColorMatrix();m.setSaturation(0);
        m.postConcat(new ColorMatrix(new float[]{1.44f,0,0,0,-4,0,1.44f,0,0,-4,0,0,1.44f,0,-4,0,0,0,1,0}));
        silver=new ColorMatrixColorFilter(m);
        setBackgroundColor(BASE);setClickable(!preview);setFocusable(!preview);
        setContentDescription(preview?"ロック画面のプレビュー":"HaruomiOS ロック画面。上にスワイプしてホームへ");
        try(BufferedReader in=new BufferedReader(new InputStreamReader(getResources().getAssets().open("glyphs.json")))){
            JSONObject chars=new JSONObject(in.readLine());
            Iterator<String> keys=chars.keys();
            while(keys.hasNext()){
                String k=keys.next();JSONArray rows=chars.getJSONArray(k);int[] glyph=new int[rows.length()];
                for(int j=0;j<glyph.length;j++)glyph[j]=rows.getInt(j);
                font.put(k.charAt(0),glyph);
            }
        }catch(Exception ignored){}
        Bitmap base=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
        base.eraseColor(BASE);glass.source(base,null);
        if(Wallpapers.builtIn(wallID)){
            new Thread(()->{
                Bitmap background=Wallpapers.load(a,wallID,"square.webp",preview?3:1);
                Bitmap texture=LiquidGlass.texture(background);
                handler.post(()->{
                    if(a.isDestroyed()||background==null)return;
                    wall=background;glass.source(texture,Wallpapers.filter(wallID));
                    if(backdrop!=null){backdrop.invalidate();syncControls();}else invalidate();
                });
            },"LockWallpaper").start();
        }
        if(preview||design.style<LockDesign.BLACK){
            int display=Math.max(getResources().getDisplayMetrics().widthPixels,getResources().getDisplayMetrics().heightPixels);
            new Thread(()->{
                try(InputStream in=a.getAssets().open("eclipse.webp")){
                    BitmapFactory.Options opt=new BitmapFactory.Options();if(preview||display<=1200)opt.inSampleSize=2;
                    Bitmap bitmap=BitmapFactory.decodeStream(in,null,opt);
                    if(bitmap!=null)bitmap.prepareToDraw();
                    handler.post(()->{if(!a.isDestroyed()){eclipse=bitmap;invalidate();}});
                }catch(Exception ignored){}
            },"Eclipse").start();
        }
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(preview){live=true;shownMinute=-1;tick.run();}
    }
    @Override protected void onDetachedFromWindow(){
        live=false;handler.removeCallbacks(tick);super.onDetachedFromWindow();
    }
    void start(){widgets.reset();Weather.start(this,settings);LockNotifications.attach(this);live=true;shownMinute=-1;handler.removeCallbacks(tick);tick.run();}
    void stop(){Weather.stop(this);LockNotifications.detach(this);live=false;handler.removeCallbacks(tick);}
    void noticeStatus(String hint){
        notices=Collections.emptyList();noticeHint=hint;
        setContentDescription("HaruomiOS ロック画面。"+hint+"。上にスワイプして戻る");
        invalidate();
    }
    void setNotices(List<String> lines){
        notices=lines;noticeHint="";
        String desc="HaruomiOS ロック画面。上にスワイプして戻る";
        if(!lines.isEmpty())desc+="。"+android.text.TextUtils.join("、",lines.subList(0,Math.min(3,lines.size())));
        setContentDescription(desc);invalidate();
    }
    // Return the remaining lower boundary for the artwork.
    private float notificationArea(Canvas canvas,float space,float bottom){
        boolean hint=!noticeHint.isEmpty();
        if((notices.isEmpty()&&!hint)||space<dp(92))return bottom;
        int rows=hint?1:Math.min(notices.size(),space>dp(460)?3:space>dp(280)?2:1);
        float row=Math.min(dp(49),Math.max(dp(32),h*.065f));
        float width=Math.min(w*.87f,dp(422)),left=(w-width)/2;
        float first=bottom-row*rows;
        caption.setTextSize(Math.min(dp(15),row*.4f));caption.setTypeface(MEDIUM);
        caption.setTextAlign(Paint.Align.LEFT);caption.setColor(WHITE);
        for(int j=0;j<rows;j++){
            float y=first+row*(j+.5f);
            chip.set(left,y-row*.44f,left+width,y+row*.44f);
            color(0xd1242429);canvas.drawRoundRect(chip,row*.42f,row*.42f,p);
            pen(0x58ffffff,Math.max(1,dp(.8f)));canvas.drawRoundRect(chip,row*.42f,row*.42f,p);
            color(hint?0xffa1a1a8:design.tint());canvas.drawCircle(left+row*.48f,y,row*.084f,p);
            String extra=(j==rows-1&&notices.size()>rows)?"  ＋"+(notices.size()-rows):"";
            float usable=width-row*1.25f-caption.measureText(extra);
            String label=android.text.TextUtils.ellipsize(hint?noticeHint:notices.get(j),caption,Math.max(0,usable),android.text.TextUtils.TruncateAt.MIDDLE).toString();
            canvas.drawText(label+extra,left+row*.84f,y-(caption.ascent()+caption.descent())*.5f,caption);
        }
        return first-dp(5);
    }
    // Keep the wallpaper opaque and stationary. Only the foreground render node
    // moves, so dragging never has to redraw the sphere or query the widgets.
    View surface(){
        android.widget.FrameLayout layers=new android.widget.FrameLayout(getContext());
        backdrop=new View(getContext()){
            @Override protected void onDraw(Canvas canvas){drawWallpaper(canvas);}
        };
        backdrop.setBackgroundColor(BASE);
        setBackground(null);
        // Only the small lenses need new samples while swiping. Keep the clock cached.
        controlLayer=new View(getContext()){
            @Override protected void onDraw(Canvas canvas){
                if(controlRadius<=0)return;
                float scale=LockFace.this.getScaleX();
                float dx=LockFace.this.getPivotX()*(1-scale)+LockFace.this.getPaddingLeft()*scale;
                float dy=LockFace.this.getTranslationY()+LockFace.this.getPivotY()*(1-scale)+LockFace.this.getPaddingTop()*scale;
                canvas.save();canvas.translate(dx,dy);canvas.scale(scale,scale);
                drawControls(canvas,scale,dx,dy);canvas.restore();
            }
        };
        controlLayer.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        layers.addView(backdrop,-1,-1);layers.addView(this,-1,-1);layers.addView(controlLayer,-1,-1);
        animate().setUpdateListener(v->syncControls());
        return layers;
    }
    private void syncControls(){
        if(controlLayer!=null){controlLayer.setAlpha(getAlpha());controlLayer.invalidate();}
    }
    private void drawControls(Canvas c,float scale,float dx,float dy){
        float left=0,top=0;
        if(wall!=null){
            float s=Math.max(getWidth()/(float)wall.getWidth(),getHeight()/(float)wall.getHeight());
            left=(getWidth()-wall.getWidth()*s)/2;top=(getHeight()-wall.getHeight()*s)/2;
        }
        glassCrop.set((left-dx)/scale,(top-dy)/scale,(getWidth()-left-dx)/scale,(getHeight()-top-dy)/scale);
        reflection.y=GlassMotion.unit(-getTranslationY()/Math.max(1,dp(80)));
        reflection.x=reflection.y*.62f;
        glass.begin(glassCrop,w,h,density,settings.getInt("glass",70),reflection);
        controls(c,controlY,controlRadius);
    }
    private void rest(){
        setTranslationY(0);setScaleX(1);setScaleY(1);setAlpha(1);syncControls();
    }
    void reset(){
        committed=false;pressed=0;speed=0;animate().cancel();invalidate();
        if(!motion||!isAttachedToWindow()||getTranslationY()==0){rest();return;}
        animate().translationY(0).scaleX(1).scaleY(1).alpha(1)
            .setDuration(215).setInterpolator(settle).start();
    }
    void interrupt(){
        animate().cancel();committed=false;pressed=0;speed=0;rest();invalidate();
    }
    private void follow(float up){
        if(!motion)return;
        float distance=UnlockMotion.travel(h,density);
        float lift=UnlockMotion.lift(up,distance);
        float fraction=lift/Math.max(1,distance);
        setTranslationY(-lift);setScaleX(1-.042f*fraction);setScaleY(getScaleX());
        setAlpha(1-.34f*fraction);syncControls();
    }
    void depart(Runnable finish){
        committed=true;pressed=0;animate().cancel();
        if(!motion||!PageMotion.enabled(getContext())||!isAttachedToWindow()||!isShown()||h<1){
            finish.run();return;
        }
        float distance=UnlockMotion.travel(h,density),lift=Math.max(0,-getTranslationY());
        // Continue from the last frame, including a partially completed swipe.
        float end=Math.max(distance*.56f,lift+(distance-lift)*.62f);
        animate().translationY(-end).scaleX(.95f).scaleY(.95f).alpha(.61f)
            .setDuration(UnlockMotion.finishMs(lift,distance,speed))
            .setInterpolator(new android.view.animation.PathInterpolator(.17f,.35f,.42f,.91f))
            .withEndAction(finish).start();
    }
    private float dp(float n){return n*density;}
    private void color(int value){
        p.setStyle(Paint.Style.FILL);p.setColor(value);p.setColorFilter(null);p.setShader(null);
    }
    private void pen(int value,float stroke){
        color(value);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);
    }
    private void text(Canvas c,String s,float cx,float cy,float height,int col,Typeface font){
        color(col);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(height);p.setTypeface(font);
        c.drawText(s,cx,cy-(p.ascent()+p.descent())*.5f,p);
    }
    private void dots(Canvas c,String txt,float cx,float top,float width,boolean logo){
        float units=-1.8f;
        for(int i=0;i<txt.length();i++)units+=(logo?5:txt.charAt(i)==':'?2:8)+1.8f;
        float step=width/units,x=cx-width/2;
        for(int i=0;i<txt.length();i++){
            char ch=txt.charAt(i);
            int cols=logo?5:ch==':'?2:8;
            int[] glyph=font.get(ch);
            color(ch==':'?design.tint():WHITE);
            if(glyph!=null)for(int y=0;y<glyph.length;y++)for(int j=0;j<cols;j++){
                if((glyph[y]&(1<<(cols-1-j)))!=0)c.drawCircle(x+(j+.5f)*step,top+(y+.5f)*step,step*.402f,p);
            }
            x+=step*(cols+1.8f);
        }
    }
    private void digits(Canvas c,String value,float cx,float top,float width){
        if(design.dots&&!font.isEmpty()){dots(c,value,cx,top,width,false);return;}
        p.setTextSize(120);p.setTypeface(MEDIUM);
        float size=120*width/p.measureText(value);
        text(c,value,cx,top+(value.length()==2?.365f:.158f)*width,size,WHITE,MEDIUM);
    }
    private void brand(Canvas c){
        float y=Math.max(dp(28),h*.055f);
        float margin=Math.max(w*.042f,dp(19));
        float size=Math.min(w*.27f,dp(106));
        color(design.tint());c.drawCircle(margin,y,dp(3.6f),p);
        dots(c,"HARUOMI OS",margin+dp(12)+size*.5f,y-size*.061f,size,true);
        if(!design.widgets.contains(LockDesign.BATTERY))text(c,charge,w-margin-dp(20),y,dp(13),WHITE,MEDIUM);
        float x=w*.5f;
        pen(0xffefefef,dp(1.9f));c.drawArc(new RectF(x-dp(5.5f),y-dp(11),x+dp(5.5f),y),180,180,false,p);
        c.drawLine(x-dp(5.5f),y-dp(5),x-dp(5.5f),y,p);c.drawLine(x+dp(5.5f),y-dp(5),x+dp(5.5f),y,p);
        color(WHITE);c.drawRoundRect(x-dp(8),y-dp(2.5f),x+dp(8),y+dp(10),dp(3),dp(3),p);
        color(BASE);c.drawCircle(x,y+dp(3.5f),dp(1.65f),p);
    }
    private void sphere(Canvas c,float cx,float cy,float radius,int sec){
        if(eclipse!=null){
            float b=radius*1.114f;imageBox.set(cx-b,cy-b,cx+b,cy+b);
            color(WHITE);p.setColorFilter(design.style==LockDesign.SILVER?silver:null);c.drawBitmap(eclipse,null,imageBox,p);
        }
        c.save();c.translate(cx,cy);
        float dot=radius*.023f;
        for(int j=0;j<60;j++){
            boolean major=j%5==0;
            pen(j==sec?design.tint():major?0xbbececf0:0x66c7c7ce,Math.max(dp(1),radius*(major?.011f:.006f)));
            c.drawLine(0,-radius,0,-radius*(major?.942f:.98f),p);
            if(j==sec){
                color(design.tint());c.drawCircle(0,-radius*1.055f,dot,p);
            }
            c.rotate(6f);
        }
        c.restore();
    }
    private void analog(Canvas c,float x,float y,float radius,Calendar now){
        c.save();c.translate(x,y);
        color(0xa017171a);c.drawCircle(0,0,radius,p);
        pen(0x50ffffff,Math.max(1,radius*.007f));c.drawCircle(0,0,radius,p);
        for(int j=0;j<60;j++){
            boolean hour=j%5==0;
            pen(hour?WHITE:0x77ffffff,radius*(hour?.024f:.009f));
            c.drawLine(0,-radius*.927f,0,-radius*(hour?.84f:.90f),p);
            c.rotate(6);
        }
        float second=now.get(Calendar.SECOND),minute=now.get(Calendar.MINUTE)+second/60f;
        for(int j=0;j<3;j++){
            c.save();
            c.rotate(j==0?30*now.get(Calendar.HOUR)+minute*.5f:j==1?minute*6:second*6);
            pen(j==2?design.tint():WHITE,radius*(j==0?.073f:j==1?.043f:.014f));
            c.drawLine(0,j==2?radius*.14f:0,0,-radius*(j==0?.48f:j==1?.74f:.84f),p);
            c.restore();
        }
        color(design.tint());c.drawCircle(0,0,radius*.055f,p);
        color(BASE);c.drawCircle(0,0,radius*.023f,p);c.restore();
    }
    private void capsule(Canvas c,RectF b,boolean active){
        float r=b.height()*.5f;
        glass.draw(c,b,r,false);
        if(active){color(0x49ffffff);c.drawRoundRect(b,r,r,p);}
    }
    private void controls(Canvas c,float y,float side){
        float x=Math.max(w*.079f,side*1.8f);
        float pillW=Math.min(dp(218),buttons?Math.min(w*.52f,w-2*(x+side+dp(8))):w*.7f);
        unlock.set((w-pillW)*.5f,y-side,(w+pillW)*.5f,y+side);
        capsule(c,unlock,pressed==1);
        float fs=Math.min(Math.min(side*.55f,pillW/9.4f),dp(16));
        float middle=w/2+fs*.92f;
        text(c,"上にスワイプ",middle,y,fs,WHITE,MEDIUM);
        float arrow=middle-3.9f*fs;
        pen(design.tint(),Math.max(1.8f,side*.10f));
        c.drawLine(arrow-fs*.38f,y+fs*.14f,arrow,y-fs*.23f,p);
        c.drawLine(arrow,y-fs*.23f,arrow+fs*.38f,y+fs*.14f,p);
        if(buttons){
            clockButton.set(x-side,y-side,x+side,y+side);
            cameraButton.set(w-x-side,y-side,w-x+side,y+side);
            capsule(c,clockButton,pressed==2);capsule(c,cameraButton,pressed==3);
            pen(WHITE,side*.08f);c.drawCircle(x,y,side*.397f,p);
            c.drawLine(x,y,x,y-side*.26f,p);c.drawLine(x,y,x+side*.195f,y+side*.09f,p);
            float xc=w-x;
            pen(WHITE,side*.074f);
            c.drawRoundRect(xc-side*.46f,y-side*.296f,xc+side*.46f,y+side*.343f,side*.12f,side*.12f,p);
            c.drawCircle(xc,y+side*.02f,side*.17f,p);
            c.drawLine(xc-side*.147f,y-side*.398f,xc+side*.147f,y-side*.398f,p);
        }
    }
    private void drawWallpaper(Canvas c){
        if(design.style==LockDesign.BLACK)c.drawColor(Color.BLACK);
        if(wall!=null){
            float s=Math.max(getWidth()/(float)wall.getWidth(),getHeight()/(float)wall.getHeight());
            float left=(getWidth()-wall.getWidth()*s)/2,top=(getHeight()-wall.getHeight()*s)/2;
            color(WHITE);p.setColorFilter(Wallpapers.filter(wallID));
            imageBox.set(left,top,getWidth()-left,getHeight()-top);
            c.drawBitmap(wall,null,imageBox,p);p.setColorFilter(null);c.drawColor(0x73000000);
        }
    }
    @Override protected void onDraw(Canvas c){
        android.util.DisplayMetrics display=getResources().getDisplayMetrics();
        density=display.density;
        if(preview)density*=Math.min(getWidth()/(float)display.widthPixels,getHeight()/(float)display.heightPixels);
        if(preview)drawWallpaper(c);
        w=getWidth()-getPaddingLeft()-getPaddingRight();h=getHeight()-getPaddingTop()-getPaddingBottom();
        if(w<1||h<1)return;
        c.save();c.translate(getPaddingLeft(),getPaddingTop());
        Calendar now=Calendar.getInstance();
        String hh=String.format(Locale.US,"%02d",now.get(Calendar.HOUR_OF_DAY)), mm=String.format(Locale.US,"%02d",now.get(Calendar.MINUTE));
        String date=(now.get(Calendar.MONTH)+1)+"月"+now.get(Calendar.DAY_OF_MONTH)+"日   "+DAYS[now.get(Calendar.DAY_OF_WEEK)-1]+"曜日";
        brand(c);
        float r=Math.min(dp(30),Math.min(h*.069f,w*.069f));
        float barY=h-Math.max(h*.122f,dp(32)+r);
        float top=Math.max(h*.124f,dp(49)),bottom=barY-r-Math.min(dp(23),h*.03f);
        if(Weather.enabled(settings)&&!design.widgets.contains(LockDesign.WEATHER)){
            float y=Math.max(dp(28),h*.055f)+Math.max(dp(33),h*.044f);
            float f=Math.min(dp(19),Math.min(w*.042f,h*.039f));
            Weather.draw(c,settings,w*.5f,y,w*.6f,f);
            text(c,"Open-Meteo",w*.5f,y+f*1.04f,Math.min(f*.68f,dp(11)),0xccffffff,MEDIUM);
            top=Math.max(top,y+f*1.9f);
        }
        bottom=notificationArea(c,bottom-top,bottom);
        bottom=widgets.draw(c,getContext(),now,charge,w,top,bottom,density);
        float available=Math.max(1,bottom-top),center=(top+bottom)*.5f;
        float fs=Math.min(available*.11f,Math.min(dp(22),Math.min(h*.034f,w*.043f)));
        if(design.style==LockDesign.ANALOG&&available>=dp(92)){
            float limit=Math.min(w*.425f,(available-fs*2.2f)*.48f);
            float radius=design.scaled(limit*.78f,limit);
            analog(c,w*.5f,center-fs,radius,now);
            text(c,date,w*.5f,center+radius+fs*.42f,fs,WHITE,MEDIUM);
        }else if(design.style==LockDesign.BLACK||available<dp(127)){
            float width=design.scaled(Math.min(w*.74f,available*1.55f),Math.min(w*.925f,(available-fs*2.5f)*2.7f));
            digits(c,hh+":"+mm,w*.5f,center-width*.16f-fs*.9f,width);
            text(c,date,w*.5f,center+width*.16f+fs*.95f,fs,WHITE,MEDIUM);
        }else if(w/h>1.08f){
            float limit=Math.min(w*.402f,(available-fs*2.25f)/1.62f);
            float size=design.scaled(Math.min(w*.248f,limit*.82f),limit);
            float cx=w*.247f,cy=center+fs*.91f;
            float radius=Math.min(Math.min(w*.247f,available*.44f),(w*.421f-size*.5f)/1.114f);
            sphere(c,w*.691f,center,radius,now.get(Calendar.SECOND));
            text(c,date,cx,cy-size*.805f-fs*1.16f,fs,WHITE,MEDIUM);
            digits(c,hh,cx,cy-size*.798f,size);
            digits(c,mm,cx,cy+size*.064f,size);
        }else{
            float size=design.scaled(Math.min(w*.76f,available*.873f),Math.min(w*.926f,available*1.21f));
            float cy=top+fs*.78f;
            text(c,date,w*.5f,cy,fs,WHITE,MEDIUM);
            float origin=cy+fs*1.45f;
            digits(c,hh+":"+mm,w*.5f,origin,size);
            float space=bottom-origin-size*.324f;
            sphere(c,w*.5f,bottom-space*.5f,Math.min(w*.394f,space*.424f),now.get(Calendar.SECOND));
        }
        controlY=barY;controlRadius=r;
        if(controlLayer==null)drawControls(c,1,getPaddingLeft(),getPaddingTop());
        else syncControls();
        c.restore();
    }
    private int target(float x,float y){
        if(unlock.contains(x,y))return 1;
        if(buttons&&clockButton.contains(x,y))return 2;
        if(buttons&&cameraButton.contains(x,y))return 3;
        return 0;
    }
    @Override public boolean performClick(){
        if(preview||committed)return false;
        super.performClick();done(1);return true;
    }
    private void done(int hit){
        if(committed)return;
        committed=true;pressed=0;invalidate();
        if(vibrate)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        owner.leave(hit==2?"clock":hit==3?"camera":"home");
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(preview)return false;
        if(committed)return true;
        float x=e.getX()-getPaddingLeft(),y=e.getY()-getPaddingTop();
        // Local coordinates move with this view. Raw deltas stay stable as it lifts.
        float up=startY-e.getRawY(),dx=e.getRawX()-startX;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                animate().cancel();
                float limit=UnlockMotion.travel(h,density),lift=Math.max(0,-getTranslationY());
                baseLift=lift*limit/(.85f*Math.max(1,limit-lift));
                startX=e.getRawX();startY=e.getRawY();speed=0;
                pressed=target(x,y);invalidate();break;
            case MotionEvent.ACTION_MOVE:
                follow(baseLift+up);break;
            case MotionEvent.ACTION_UP:
                if(UnlockMotion.accepts(dx,up,h,density)){
                    speed=1000f*up/Math.max(1,e.getEventTime()-e.getDownTime())/density;
                    performClick();return true;
                }
                if(pressed>0&&target(x,y)==pressed&&Math.hypot(dx,up)<dp(20)){
                    if(pressed==1)performClick();else done(pressed);
                }else reset();break;
            case MotionEvent.ACTION_CANCEL:reset();break;
        }
        return true;
    }
}
