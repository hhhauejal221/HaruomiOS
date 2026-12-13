package jp.haruomi.space;

import android.content.Context;
import android.graphics.*;
import java.io.InputStream;

/** IDs 0-3 and 4 (a private photo) match the previous release. */
final class Wallpapers {
    static final int[] CHOICES={0,1,2,3,5,6,7,8};
    static final String[] NAMES={"Orbit","Silver","Ice","Amber","写真","Prism","Dusk","Pulse","Tide"};
    static boolean builtIn(int id){return id>=0&&id<NAMES.length&&id!=4;}
    static ColorMatrixColorFilter filter(int id){
        if(id<1||id>3)return null;
        ColorMatrix m=new ColorMatrix();
        if(id==1)m.setSaturation(0);
        else if(id==2)m=new ColorMatrix(new float[]{0,0,1,0,0, .46f,.54f,0,0,0, .92f,.08f,0,0,0, 0,0,0,1,0});
        else m=new ColorMatrix(new float[]{1,0,0,0,0, .37f,.63f,0,0,0, 0,0,1,0,0, 0,0,0,1,0});
        return new ColorMatrixColorFilter(m);
    }
    static Bitmap load(Context c,int id,String base,int sample){
        if(id==7||id==8)return pattern(id,Math.max(224,1920/sample));
        String file=id==5?"walls/prism.webp":id==6?"walls/dusk.webp":base;
        try(InputStream in=c.getAssets().open(file)){
            BitmapFactory.Options o=new BitmapFactory.Options();
            o.inSampleSize=(id==5||id==6)?Math.max(1,sample/2):sample;
            return BitmapFactory.decodeStream(in,null,o);
        }catch(Exception unavailable){return null;}
    }
    // Render the dot matrix and contours once off the UI thread, reused for the glass shader.
    private static Bitmap pattern(int id,int size){
        Bitmap b=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        c.scale(size/1000f,size/1000f);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        if(id==7){
            c.drawColor(0xff09090c);
            p.setShader(new RadialGradient(488,462,455,0xff46161a,0xff09090c,Shader.TileMode.CLAMP));
            c.drawRect(0,0,1000,1000,p);p.setShader(null);
            for(int i=-45;i<=45;i++)for(int j=-45;j<=45;j++){
                float x=i*12,y=j*12;
                double d=Math.hypot(x,y);
                double angle=Math.atan2(y,x);
                double radius=d+Math.sin(angle*3+d*.009)*24;
                double pulse=.5+.5*Math.cos(radius*.046-1.1);
                float strength=(float)(Math.exp(-Math.pow((radius-194)/166,2))*(.17+.83*pulse));
                float r=.68f+4.48f*strength;
                p.setColor(radius<214?0xffff3931:0xfff0edeb);
                p.setAlpha((int)(22+232*strength));
                c.drawCircle(500+x,478+y,r,p);
            }
        }else{
            p.setShader(new LinearGradient(70,0,820,900,new int[]{0xff040f1d,0xff0e3544,0xff061123},null,Shader.TileMode.CLAMP));
            c.drawRect(0,0,1000,1000,p);
            for(int i=0;i<125;i++){
                float v=i/124f;
                Path curve=new Path();curve.moveTo(-80,550+270*v);
                curve.cubicTo(275,25+545*v,644,910-405*v,1090,154+460*v);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.35f+1.45f*(1-v));
                p.setShader(new LinearGradient(0,320+v*340,960,440-v*95,
                    new int[]{0xff2b5ea2,0xffb3fff4,0xff25d3c4,0xff2878b7,0xff3aeaba},null,Shader.TileMode.CLAMP));
                p.setAlpha((int)(39+151*Math.pow(Math.cos(v*7.6),2)));c.drawPath(curve,p);
            }
        }
        return b;
    }
}
