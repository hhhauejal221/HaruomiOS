package jp.haruomi.space;

import java.util.*;

/** Maps grid cells around the four dock entries used since 0.3. Saved positions stay stable. */
final class HomeSlots {
    static final int PAGE_SIZE=8;
    static final int ADD=-2, BROWSE=-1, DOCK_START=8, DOCK_END=12;
    static final String[] DEFAULTS={"clock","cal","gallery","calc","notes","music","dot","settings","web","camera","todo","history"};
    private final ArrayList<String> entries=new ArrayList<>();

    HomeSlots(List<String> saved){
        for(int i=0;i<Math.max(DOCK_END,saved.size());i++){
            String id=i<saved.size()?saved.get(i):DEFAULTS[i];
            entries.add(id==null?"":id);
        }
        trim();
    }
    static boolean dock(int slot){return slot>=DOCK_START&&slot<DOCK_END;}
    static int slotForCell(int cell){return cell<DOCK_START?cell:cell+(DOCK_END-DOCK_START);}
    static int cellForSlot(int slot){return dock(slot)?-1:slot<DOCK_START?slot:slot-(DOCK_END-DOCK_START);}
    int size(){return entries.size();}
    String get(int slot){return entries.get(slot);}
    int cells(){return entries.size()-(DOCK_END-DOCK_START);}
    int pages(){return (cells()+PAGE_SIZE-1)/PAGE_SIZE;}
    int indexOf(String id){return entries.indexOf(id);}
    Set<String> snapshot(){return new HashSet<>(entries);}
    int add(String id){
        check(id);
        int slot=indexOf(id);
        if(slot>=0)return slot;
        for(int i=0;i<entries.size();i++){
            if(!dock(i)&&entries.get(i).isEmpty()){entries.set(i,id);return i;}
        }
        entries.add(id);
        return entries.size()-1;
    }
    void place(int slot,String id){
        check(id);
        int old=indexOf(id);
        if(old>=0)entries.set(old,entries.get(slot));
        entries.set(slot,id);
        trim();
    }
    void remove(int slot){entries.set(slot,"");trim();}
    private void trim(){
        while(entries.size()>DOCK_END&&entries.get(entries.size()-1).isEmpty())entries.remove(entries.size()-1);
    }
    private static void check(String id){
        if(id==null||id.isEmpty())throw new IllegalArgumentException("Empty app id");
    }
}
