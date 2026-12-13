package jp.haruomi.space;

import android.app.AlarmManager;
import android.content.*;
import android.graphics.*;
import android.text.*;
import java.util.*;
import static jp.haruomi.space.LockDesign.*;

/** Read-only tiles. No intents or actions are exposed on a locked device. */
final class LockWidgets {
    private final SharedPreferences settings;
    private final LockDesign design;
    private final TextPaint ink=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF card=new RectF();
    private String alarm="なし",world="",day="";
    private long lastMinute=-1;
    private int lastCity=-1;
    private boolean hasAlarm;
    LockWidgets(SharedPreferences prefs,LockDesign config){settings=prefs;design=config;}
    void reset(){lastMinute=-1;}
    private void refresh(Context c,Calendar now){
        long minute=now.getTimeInMillis()/60000;
        boolean needAlarm=design.widgets.contains(ALARM);
        if(minute==lastMinute&&lastCity==design.zone&&needAlarm==hasAlarm)return;
        lastMinute=minute;lastCity=design.zone;hasAlarm=needAlarm;
        Calendar other=Calendar.getInstance(TimeZone.getTimeZone(ZONES[design.zone]));
        other.setTimeInMillis(now.getTimeInMillis());
        world=String.format(Locale.US,"%02d:%02d",other.get(Calendar.HOUR_OF_DAY),other.get(Calendar.MINUTE));
        day=String.format(Locale.JAPAN,"%d月%d日",now.get(Calendar.MONTH)+1,now.get(Calendar.DAY_OF_MONTH));
        alarm="なし";
        if(needAlarm)try{
            AlarmManager.AlarmClockInfo next=c.getSystemService(AlarmManager.class).getNextAlarmClock();
            if(next!=null){
                Calendar time=Calendar.getInstance();time.setTimeInMillis(next.getTriggerTime());
                alarm=String.format(Locale.JAPAN,"%ta %tH:%tM",time,time,time);
            }
        }catch(RuntimeException unavailable){alarm="—";}
    }
    private void label(Canvas c,String value,float x,float y,float size,float width,int color){
        ink.setStyle(Paint.Style.FILL);ink.setColor(color);ink.setTextAlign(Paint.Align.CENTER);
        ink.setTextSize(size);
        float measured=ink.measureText(value);
        if(measured>width)ink.setTextSize(size*width/measured);
        c.drawText(value,x,y-(ink.ascent()+ink.descent())*.5f,ink);
    }
    float draw(Canvas c,Context context,Calendar now,String charge,float w,float top,float bottom,float unit){
        float height=design.widgetHeight(w,bottom-top,unit);
        if(height<=0)return bottom;
        refresh(context,now);
        int count=design.widgets.size();
        float step=Math.min(w*.90f/count,170*unit),gap=Math.min(9*unit,step*.065f);
        float radius=Math.min(height*.30f,20*unit),y=bottom-height*.5f;
        float size=Math.min(height*.30f,step*.18f);
        ink.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        for(int i=0;i<count;i++){
            int id=design.widgets.get(i);
            float x=w*.5f+(i-(count-1)*.5f)*step,span=(step-gap)*.5f;
            card.set(x-span,bottom-height,x+span,bottom);
            ink.setColor(0xc0202024);ink.setStyle(Paint.Style.FILL);c.drawRoundRect(card,radius,radius,ink);
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(Math.max(.6f,unit));ink.setColor(0x51ffffff);
            c.drawRoundRect(card,radius,radius,ink);
            if(id==WEATHER&&Weather.enabled(settings)){
                Weather.draw(c,settings,x,y-height*.1f,span*1.85f,size*.84f);
                label(c,"Open-Meteo",x,y+height*.22f,size*.53f,span*1.75f,0xccffffff);
                continue;
            }
            String title=id==WORLD?CITIES[design.zone]:WIDGETS[id];
            String value=id==BATTERY?(charge.isEmpty()?"—":charge):id==ALARM?alarm:id==WORLD?world:id==CALENDAR?day:"オフ";
            boolean meter=id==BATTERY||id==CALENDAR;
            label(c,title,x,y-height*.20f,size*.68f,span*1.7f,0xffd2d2d6);
            label(c,value,x,y+height*(meter?.08f:.15f),size,span*1.75f,0xfffafafa);
            if(meter){
                float length=span*1.24f,r=Math.max(.6f,height*.021f),bottomY=bottom-height*.15f;
                if(id==BATTERY){
                    float level=0;
                    try{level=Integer.parseInt(charge.replace("%",""))*.01f;}catch(NumberFormatException ignored){}
                    ink.setColor(0x47ffffff);
                    c.drawRoundRect(x-length/2,bottomY-r,x+length/2,bottomY+r,r,r,ink);
                    ink.setColor(design.tint());
                    c.drawRoundRect(x-length/2,bottomY-r,x-length/2+length*level,bottomY+r,r,r,ink);
                }else{
                    for(int j=0;j<7;j++){
                        ink.setColor(j==now.get(Calendar.DAY_OF_WEEK)-1?design.tint():0x66ffffff);
                        c.drawCircle(x+(j-3)*length/7,bottomY,r*1.55f,ink);
                    }
                }
            }
        }
        return bottom-height-Math.min(13*unit,height*.18f);
    }
}
