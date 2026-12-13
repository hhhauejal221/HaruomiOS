package jp.haruomi.space;

import java.util.ArrayList;

/** Editable, bounded settings. Widget IDs are stable and stored in the chosen order. */
final class LockDesign {
    static final int ECLIPSE=0,SILVER=1,BLACK=2,ANALOG=3;
    static final int BATTERY=0,ALARM=1,WORLD=2,WEATHER=3,CALENDAR=4,MAX=3;
    static final int MIN_SIZE=60,MAX_SIZE=140;
    static final String[] STYLES={"Eclipse","Silver","Black","アナログ"};
    static final String[] WIDGETS={"電池残量","次のアラーム","世界時計","天気","カレンダー"};
    static final String[] COLORS={"レッド","ブルー","ミント","アンバー","ライラック"};
    static final int[] TINTS={0xffff4137,0xff82c5ff,0xff71e5bf,0xffffc164,0xffd1adff};
    static final String[] CITIES={"ソウル","ロンドン","ニューヨーク","パリ","シドニー","台北","ロサンゼルス","東京"};
    static final String[] ZONES={"Asia/Seoul","Europe/London","America/New_York","Europe/Paris",
        "Australia/Sydney","Asia/Taipei","America/Los_Angeles","Asia/Tokyo"};
    int style,size,zone,accent;
    boolean dots;
    final ArrayList<Integer> widgets=new ArrayList<>(MAX);

    LockDesign(int style,int size,boolean dots,int accent,int zone,String order){
        this.style=valid(style,STYLES.length);
        this.size=Math.max(MIN_SIZE,Math.min(MAX_SIZE,size));
        this.dots=dots;this.accent=valid(accent,TINTS.length);this.zone=valid(zone,ZONES.length);
        if(order!=null)for(String s:order.split(",")){
            if(widgets.size()==MAX)break;
            try{
                int id=Integer.parseInt(s);
                if(id>=0&&id<WIDGETS.length&&!widgets.contains(id))widgets.add(id);
            }catch(NumberFormatException ignored){}
        }
    }
    private static int valid(int n,int count){return n>=0&&n<count?n:0;}
    String order(){
        StringBuilder result=new StringBuilder();
        for(int id:widgets){if(result.length()>0)result.append(',');result.append(id);}
        return result.toString();
    }
    boolean toggle(int id){
        if(widgets.remove(Integer.valueOf(id)))return true;
        if(id<0||id>=WIDGETS.length||widgets.size()==MAX)return false;
        widgets.add(id);return true;
    }
    void reset(){
        style=ECLIPSE;size=100;accent=zone=0;dots=true;widgets.clear();
    }
    int tint(){return TINTS[accent];}
    float scaled(float normal,float limit){return Math.max(0,Math.min(normal*size/100f,limit));}
    float widgetHeight(float w,float space,float density){
        if(widgets.isEmpty()||space<90*density)return 0;
        float width=Math.min(w*.9f,widgets.size()*170*density)/widgets.size();
        return Math.min(width*.52f,Math.min(76*density,Math.max(29*density,space*.20f)));
    }
}
