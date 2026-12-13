package jp.haruomi.space;

import java.util.*;

/** Stored separately from application slots, including the four dock entries. */
final class WidgetStack {
    static final String[] KEYS={"clock","calendar","power","todo"};
    static final String[] NAMES={"時計と天気","カレンダー","バッテリー","やること"};
    final ArrayList<String> entries=new ArrayList<>();
    String current="";
    WidgetStack(List<String> saved,String selected){
        for(String key:saved)if((builtIn(key)>=0||id(key)>0)&&!entries.contains(key))entries.add(key);
        if(entries.contains(selected))current=selected;
    }
    static int builtIn(String key){return Arrays.asList(KEYS).indexOf(key);}
    static int id(String key){
        if(key!=null&&key.startsWith("android:"))try{
            int id=Integer.parseInt(key.substring(8));if(id>0&&key.equals("android:"+id))return id;
        }catch(NumberFormatException ignored){}
        return -1;
    }
    void select(String key){
        if(!key.isEmpty()&&builtIn(key)<0&&id(key)<=0)return;
        if(!key.isEmpty()&&!entries.contains(key))entries.add(key);
        current=key;
    }
    void next(){if(!entries.isEmpty())current=entries.get((entries.indexOf(current)+1)%entries.size());}
    void remove(String key){
        int index=entries.indexOf(key);if(index<0)return;
        entries.remove(index);
        if(current.equals(key))current=entries.isEmpty()?"":entries.get(index%entries.size());
    }
}
