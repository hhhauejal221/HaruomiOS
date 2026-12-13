package jp.haruomi.space;

import java.text.Normalizer;
import java.util.*;

/** Labels, destinations and search terms share one source. No account or notification data. */
final class SettingsIndex {
    enum Section {
        HOME("ホーム画面","home"), LOCK("ロック画面","lock"), BAR("下のバー","toggle"),
        LOOK("壁紙とアイコン","glass"), ALERTS("通知と操作","controls"),
        SERVICES("天気と写真","sun"), SYSTEM("端末とアプリ情報","browser_globe");
        final String title,icon;
        Section(String title,String icon){this.title=title;this.icon=icon;}
    }
    enum Item {
        LAUNCHER(Section.HOME,"標準ホーム","標準ホームにする ランチャー 既定 デフォルト launcher システム"),
        WIDGETS(Section.HOME,"ホームのウィジェット","ウィジェット追加 ウイジェット widget カレンダー バッテリー"),
        HIDDEN(Section.HOME,"非表示のアプリ","隠す 戻す 表示する 復元 かくす"),
        ANIMATION(Section.HOME,"アニメーション","ページ移動 スワイプ 滑らか 動き"),
        VIBRATE(Section.HOME,"タップの振動","バイブ 触覚 ハプティクス"),
        RESET(Section.HOME,"アプリの配置を戻す","初期化 並び順 リセット"),
        CLOCK(Section.LOCK,"時計とウィジェットを編集","サイズ 大きさ 色 スタイル 球体 アナログ 世界時計 電池 アラーム うぃじぇっと とけい"),
        PREVIEW(Section.LOCK,"ロック画面を開く","プレビュー"),
        WAKE(Section.LOCK,"消灯時に時計を準備する","点灯 スリープ 自動 電源"),
        WAKE_HELP(Section.LOCK,"点灯時の表示を確認","Xiaomi HyperOS シャオミ ロック 出ない 権限 バックグラウンド"),
        LOCK_ALERTS(Section.LOCK,"ロック画面に通知","アクセス 許可 件数 つうち"),
        LOCK_WALL(Section.LOCK,"ロック画面の壁紙","背景 黒 かべがみ"),
        DOUBLE(Section.LOCK,"余白をダブルタップ","ホーム ロック ダブルタップ"),
        SHORTCUTS(Section.LOCK,"時計とカメラのショートカット","ボタン"),
        POSITION(Section.BAR,"下のバーの位置","高さ 左右 ホームバー 移動 ジェスチャー"),
        KEYBOARD(Section.BAR,"キーボード表示中はバーを隠す","文字入力 自動 非表示 ime"),
        FULL(Section.BAR,"全画面表示","ナビゲーション 3ボタン フルスクリーン"),
        HANDLE(Section.BAR,"下のジェスチャーバー","ホームバー 白い線 スワイプ"),
        OVERLAY(Section.BAR,"他のアプリでもバーを表示","重ねて表示 テスト 許可 オーバーレイ 常時表示"),
        WALL(Section.LOOK,"ホームの壁紙","背景 かべがみ"),
        PERSONAL(Section.LOOK,"自分の写真を使う","フォト 壁紙 画像 ギャラリー"),
        GLASS(Section.LOOK,"ガラスの強さ","リキグラ 透明度 リキッドグラス liquid glass"),
        TILT(Section.LOOK,"傾きで反射を動かす","ガラス センサー リキグラ 傾ける"),
        COLOR(Section.LOOK,"アイコンの配色","ガラス モノクロ ホワイト 白黒"),
        SHAPE(Section.LOOK,"角丸のアイコン","四角 丸い 形"),
        ISLAND(Section.ALERTS,"Haru Island","dynamic island dynamicisland ダイナミックアイランド 音楽 タイマー 上のバー"),
        ISLAND_POSITION(Section.ALERTS,"Haru Island の位置","アイランド いち 高さ 左右 上下 ドラッグ 移動"),
        MEDIA(Section.ALERTS,"Apple Music などと連携","音楽 再生 曲送り アップルミュージック apple music spotify youtube music"),
        FLOATING(Section.ALERTS,"他のアプリにも Island を表示","アイランド 音楽 上のバー"),
        NOTICES(Section.ALERTS,"通知センター","本文 アクセス 許可 ベル 通知一覧 つうち"),
        CONTROLS(Section.ALERTS,"コントロールセンター","明るさ 音量 bluetooth wifi"),
        TILE(Section.ALERTS,"クイック設定に追加","タイル コントロール"),
        WEATHER(Section.SERVICES,"天気","都市 気温 地域 てんき"),
        PHOTOS(Section.SERVICES,"Google フォト連携","同期 写真 グーグル バックアップ"),
        ABOUT(Section.SYSTEM,"HaruomiOS について","バージョン 使い方 version"),
        ANDROID(Section.SYSTEM,"Android の設定","端末 アンドロイド 本体 システム");

        final Section section;
        final String title,direct,terms;
        Item(Section section,String title,String aliases){
            this.section=section;this.title=title;
            direct=normalize(title).replace(" ","");
            terms=normalize(section.title+" "+title+" "+aliases);
        }
    }
    static String normalize(String input){
        String clean=Normalizer.normalize(input,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).trim();
        StringBuilder out=new StringBuilder();
        for(int i=0;i<clean.length();i++){
            char c=clean.charAt(i);
            out.append(c>='ァ'&&c<='ヶ'?(char)(c-0x60):c);
        }
        return out.toString().replaceAll("\\s+"," ");
    }
    static List<Item> search(String query){
        String text=normalize(query);
        if(text.isEmpty())return Collections.emptyList();
        String target=text.replace(" ","");
        String[] words=text.split(" ");
        List<Item> names=new ArrayList<>(),others=new ArrayList<>();
        outer:for(Item item:Item.values()){
            if(item.direct.contains(target)){
                if(item.direct.equals(target))names.add(0,item);else names.add(item);
                continue;
            }
            for(String part:words)if(!item.terms.contains(part))continue outer;
            others.add(item);
        }
        names.addAll(others);return names;
    }
    static boolean split(int widthDp,float fontScale){
        return widthDp>=Math.round(752*Math.max(1f,Math.min(1.28f,fontScale)));
    }
}
