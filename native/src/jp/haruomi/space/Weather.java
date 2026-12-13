package jp.haruomi.space;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.View;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** One small read-only forecast per selected city. Share results between the two clock surfaces. */
final class Weather {
    static final long REFRESH=30*60000L;
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    private static final Set<View> active=Collections.newSetFromMap(new WeakHashMap<View,Boolean>());
    private static final Set<Integer> running=new HashSet<>();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static int lastCity=-1;
    private static long tried;
    private static final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Typeface font=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    static int city(SharedPreferences p){return Forecast.city(p.getInt("weatherCity",0));}
    static boolean enabled(SharedPreferences p){return p.getBoolean("weather",true);}
    static void start(View v,SharedPreferences p){active.add(v);refresh(p,false);}
    static void stop(View v){active.remove(v);}
    private static boolean valid(SharedPreferences p){
        return Forecast.usable(city(p),p.getInt("weatherFor",-1),System.currentTimeMillis(),p.getLong("weatherAt",0));
    }
    static String description(SharedPreferences p){
        int id=city(p);
        String status=running.contains(id)?"更新中":"取得できませんでした";
        if(!valid(p))return Forecast.CITIES[id]+"   "+status;
        return Forecast.CITIES[id]+"   "+Forecast.name(p.getInt("weatherCode",-1))+"   "+p.getInt("degrees",0)
            +"°C   "+new java.text.SimpleDateFormat("HH:mm",Locale.JAPAN).format(new Date(p.getLong("weatherAt",0)));
    }
    private static void notifyViews(){
        for(View v:new ArrayList<>(active)){
            if(v==null)continue;
            v.invalidate();
            if(v instanceof HomeView)((HomeView)v).weatherChanged();
        }
    }
    static void refresh(SharedPreferences p,boolean manual){
        int id=city(p);
        if(!enabled(p)||running.contains(id))return;
        long elapsed=SystemClock.elapsedRealtime();
        if(!manual&&valid(p)&&System.currentTimeMillis()-p.getLong("weatherFetched",0)<REFRESH)return;
        if(id==lastCity&&elapsed-tried<(manual?5000:5*60000))return;
        lastCity=id;tried=elapsed;running.add(id);
        io.execute(()->{
            HttpURLConnection conn=null;
            try{
                conn=(HttpURLConnection)new URL(Forecast.url(id)).openConnection();
                conn.setConnectTimeout(6500);conn.setReadTimeout(6500);conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("Accept","application/json");
                if(conn.getResponseCode()!=200)return;
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                try(InputStream in=conn.getInputStream()){
                    byte[] b=new byte[1024];int n;
                    while((n=in.read(b))!=-1){if(out.size()+n>16384)return;out.write(b,0,n);}
                }
                JSONObject now=new JSONObject(out.toString("UTF-8")).getJSONObject("current");
                long sample=now.getLong("time")*1000L;
                int code=now.getInt("weather_code");double degrees=now.getDouble("temperature_2m");
                if(!Forecast.usable(id,id,System.currentTimeMillis(),sample)||!Double.isFinite(degrees)
                    ||degrees< -90||degrees>65||Forecast.name(code).isEmpty())return;
                boolean day=now.getInt("is_day")==1;
                main.post(()->{
                    if(enabled(p)&&id==city(p))p.edit().putInt("weatherCode",code).putInt("weatherFor",id)
                        .putLong("weatherAt",sample).putLong("weatherFetched",System.currentTimeMillis())
                        .putBoolean("weatherDay",day).putInt("degrees",(int)Math.round(degrees)).apply();
                });
            }catch(Exception unavailable){/* Keep the previous reading until it expires. */}
            finally{
                if(conn!=null)conn.disconnect();
                main.post(()->{running.remove(id);notifyViews();});
            }
        });
    }
    // Compact forecast chip with vector glyph, city and temperature; each host draws the attribution underneath.
    static void draw(Canvas c,SharedPreferences p,float x,float y,float width,float unit){
        if(!enabled(p)||width<1)return;
        boolean ok=valid(p);
        int id=city(p);
        String sky=ok?Forecast.name(p.getInt("weatherCode",-1)):"";
        boolean stale=ok&&System.currentTimeMillis()-p.getLong("weatherFetched",0)>REFRESH+300000;
        String value=ok?p.getInt("degrees",0)+"°"+(stale?"*":""):running.contains(id)?"…":"--°";
        String title=Forecast.CITIES[id]+"  "+value;
        float fs=Math.min(unit,width/8.5f);
        ink.setTypeface(font);ink.setTextSize(fs);ink.setStyle(Paint.Style.FILL);
        float length=ink.measureText(title)+fs*2.05f;
        float left=x-length/2;
        c.save();c.translate(left+fs*.78f,y);c.scale(fs/24,fs/24);
        ink.setStrokeWidth(2);ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setColor(0xfffafafa);ink.setStyle(Paint.Style.STROKE);
        if(sky.equals("晴れ")){
            if(p.getBoolean("weatherDay",true)){
                ink.setColor(0xffffcc63);c.drawCircle(0,0,6,ink);
                for(int i=0;i<8;i++){c.drawLine(0,10,0,13,ink);c.rotate(45);}
            }else{
                Path moon=new Path();moon.moveTo(4,-11);moon.cubicTo(-15,-12,-15,14,4,11);
                moon.quadTo(11,8,11,4);moon.cubicTo(1,6,-4,-5,4,-11);
                ink.setStyle(Paint.Style.FILL);c.drawPath(moon,ink);
            }
        }else if(sky.equals("霧")){
            for(int i=-1;i<=1;i++)c.drawLine(-10+i*2,6*i,10+i*2,6*i,ink);
        }else if(ok){
            ink.setStyle(Paint.Style.FILL);c.drawCircle(-7,-1,6,ink);c.drawCircle(0,-5,8,ink);
            c.drawCircle(7,-1,6,ink);c.drawRect(-7,-3,7,5,ink);
            if(sky.equals("雨")||sky.equals("雪")){
                ink.setColor(0xffa0daff);for(int i=-1;i<=1;i++){
                    if(sky.equals("雪"))c.drawCircle(i*7,10,2.2f,ink);
                    else c.drawLine(i*7+1,8,i*7-1,12,ink);
                }
            }else if(sky.equals("雷雨")){
                ink.setColor(0xffffce50);ink.setStrokeWidth(3);c.drawLine(3,2,-2,8,ink);
                c.drawLine(-2,8,4,8,ink);c.drawLine(4,8,-1,14,ink);
            }
        }else{c.drawCircle(0,0,10,ink);c.drawLine(0,-4,0,1,ink);c.drawPoint(0,5,ink);}
        c.restore();
        ink.setStyle(Paint.Style.FILL);ink.setColor(0xfffafafa);ink.setTextSize(fs);
        c.drawText(title,left+fs*2.05f,y-(ink.ascent()+ink.descent())*.5f,ink);
    }
}
