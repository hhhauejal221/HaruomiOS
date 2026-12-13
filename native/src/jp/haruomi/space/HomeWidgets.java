package jp.haruomi.space;

import android.appwidget.*;
import android.graphics.*;
import android.os.Build;
import android.util.SizeF;
import android.view.*;
import android.widget.*;
import java.util.*;
import static jp.haruomi.space.MainActivity.*;

/** One upper area on every app page. The dock and eight app slots remain independent. */
final class HomeWidgets extends ViewGroup {
    private final MainActivity a;
    final WidgetStack stack;
    final AndroidWidgets androidHost;
    private final TextView switcher;
    private View card;
    private float fit=1;
    private int contentWidth,lastWidth,lastHeight;
    HomeWidgets(MainActivity activity){
        super(activity);a=activity;
        stack=new WidgetStack(a.array("homeWidgets"),a.get("shownWidget",""));
        androidHost=new AndroidWidgets(a,this);
        switcher=a.action("",0x6f0a0a0d,()->{stack.next();apply(true);});
        switcher.setPadding(0,0,0,0);switcher.setTextSize(12);
        switcher.setMinHeight(0);switcher.setTypeface(Typeface.DEFAULT_BOLD);

        switcher.setOnLongClickListener(v->{manage();return true;});
        addView(switcher);render(false);
    }
    void refresh(){if(card instanceof LocalWidget)card.invalidate();}
    void choose(String key){
        stack.select(key);apply(false);a.showHome();
    }
    private void apply(boolean animate){
        a.sp.edit().putString("homeWidgets",new org.json.JSONArray(stack.entries).toString())
            .putString("shownWidget",stack.current).apply();
        render(animate);
    }
    private boolean hidden(AppWidgetProviderInfo info){
        return info!=null&&a.isHidden("@"+info.provider.getPackageName());
    }
    void privacyChanged(){
        if(WidgetStack.id(stack.current)>0)render(false);
    }
    private void render(boolean animate){
        if(card!=null){card.animate().cancel();removeView(card);card=null;}
        androidHost.clear();lastWidth=lastHeight=0;
        if(stack.current.isEmpty()){setVisibility(GONE);return;}
        int id=WidgetStack.id(stack.current);
        if(id>0){
            if(!hidden(androidHost.info(id)))card=androidHost.create(id);
            if(card==null)card=a.button("表示できません　管理する",this::manage);
        }else card=new LocalWidget(a,stack.current,this::manage);
        addView(card,0);setVisibility(VISIBLE);
        switcher.setVisibility(stack.entries.size()>1?VISIBLE:GONE);
        int index=stack.entries.indexOf(stack.current)+1;
        android.text.SpannableString count=new android.text.SpannableString("›\n"+index+"/"+stack.entries.size());
        count.setSpan(new android.text.style.RelativeSizeSpan(1.85f),0,1,0);
        switcher.setText(count);
        switcher.setContentDescription("次のウィジェット。"+stack.entries.size()+"件中"+index+"件目。長押しで管理");
        if(animate&&PageMotion.enabled(a)){
            card.setAlpha(.36f);card.setTranslationX(a.dp(14));
            card.animate().translationX(0).alpha(1).setDuration(195).start();
        }
        requestLayout();
    }
    @Override protected void onMeasure(int ws,int hs){
        int width=MeasureSpec.getSize(ws),height=MeasureSpec.getSize(hs);
        setMeasuredDimension(width,height);if(card==null)return;
        int button=switcher.getVisibility()==VISIBLE?Math.min(a.dp(56),width/4):0;
        switcher.measure(exact(Math.max(0,button-a.dp(10))),exact(Math.min(a.dp(70),height)));
        int w=contentWidth=Math.max(1,width-button),h=Math.max(1,height);
        fit=1;
        if(card instanceof AppWidgetHostView){
            AppWidgetProviderInfo p=((AppWidgetHostView)card).getAppWidgetInfo();
            // Keep large provider layouts intact on narrow screens, scaling hit testing along with them.
            if(p!=null){
                float needW=(p.resizeMode&AppWidgetProviderInfo.RESIZE_HORIZONTAL)!=0&&p.minResizeWidth>0?p.minResizeWidth:p.minWidth;
                float needH=(p.resizeMode&AppWidgetProviderInfo.RESIZE_VERTICAL)!=0&&p.minResizeHeight>0?p.minResizeHeight:p.minHeight;
                fit=Math.max(.25f,Math.min(1,Math.min(w/Math.max(1,needW),h/Math.max(1,needH))));
            }
            w=Math.round(w/fit);h=Math.round(h/fit);
        }
        card.measure(exact(w),exact(h));
    }
    private static int exact(int px){return MeasureSpec.makeMeasureSpec(px,MeasureSpec.EXACTLY);}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        if(card==null)return;
        int w=card.getMeasuredWidth(),h=card.getMeasuredHeight();
        card.layout(0,0,w,h);card.setPivotX(0);card.setPivotY(0);card.setScaleX(fit);card.setScaleY(fit);
        int top=(getHeight()-switcher.getMeasuredHeight())/2;
        switcher.layout(contentWidth,top,contentWidth+switcher.getMeasuredWidth(),top+switcher.getMeasuredHeight());
        if(card instanceof AppWidgetHostView&&(w!=lastWidth||h!=lastHeight)){
            lastWidth=w;lastHeight=h;
            AppWidgetHostView view=(AppWidgetHostView)card;
            post(()->{
                if(card!=view||lastWidth!=w||lastHeight!=h)return;
                float x=w/a.scale,y=h/a.scale;
                try{
                    if(Build.VERSION.SDK_INT>=31)view.updateAppWidgetSize(null,Collections.singletonList(new SizeF(x,y)));
                    else view.updateAppWidgetSize(null,(int)x,(int)y,(int)x,(int)y);
                }catch(RuntimeException ignored){/* Provider was removed while resizing. */}
            });
        }
    }
    private String label(String key){
        int n=WidgetStack.builtIn(key);
        if(n>=0)return WidgetStack.NAMES[n];
        AppWidgetProviderInfo info=androidHost.info(WidgetStack.id(key));
        return hidden(info)?"非表示のアプリ":androidHost.label(info);
    }
    void manage(){
        a.parentPage="";a.screen("widgets","ホームのウィジェット");
        a.add(a.txt("ホーム上部に表示します。複数あるときは右の矢印で切り替えられます。",15,MID));
        if(!stack.entries.isEmpty()){
            a.heading("追加済み");
            for(String key:stack.entries){
                LinearLayout line=a.box(true);
                boolean active=key.equals(stack.current);
                TextView title=a.action((active?"●  ":"")+label(key),active?WHITE:CARD,()->choose(key));
                title.setGravity(Gravity.CENTER_VERTICAL);a.slotView(line,title,WRAP);
                line.addView(a.iconButton("cross","ホームから外す",()->a.confirm("このウィジェットをホームから外しますか？",()->{
                    stack.remove(key);apply(false);androidHost.delete(WidgetStack.id(key));manage();
                })),a.dp(48),a.dp(48));a.add(line);
            }
            a.add(a.button("標準の時計・音楽に戻す",()->choose("")));
        }
        a.heading("HaruomiOS");
        for(int i=0;i<WidgetStack.KEYS.length;i+=2)a.add(a.row(local(i),local(i+1)));
        a.heading("Android アプリ");
        EditText search=a.input("ウィジェットを検索","",true);a.add(search);
        LinearLayout list=a.box(false);a.add(list);
        List<AppWidgetProviderInfo> items=androidHost.providers();
        Map<AppWidgetProviderInfo,String> names=new HashMap<>();
        for(AppWidgetProviderInfo p:items)names.put(p,androidHost.label(p));
        items.sort(Comparator.comparing(names::get));
        Runnable populate=()->{
            list.removeAllViews();
            String term=search.getText().toString().trim().toLowerCase(Locale.ROOT);
            for(AppWidgetProviderInfo p:items){
                String name=names.get(p);
                if(!(name+" "+p.provider.getPackageName()).toLowerCase(Locale.ROOT).contains(term))continue;
                TextView row=a.button(name,()->{a.hideKeys();androidHost.pick(p);});
                row.setGravity(Gravity.CENTER_VERTICAL);row.setMaxLines(2);
                try{
                    android.graphics.drawable.Drawable icon=p.loadIcon(a,a.getResources().getDisplayMetrics().densityDpi);
                    if(icon!=null){icon.setBounds(0,0,a.dp(30),a.dp(30));row.setCompoundDrawables(icon,null,null,null);row.setCompoundDrawablePadding(a.dp(12));}
                }catch(RuntimeException ignored){}
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH,WRAP);
                lp.bottomMargin=a.dp(9);list.addView(row,lp);
            }
            if(list.getChildCount()==0)list.addView(a.txt(items.isEmpty()?"追加できるAndroidウィジェットが見つかりません":"一致するウィジェットがありません",14,MID));
        };
        a.observe(search,s->populate.run());populate.run();
    }
    private View local(int i){
        String key=WidgetStack.KEYS[i];
        TextView button=a.button((stack.entries.contains(key)?"✓  ":"＋  ")+WidgetStack.NAMES[i],()->choose(key));
        button.setTextSize(14);button.setPadding(a.dp(4),a.dp(9),a.dp(4),a.dp(9));return button;
    }
}
