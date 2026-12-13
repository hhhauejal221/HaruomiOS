package jp.haruomi.space;

import android.graphics.*;
import android.text.*;
import android.view.*;
import java.util.*;
import static jp.haruomi.space.MainActivity.*;

/** Local cards use the same time, forecast, battery and tasks as the rest of the launcher. */
final class LocalWidget extends View {
    private final MainActivity a;
    private final String key;
    private final TextPaint pen=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private static final String[] DAYS={"日","月","火","水","木","金","土"};
    LocalWidget(MainActivity owner,String name,Runnable manage){
        super(owner);a=owner;key=name;
        setContentDescription(WidgetStack.NAMES[WidgetStack.builtIn(key)]+"。長押しで管理");
        setOnLongClickListener(v->{manage.run();return true;});
        setOnClickListener(v->{a.tap();a.open(key.equals("calendar")?"cal":key.equals("power")?"about":key);});
    }
    private void label(Canvas c,String text,float x,float y,float size,int color,boolean bold){
        pen.setStyle(Paint.Style.FILL);pen.setTextAlign(Paint.Align.CENTER);pen.setTextSize(size);
        pen.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);pen.setColor(color);
        c.drawText(text,x,y-(pen.ascent()+pen.descent())/2,pen);
    }
    @Override protected void onDraw(Canvas c){
        Calendar day=Calendar.getInstance();
        int date=day.get(Calendar.DATE),month=day.get(Calendar.MONTH)+1;
        String dow=DAYS[day.get(Calendar.DAY_OF_WEEK)-1];
        float w=getWidth(),h=getHeight(),s=Math.min(Math.min(w/16,h/8),a.dp(23));
        if(s<=0)return;
        if(key.equals("clock")){
            String time=String.format(Locale.US,"%02d:%02d",day.get(Calendar.HOUR_OF_DAY),day.get(Calendar.MINUTE));
            label(c,time,w*.5f,h*.34f,s*3.05f,WHITE,true);
            if(Weather.enabled(a.sp)){
                Weather.draw(c,a.sp,w*.5f,h*.69f,w*.9f,s*1.2f);
                label(c,"Open-Meteo",w*.5f,h*.86f,s*.64f,0xcfffffff,false);
            }else label(c,month+"月"+date+"日  "+dow+"曜日",w*.5f,h*.68f,s,WHITE,false);
        }else if(key.equals("calendar")){
            label(c,month+"月  "+dow+"曜日",w*.23f,h*.28f,s,0xffffa196,true);
            label(c,""+date,w*.23f,h*.60f,s*3.7f,WHITE,true);
            float cell=Math.min(w*.072f,h/8),x0=w*.70f-3*cell,y0=h*.5f-3*cell;
            day.set(Calendar.DATE,1);int first=day.get(Calendar.DAY_OF_WEEK)-1;
            for(int i=0;i<7;i++)label(c,DAYS[i],x0+i*cell,y0,cell*.58f,i==0?0xffffa196:MID,true);
            for(int i=1;i<=day.getActualMaximum(Calendar.DATE);i++){
                int n=i-1+first;
                float x=x0+n%7*cell,y=y0+(1+n/7)*cell;
                if(i==date){
                    pen.setColor(0xfffafafa);c.drawCircle(x,y,cell*.51f,pen);
                    pen.setColor(0xffce261f);c.drawCircle(x,y,cell*.445f,pen);
                }
                label(c,""+i,x,y,cell*.60f,WHITE,i==date);
            }
        }else if(key.equals("power")){
            float x=w*.27f,y=h*.50f,r=Math.min(w*.15f,h*.34f);
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(r*.17f);pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setColor(0x45ffffff);c.drawCircle(x,y,r,pen);pen.setColor(a.battery<20?RED:0xffc7ffc2);
            c.drawArc(x-r,y-r,x+r,y+r,-90,Math.max(0,a.battery)*3.6f,false,pen);
            label(c,a.percent().isEmpty()?"—":a.percent(),x,y,r*.52f,WHITE,true);
            label(c,"バッテリー",w*.69f,h*.40f,s*1.35f,WHITE,true);
            label(c,android.os.Build.MODEL,w*.69f,h*.61f,s*.83f,0xe0ffffff,false);
        }else{
            ArrayList<String> todo=new ArrayList<>();
            for(String task:a.array("tasks"))if(task.startsWith("0"))todo.add(task.substring(1));
            label(c,"やること    "+todo.size(),w/2,h*.20f,s*1.15f,0xffffb2aa,true);
            if(todo.isEmpty())label(c,"＋  タスクを追加",w/2,h*.57f,s,WHITE,false);
            for(int i=0;i<Math.min(3,todo.size());i++){
                pen.setTextSize(s);String title=TextUtils.ellipsize(todo.get(i),pen,.85f*w,TextUtils.TruncateAt.END).toString();
                label(c,title,w/2,h*(.42f+i*.18f),s,WHITE,false);
            }
        }
    }
}
