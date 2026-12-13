package jp.haruomi.space;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;

/** Draw the sheet, buttons and slider lenses together in screen space, below the live views. */
final class ControlGlass {
    static final int CLEAR=0,ON=1,PLAY=2;
    private final ControlPanel owner;
    private final HomeView home;
    private final SharedPreferences settings;
    private final float u;
    private final LiquidGlass lens=new LiquidGlass();
    private final GlassMotion light=new GlassMotion();
    private final GlassTilt tilt;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF crop=new RectF(),panel=new RectF(),box=new RectF(),detail=new RectF();
    private final Path mask=new Path();
    private final Matrix transform=new Matrix();
    private final int[] location=new int[2];
    private final Bitmap neutral;
    private final LinearGradient gloss=new LinearGradient(0,0,0,1,
        new int[]{0x56ffffff,0x04ffffff,0x08000000,0x19000000,0x16ffffff},
        new float[]{0,.36f,.52f,.79f,1},Shader.TileMode.CLAMP);
    private final LinearGradient fill=new LinearGradient(0,0,0,1,0xfffafafa,0xffa9acb4,Shader.TileMode.CLAMP);
    private final RadialGradient glint=new RadialGradient(0,0,1,0x66ffffff,0x00ffffff,Shader.TileMode.CLAMP);
    private Bitmap texture;
    private boolean animated,wallpaper;
    private int level;
    private float cursor;
    ControlGlass(ControlPanel view,MainActivity launcher){
        owner=view;home=launcher==null?null:launcher.home;
        u=view.getResources().getDisplayMetrics().density;
        settings=view.getContext().getSharedPreferences("haruomi",0);
        neutral=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);neutral.eraseColor(0xff46484f);
        tilt=new GlassTilt(view,light);
    }
    // Let the compositor blur what is behind the window. No screen capture or readback.
    static void blur(Context context,WindowManager.LayoutParams p){
        if(Build.VERSION.SDK_INT<31)return;
        try{
            WindowManager wm=context.getSystemService(WindowManager.class);
            if(wm==null||!wm.isCrossWindowBlurEnabled())return;
            float u=context.getResources().getDisplayMetrics().density;
            p.setBlurBehindRadius(Math.round(15*u));p.flags|=WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        }catch(RuntimeException ignored){/* Translucency also works without compositor blur. */}
    }
    static void blur(Window w){
        WindowManager.LayoutParams p=w.getAttributes();blur(w.getContext(),p);w.setAttributes(p);
    }
    void resume(boolean visible){
        level=settings.getInt("glass",70);
        animated=visible&&PageMotion.enabled(owner.getContext());
        tilt.listen(animated&&settings.getBoolean("glassTilt",true)&&level>0);
        if(!animated){light.reset();cursor=0;}
        owner.invalidate();
    }
    void touch(MotionEvent e){
        if(!animated)return;
        int action=e.getActionMasked();
        boolean down=(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE)&&e.getPointerCount()==1;
        float x=(e.getX()-panel.centerX())/Math.max(1,panel.width()*.5f);
        float y=(e.getY()-panel.centerY())/Math.max(1,panel.height()*.5f);
        if(action==MotionEvent.ACTION_DOWN)cursor=0;
        if(down)cursor=-GlassMotion.unit(x)*.23f;
        light.touch(x,y,down);owner.postInvalidateOnAnimation();
    }
    private void source(){
        Bitmap next=home!=null&&home.isShown()?home.controlTexture():null;
        wallpaper=next!=null;
        if(!wallpaper)next=neutral;
        if(texture!=next){
            texture=next;lens.source(next,wallpaper?home.controlGrade():null);
        }
        if(wallpaper){
            home.copyWallpaperCrop(crop);home.getLocationOnScreen(location);
            float x=location[0],y=location[1];
            owner.getLocationOnScreen(location);
            crop.offset(x-location[0],y-location[1]);
        }else crop.set(0,0,owner.getWidth(),owner.getHeight());
    }
    private void color(int value){
        ink.setShader(null);ink.setStyle(Paint.Style.FILL);ink.setColor(value);
    }
    private void gradient(Canvas c,RectF rect,float r,LinearGradient shader,int alpha){
        transform.setScale(rect.width(),rect.height());transform.postTranslate(rect.left,rect.top);
        shader.setLocalMatrix(transform);color(Color.WHITE);ink.setAlpha(alpha);ink.setShader(shader);
        c.drawRoundRect(rect,r,r,ink);
    }
    private void shine(Canvas c,RectF b,float radius,float x,float y,float size,float power){
        if(power<.006f)return;
        transform.setScale(size,size);transform.postTranslate(x,y);
        glint.setLocalMatrix(transform);color(Color.WHITE);ink.setShader(glint);
        ink.setAlpha(Math.min(255,Math.round(power*255)));c.drawRoundRect(b,radius,radius,ink);
    }
    void draw(Canvas c,ScrollView scroll,ControlGrid grid){
        if(scroll.getWidth()==0||scroll.getHeight()==0)return;
        panel.set(scroll.getX(),scroll.getY(),scroll.getX()+scroll.getWidth(),scroll.getY()+scroll.getHeight());
        source();
        if(animated&&light.frame(SystemClock.uptimeMillis(),cursor))owner.postInvalidateOnAnimation();
        // All the lenses share the panel's moving light and the same stationary wallpaper crop.
        lens.begin(crop,owner.getWidth(),owner.getHeight(),u,level,light);
        float radius=Math.min(36*u,panel.height()/2);
        float px=panel.centerX()+light.focusX*panel.width()*.5f;
        float py=panel.centerY()+light.focusY*panel.height()*.5f;
        lens.draw(c,panel,radius,false,wallpaper?218:140);
        color(wallpaper?0x5104070d:0x68090b12);c.drawRoundRect(panel,radius,radius,ink);
        gradient(c,panel,radius,gloss,85);
        shine(c,panel,radius,px,py,145*u,light.press*.62f);
        c.save();
        mask.rewind();mask.addRoundRect(panel,radius,radius,Path.Direction.CW);c.clipPath(mask);
        for(int i=0;i<grid.getChildCount();i++){
            ViewGroup row=(ViewGroup)grid.getChildAt(i);
            float top=panel.top+grid.getTop()+row.getTop()-scroll.getScrollY();
            if(top>panel.bottom||top+row.getHeight()<panel.top)continue;
            float left=panel.left+grid.getLeft()+row.getLeft();
            for(int j=0;j<row.getChildCount();j++){
                View v=row.getChildAt(j);
                box.set(left+v.getLeft(),top+v.getTop(),left+v.getRight(),top+v.getBottom());
                if(box.isEmpty())continue;
                if(v instanceof SeekBar)slider(c,(SeekBar)v);
                else button(c,(ControlPanel.Key)v,px,py);
            }
        }
        c.restore();
        color(0x43ffffff);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(Math.max(1,u));
        c.drawRoundRect(panel,radius,radius,ink);
    }
    private void button(Canvas c,ControlPanel.Key key,float px,float py){
        float r=Math.min(box.width(),box.height())/2;
        if(key.isPressed()&&animated)box.inset(1.6f*u,1.6f*u);
        r=Math.min(r,Math.min(box.width(),box.height())*.5f);
        lens.draw(c,box,r,false,wallpaper?221:160);
        detail.set(box);detail.inset(u,u);float inner=Math.max(1,r-u);
        int tint=key.tone==PLAY?0xe8f22b25:key.tone==ON?0xd3ffffff:0x3c060810;
        color(tint);c.drawRoundRect(detail,inner,inner,ink);
        gradient(c,detail,inner,gloss,key.tone==PLAY?255:138);
        shine(c,detail,inner,px,py,r*2.5f,light.press*.93f);
        if(key.isPressed()||key.isFocused()){
            color(key.isFocused()?0xeaffffff:0x46ffffff);
            if(key.isFocused()){ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(2*u);}
            c.drawRoundRect(detail,inner,inner,ink);
        }
    }
    private void slider(Canvas c,SeekBar v){
        boolean rtl=v.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
        float cy=box.centerY(),r=Math.min(23*u,box.height()*.44f);
        box.top=cy-r;box.bottom=cy+r;
        lens.draw(c,box,r,false,wallpaper?195:112);
        color(0x85030409);c.drawRoundRect(box,r,r,ink);
        float x=ControlGeometry.thumb(box.left+v.getPaddingLeft(),box.right-v.getPaddingRight(),
            v.getProgress(),v.getMax(),rtl);
        float inset=4*u;
        detail.set(box);detail.inset(inset,inset);
        if(rtl)detail.left=x-r+inset;else detail.right=x+r-inset;
        gradient(c,detail,r-inset,fill,v.isEnabled()?218:88);
        float size=r*(animated&&v.isPressed()?1.11f:.91f);
        detail.set(x-size,cy-size,x+size,cy+size);
        lens.draw(c,detail,size,false,230);
        color(v.isPressed()?0x68ffffff:0x39ffffff);c.drawCircle(x,cy,size,ink);
        color(v.isFocused()?0xffffffff:0xc4ffffff);ink.setStrokeWidth(v.isFocused()?2.4f*u:1.2f*u);
        ink.setStyle(Paint.Style.STROKE);c.drawCircle(x,cy,size-u,ink);
        color(0xfffb4239);c.drawCircle(x,cy,4.2f*u,ink);
    }
}
