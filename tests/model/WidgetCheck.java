package jp.haruomi.space;

import java.util.*;

public final class WidgetCheck {
    private static void expect(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        int list=1<<8;
        expect(NoticeCounts.listAllowed(0,list));
        expect(NoticeCounts.listAllowed(1<<4|1<<6,list));
        expect(!NoticeCounts.listAllowed(list,list)&&!NoticeCounts.listAllowed(list|1<<4,list));
        NoticeCounts n=new NoticeCounts(Collections.singleton("@hidden"));
        n.add("hidden",true,false,false);
        n.add("otherProfile",false,false,false);
        n.add("secret",true,true,false);
        n.add("summary",true,false,true);
        expect(n.entries().isEmpty());
        n.add("first",true,false,false);
        n.add("second",true,false,false);
        n.add("first",true,false,false);
        n.add("first",true,false,true);
        expect(n.entries().equals(Arrays.asList("first","second")));
        expect(n.count("first")==2&&n.count("second")==1&&n.count("hidden")==0);
        String[] conditions={"晴れ","薄曇り","曇り","霧","雪","雨","雷雨","雪","雨",""};
        int[] codes={0,2,3,45,75,61,99,86,82,-1};
        for(int i=0;i<codes.length;i++)expect(conditions[i].equals(Forecast.name(codes[i])));
        HashSet<String> queries=new HashSet<>();
        for(int i=0;i<Forecast.CITIES.length;i++){
            String url=Forecast.url(i);
            expect(url.startsWith("https://api.open-meteo.com/v1/forecast?latitude="));
            expect(url.contains("&longitude=")&&url.contains("&current=temperature_2m,weather_code,is_day"));
            expect(queries.add(url));
        }
        expect(Forecast.url(-1).equals(Forecast.url(0)));
        long now=1000000000;
        expect(Forecast.usable(0,0,now,now-7200000));
        expect(!Forecast.usable(0,0,now,now-10800000));
        expect(!Forecast.usable(0,1,now,now));
        expect(!Forecast.usable(0,0,now,now+1800000));
        System.out.println("PASS: notification privacy, grouping, "+queries.size()+" cities, weather codes and expiry");
    }
}
