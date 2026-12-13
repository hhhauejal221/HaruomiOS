package jp.haruomi.space;

import java.util.*;

/** Only package names and counters survive aggregation. Input order is newest first. */
final class NoticeCounts {
    private final Set<String> hidden;
    private final LinkedHashMap<String,Integer> counts=new LinkedHashMap<>();
    NoticeCounts(Set<String> blocked){hidden=blocked;}
    void add(String pkg,boolean ownProfile,boolean restricted,boolean summary){
        if(pkg==null||pkg.isEmpty()||!ownProfile||restricted||summary||hidden.contains("@"+pkg))return;
        counts.put(pkg,counts.getOrDefault(pkg,0)+1);
    }
    List<String> entries(){return new ArrayList<>(counts.keySet());}
    int count(String pkg){return counts.getOrDefault(pkg,0);}
}
