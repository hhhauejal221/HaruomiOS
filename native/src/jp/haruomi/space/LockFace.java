package jp.haruomi.space;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** No private widgets are drawn on the display facing the keyguard. */
final class LockFace extends View {
    private static final int BASE=0xff09090b, WHITE=0xfffafafa, RED=0xffff4137;
    private static final String[] DAYS={"日","月","火","水","木","金","土"};
    private static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final LockActivity owner;
    private final int style;
    private final boolean useDots,buttons,handle,vibrate,motion;
    private final HashMap<Character,int[]> font=new HashMap<>();
    private final RectF unlock=new RectF(),clockButton=new RectF(),cameraButton=new RectF();
    private final ColorMatrixColorFilter silver;
    private final RectF imageBox=new RectF();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Bitmap eclipse;
    private float density,w,h,startX,startY,drag,dy;
    private int pressed;
    private String charge="";
    private boolean live;
    private int shownMinute=-1;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(!live)return;
            long time=System.currentTimeMillis();
            int minute=(int)(time/60000);
            if(shownMinute!=minute){
                shownMinute=minute;
                try{
                    int n=getContext().getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                    charge=n>=0&&n<=100?n+"%":"";
                }catch(RuntimeException ignored){}
            }
            invalidate();int period=style==2?60000:1000;
            handler.postDelayed(this,period-(time%period)+10);
        }
    };
    LockFace(LockActivity a,SharedPreferences pref){
        super(a);owner=a;
        style=pref.getInt("faceStyle",0);
        useDots=pref.getBoolean("dots",true);buttons=pref.getBoolean("shortcuts",true);
        handle=pref.getBoolean("handle",true)&&pref.getBoolean("full",true);
        vibrate=pref.getBoolean("vibrate",true);motion=pref.getBoolean("motion",true);
        ColorMatrix m=new ColorMatrix();m.setSaturation(0);
        m.postConcat(new ColorMatrix(new float[]{1.44f,0,0,0,-4,0,1.44f,0,0,-4,0,0,1.44f,0,-4,0,0,0,1,0}));
        silver=new ColorMatrixColorFilter(m);
        setBackgroundColor(style==2?Color.BLACK:BASE);setClickable(true);setFocusable(true);
        setContentDescription("HaruomiOS ロック画面。上にスワイプしてホームへ");
        try(BufferedReader in=new BufferedReader(new InputStreamReader(getResources().getAssets().open("glyphs.json")))){
            JSONObject chars=new JSONObject(in.readLine());
            Iterator<String> keys=chars.keys();
            while(keys.hasNext()){
                String k=keys.next();JSONArray rows=chars.getJSONArray(k);int[] glyph=new int[rows.length()];
                for(int j=0;j<glyph.length;j++)glyph[j]=rows.getInt(j);
                font.put(k.charAt(0),glyph);
            }
        }catch(Exception ignored){}
        if(style!=2){
            int display=Math.max(getResources().getDisplayMetrics().widthPixels,getResources().getDisplayMetrics().heightPixels);
            new Thread(()->{
                try(InputStream in=a.getAssets().open("eclipse.webp")){
                    BitmapFactory.Options opt=new BitmapFactory.Options();if(display<=1200)opt.inSampleSize=2;
                    Bitmap bitmap=BitmapFactory.decodeStream(in,null,opt);
                    if(bitmap!=null)bitmap.prepareToDraw();
                    handler.post(()->{if(!a.isDestroyed()){eclipse=bitmap;invalidate();}});
                }catch(Exception ignored){}
            },"Eclipse").start();
        }
    }
    void start(){live=true;shownMinute=-1;handler.removeCallbacks(tick);tick.run();}
    void stop(){live=false;handler.removeCallbacks(tick);}
    void reset(){pressed=0;drag=0;invalidate();}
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
            color(ch==':'?RED:WHITE);
            if(glyph!=null)for(int y=0;y<glyph.length;y++)for(int j=0;j<cols;j++){
                if((glyph[y]&(1<<(cols-1-j)))!=0)c.drawCircle(x+(j+.5f)*step,top+(y+.5f)*step,step*.402f,p);
            }
            x+=step*(cols+1.8f);
        }
    }
    private void digits(Canvas c,String value,float cx,float top,float width){
        if(useDots&&!font.isEmpty()){dots(c,value,cx,top,width,false);return;}
        p.setTextSize(120);p.setTypeface(MEDIUM);
        float size=120*width/p.measureText(value);
        text(c,value,cx,top+(value.length()==2?.365f:.158f)*width,size,WHITE,MEDIUM);
    }
    private void brand(Canvas c){
        float y=Math.max(dp(28),h*.055f);
        float margin=Math.max(w*.042f,dp(19));
        float size=Math.min(w*.27f,dp(106));
        color(RED);c.drawCircle(margin,y,dp(3.6f),p);
        dots(c,"HARUOMI OS",margin+dp(12)+size*.5f,y-size*.061f,size,true);
        text(c,charge,w-margin-dp(20),y,dp(13),WHITE,MEDIUM);
        float x=w*.5f;
        pen(0xffefefef,dp(1.9f));c.drawArc(new RectF(x-dp(5.5f),y-dp(11),x+dp(5.5f),y),180,180,false,p);
        c.drawLine(x-dp(5.5f),y-dp(5),x-dp(5.5f),y,p);c.drawLine(x+dp(5.5f),y-dp(5),x+dp(5.5f),y,p);
        color(WHITE);c.drawRoundRect(x-dp(8),y-dp(2.5f),x+dp(8),y+dp(10),dp(3),dp(3),p);
        color(BASE);c.drawCircle(x,y+dp(3.5f),dp(1.65f),p);
    }
    private void sphere(Canvas c,float cx,float cy,float radius,int sec){
        if(eclipse!=null){
            float b=radius*1.114f;imageBox.set(cx-b,cy-b,cx+b,cy+b);
            color(WHITE);p.setColorFilter(style==1?silver:null);c.drawBitmap(eclipse,null,imageBox,p);
        }
        c.save();c.translate(cx,cy);
        float dot=radius*.023f;
        for(int j=0;j<60;j++){
            boolean major=j%5==0;
            pen(j==sec?RED:major?0xbbececf0:0x66c7c7ce,Math.max(dp(1),radius*(major?.011f:.006f)));
            c.drawLine(0,-radius,0,-radius*(major?.942f:.98f),p);
            if(j==sec){
                color(RED);c.drawCircle(0,-radius*1.055f,dot,p);
            }
            c.rotate(6f);
        }
        c.restore();
    }
    private void capsule(Canvas c,RectF b,boolean active){
        float r=b.height()*.5f;
        color(WHITE);p.setShader(new LinearGradient(b.left,b.top,b.left,b.bottom,
            active?new int[]{0xaa8a8a8f,0xaa505058,0xbb6b6b72}:new int[]{0xb34b4b50,0xc9252529,0xea1a1a1e,0xca343438},
            null,Shader.TileMode.CLAMP));
        c.drawRoundRect(b,r,r,p);
        pen(WHITE,Math.max(1.15f,dp(1.1f)));p.setShader(new LinearGradient(b.left,b.top,b.right,b.bottom,
            new int[]{0xe6ffffff,0x46ffffff,0x33ffffff,0xafffffff},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(b,r,r,p);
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
        pen(RED,Math.max(1.8f,side*.10f));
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
        if(handle){
            float r=dp(2),len=Math.min(w*.16f,dp(55));color(0xdfffffff);
            c.drawRoundRect(w*.5f-len,h-dp(12)-r,w*.5f+len,h-dp(12)+r,r,r,p);
        }
    }
    @Override protected void onDraw(Canvas c){
        density=getResources().getDisplayMetrics().density;
        w=getWidth()-getPaddingLeft()-getPaddingRight();h=getHeight()-getPaddingTop()-getPaddingBottom();
        if(w<1||h<1)return;
        c.save();c.translate(getPaddingLeft(),getPaddingTop()-drag*.29f);
        Calendar now=Calendar.getInstance();
        String hh=String.format(Locale.US,"%02d",now.get(Calendar.HOUR_OF_DAY)), mm=String.format(Locale.US,"%02d",now.get(Calendar.MINUTE));
        String date=(now.get(Calendar.MONTH)+1)+"月"+now.get(Calendar.DAY_OF_MONTH)+"日   "+DAYS[now.get(Calendar.DAY_OF_WEEK)-1]+"曜日";
        brand(c);
        float r=Math.min(dp(30),Math.min(h*.069f,w*.069f));
        float barY=h-Math.max(h*.122f,dp(handle?31:22)+r);
        float top=Math.max(h*.124f,dp(49)),bottom=barY-r-Math.min(dp(23),h*.03f);
        float available=bottom-top,center=(top+bottom)*.5f;
        float fs=Math.min(dp(22),Math.min(h*.034f,w*.043f));
        if(style==2||available<dp(127)){
            float width=Math.min(w*.78f,available*1.8f);
            digits(c,hh+":"+mm,w*.5f,center-width*.16f-fs*.9f,width);
            text(c,date,w*.5f,center+width*.16f+fs*.95f,fs,WHITE,MEDIUM);
        }else if(w/h>1.08f){
            float size=Math.min(w*.248f,(available-fs*2.1f)/1.60f);
            float cx=w*.247f,cy=center+fs*.91f;
            sphere(c,w*.691f,center,Math.min(w*.251f,available*.47f),now.get(Calendar.SECOND));
            text(c,date,cx,cy-size*.805f-fs*1.16f,fs,WHITE,MEDIUM);
            digits(c,hh,cx,cy-size*.798f,size);
            digits(c,mm,cx,cy+size*.064f,size);
        }else{
            float size=Math.min(w*.782f,available*.873f);
            float cy=top+fs*.78f;
            text(c,date,w*.5f,cy,fs,WHITE,MEDIUM);
            float origin=cy+fs*1.45f;
            digits(c,hh+":"+mm,w*.5f,origin,size);
            float space=bottom-origin-size*.324f;
            sphere(c,w*.5f,bottom-space*.5f,Math.min(w*.394f,space*.424f),now.get(Calendar.SECOND));
        }
        controls(c,barY,r);c.restore();
    }
    private int target(float x,float y){
        if(unlock.contains(x,y))return 1;
        if(buttons&&clockButton.contains(x,y))return 2;
        if(buttons&&cameraButton.contains(x,y))return 3;
        return 0;
    }
    @Override public boolean performClick(){super.performClick();done(1);return true;}
    private void done(int hit){
        if(vibrate)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        reset();owner.leave(hit==2?"clock":hit==3?"camera":"home");
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        float x=e.getX()-getPaddingLeft(),y=e.getY()-getPaddingTop();
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                startX=x;startY=y;pressed=target(x,y);drag=0;invalidate();break;
            case MotionEvent.ACTION_MOVE:
                if(motion)drag=Math.min(h*.18f,Math.max(0,startY-y));
                invalidate();break;
            case MotionEvent.ACTION_UP:
                dy=startY-y;
                if(dy>Math.min(h*.12f,dp(64))&&dy>Math.abs(x-startX)){performClick();return true;}
                if(pressed>0&&target(x,y)==pressed&&Math.hypot(x-startX,y-startY)<dp(20)){
                    if(pressed==1)performClick();else done(pressed);
                }else reset();break;
            case MotionEvent.ACTION_CANCEL:reset();break;
        }
        return true;
    }
}
