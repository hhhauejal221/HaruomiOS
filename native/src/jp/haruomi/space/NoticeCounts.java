package jp.haruomi.space;

import java.util.*;

/** Only package names and counters survive aggregation. Input order is newest first. */
final class NoticeCounts {
    private final Set<String> hidden;
    private final LinkedHashMap<String,Integer> counts=new LinkedHashMap<>();
    NoticeCounts(Set<String> blocked){hidden=blocked;}
    // A badge, light or heads-up restriction alone does not hide the lock-screen list.
    static boolean listAllowed(int effects,int listMask){return (effects&listMask)==0;}
    static boolean include(Set<String> hidden,String pkg,boolean ownProfile,boolean restricted,boolean summary){
        return pkg!=null&&!pkg.isEmpty()&&ownProfile&&!restricted&&!summary&&!hidden.contains("@"+pkg);
    }
    void add(String pkg,boolean ownProfile,boolean restricted,boolean summary){
        if(!include(hidden,pkg,ownProfile,restricted,summary))return;
        counts.put(pkg,counts.getOrDefault(pkg,0)+1);
    }
    List<String> entries(){return new ArrayList<>(counts.keySet());}
    int count(String pkg){return counts.getOrDefault(pkg,0);}
}
