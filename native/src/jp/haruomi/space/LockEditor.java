package jp.haruomi.space;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static jp.haruomi.space.MainActivity.*;
import static jp.haruomi.space.LockDesign.*;

/** Live preview and a draft shared only by the editor until Save is tapped. */
final class LockEditor extends LinearLayout {
    private final MainActivity a;
    private final LockDesign draft;
    private final LockFace preview;
    private final FrameLayout stage;
    private final ScrollView scroll;
    private final LinearLayout tools;
    private final SeekBar size;
    private final TextView level,dots,city,widgetTitle;
    private final TextView[] styles=new TextView[STYLES.length],tiles=new TextView[WIDGETS.length],colors=new TextView[COLORS.length];

    static void open(MainActivity a){
        a.beginPage("lockEdit");a.parentPage="face";
        LinearLayout heading=a.box(true);heading.setPadding(a.dp(10),a.dp(7),a.dp(10),a.dp(7));
        TextView title=a.txt("ロック画面",19,WHITE);title.setGravity(Gravity.CENTER);title.setTypeface(Typeface.DEFAULT_BOLD);
        heading.addView(a.button("キャンセル",a::faceSettings),WRAP,WRAP);
        a.slotView(heading,title,WRAP);
        LockEditor editor=new LockEditor(a);
        heading.addView(a.action("保存",WHITE,editor::save),a.dp(78),WRAP);
        a.page.addView(heading,MATCH,WRAP);
        a.page.addView(editor,new LinearLayout.LayoutParams(MATCH,0,1));
    }
    private LockEditor(MainActivity activity){
        super(activity);a=activity;draft=LockFace.readDesign(a.sp);
        stage=new FrameLayout(a);preview=new LockFace(a,a.sp,draft);
        preview.setClipToOutline(true);
        preview.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View v,Outline out){
                out.setRoundRect(0,0,v.getWidth(),v.getHeight(),Math.min(a.dp(22),v.getWidth()*.063f));
            }
        });
        if(a.flag("lockAlerts",false))preview.noticeStatus("通知の表示位置");
        stage.addView(preview,new FrameLayout.LayoutParams(1,1,Gravity.CENTER));
        addView(stage,new LayoutParams(MATCH,WRAP));
        scroll=new ScrollView(a);scroll.setClipToPadding(false);
        addView(scroll,new LayoutParams(MATCH,WRAP));
        tools=a.box(false);tools.setPadding(a.dp(14),a.dp(6),a.dp(14),a.dp(28));
        scroll.addView(tools,new ScrollView.LayoutParams(MATCH,WRAP));
        level=section("");
        size=a.slider(draft.size-MIN_SIZE,n->{
            draft.size=MIN_SIZE+n;
            level.setText("時計のサイズ　"+draft.size+"％");preview.invalidate();
        });
        size.setMax(MAX_SIZE-MIN_SIZE);size.setContentDescription("時計のサイズ");
        size.setLayoutDirection(LAYOUT_DIRECTION_LTR);size.setThumbTintList(ColorStateList.valueOf(WHITE));
        tools.addView(size,MATCH,a.dp(48));
        section("時計のスタイル");
        for(int i=0;i<styles.length;i++){
            final int choice=i;
            styles[i]=a.button(STYLES[i],()->{draft.style=choice;refresh();});
        }
        pair(styles[0],styles[1]);pair(styles[2],styles[3]);
        dots=a.button("",()->{draft.dots=!draft.dots;refresh();});line(dots);
        widgetTitle=section("");
        for(int i=0;i<tiles.length;i++){
            final int id=i;
            tiles[i]=a.button("",()->{
                if(!draft.toggle(id)){a.notice("先にウィジェットを1個外してください");return;}
                if(id==WEATHER&&draft.widgets.contains(WEATHER)&&!Weather.enabled(a.sp))
                    a.notice("天気は設定の「天気」でオンにできます");
                refresh();
            });
            tiles[i].setTextSize(14);tiles[i].setPadding(a.dp(4),a.dp(7),a.dp(4),a.dp(7));
        }
        pair(tiles[BATTERY],tiles[ALARM]);pair(tiles[WORLD],tiles[WEATHER]);line(tiles[CALENDAR]);
        city=a.button("",this::chooseCity);line(city);
        line(a.txt("選んだ順に左から並びます。もう一度タップすると外せます。",13,MID));
        section("アクセントカラー");
        LinearLayout dotsRow=a.box(true);
        for(int i=0;i<colors.length;i++){
            final int id=i;
            TextView v=colors[i]=a.button("",()->{draft.accent=id;refresh();});
            v.setContentDescription(COLORS[i]);v.setTextSize(18);v.setPadding(0,0,0,0);v.setTextColor(BG);
            a.slotView(dotsRow,v,a.dp(48));
        }
        line(dotsRow);
        line(a.button("時計とウィジェットを初期設定に戻す",()->{draft.reset();refresh();}));
        refresh();
    }
    private TextView section(String text){
        TextView t=a.txt(text,15,WHITE);t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(a.dp(7),a.dp(13),a.dp(4),a.dp(7));tools.addView(t,MATCH,WRAP);return t;
    }
    private void line(View v){
        LayoutParams p=new LayoutParams(MATCH,WRAP);p.bottomMargin=a.dp(7);tools.addView(v,p);
    }
    private void pair(View x,View y){line(a.row(x,y));}
    private void selected(TextView v,boolean on){
        v.setSelected(on);v.setBackground(a.shape(on?WHITE:CARD,30));v.setTextColor(on?BG:WHITE);
    }
    private void refresh(){
        level.setText("時計のサイズ　"+draft.size+"％");
        size.setProgress(draft.size-MIN_SIZE);
        size.setProgressTintList(ColorStateList.valueOf(draft.tint()));
        for(int j=0;j<styles.length;j++)selected(styles[j],draft.style==j);
        dots.setVisibility(draft.style==ANALOG?GONE:VISIBLE);
        dots.setText(draft.dots?"ドット数字　ON":"ドット数字　OFF");selected(dots,draft.dots);
        widgetTitle.setText("ウィジェット　"+draft.widgets.size()+" / "+MAX);
        for(int j=0;j<tiles.length;j++){
            int order=draft.widgets.indexOf(j);
            tiles[j].setText((order<0?"＋  ":(order+1)+"   ")+WIDGETS[j]);
            selected(tiles[j],order>=0);
        }
        city.setVisibility(draft.widgets.contains(WORLD)?VISIBLE:GONE);city.setText("都市を変更　"+CITIES[draft.zone]);
        for(int i=0;i<colors.length;i++){
            colors[i].setBackground(a.shape(TINTS[i],24));colors[i].setSelected(i==draft.accent);
            colors[i].setText(i==draft.accent?"✓":"");
        }
        preview.invalidate();
    }
    private void chooseCity(){
        a.dismissPanel();
        a.panel=new AlertDialog.Builder(a).setTitle("世界時計の都市")
            .setSingleChoiceItems(CITIES,draft.zone,(dialog,index)->{draft.zone=index;dialog.dismiss();refresh();})
            .setNegativeButton("キャンセル",null).show();
    }
    private void save(){
        a.sp.edit().putInt("faceStyle",draft.style).putInt("clockScale",draft.size)
            .putBoolean("dots",draft.dots).putInt("clockAccent",draft.accent)
            .putInt("clockZone",draft.zone).putString("clockWidgets",draft.order()).apply();
        a.faceSettings();a.notice("ロック画面を保存しました");
    }
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);
        boolean side=w>=a.dp(670)&&w>h;
        setOrientation(side?HORIZONTAL:VERTICAL);
        LayoutParams left=(LayoutParams)stage.getLayoutParams(),right=(LayoutParams)scroll.getLayoutParams();
        int pw=side?Math.max(1,w-Math.min(a.dp(460),Math.round(w*.47f))):w;
        int ph=side?h:Math.max(1,Math.round(h*.42f));
        left.width=pw;left.height=ph;
        right.width=side?w-pw:w;right.height=side?h:h-ph;
        int realW=Math.max(1,a.root.getWidth()),realH=Math.max(1,a.root.getHeight());
        float scale=Math.min((pw-a.dp(22))/(float)realW,(ph-a.dp(12))/(float)realH);
        FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)preview.getLayoutParams();
        params.width=Math.max(1,Math.round(realW*scale));params.height=Math.max(1,Math.round(realH*scale));
        super.onMeasure(ws,hs);
    }
}
