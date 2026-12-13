package jp.haruomi.space;

import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.EnumMap;
import java.util.List;
import static jp.haruomi.space.MainActivity.*;
import static jp.haruomi.space.SettingsIndex.*;
import static jp.haruomi.space.SettingsIndex.Item.*;

/** A searchable category list and a detail pane sharing the same rows at all widths. */
final class SettingsPanel extends LinearLayout {
    private static final int PANEL=0xff202022,SECONDARY=0xffbfc0c5,SURFACE=0xff181819;
    private static final String[] ICON_STYLES={"モノクロ","ガラス","ホワイト"};
    private final MainActivity a;
    private final LinearLayout rail,detail,menu,content,head;
    private final ScrollView menuScroll,scroll;
    final EditText search;
    private final ImageButton clear,back;
    private final TextView title;
    private final EnumMap<Item,View> anchors=new EnumMap<>(Item.class);
    private LinearLayout group;
    private TextView barStatus;
    private boolean two,measured;
    private int revision;

    SettingsPanel(MainActivity activity){
        super(activity);a=activity;setOrientation(HORIZONTAL);setGravity(Gravity.TOP);
        rail=column();rail.setBackgroundColor(SURFACE);
        detail=column();
        addView(rail,new LayoutParams(MATCH,MATCH));
        addView(detail,new LayoutParams(0,MATCH,1));
        LinearLayout top=a.box(true);top.setPadding(dp(12),dp(9),dp(12),dp(8));
        top.addView(a.iconButton("back","戻る",a::onBackPressed),dp(46),dp(46));
        TextView label=heading("設定",26);label.setPadding(dp(13),0,0,0);
        top.addView(label,new LayoutParams(0,WRAP,1));rail.addView(top,MATCH,WRAP);

        LinearLayout field=a.box(true);field.setBackground(a.shape(0xff2a2a2d,17));
        ImageView glass=image("browser_search",SECONDARY);
        glass.setPadding(dp(13),dp(12),dp(7),dp(12));field.addView(glass,dp(42),dp(48));
        search=a.input("設定を検索","",true);search.setBackground(null);search.setPadding(0,0,0,0);
        search.setTextSize(16);search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.addView(search,new LayoutParams(0,dp(50),1));
        clear=a.iconButton("cross","検索をクリア",this::clearSearch);clear.setBackground(null);
        clear.setVisibility(GONE);field.addView(clear,dp(46),dp(46));
        LayoutParams searchLP=new LayoutParams(MATCH,WRAP);searchLP.setMargins(dp(14),dp(4),dp(14),dp(9));rail.addView(field,searchLP);
        rail.setFocusableInTouchMode(true);rail.requestFocus();
        menuScroll=new ScrollView(a);menuScroll.setClipToPadding(false);
        menu=column();menu.setPadding(dp(12),dp(3),dp(12),dp(26));
        menuScroll.addView(menu,MATCH,WRAP);
        rail.addView(menuScroll,new LayoutParams(MATCH,0,1));
        a.observe(search,q->{clear.setVisibility(q.isEmpty()?GONE:VISIBLE);buildMenu();menuScroll.scrollTo(0,0);});
        search.setOnEditorActionListener((v,id,e)->{
            if(id!=EditorInfo.IME_ACTION_SEARCH)return false;
            List<Item> matches=SettingsIndex.search(query());
            if(!matches.isEmpty())pick(matches.get(0));else a.hideKeys();
            return true;
        });

        head=a.box(true);head.setPadding(dp(14),dp(9),dp(14),dp(8));
        back=a.iconButton("back","設定一覧に戻る",this::list);head.addView(back,dp(46),dp(46));
        title=heading("",22);title.setPadding(dp(12),dp(5),dp(8),dp(5));
        head.addView(title,new LayoutParams(0,WRAP,1));
        head.addView(a.iconButton("home","ホーム",a::showHome),dp(46),dp(46));detail.addView(head,MATCH,WRAP);
        scroll=a.scroll=new ScrollView(a);scroll.setClipToPadding(false);
        detail.addView(scroll,new LayoutParams(MATCH,0,1));
        content=a.body=column();content.setPadding(dp(16),0,dp(16),dp(28));
        scroll.addView(content,new FrameLayout.LayoutParams(MATCH,WRAP,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        render(false);
    }
    private int dp(int n){return a.dp(n);}
    private LinearLayout column(){LinearLayout l=a.box(false);l.setGravity(Gravity.TOP);return l;}
    private TextView heading(String text,int size){
        TextView t=a.txt(text,size,WHITE);t.setTypeface(Typeface.DEFAULT_BOLD);t.setAccessibilityHeading(true);return t;
    }
    private String query(){return search.getText().toString();}
    private ImageView image(String key,int color){
        ImageView image=new ImageView(a);image.setImageResource(ControlPanel.icon(a,key));
        image.setColorFilter(color);image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }
    private void click(View view,Runnable action){
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),view.getBackground(),a.shape(WHITE,15)));
        view.setFocusable(true);view.setOnClickListener(v->{a.tap();action.run();});
    }
    private TextView caption(String text){
        TextView t=a.txt(text,13,SECONDARY);t.setTypeface(Typeface.DEFAULT_BOLD);t.setAccessibilityHeading(true);
        t.setPadding(dp(9),dp(14),dp(5),dp(8));return t;
    }
    private void clearSearch(){a.hideKeys();search.clearFocus();if(search.length()!=0)search.setText("");}
    Section selected(){return a.settingsSection==null?Section.HOME:a.settingsSection;}
    private void list(){
        clearSearch();a.settingsSection=null;render(false);layoutMode();
    }
    boolean back(){
        if(search.length()!=0||search.hasFocus()){clearSearch();return true;}
        if(a.settingsSection!=null&&(!two||selected()!=Section.HOME)){list();return true;}
        return false;
    }
    void show(Section section){
        clearSearch();a.settingsSection=section;render(false);layoutMode();
        if(PageMotion.enabled(a)&&detail.isShown()){
            content.animate().cancel();content.setTranslationX(dp(10));content.setAlpha(.60f);
            content.animate().translationX(0).alpha(1).setDuration(155).start();
        }
    }
    private void pick(Item item){
        show(item.section);
        View row=anchors.get(item);int expected=revision;
        if(row==null)return;
        scroll.post(()->{
            if(expected!=revision||!row.isAttachedToWindow())return;
            Rect bounds=new Rect();row.getDrawingRect(bounds);content.offsetDescendantRectToMyCoords(row,bounds);
            scroll.scrollTo(0,Math.max(0,bounds.top-dp(42)));
            row.setPressed(true);row.postDelayed(()->row.setPressed(false),520);
            row.announceForAccessibility(item.title);
        });
    }
    private void layoutMode(){
        boolean list=!two&&a.settingsSection==null;
        rail.setVisibility(two||list?VISIBLE:GONE);
        detail.setVisibility(list?GONE:VISIBLE);
        back.setVisibility(two?GONE:VISIBLE);
        rail.setBackgroundColor(two?SURFACE:BG);
    }
    @Override protected void onMeasure(int ws,int hs){
        int width=MeasureSpec.getSize(ws);
        boolean split=SettingsIndex.split(Math.round(width/a.scale),getResources().getConfiguration().fontScale);
        if(!measured||split!=two){
            measured=true;two=split;layoutMode();buildMenu();
        }
        int left=two?Math.max(dp(260),Math.min(dp(332),Math.round(width*.33f))):width;
        rail.getLayoutParams().width=left;
        content.getLayoutParams().width=Math.min(dp(780),Math.max(1,two?width-left:width));
        super.onMeasure(ws,hs);
    }
    private String summary(Section s){
        switch(s){
            case HOME:return a.controller.active?"標準ホームとして使用中":"標準ホーム、非表示のアプリ";
            case LOCK:return LockDesign.STYLES[LockFace.readDesign(a.sp).style]+"  ·  時計とウィジェット";
            case BAR:return "位置、キーボード、他のアプリ";
            case LOOK:return "壁紙、ガラスの強さ、配色";
            case ALERTS:return "Haru Island、通知、操作パネル";
            case SERVICES:return "天気の地域、Google フォト";
            default:return "バージョン、Android の設定";
        }
    }
    private void navigation(Section section,String name,String sub,boolean active,Runnable run){
        LinearLayout row=a.box(true);
        row.setPadding(dp(10),dp(9),dp(10),dp(9));row.setMinimumHeight(dp(58));
        if(active)row.setBackground(a.shape(0xff303033,16));
        ImageView icon=image(section.icon,WHITE);
        icon.setBackground(a.shape(active?RED:0xff343438,13));icon.setPadding(dp(8),dp(8),dp(8),dp(8));
        row.addView(icon,dp(37),dp(37));
        LinearLayout text=column();text.setPadding(dp(11),0,dp(4),0);
        TextView label=a.txt(name,16,WHITE);label.setPadding(0,dp(2),0,dp(2));
        if(active)label.setTypeface(Typeface.DEFAULT_BOLD);
        text.addView(label,MATCH,WRAP);
        if(sub!=null){
            TextView hint=a.txt(sub,13,SECONDARY);hint.setPadding(0,dp(2),0,dp(1));text.addView(hint,MATCH,WRAP);
        }
        row.addView(text,new LayoutParams(0,WRAP,1));
        if(!two||sub!=null)row.addView(image("browser_forward",MID),dp(16),dp(16));
        row.setSelected(active);row.setContentDescription(name);click(row,run);menu.addView(row,MATCH,WRAP);
    }
    private void buildMenu(){
        menu.removeAllViews();
        String q=query();
        if(!q.trim().isEmpty()){
            List<Item> found=SettingsIndex.search(q);
            menu.addView(caption("検索結果　"+found.size()+"件"));
            if(found.isEmpty())menu.addView(a.txt("見つかりませんでした。短い言葉で検索してみてください。",15,SECONDARY));
            for(Item item:found)navigation(item.section,item.title,item.section.title,false,()->pick(item));
            return;
        }
        if(!two){
            menu.addView(caption("よく使う設定"));
            navigation(Section.BAR,POSITION.title,null,false,a::editBar);
            navigation(Section.LOCK,CLOCK.title,null,false,()->LockEditor.open(a));
            menu.addView(caption("すべての設定"));
        }
        for(Section s:Section.values())navigation(s,s.title,two?null:summary(s),two&&s==selected(),()->show(s));
    }
    void refresh(){render(true);}
    private void render(boolean keep){
        int y=keep?scroll.getScrollY():0;
        int request=++revision;
        content.removeAllViews();anchors.clear();group=null;barStatus=null;
        title.setText(selected().title);
        switch(selected()){
            case HOME:home();break;
            case LOCK:lock();break;
            case BAR:bar();break;
            case LOOK:look();break;
            case ALERTS:alerts();break;
            case SERVICES:services();break;
            case SYSTEM:system();break;
        }
        buildMenu();
        if(y==0)scroll.scrollTo(0,0);
        else scroll.post(()->{if(request==revision)scroll.scrollTo(0,y);});
    }
    private void section(String name){
        content.addView(caption(name),MATCH,WRAP);group=column();
        group.setBackground(a.shape(PANEL,20));group.setClipToOutline(true);
        content.addView(group,MATCH,WRAP);
    }
    private void note(String text){
        TextView t=a.txt(text,14,SECONDARY);t.setPadding(dp(10),dp(9),dp(10),dp(3));t.setLineSpacing(dp(2),1);
        content.addView(t,MATCH,WRAP);
    }
    private void append(View row){
        if(group.getChildCount()>0){
            View rule=new View(a);rule.setBackgroundColor(0x21ffffff);
            LayoutParams line=new LayoutParams(MATCH,Math.max(1,a.dp(.6f)));line.leftMargin=dp(17);group.addView(rule,line);
        }
        group.addView(row,MATCH,WRAP);
    }
    private LinearLayout entry(Item item,String name,String sub){
        LinearLayout row=a.box(true);row.setMinimumHeight(dp(60));
        row.setPadding(dp(15),dp(10),dp(15),dp(10));
        LinearLayout text=column();TextView t=a.txt(name,16,item==RESET?0xffff817a:WHITE);
        t.setPadding(0,dp(2),dp(6),dp(2));text.addView(t,MATCH,WRAP);
        if(sub!=null){
            TextView small=a.txt(sub,13,SECONDARY);small.setPadding(0,dp(3),dp(8),dp(3));text.addView(small,MATCH,WRAP);
        }
        row.addView(text,new LayoutParams(0,WRAP,1));
        if(item!=null)anchors.put(item,row);
        row.setContentDescription(name);append(row);return row;
    }
    private void link(Item item,String sub,Runnable run){link(item,item.title,sub,run);}
    private void link(Item item,String name,String sub,Runnable run){
        LinearLayout row=entry(item,name,sub);row.addView(image("browser_forward",MID),dp(18),dp(18));click(row,run);
    }
    private void toggle(Item item,String sub,boolean yes,Runnable run){
        LinearLayout row=entry(item,item.title,sub);
        Switch sw=new Switch(a){
            @Override public boolean onTouchEvent(MotionEvent event){return false;}
        };
        sw.setChecked(yes);sw.setClickable(false);sw.setFocusable(false);
        sw.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        sw.setThumbTintList(ColorStateList.valueOf(WHITE));
        sw.setTrackTintList(ColorStateList.valueOf(yes?RED:0xff69696e));
        row.addView(sw,WRAP,WRAP);
        row.setContentDescription(item.title+"、"+(yes?"オン":"オフ"));
        row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(v,info);
                info.setClassName(Switch.class.getName());info.setCheckable(true);info.setChecked(yes);
            }
        });
        click(row,run);
    }
    private void pref(Item item,String key,boolean def,String sub){
        boolean on=a.flag(key,def);
        toggle(item,sub,on,()->{
            a.sp.edit().putBoolean(key,!on).apply();
            if(item==KEYBOARD||item==FLOATING||item==ISLAND)BarService.stopPreview();
            if(item==FULL||item==HANDLE||item==KEYBOARD){a.bars();a.home.invalidate();}
            if(item==ISLAND||item==FLOATING)a.refreshIsland();
            refresh();
        });
    }
    private void home(){
        section("よく使う設定");
        link(WIDGETS,"追加・切り替え・削除",a.home.widgets::manage);
        link(POSITION,"左右と高さを調整",a::editBar);
        link(CLOCK,null,()->LockEditor.open(a));
        section("ホームアプリ");
        link(LAUNCHER,a.controller.active?"標準ホームを変更":"標準ホームにする",
            a.controller.active?"HaruomiOS を使用中":"ホームボタンで起動するアプリを選択",a.controller::selectHome);
        if(!a.controller.active)link(null,"ホームアプリの選択画面",null,a.controller::homeSettings);
        link(HIDDEN,a.hidden.isEmpty()?"非表示のアプリはありません":a.hidden.size()+" 個を非表示中",a::hiddenApps);
        section("操作");
        pref(ANIMATION,"motion",true,"ページ移動やアプリの開閉");
        pref(VIBRATE,"vibrate",true,null);
        section("配置のリセット");
        link(RESET,"ホームとドックの並びを初期設定に戻します",a::resetSlots);
    }
    private void lock(){
        LockDesign design=LockFace.readDesign(a.sp);
        section("デザイン");
        link(CLOCK,LockDesign.STYLES[design.style]+"   ·   "+design.size+"％   ·   ウィジェット "+design.widgets.size()+" 個",()->LockEditor.open(a));
        link(PREVIEW,"保存したデザインを確認",a.controller::showLock);
        section("表示と操作");
        pref(WAKE,"wakeClock",true,"ホームまたは外部バーの使用中に動作します");
        link(WAKE_HELP,"端末のアプリ情報を開く",()->a.launch(new Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.getPackageName()))));
        if(a.flag("wakeClock",true)){
            String status=WakeClock.status();
            if(!status.isEmpty())note("前回の消灯　"+status);
            link(null,"他のアプリの使用中",BarService.enabled(a)&&BarService.running()?
                "外部バーを使用中":"「他のアプリでもバーを表示」で設定",()->pick(OVERLAY));
            String make=Build.MANUFACTURER;
            if("Xiaomi".equalsIgnoreCase(make)||"Redmi".equalsIgnoreCase(make)||"POCO".equalsIgnoreCase(make))
                note("時計が出ない場合は、端末の「その他の権限」で「ロック画面に表示」とバックグラウンドでの画面表示を確認してください。項目名は機種により異なります。");
        }
        section("ショートカット");
        pref(DOUBLE,"doubleLock",true,"ホームから時計画面を開きます");
        pref(SHORTCUTS,"shortcuts",true,null);
        note("端末のロックと本人確認は Android が管理します。端末の設定によっては標準のロック画面も表示されます。");
        section("通知");
        boolean requested=a.flag("lockAlerts",false),access=LockNotifications.allowed(a);
        toggle(LOCK_ALERTS,requested&&!access?"通知へのアクセスが必要です":"アプリ名と件数のみ",requested,()->{
            if(requested){a.sp.edit().putBoolean("lockAlerts",false).apply();refresh();return;}
            a.confirm("通知へのアクセスは通知の内容を読める権限です。ロック画面にはアプリ名と件数だけを表示します。",()->{
                a.sp.edit().putBoolean("lockAlerts",true).apply();refresh();
                if(!LockNotifications.allowed(a))a.notificationAccess();
            });
        });
        if(requested||access)link(null,access?"通知へのアクセスを管理":"通知へのアクセスを許可する",null,a::notificationAccess);
        if(requested){
            TextView status=a.txt(LockNotifications.status(a),14,SECONDARY);status.setPadding(dp(10),dp(9),dp(10),dp(4));
            content.addView(status,MATCH,WRAP);
            status.postDelayed(()->{if(status.isAttachedToWindow())status.setText(LockNotifications.status(a));},1350);
        }
        section(LOCK_WALL.title);
        link(LOCK_WALL,"背景を黒に戻す",wallName(true),()->{a.num("clockWall",-1);refresh();});
        a.wallpaperChoices(true);
    }
    private String wallName(boolean lock){
        int id=a.opt(lock?"clockWall":"wall",lock?-1:0);
        return "現在の壁紙　"+(id>=0&&id<Wallpapers.NAMES.length?Wallpapers.NAMES[id]:"ブラック");
    }
    private void bar(){
        section("位置と動作");
        link(POSITION,"縦向き・横向きで別々に保存できます",a::editBar);
        pref(KEYBOARD,BarKeyboard.PREF,true,null);
        section("HaruomiOS 内の表示");
        pref(FULL,"full",true,a.flag("full",true)?null:"端末のナビゲーションバーを使用中");
        pref(HANDLE,"handle",true,a.flag("full",true)?"タップでホーム、長押しで履歴":"全画面表示をオンにすると使えます");
        section("他のアプリで使う");
        boolean enabled=BarService.enabled(a);
        toggle(OVERLAY,"画面下にバーと操作ボタンを表示",enabled,a::toggleExternalBar);
        if(enabled){
            link(null,"表示テスト","12秒間バーを表示",()->{
                BarService.enable(a,true);a.notice("12秒間、外部アプリ用のバーを表示します");
                postDelayed(this::refreshStatus,600);postDelayed(this::refreshStatus,12500);
            });
            link(null,"端末のアプリ設定","省電力と表示の許可",()->a.launch(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.getPackageName()))));
            if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                link(null,"通知からも開けるようにする",null,()->a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},74));
        }
        barStatus=a.txt("",14,SECONDARY);barStatus.setPadding(dp(9),dp(9),dp(9),dp(2));
        content.addView(barStatus,MATCH,WRAP);refreshStatus();barStatus.postDelayed(this::refreshStatus,900);
        if(enabled)note("下に払うとコントロールセンター、横に払うと一時的に非表示にできます。端末が重ね表示を制限する画面もあります。");
    }
    void refreshStatus(){
        if(barStatus==null||a.settingsPanel!=this)return;
        String status=!BarService.allowed(a)?"「他のアプリの上に表示」の許可が必要です。":
            !a.flag("externalBar",false)?"表示する権限があります。":!BarService.running()?"起動待ちです。表示テストで再起動できます。":
            BarService.attached()?"表示テスト中":"バーを実行中";
        barStatus.setText(status);
    }
    private void look(){
        section("アイコン");
        entry(COLOR,COLOR.title,null);
        LinearLayout choices=a.box(true);choices.setPadding(dp(9),0,dp(9),dp(13));
        for(int n=0;n<ICON_STYLES.length;n++){
            final int index=n;
            TextView v=a.action(ICON_STYLES[n],a.opt("icons",1)==n?WHITE:0xff37373b,()->{
                a.num("icons",index);a.home.invalidate();refresh();
            });
            v.setSelected(a.opt("icons",1)==n);v.setTextSize(14);v.setPadding(dp(2),dp(6),dp(2),dp(6));
            a.slotView(choices,v,WRAP);
        }
        group.addView(choices,MATCH,WRAP);
        pref(SHAPE,"square",false,null);
        section("リキッドグラス");
        LinearLayout strength=entry(GLASS,GLASS.title,"ガラスを左右に動かして試せます");
        GlassPreview sample=new GlassPreview(a);
        LayoutParams sampleBox=new LayoutParams(MATCH,dp(100));
        sampleBox.setMargins(dp(15),0,dp(15),dp(3));group.addView(sample,sampleBox);
        TextView percent=a.txt(a.opt("glass",70)+"%",15,WHITE);strength.addView(percent);
        SeekBar level=a.slider(a.opt("glass",70),v->{a.num("glass",v);percent.setText(v+"%");sample.invalidate();a.home.invalidate();});
        level.setProgressTintList(ColorStateList.valueOf(RED));level.setThumbTintList(ColorStateList.valueOf(WHITE));
        level.setContentDescription(GLASS.title);group.addView(level,MATCH,dp(50));
        pref(TILT,"glassTilt",true,"ホームを表示中に端末の傾きに合わせて光が動きます");
        section(WALL.title);link(PERSONAL,wallName(false),a::gallery);
        anchors.put(WALL,group);a.wallpaperChoices(false);
    }
    private void alerts(){
        section("Haru Island");
        pref(ISLAND,"island",true,"再生中の曲やタイマーを表示");
        link(ISLAND_POSITION,"黒いバーをドラッグ。縦向き・横向きで別々に保存",()->{
            if(!a.flag("island",true)){a.notice("先に Haru Island をオンにしてください");return;}
            a.island.preview();
        });
        if(a.flag("island",true))link(null,"位置を上中央に戻す","今の画面の向きだけリセット",a.island::resetPosition);
        boolean on=a.flag("mediaSessions",false),allowed=LockNotifications.allowed(a);
        toggle(MEDIA,on&&!allowed?"端末で通知へのアクセスを許可してください":"再生中の曲名と曲送りなどの操作",on,()->{
            if(on){a.sp.edit().putBoolean("mediaSessions",false).apply();BarService.stopPreview();a.refreshIsland();refresh();return;}
            a.confirm("Apple Music などが Android に公開している再生情報を表示します。「通知へのアクセス」は通知の内容を読める権限です。通知センターとロック画面の通知表示は別に設定できます。",()->{
                a.sp.edit().putBoolean("mediaSessions",true).apply();a.refreshIsland();refresh();
                if(!LockNotifications.allowed(a))a.notificationAccess();
            });
        });
        if(on)link(null,allowed?"通知へのアクセスを管理":"通知へのアクセスを許可する",a.mediaStatus(),a::notificationAccess);
        pref(FLOATING,"floatingIsland",false,"音楽連携と外部アプリ用の下のバーが必要です");
        if(a.flag("floatingIsland",false)&&!BarService.enabled(a))
            link(null,"下のバーの設定","「他のアプリでもバーを表示」をオンにします",()->show(Section.BAR));
        section("ホームの通知");
        link(NOTICES,a.flag("homeNotices",false)?a.flag("homeBodies",false)?"タイトルと本文を表示":"アプリ名と時刻を表示":"ホームの通知はオフ",()->{
            a.parentPage="settings";a.notifications.open();
        });
        link(null,"ロック画面の通知","表示する内容とアクセス権",()->pick(LOCK_ALERTS));
        section("クイック操作");
        link(CONTROLS,"ホーム右上から下にスワイプ",a::quick);
        link(TILE,"他のアプリからも開けます",()->ControlTile.offer(a));
    }
    private void services(){
        section("表示と連携");
        link(WEATHER,Weather.enabled(a.sp)?Forecast.CITIES[Weather.city(a.sp)]:"オフ",()->{
            a.parentPage="settings";a.weatherSettings();
        });
        link(PHOTOS,"写真の選択とバックアップ設定",a.cloudPhotos::settings);
    }
    private void system(){
        section("アプリ情報");
        link(ABOUT,"バージョン 0.5.7",()->{a.parentPage="settings";a.about();});
        section("端末");
        link(ANDROID,Build.MODEL+"   ·   Android "+Build.VERSION.RELEASE,()->a.launch(new Intent(Settings.ACTION_SETTINGS)));
    }
}
