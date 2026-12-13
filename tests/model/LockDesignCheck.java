package jp.haruomi.space;

import java.util.TimeZone;
import static jp.haruomi.space.LockDesign.*;

public final class LockDesignCheck {
    static void expect(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        LockDesign d=new LockDesign(-2,260,true,500,500,"2,2,-1,bad,7,4,0,3");
        expect(d.size==MAX_SIZE&&d.style==ECLIPSE&&d.accent==0&&d.zone==0);
        expect(d.order().equals("2,4,0")&&!d.toggle(WEATHER));
        expect(d.toggle(CALENDAR)&&d.toggle(WEATHER)&&d.order().equals("2,0,3"));
        d.reset();expect(d.size==100&&d.dots&&d.widgets.isEmpty());
        expect(d.widgetHeight(900,580,1)==0);
        expect(ZONES.length==CITIES.length&&COLORS.length==TINTS.length);
        for(String id:ZONES)expect(TimeZone.getTimeZone(id).getID().equals(id));
        int cases=0;
        for(int style=0;style<STYLES.length;style++){
            for(int n=1;n<=MAX;n++){
                String order=n==1?"1":n==2?"0,4":"4,2,1";
                for(int percent=MIN_SIZE;percent<=MAX_SIZE;percent++){
                    d=new LockDesign(style,percent,false,1,1,order);
                    expect(d.order().equals(order)&&d.style==style&&d.size==percent&&!d.dots);
                    expect(d.scaled(100,200)==percent&&d.scaled(100,80)<=80);
                    for(int w:new int[]{320,390,640,800,1280}){
                        for(int room:new int[]{88,100,170,260,500,980}){
                            float row=d.widgetHeight(w,room,1);
                            expect(row>=0&&row<=76&&row*1.18f<room*.42f);
                            expect(room>=90?row>0:row==0);
                            cases++;
                        }
                    }
                }
            }
        }
        System.out.println("PASS: lock styles, sizes, time zones, widget limits, ordering, restore, reset and "+cases+" layouts");
    }
}
