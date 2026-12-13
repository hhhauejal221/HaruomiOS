package jp.haruomi.space;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;

/** Interactive material sample. The red disc and ridges stay behind the movable lens. */
final class GlassPreview extends View {
    private final MainActivity a;
    private final LiquidGlass glass=new LiquidGlass();
    private final GlassMotion light=new GlassMotion();
    private final RectF bounds=new RectF(),lens=new RectF();
    private final Paint ink=new Paint(3);
    private final float u;
    private Bitmap scene;
    private float fraction=.5f,down;
    private ValueAnimator settle;
    GlassPreview(MainActivity home){
        super(home);a=home;u=a.scale;
        setBackground(a.shape(0xff111114,18));setClipToOutline(true);
        setContentDescription("ガラスのプレビュー。左右にスライドして反射を確認");
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        if(w<1||h<1)return;
        bounds.set(0,0,w,h);
        scene=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(scene);c.drawColor(0xff101013);
        float step=Math.max(5*u,w/58f);
        ink.setShader(new LinearGradient(0,0,step,step*.34f,0xff151519,0xff74747a,Shader.TileMode.REPEAT));
        c.drawRect(bounds,ink);
        ink.setShader(new RadialGradient(w*.40f,h*.15f,h,0xffff9a75,0xffbe1017,Shader.TileMode.CLAMP));
        c.drawCircle(w*.47f,h*.48f,h*.72f,ink);ink.setShader(null);
        glass.source(LiquidGlass.texture(scene),null);
    }
    @Override protected void onDraw(Canvas c){
        if(scene==null)return;
        float w=getWidth(),h=getHeight(),r=h*.32f,half=Math.min(w*.27f,h*.72f);
        float x=half+u*6+(w-2*half-u*12)*fraction,y=h*.50f;
        c.drawBitmap(scene,0,0,ink);
        if(PageMotion.enabled(a)&&light.frame(SystemClock.uptimeMillis(),-fraction))postInvalidateOnAnimation();
        glass.begin(bounds,w,h,u,a.opt("glass",70),light);
        lens.set(x-half,y-r,x+half,y+r);glass.draw(c,lens,r,true);
        ink.setColor(Color.WHITE);ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeWidth(u*2.3f);
        for(int i=-1;i<=1;i++)c.drawLine(x+i*u*5,y-7*u,x+i*u*5,y+7*u,ink);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(settle!=null)settle.cancel();
                down=e.getX();break;
            case MotionEvent.ACTION_MOVE:
                if(Math.abs(e.getX()-down)>ViewConfiguration.get(a).getScaledTouchSlop())
                    getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                light.touch(0,0,false);
                if(!PageMotion.enabled(a)){fraction=.5f;light.reset();invalidate();return true;}
                settle=ValueAnimator.ofFloat(fraction,.5f);settle.setDuration(320);
                settle.setInterpolator(new DecelerateInterpolator(1.7f));
                settle.addUpdateListener(v->{fraction=(float)v.getAnimatedValue();invalidate();});settle.start();return true;
            default:return true;
        }
        float w=getWidth(),inset=Math.min(w*.27f,getHeight()*.72f)+u*6;
        fraction=Math.min(1,Math.max(0,(e.getX()-inset)/Math.max(1,w-2*inset)));
        light.touch(2*fraction-1,0,true);invalidate();return true;
    }
    @Override protected void onDetachedFromWindow(){
        if(settle!=null)settle.cancel();super.onDetachedFromWindow();
    }
}
