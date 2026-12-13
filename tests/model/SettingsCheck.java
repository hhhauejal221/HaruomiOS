package jp.haruomi.space;

import static jp.haruomi.space.SettingsIndex.*;
import static jp.haruomi.space.SettingsIndex.Item.*;
import java.util.*;

public final class SettingsCheck {
    private static void first(String term,Item item){
        List<Item> found=search(term);
        if(found.isEmpty()||found.get(0)!=item)throw new AssertionError(term+" -> "+found);
    }
    public static void main(String[] args){
        for(Item item:Item.values())first(item.title,item);
        first("キーボード",KEYBOARD);
        first("きーぼーど",KEYBOARD);
        first("文字入力",KEYBOARD);
        first(" Ａｐｐｌｅ　Ｍｕｓｉｃ ",MEDIA);
        first("applemusic",MEDIA);
        first("あっぷるみゅーじっく",MEDIA);
        first("Spotify",MEDIA);
        first("ダイナミックアイランド",ISLAND);
        first("dynamic island",ISLAND);
        first("時計 サイズ",CLOCK);
        first("下のバー 位置",POSITION);
        first("island 位置",ISLAND_POSITION);
        first("傾き",TILT);
        first("ホーム ウィジェット",WIDGETS);
        first("ロック 件数",LOCK_ALERTS);
        first("xiaomi",WAKE_HELP);
        first("ロック 出ない",WAKE_HELP);
        if(!search("  ").isEmpty()||!search("xyz9876").isEmpty())throw new AssertionError("empty results");
        if(split(419,1)||split(751,1)||!split(752,1)||!split(900,1)||split(900,1.3f)||!split(1200,1.5f))
            throw new AssertionError("pane widths");
        EnumSet<Section> found=EnumSet.noneOf(Section.class);
        for(Item item:Item.values())found.add(item.section);
        if(found.size()!=7)throw new AssertionError("category coverage");
        System.out.println("Settings search, destination and responsive layout checks passed");
    }
}
