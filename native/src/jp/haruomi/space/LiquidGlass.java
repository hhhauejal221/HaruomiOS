package jp.haruomi.space;

import android.graphics.*;
import android.os.Build;

/** Samples only our own wallpaper, using the same center crop as the surface behind it. */
final class LiquidGlass {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix=new Matrix();
    private final RectF shape=new RectF();
    private final RectF crop=new RectF();
    private BitmapShader source;
    private ColorFilter grade;
    private int tw,th;
    private Optics optics;
    private boolean software;
    private float amount,density,width,height;
    private GlassMotion light;

    static Bitmap texture(Bitmap image){
        if(image==null)return null;
        // A RuntimeShader child may sample the nearest texel. Filter before upload
        // and expand the soft image once to avoid steps along moving high-contrast edges.
        int w=image.getWidth(),h=image.getHeight(),longest=Math.max(w,h);
        float down=Math.min(1,320f/longest),up=Math.min(1,1280f/longest);
        Bitmap small=Bitmap.createScaledBitmap(image,Math.max(1,Math.round(w*down)),
            Math.max(1,Math.round(h*down)),true);
        Bitmap filtered=Bitmap.createScaledBitmap(small,Math.max(1,Math.round(w*up)),
            Math.max(1,Math.round(h*up)),true);
        filtered.prepareToDraw();return filtered;
    }
    void source(Bitmap small,ColorFilter filter){
        grade=filter;optics=null;software=false;
        if(small==null){source=null;return;}
        tw=small.getWidth();th=small.getHeight();
        source=new BitmapShader(small,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        if(Build.VERSION.SDK_INT>=33)source.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
    }
    void begin(RectF background,float w,float h,float u,int level,GlassMotion motion){
        crop.set(background);width=w;height=h;density=u;
        amount=Math.max(0,Math.min(100,level))*.01f;light=motion;
    }
    void draw(Canvas c,RectF b,float radius,boolean flexible){
        draw(c,b,radius,flexible,255);
    }
    void draw(Canvas c,RectF b,float radius,boolean flexible,int opacity){
        float cx=b.centerX(),cy=b.centerY(),r=Math.min(b.width(),b.height())*.5f;
        if(r<=0)return;
        float nx=2*cx/width-1,ny=2*cy/height-1;
        float dx=light.focusX-nx,dy=light.focusY-ny;
        float near=light.press/(1+4*(dx*dx+dy*dy));
        float lx=GlassMotion.unit(light.x+light.flow*.9f+dx*near*2.6f-nx*.14f);
        float ly=GlassMotion.unit(light.y+dy*near*2.6f-ny*.16f);
        float stretch=flexible?light.stretch()*amount:0;
        shape.set(b);shape.inset(-r*stretch,r*stretch*.54f);
        radius=Math.min(radius,shape.height()*.5f);
        paint.setStyle(Paint.Style.FILL);paint.setShader(null);paint.setColor(Color.argb(opacity*41/255,0,0,0));
        shape.offset(0,density*1.8f);c.drawRoundRect(shape,radius,radius,paint);shape.offset(0,-density*1.8f);
        paint.setColor(Color.WHITE);paint.setAlpha(opacity);
        if(source!=null&&!crop.isEmpty()&&Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!software){
            try{
                if(optics==null)optics=new Optics(source);
                Shader shader=optics.lens(shape,crop,tw,th,radius,amount,density,lx,ly,near);
                paint.setShader(shader);paint.setColorFilter(grade);
                c.drawRoundRect(shape,radius,radius,paint);
                return;
            }catch(RuntimeException unavailable){
                software=true;optics=null;
                android.util.Log.w("HaruGlass","Using canvas lens",unavailable);
            }finally{paint.setShader(null);paint.setColorFilter(null);}
        }
        // Older devices and bitmap canvases still refract the correct patch as a lens moves.
        if(source!=null&&!crop.isEmpty()){
            float zoom=1+.12f*amount;
            matrix.setScale(crop.width()*zoom/tw,crop.height()*zoom/th);
            matrix.postTranslate(cx+(crop.left-cx)*zoom-lx*r*.14f*amount,
                cy+(crop.top-cy)*zoom-ly*r*.14f*amount);
            source.setLocalMatrix(matrix);
            paint.setShader(source);paint.setColorFilter(grade);c.drawRoundRect(shape,radius,radius,paint);
            paint.setColorFilter(null);paint.setShader(null);
        }
        float skew=r*(.50f+lx*.85f),slant=r*(.9f+ly*.35f);
        int tint=(int)(204-109*amount);
        paint.setShader(new LinearGradient(cx-skew,cy-slant,cx+skew,cy+slant,
            new int[]{Color.argb(tint,111,113,123),Color.argb(tint,28,29,34),Color.argb(tint,69,72,79)},
            null,Shader.TileMode.CLAMP));
        c.drawRoundRect(shape,radius,radius,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1.1f,1.3f*density));
        paint.setShader(new LinearGradient(cx-skew,cy-slant,cx+skew,cy+slant,
            new int[]{0xe5ffffff,0x36ffffff,0xb0ffffff},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(shape,radius,radius,paint);paint.setShader(null);
        // Do not let the software lens transform leak into a later hardware pass.
        if(source!=null)source.setLocalMatrix(null);
    }

    /** One program per wallpaper. Per-draw uniforms carry the moving frame, never a shader cache key. */
    private static final class Optics {
        private static final String CODE=
            "uniform shader tex; uniform float4 box; uniform float4 uvMap;"+
            "uniform float4 optics; uniform float2 tilt;"+
            "half4 main(float2 pos){"+
            " float2 v=pos-box.xy; float2 h=box.zw; float r=optics.x; float f=optics.y;"+
            " float2 q=abs(v)-h+r; float2 corner=max(q,float2(0));"+
            " float len=length(corner); float d=max(0.,r-len-min(max(q.x,q.y),0.));"+
            " float2 n=sign(v)*corner/max(.001,len);"+
            " float bevel=max(1.,min(r*.69,16.*optics.z)); float t=clamp(d/bevel,0.,1.);"+
            " float edge=1.-t; float lens=edge*sqrt(t)*2.598;"+
            " float2 uv=pos+f*(tilt*bevel*.39-v*.083-n*bevel*lens*1.28);"+
            " uv=uv*uvMap.xy+uvMap.zw; float2 split=n*lens*optics.z*1.3*f*uvMap.xy;"+
            " float3 rgb=float3(tex.eval(uv-split).r,tex.eval(uv).g,tex.eval(uv+split).b);"+
            " float2 unitV=v/max(h,float2(1)); float2 lamp=normalize(float2(-.65,-.93)+tilt*.84);"+
            " float facing=dot(n,lamp); float shine=pow(abs(facing),6.);"+
            " float rim=1.-smoothstep(0.,max(1.55,optics.z*1.8),d);"+
            " float reflection=dot(unitV,lamp)+dot(tilt,float2(.61,.37));"+
            " float sweep=1.-smoothstep(.01,.51,abs(reflection-.53));"+
            " float3 body=mix(float3(.143,.151,.17),rgb,.18+.51*f);"+
            " body*=1.-.25*lens; body+=float3(.95,.976,1.)*(.046+.043*reflection+sweep*(.065+.11*optics.w));"+
            " body+=edge*edge*(.08+.29*shine)*(.6+.4*f);"+
            " body+=rim*(.16+.53*shine)+lens*max(0.,-facing)*.12;"+
            " return half4(half3(clamp(body,0.,1.)),1.);}";
        private final RuntimeShader shader=new RuntimeShader(CODE);
        Optics(BitmapShader source){shader.setInputShader("tex",source);}
        Shader lens(RectF b,RectF crop,int tw,int th,float r,float f,float density,float lx,float ly,float near){
            float sx=tw/crop.width(),sy=th/crop.height();
            shader.setFloatUniform("box",b.centerX(),b.centerY(),b.width()*.5f,b.height()*.5f);
            shader.setFloatUniform("uvMap",sx,sy,-crop.left*sx,-crop.top*sy);
            shader.setFloatUniform("optics",r,f,density,near);
            shader.setFloatUniform("tilt",lx,ly);
            return shader;
        }
    }
}
