package jp.haruomi.space;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.*;
import android.text.TextUtils;
import android.text.TextPaint;
import java.io.*;
import java.util.*;
import org.json.*;
import static jp.haruomi.space.MainActivity.*;

/** Adaptive Android home surface. The wallpaper is also the optical source for the dock. */
final class HomeView extends View {
    private final MainActivity a;
    private final Paint p=new Paint(3);
    private final TextPaint type=new TextPaint(3);
    private final Map<Character,int[]> alphabet=new HashMap<>();
    private final ArrayList<Hit> hits=new ArrayList<>();
    private final GestureDetector gestures;
    private Bitmap bg,soft;
    private BitmapShader sky;
    private String source="";
    private ColorMatrixColorFilter grade;
    private static final int D=0xff19191a;
    private static final int[] dock={8,9,-1,10,11};
    private static final String[] day={"SUN","MON","TUE","WED","THU","FRI","SAT"};
    private String dow;
    private Calendar now;

    private float w,h,u;
    private int pressed=-1;

    private static class Hit {
        RectF box;String id;int slot;
        Hit(RectF box,String id,int slot){this.box=box;this.id=id;this.slot=slot;}
    }
    HomeView(MainActivity host){
        super(host);a=host;u=getResources().getDisplayMetrics().density;
        setBackgroundColor(BG);setClickable(true);setFocusable(true);
        setContentDescription("HaruomiOS ホーム。上にスワイプでアプリ一覧、下にスワイプでクイック設定");
        try(BufferedReader in=new BufferedReader(new InputStreamReader(a.getAssets().open("glyphs.json")))){
            JSONObject o=new JSONObject(in.readLine());
            Iterator<String> keys=o.keys();
            while(keys.hasNext()){
                String k=keys.next();JSONArray l=o.getJSONArray(k);int[] values=new int[l.length()];
                for(int i=0;i<values.length;i++)values[i]=l.getInt(i);
                alphabet.put(k.charAt(0),values);
            }
        }catch(Exception ignored){}
        gestures=new GestureDetector(a,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(android.view.MotionEvent e){pressed=find(e);invalidate();return true;}
            @Override public boolean onSingleTapUp(android.view.MotionEvent e){

                int idx=find(e);if(idx>=0){Hit hit=hits.get(idx);a.tap();a.open(hit.id);}
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e){
                if(find(e)<0&&a.flag("doubleLock",true)){a.tap();a.controller.showLock();return true;}
                return false;
            }
            @Override public void onLongPress(android.view.MotionEvent e){
                int i=find(e);
                if(i<0){a.tap();a.open("settings");return;}
                Hit hit=hits.get(i);if(hit.slot>=0){a.tap();a.chooseSlot(hit.slot);}
            }
        });
    }
    private int find(MotionEvent e){for(int i=hits.size()-1;i>=0;i--)if(hits.get(i).box.contains(e.getX(),e.getY()))return i;return -1;}

    float startX,startY;
    @Override public boolean onTouchEvent(MotionEvent e){
        int kind=e.getActionMasked();
        if(kind==MotionEvent.ACTION_DOWN){startX=e.getX();startY=e.getY();}
        float y=e.getY()-startY;
        if(kind==MotionEvent.ACTION_CANCEL||kind==MotionEvent.ACTION_UP||Math.abs(y)>10*u){pressed=-1;invalidate();}
        if(kind==MotionEvent.ACTION_UP&&Math.abs(y)>50*u&&Math.abs(y)>Math.abs(e.getX()-startX)){
            MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
            gestures.onTouchEvent(cancel);cancel.recycle();a.open(y>0?"quick":"drawer");return true;
        }
        gestures.onTouchEvent(e);return true;
    }
    private int backgroundRequest;
    private boolean ready;
    boolean readyForInput(){return ready&&!hits.isEmpty();}
    void clearBackground(){u=getResources().getDisplayMetrics().density;source="";backgroundRequest++;invalidate();}
    private void loadBackground(int request,String file,int mode,String photo,boolean sample){
        if(a.worker.isShutdown()||request!=backgroundRequest)return;
        a.worker.execute(()->{
            Bitmap decoded=mode==4?a.photoBitmap(photo,2600):null;
            if(decoded==null)try(InputStream in=a.getAssets().open(file)){
                BitmapFactory.Options opt=new BitmapFactory.Options();
                if(sample)opt.inSampleSize=2;
                decoded=BitmapFactory.decodeStream(in,null,opt);
            }catch(Exception ignored){}
            final Bitmap wall=decoded;
            Bitmap small=null;
            if(wall!=null){
                // Pre-filter once, then sample the smaller texture through the glass.
                int m=Math.max(2,Math.round(Math.max(wall.getWidth(),wall.getHeight())/145f));
                small=Bitmap.createScaledBitmap(wall,Math.max(1,wall.getWidth()/m),Math.max(1,wall.getHeight()/m),true);
                wall.prepareToDraw();small.prepareToDraw();
            }
            final Bitmap thumbnail=small;
            for(String id:new String[]{"prev","play","next","down","gallery","calc","notes","music","dot","settings","camera","history","drawer","web","todo"}){
                a.icon(id,true);a.icon(id,false);
            }
            a.handler.post(()->{
                if(a.isDestroyed()||request!=backgroundRequest)return;
                bg=wall;soft=thumbnail;grade=null;sky=null;programs.clear();
                if(bg!=null){
                    ColorMatrix matrix=new ColorMatrix();
                    if(mode==1)matrix.setSaturation(0);
                    if(mode==2)matrix=new ColorMatrix(new float[]{0,0,1,0,0, .46f,.54f,0,0,0, .92f,.08f,0,0,0, 0,0,0,1,0});
                    if(mode==3)matrix=new ColorMatrix(new float[]{1,0,0,0,0, .37f,.63f,0,0,0, 0,0,1,0,0, 0,0,0,1,0});
                    if(mode>0&&mode<4)grade=new ColorMatrixColorFilter(matrix);
                    sky=new BitmapShader(soft,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
                    if(Build.VERSION.SDK_INT>=33)sky.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
                }
                ready=true;
                invalidate();
            });
        });
    }
    private void background(Canvas c){
        int mode=a.opt("wall",0);
        String file=w/h>1.22?"wide.webp":w/h<.72?"tall.webp":"square.webp";
        String photo=mode==4?a.get("photo",""):"";
        boolean sample=Math.max(w,h)<1280;
        String key=file+mode+"_"+photo+"_"+sample;
        if(!source.equals(key)){
            source=key;
            int request=++backgroundRequest;
            post(()->loadBackground(request,file,mode,photo,sample));
        }
        if(bg==null)return;
        float s=Math.max(w/bg.getWidth(),h/bg.getHeight());
        float l=(w-s*bg.getWidth())/2,t=(h-s*bg.getHeight())/2;
        rectPaint(WHITE);p.setColorFilter(grade);
        c.drawBitmap(bg,null,new RectF(l,t,w-l,h-t),p);p.setColorFilter(null);
        Matrix map=new Matrix();map.setRectToRect(new RectF(0,0,soft.getWidth(),soft.getHeight()),new RectF(l,t,w-l,h-t),Matrix.ScaleToFit.FILL);
        sky.setLocalMatrix(map);
        p.setShader(new LinearGradient(0,0,0,h,new int[]{0x39000000,0,0x43000000},new float[]{0,.41f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);p.setShader(null);
    }
    private void rectPaint(int color){p.setShader(null);p.setColorFilter(null);p.setStyle(Paint.Style.FILL);p.setColor(color);}
    private void label(Canvas c,String text,float x,float baseline,float font,int color,boolean center,boolean bold){
        type.setColor(color);type.setTextSize(font);type.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);
        type.setTypeface(bold?Typeface.create("sans-serif-medium",0):Typeface.DEFAULT);
        type.setShadowLayer(2*u,0,1*u,0x53000000);c.drawText(text,x,baseline,type);
    }
    private void matrix(Canvas c,String value,float x,float y,float size,boolean small){
        float step=size/(small?58.2f:40.8f);rectPaint(WHITE);
        for(char ch:value.toCharArray()){
            int cols=ch==':'?2:small?5:8;
            int[] rows=alphabet.get(ch);
            if(rows!=null)for(int r=0;r<rows.length;r++)for(int j=0;j<cols;j++){
                if((rows[r]&(1<<(cols-j-1)))!=0)c.drawCircle(x+(j+.5f)*step,y+(r+.5f)*step,step*.405f,p);
            }
            x+=step*(cols+1.7f);
        }
    }
    private void hit(String key,float x,float y,float w,float h){hits.add(new Hit(new RectF(x,y,x+w,y+h),key,-1));}
    private void pic(Canvas c,String id,float x,float y,float size,boolean white){
        Bitmap b=a.icon(id,white);if(b==null)return;rectPaint(WHITE);float r=size/2;
        c.drawBitmap(b,null,new RectF(x-r,y-r,x+r,y+r),p);
    }
    private void glass(Canvas c,RectF box,float radius){
        rectPaint(WHITE);
        float f=a.opt("glass",70)/100f;
        if(sky!=null){
            Shader shader=sky;
            if(Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!broken){
                try{
                    String key=box.toShortString()+":"+radius+":"+f;
                    shader=programs.get(key);
                    if(shader==null){
                        shader=Lens.program(sky,box,radius,f);
                        if(programs.size()>=36)programs.clear();
                        programs.put(key,shader);
                    }
                }catch(RuntimeException ex){broken=true;shader=sky;}
            }
            p.setShader(shader);p.setColorFilter(grade);c.drawRoundRect(box,radius,radius,p);
        }
        p.setColorFilter(null);
        int tint=(int)(158-108*f);
        p.setShader(new LinearGradient(box.left,box.top,box.right,box.bottom,new int[]{
            Color.argb(tint+15,139,139,145),Color.argb(tint,42,42,46),Color.argb(tint+12,72,72,75)},
            new float[]{0,.43f,1},Shader.TileMode.CLAMP));c.drawRoundRect(box,radius,radius,p);
        p.setShader(new LinearGradient(0,box.top,0,box.bottom,new int[]{0xc5ffffff,0x30ffffff,0x93ffffff},null,Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1.2f,1.4f*u));c.drawRoundRect(box,radius,radius,p);
        rectPaint(WHITE);
    }
    private boolean broken;
    private final Map<String,Shader> programs=new HashMap<>();
    private static final class Lens{
        static Shader program(BitmapShader source,RectF b,float r,float f){
            android.graphics.RuntimeShader s=new android.graphics.RuntimeShader(
                "uniform shader tex;uniform float2 origin;uniform float2 halfSize;uniform float rad;uniform float amount;"+
                "half4 main(float2 pos){float2 v=pos-origin;float2 q=max(abs(v)-halfSize+rad,float2(0.0));"+
                "float len=length(q);float edge=max(1.0,rad*0.48);float t=clamp((rad-len)/edge,0.0,1.0);"+
                "float2 n=sign(v)*q/max(len,0.01);float2 uv=pos-n*edge*amount*sin(sqrt(t)*3.14159);"+
                "half4 col=tex.eval(uv);float shine=pow(1.0-t,4.0)*(0.08+0.19*abs(n.x-n.y));"+
                "return half4(col.rgb*0.91+shine,1.0);}");
            s.setInputShader("tex",source);s.setFloatUniform("origin",b.centerX(),b.centerY());
            s.setFloatUniform("halfSize",b.width()/2,b.height()/2);s.setFloatUniform("rad",r);s.setFloatUniform("amount",f*1.34f);return s;
        }
    }
    private void item(Canvas c,String id,int slot,float x,float y,float d,boolean text,float cell){
        int index=hits.size();float r=d*.5f;
        hits.add(new Hit(new RectF(x-cell*.49f,y-r-4*u,x+cell*.49f,y+r+(text?26*u:5*u)),id,slot));
        if(pressed==index)r*=.91f;
        boolean dark=" cal calc music settings web history ".contains(" "+id+" ");
        int variant=a.opt("icons",0);if(variant==2)dark=false;
        if(id.startsWith("@"))variant=0;
        float corner=a.flag("square",false)?r*.61f:r;
        RectF rect=new RectF(x-r,y-r,x+r,y+r);
        boolean center=id.equals("drawer");
        if(variant==1&&!center){glass(c,rect,corner);dark=true;}
        else{
            rectPaint(center?RED:dark?D:WHITE);
            c.drawRoundRect(rect,corner,corner,p);
            p.setColor(0x46ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(u);c.drawRoundRect(rect,corner,corner,p);
        }
        if(id.equals("cal")){
            type.setTextAlign(Paint.Align.CENTER);type.setTypeface(Typeface.DEFAULT_BOLD);type.clearShadowLayer();
            type.setTextSize(r*.31f);type.setColor(RED);c.drawText(dow,x,y-r*.34f,type);
            type.setTextSize(r*.80f);type.setColor(dark?WHITE:D);c.drawText(String.valueOf(now.get(Calendar.DATE)),x,y+r*.46f,type);
        }else if(id.equals("clock")){
            rectPaint(dark?WHITE:D);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.084f*r);p.setStrokeCap(Paint.Cap.ROUND);
            c.drawCircle(x,y,.486f*r,p);
            for(int j=0;j<2;j++){
                float mins=now.get(Calendar.MINUTE);
                double theta=Math.toRadians(j==0?now.get(Calendar.HOUR)*30+mins*.5f:mins*6);
                float hand=r*(j==0?.26f:.373f);
                c.drawLine(x,y,x+hand*(float)Math.sin(theta),y-hand*(float)Math.cos(theta),p);
            }
            rectPaint(RED);c.drawCircle(x,y,r*.073f,p);
        }else if(id.startsWith("@")){
            Drawable icon=a.pinnedIcon(id);
            if(icon!=null){
                int layer=c.save();Path clip=new Path();clip.addRoundRect(rect,corner,corner,Path.Direction.CW);c.clipPath(clip);
                icon.setBounds((int)rect.left,(int)rect.top,(int)rect.right,(int)rect.bottom);icon.draw(c);c.restoreToCount(layer);
            }
            else pic(c,"drawer",x,y,r,false);
        }else pic(c,id,x,y,r*1.14f,dark||center);
        if(text){
            float fs=Math.min(16*u,Math.max(11*u,Math.min(h*.019f,cell*.132f)));
            type.setTextSize(fs);type.setTypeface(Typeface.DEFAULT);
            String name=TextUtils.ellipsize(a.title(id),type,cell*.94f,TextUtils.TruncateAt.END).toString();
            label(c,name,x,y+d*.5f+fs*1.48f,fs,WHITE,true,false);
        }
    }
    private void player(Canvas c,float right,float top,float width){
        float left=right-width,ph=width*.409f,middle=top+ph/2;
        RectF box=new RectF(left,top,right,top+ph);glass(c,box,ph*.27f);
        hit("music",left,top,width,ph);
        float rad=ph*.376f,x=left+ph*.50f;
        rectPaint(Color.BLACK);
        p.setShader(new SweepGradient(x,middle,new int[]{0xff111112,0xff373739,0xff101010,0xff434345,0xff0c0c0d,0xff333334,0xff111111},null));
        c.drawCircle(x,middle,rad,p);rectPaint(0x16ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.75f*u);
        for(int i=5;i<14;i++)c.drawCircle(x,middle,rad*i/14,p);
        rectPaint(RED);c.drawCircle(x,middle,rad*.29f,p);rectPaint(D);c.drawCircle(x,middle,rad*.053f,p);
        float cx=left+width*.69f;
        String name=a.songName();type.setTextSize(ph*.196f);type.setTypeface(Typeface.DEFAULT_BOLD);
        label(c,TextUtils.ellipsize(name,type,width*.48f,TextUtils.TruncateAt.END).toString(),cx,top+ph*.33f,ph*.188f,WHITE,true,true);
        for(int j=-1;j<=1;j++){
            float xx=cx+width*.173f*j,yy=top+ph*.654f;
            if(j==0){rectPaint(WHITE);c.drawCircle(xx,yy,ph*.194f,p);}
            pic(c,j==-1?"prev":j==1?"next":a.playing()?"pause":"play",xx,yy,ph*.22f,j!=0);
            hit(j==-1?"prev":j==1?"next":"play",xx-width*.083f,top+ph*.394f,width*.166f,ph*.60f);
        }
    }
    @Override protected void onDraw(Canvas c){
        hits.clear();w=getWidth();h=getHeight();if(w<10||h<10)return;
        {
            background(c);
            if(!ready){
                float brand=Math.min(w*.48f,200*u);
                rectPaint(RED);c.drawCircle(w/2-brand*.55f,h/2,5*u,p);
                matrix(c,"HARUOMI OS",w/2-brand*.44f,h/2-brand*.06f,brand,true);
                return;
            }
        }
        now=Calendar.getInstance();dow=day[now.get(Calendar.DAY_OF_WEEK)-1];
        String clock=String.format(Locale.US,"%02d:%02d",now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE));
        String date=(now.get(Calendar.MONTH)+1)+"月"+now.get(Calendar.DAY_OF_MONTH)+"日";
        // Keep the wallpaper full bleed. Lay out controls only above the handle's touch area.
        boolean portrait=w/h<=1.1f;
        h-=Math.max(h*.042f,Math.max(a.handleSpace(),10*u));
        if(h<1)return;
        float bar=Math.min(Math.max(h*.029f,18*u),31*u),side=w*.027f;
        rectPaint(RED);c.drawCircle(side+5*u,bar,3.7f*u,p);
        float brand=Math.min(105*u,w*.287f);
        matrix(c,"HARUOMI OS",side+17*u,bar-brand*.06f,brand,true);
        hit("about",0,0,side+brand+28*u,bar*2.2f);
        String status=a.percent();
        label(c,status,w-side-49*u,bar+4.5f*u,13*u,WHITE,true,true);
        pic(c,"down",w-side-9*u,bar,16*u,true);
        if(a.wifi)pic(c,"radio",w-side-82*u,bar,17*u,true);
        hit("quick",w-side-115*u,0,side+115*u,bar*2.2f);
        float left=w*(portrait?.055f:.075f),ts=portrait?Math.min(w*.428f,h*.50f):Math.min(w*.32f,h*.464f);
        float y0=Math.max(bar*2.25f,h*.117f);
        matrix(c,clock,left,y0,ts,false);
        float fs=Math.min(u*23,Math.max(u*13,Math.min(w*.037f,h*.026f)));
        label(c,dow,left,y0+ts*.319f+1.58f*fs,fs,RED,false,true);
        label(c,date,left+fs*2.78f,y0+ts*.319f+1.58f*fs,fs,WHITE,false,false);
        hit("clock",left-u*6,y0-u*6,ts+12*u,ts*.319f+2*fs+u*12);
        float pw=portrait?Math.min(w*.408f,h*.46f):Math.min(w*.30f,h*.42f);
        player(c,w-left,y0+.011f*h,pw);
        float dd=portrait?Math.min(Math.min(.138f*w,.077f*h),76*u):Math.min(Math.min(.065f*w,h*.087f),78*u);
        float dw=portrait?Math.min(w*.91f,dd*7.2f):Math.min(w*.62f,dd*9);
        float bottom=h,dh=dd*1.42f,cy=bottom-dh*.5f;
        glass(c,new RectF((w-dw)/2,bottom-dh,(w+dw)/2,bottom),dh/2);
        float pitch=(dw-1.59f*dd)/4;
        for(int i=0;i<5;i++)item(c,dock[i]<0?"drawer":a.slot(dock[i]),dock[i],w/2+(i-2)*pitch,cy,dd,false,pitch);
        int columns=portrait?4:8;float cell= Math.min(w*(portrait?.942f:.91f),portrait?580*u:1480*u)/columns;
        float d=portrait?Math.min(Math.min(w*.15f,h*.081f),85*u):Math.min(Math.min(w*.072f,h*.095f),86*u);
        float bottomRow=bottom-dh-(portrait?.046f:.058f)*h-d*.5f-Math.min(26*u,Math.max(17*u,h*.032f));
        float rowGap=d+Math.min(27*u,h*.034f)+h*.032f;
        for(int i=0;i<8;i++){
            float x=w/2+(i%columns-(columns-1)*.5f)*cell;
            item(c,a.slot(i),i,x,bottomRow-(portrait&&i<4?rowGap:0),d,true,cell);
        }
    }
}
