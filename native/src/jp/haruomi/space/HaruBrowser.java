package jp.haruomi.space;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.net.http.SslError;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import org.json.JSONArray;
import java.util.*;
import static jp.haruomi.space.MainActivity.*;

/** A native start page and a small set of independent, in-memory WebView tabs. */
final class HaruBrowser {
    private static final int SKY=0xffbcdcff,MAX_TABS=8;
    private final MainActivity a;
    private final List<Tab> tabs=new ArrayList<>();
    private final ArrayList<String> bookmarks=new ArrayList<>();
    private final class Tab{
        WebView view;
        String url="",title="";
        String error;
    }
    private Tab selected;
    private FrameLayout content;
    private EditText address;
    private ProgressBar progress;
    private ImageButton previous,next,reload,site;
    private TextView count;
    private boolean visible;
    private int dp(float v){return a.dp(v);}
    HaruBrowser(MainActivity host){
        a=host;
        try{
            JSONArray saved=new JSONArray(a.get("browserFavorites","[]"));
            for(int i=0;i<saved.length();i++)if(BrowserAddress.safe(saved.optString(i)))bookmarks.add(saved.optString(i));
        }catch(Exception ignored){}
        selected=new Tab();tabs.add(selected);
    }
    void show(){
        a.beginPage("web");visible=true;
        content=new FrameLayout(a);content.setBackgroundColor(0xff0e1015);
        a.page.addView(content,new LinearLayout.LayoutParams(MATCH,0,1));
        progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(SKY));
        a.page.addView(progress,MATCH,dp(3));
        LinearLayout dock=a.box(false);dock.setGravity(Gravity.CENTER);
        dock.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff21252d,0xff111112}));
        dock.setPadding(dp(9),dp(7),dp(9),0);
        a.page.addView(dock,MATCH,WRAP);
        LinearLayout field=a.box(true);
        field.setBackground(glass(25));field.setPadding(dp(3),0,dp(3),0);
        site=icon("browser_search","アドレスを入力",this::edit);field.addView(site,dp(43),MATCH);
        address=new EditText(a);address.setHint("Google で検索 または URL");address.setHintTextColor(0xffb9c0c9);
        address.setTextSize(15);address.setTextColor(WHITE);address.setBackground(null);address.setPadding(0,0,0,0);
        address.setSingleLine();address.setSelectAllOnFocus(true);address.setGravity(Gravity.CENTER);
        address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        address.setImeOptions(EditorInfo.IME_ACTION_GO|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        address.setOnEditorActionListener((v,action,e)->{
            if(e!=null&&(e.getKeyCode()!=KeyEvent.KEYCODE_ENTER||e.getAction()!=KeyEvent.ACTION_DOWN))return false;
            navigate(v.getText().toString());return true;
        });
        address.setOnFocusChangeListener((v,focus)->{
            if(focus){address.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);address.setText(selected.url);address.selectAll();}
            else{address.setGravity(Gravity.CENTER);update();}
        });
        field.addView(address,new LinearLayout.LayoutParams(0,MATCH,1));
        reload=icon("browser_reload","再読み込み",()->{
            if(selected.view==null)edit();
            else if(selected.view.getProgress()<100&&selected.error==null)selected.view.stopLoading();
            else navigate(selected.url);
        });field.addView(reload,dp(43),MATCH);
        LinearLayout tools=a.box(true);tools.setGravity(Gravity.CENTER);
        previous=icon("browser_back","戻る",a::onBackPressed);
        next=icon("browser_forward","進む",()->{if(selected.view!=null&&selected.view.canGoForward())selected.view.goForward();});
        count=a.txt("1",15,WHITE);count.setGravity(Gravity.CENTER);count.setPadding(0,0,0,0);
        GradientDrawable outline=a.shape(0x18223552,10);outline.setStroke(dp(1.6f),SKY);count.setBackground(outline);
        count.setOnClickListener(v->tabList());count.setOnLongClickListener(v->{newTab();return true;});
        FrameLayout tabButton=new FrameLayout(a);tabButton.setOnClickListener(v->tabList());
        tabButton.addView(count,new FrameLayout.LayoutParams(dp(32),dp(29),Gravity.CENTER));
        ImageButton book=icon("browser_book","お気に入り",this::favorites);
        book.setOnLongClickListener(v->{toggleBookmark();return true;});
        for(View item:new View[]{previous,next,icon("browser_share","共有",this::share),book,
            tabButton,icon("browser_more","メニュー",this::menu),icon("home","ホームに戻る",a::showHome)})
            tools.addView(item,new LinearLayout.LayoutParams(0,MATCH,1));
        dock.addView(field,MATCH,dp(48));dock.addView(tools,MATCH,dp(51));
        dock.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int width=Math.min(dp(740),Math.max(1,r-l-dp(20)));
            for(View row:new View[]{field,tools})if(row.getLayoutParams().width!=width){
                ViewGroup.LayoutParams lp=row.getLayoutParams();lp.width=width;row.setLayoutParams(lp);
            }
        });
        content.setFocusableInTouchMode(true);content.requestFocus();render();
    }
    private Drawable glass(float radius){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xe04a515f,0xe12c323d,0xf0292b30});
        g.setCornerRadius(dp(radius));g.setStroke(Math.max(1,dp(.8f)),0x55ffffff);return g;
    }
    private ImageButton icon(String name,String label,Runnable job){
        ImageButton b=new ImageButton(a);b.setBackground(a.shape(Color.TRANSPARENT,22));
        b.setContentDescription(label);b.setImageResource(ControlPanel.icon(a,name));b.setColorFilter(SKY);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);b.setPadding(dp(6),dp(6),dp(6),dp(6));
        b.setOnClickListener(v->{a.tap();job.run();});return b;
    }
    private void edit(){
        address.requestFocus();address.selectAll();a.getSystemService(android.view.inputmethod.InputMethodManager.class)
            .showSoftInput(address,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
    }
    private void stopEditing(){a.hideKeys();content.requestFocus();address.clearFocus();}
    private void update(){
        if(!visible)return;
        Tab t=selected;
        if(!address.hasFocus())address.setText(BrowserAddress.host(t.url));
        site.setImageResource(ControlPanel.icon(a,t.url.isEmpty()?"browser_search":"browser_globe"));
        boolean forward=t.view!=null&&t.view.canGoForward();next.setEnabled(forward);next.setAlpha(forward?1:.3f);
        int value=t.view==null||t.error!=null?100:t.view.getProgress();
        progress.setProgress(value);progress.setVisibility(value<100?View.VISIBLE:View.INVISIBLE);
        String right=t.view==null?"browser_add":value<100?"close":"browser_reload";
        reload.setImageResource(ControlPanel.icon(a,right));
        reload.setContentDescription(t.view==null?"検索する":value<100?"読み込み中止":"再読み込み");
        count.setText(String.valueOf(tabs.size()));count.setContentDescription("タブ一覧  "+tabs.size()+" 件");
    }
    private void startPage(){
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);
        GradientDrawable sky=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff242636,0xff182231,0xff111117,0xff0d0e12});scroll.setBackground(sky);
        LinearLayout list=a.box(false);list.setGravity(Gravity.CENTER);list.setPadding(dp(20),dp(22),dp(20),dp(22));
        TextView logo=a.txt("HARU   /   BROWSER",13,SKY);logo.setLetterSpacing(.19f);
        logo.setTypeface(Typeface.MONOSPACE);list.addView(logo,WRAP,dp(36));
        TextView heading=a.txt(selected.error==null?"お気に入り":selected.error,selected.error==null?30:19,WHITE);
        heading.setGravity(Gravity.CENTER);list.addView(heading,WRAP,dp(64));
        if(selected.error!=null){
            list.addView(a.button("再読み込み",()->navigate(selected.url)),WRAP,dp(52));
            list.addView(a.button("他のブラウザで開く",this::external),WRAP,dp(52));
        }else{
            LinearLayout favorites=a.box(true);
            for(String[] item:new String[][]{{"Google","https://www.google.com/"},{"YouTube","https://www.youtube.com/"},{"Wikipedia","https://ja.wikipedia.org/"}}){
                TextView v=a.txt(item[0],15,WHITE);v.setGravity(Gravity.CENTER);v.setBackground(glass(19));v.setSingleLine();
                v.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                v.setOnClickListener(button->navigate(item[1]));a.slotView(favorites,v,dp(68));
            }
            list.addView(favorites,Math.max(dp(210),Math.min(dp(490),a.root.getWidth()-dp(42))),dp(82));
            for(int i=0;i<Math.min(bookmarks.size(),6);i++){
                String url=bookmarks.get(i);
                TextView v=a.button(BrowserAddress.host(url),()->navigate(url));
                v.setSingleLine();v.setEllipsize(TextUtils.TruncateAt.END);list.addView(v,WRAP,dp(54));
            }
            TextView search=a.txt("Google で検索",15,SKY);search.setOnClickListener(v->edit());list.addView(search,WRAP,dp(62));
        }
        scroll.addView(list,MATCH,WRAP);content.addView(scroll,MATCH,MATCH);
    }
    private void render(){
        if(!visible)return;
        content.removeAllViews();
        if(selected.view!=null&&selected.error==null){
            WebView w=selected.view;
            if(w.getParent()!=null)((ViewGroup)w.getParent()).removeView(w);
            content.addView(w,MATCH,MATCH);if(a.resumed)w.onResume();
        }else startPage();
        update();
    }
    void navigate(String input){
        String url=BrowserAddress.destination(input);
        if(!BrowserAddress.safe(url)){a.notice("HTTPS のアドレスか検索ワードを入力してください");return;}
        stopEditing();
        Tab t=selected;
        if(t.view==null)try{t.view=create(t);}
        catch(RuntimeException|LinkageError unavailable){
            a.confirm("この端末の WebView を開けません。他のブラウザを使いますか？",()->openExternal(url));return;
        }
        t.error=null;t.url=url;t.title="";render();t.view.loadUrl(url);
    }
    private WebView create(Tab tab){
        WebView web=new WebView(a);
        WebSettings config=web.getSettings();
        config.setAllowFileAccess(false);config.setAllowContentAccess(false);
        config.setAllowFileAccessFromFileURLs(false);config.setAllowUniversalAccessFromFileURLs(false);
        config.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);config.setSafeBrowsingEnabled(true);
        config.setDomStorageEnabled(true);config.setJavaScriptEnabled(true);
        config.setJavaScriptCanOpenWindowsAutomatically(false);config.setGeolocationEnabled(false);
        config.setBuiltInZoomControls(true);config.setDisplayZoomControls(false);config.setUseWideViewPort(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
                String url=request.getUrl().toString();
                if(BrowserAddress.safe(url))return false;
                if(request.isForMainFrame()&&request.hasGesture()&&"http".equalsIgnoreCase(request.getUrl().getScheme())){
                    String upgraded=BrowserAddress.destination(url);
                    if(BrowserAddress.safe(upgraded))v.loadUrl(upgraded);
                }
                return true;
            }
            @Override public void onPageStarted(WebView v,String url,Bitmap icon){
                if(tab.view!=v)return;
                if(!BrowserAddress.safe(url)){v.stopLoading();fail(tab,"このページは開けません");return;}
                tab.url=url;tab.title="";tab.error=null;
                if(tab==selected)update();
            }
            @Override public void doUpdateVisitedHistory(WebView v,String url,boolean reload){
                if(tab.view==v&&BrowserAddress.safe(url)){
                    tab.url=url;
                    if(tab==selected)update();
                }
            }
            @Override public void onPageFinished(WebView v,String ignored){
                if(tab.view!=v)return;
                if(BrowserAddress.safe(v.getUrl()))tab.url=v.getUrl();
                if(tab==selected)update();
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError err){
                if(tab.view==v&&request.isForMainFrame())fail(tab,"ページを読み込めませんでした");
            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler handler,SslError err){
                handler.cancel();
                if(tab.view==v&&tab.url.equals(err.getUrl()))fail(tab,"安全な接続を確認できませんでした");
            }
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                if(tab.view==v){
                    tab.view=null;
                    if(v.getParent()!=null)((ViewGroup)v.getParent()).removeView(v);
                    v.destroy();fail(tab,"ページの表示が停止しました");
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int n){if(tab==selected&&v==tab.view)update();}
            @Override public void onReceivedTitle(WebView v,String title){if(tab.view==v)tab.title=title==null?"":title;}
            @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
        });
        web.setDownloadListener((url,agent,disposition,mime,bytes)->{
            if(visible&&a.resumed&&tab==selected&&BrowserAddress.safe(url))
                a.confirm("ダウンロードを他のブラウザで開きますか？\n"+BrowserAddress.host(url),()->openExternal(url));
        });
        return web;
    }
    private void fail(Tab t,String msg){
        t.error=msg;
        if(t==selected&&visible)render();
    }
    private void newTab(){
        if(tabs.size()>=MAX_TABS){a.notice("タブは8個までです。使わないタブを閉じてください");return;}
        Tab t=new Tab();tabs.add(t);select(t);
    }
    private void select(Tab tab){
        stopEditing();pause();selected=tab;render();
    }
    private void dispose(Tab t){
        WebView v=t.view;t.view=null;
        if(v!=null){
            if(v.getParent()!=null)((ViewGroup)v.getParent()).removeView(v);
            v.stopLoading();v.setWebChromeClient(null);v.setWebViewClient(new WebViewClient());v.destroy();
        }
    }
    private void tabList(){
        stopEditing();a.dismissPanel();
        LinearLayout list=a.box(false);
        list.setPadding(dp(12),dp(8),dp(12),dp(8));
        for(Tab t:tabs){
            String label=t.title.isEmpty()?t.url.isEmpty()?"スタートページ":BrowserAddress.host(t.url):t.title;
            LinearLayout line=a.box(true);
            TextView link=a.txt((t==selected?"●  ":"")+label,16,t==selected?SKY:WHITE);
            link.setSingleLine();link.setEllipsize(TextUtils.TruncateAt.END);
            link.setOnClickListener(v->{a.dismissPanel();select(t);});a.slotView(line,link,dp(58));
            line.addView(icon("close","タブを閉じる",()->{
                a.dismissPanel();int index=tabs.indexOf(t);tabs.remove(t);dispose(t);
                if(tabs.isEmpty())tabs.add(new Tab());
                if(selected==t)selected=tabs.get(Math.min(index,tabs.size()-1));
                render();
            }),dp(48),dp(48));list.addView(line,MATCH,WRAP);
        }
        ScrollView scroll=new ScrollView(a);scroll.addView(list);
        a.panel=new AlertDialog.Builder(a).setTitle("タブ").setView(scroll)
            .setPositiveButton("＋ 新規タブ",(d,n)->newTab()).setNegativeButton("閉じる",null).show();
    }
    private void toggleBookmark(){
        String url=selected.url;
        if(!BrowserAddress.safe(url)){a.notice("保存するページを開いてください");return;}
        if(bookmarks.remove(url))a.notice("お気に入りから外しました");
        else{bookmarks.add(0,url);a.notice("お気に入りに追加しました");}
        a.put("browserFavorites",new JSONArray(bookmarks).toString());
    }
    private void favorites(){
        a.dismissPanel();
        CharSequence[] entries=new CharSequence[bookmarks.size()+1];
        entries[0]=bookmarks.contains(selected.url)?"このページをお気に入りから外す":"このページをお気に入りに追加";
        for(int i=0;i<bookmarks.size();i++)entries[i+1]=bookmarks.get(i);
        a.panel=new AlertDialog.Builder(a).setTitle("お気に入り").setItems(entries,(d,i)->{
            if(i==0)toggleBookmark();else navigate(bookmarks.get(i-1));
        }).setNegativeButton("閉じる",null).show();
    }
    private void openExternal(String url){
        if(BrowserAddress.safe(url))a.launch(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
    }
    private void external(){
        if(BrowserAddress.safe(selected.url))openExternal(selected.url);else a.notice("先にページを開いてください");
    }
    private void share(){
        if(!BrowserAddress.safe(selected.url)){a.notice("共有するページを開いてください");return;}
        a.launch(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT,selected.url),"ページを共有"));
    }
    private void menu(){
        a.dismissPanel();
        a.panel=new AlertDialog.Builder(a).setItems(new String[]{"新規タブ","スタートページ","URL をコピー","他のブラウザで開く"},
            (d,n)->{
                if(n==0)newTab();
                if(n==1)startOver();
                if(n==2&&BrowserAddress.safe(selected.url)){
                    a.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("URL",selected.url));
                    a.notice("URL をコピーしました");
                }
                if(n==3)external();
            }).setNegativeButton("閉じる",null).show();
    }
    private void startOver(){
        stopEditing();dispose(selected);selected.url="";selected.title="";selected.error=null;render();
    }
    boolean back(){
        if(address.hasFocus()){stopEditing();return true;}
        if(selected.view!=null&&selected.view.canGoBack()){
            selected.error=null;render();selected.view.goBack();return true;
        }
        if(!selected.url.isEmpty()){startOver();return true;}
        return false;
    }
    void pause(){if(selected.view!=null)selected.view.onPause();}
    void resume(){if(visible&&selected.view!=null)selected.view.onResume();}
    void hide(){pause();visible=false;}
    void destroy(){visible=false;for(Tab t:tabs)dispose(t);tabs.clear();}
}
