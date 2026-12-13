package jp.haruomi.space;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.provider.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static jp.haruomi.space.HomeSlots.*;

/** Entirely local Android UI. External apps are launched using their exported launcher intents. */
public class MainActivity extends Activity {
    static final int BG=0xff111112,WHITE=0xfff7f7f6,RED=0xffff4037,CARD=0xff252527,MID=0xffb6b6ba;
    static final String[] keys={"clock","cal","gallery","calc","notes","music","dot","settings","web","camera","todo","history","drawer","quick","about"};
    static final String[] titles={"時計","カレンダー","写真","電卓","メモ","ミュージック","ドット絵","設定","Haru Browser","カメラ","ToDo","最近使ったアプリ","アプリ一覧","コントロールセンター","HaruomiOS について"};
    static final int MATCH=-1,WRAP=-2;
    final Handler handler=new Handler(Looper.getMainLooper());
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final ConcurrentMap<String,Bitmap> art=new ConcurrentHashMap<>();
    final Map<String,Drawable> pinned=new HashMap<>();
    final android.util.LruCache<ComponentName,Drawable.ConstantState> iconCache=new android.util.LruCache<>(60);
    volatile int listing;
    DevicePhotos devicePhotos;
    CloudPhotos cloudPhotos;
    HaruBrowser browser;
    NotificationCenter notifications;
    void leaveList(){notifications.leave();if("web".equals(current))browser.hide();devicePhotos.detach();listing++;results=null;filter=null;}
    final class AppImage extends ImageView {
        final ComponentName target;
        final int version;
        boolean requested;
        AppImage(ComponentName item){
            super(MainActivity.this);
            target=item;version=listing;
            setImageBitmap(icon("drawer",true));
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(requested||target==null||worker.isShutdown()||version!=listing)return;
            requested=true;
            Drawable.ConstantState saved=iconCache.get(target);
            if(saved!=null){post(()->setImageDrawable(saved.newDrawable(getResources())));return;}
            // Queue icon I/O only when Android first draws the visible row.
            worker.execute(()->{
                if(version!=listing)return;
                try{
                    Drawable icon=getPackageManager().getActivityIcon(target);
                    handler.post(()->{
                        if(isDestroyed()||version!=listing)return;
                        if(icon.getConstantState()!=null)iconCache.put(target,icon.getConstantState());
                        setImageDrawable(icon);
                    });
                }catch(Exception ignored){}
            });
        }
    }

    final Map<String,String> labels=new HashMap<>();
    final ArrayList<String> recent=new ArrayList<>();
    static final String[] SONGS={"Orbit","Dusk","Neon","Rain","Metro","Luna"};
    final ArrayList<String> musicNames=new ArrayList<>(Arrays.asList(SONGS));
    final ArrayList<Uri> tracks=new ArrayList<>(Collections.nCopies(SONGS.length,(Uri)null));
    final Map<String,ComponentName> launchers=new LinkedHashMap<>();
    HomeSlots slots;
    final Set<String> hidden=new LinkedHashSet<>();
    WakeClock wakeClock;
    boolean quietHandoff,waitingOverlay;
    FrameLayout root;
    LauncherController controller;
    GestureBar handle;
    BarEditor barEditor;
    Dialog panel;
    boolean keyboardUp;
    private int systemEdge;
    HomeView home;
    PageMotion motion;
    boolean appReturn;
    SharedPreferences sp;
    boolean wifi,loaded,resumed,prepared;
    int battery=-1,select=-1,track,tab=0,preset=300;
    float scale;
    String current="",parentPage="";
    LinearLayout page,body;
    ScrollView scroll;
    MediaPlayer mp;
    long timerEnd=0,timerLeft=300,swStart=0,swBase=0;
    TextView timerDisplay,startButton,playLabel,elapsed;
    SeekBar position;
    int lastMinute=-1;
    final Calendar selected=Calendar.getInstance();
    final Runnable ticker=new Runnable(){
        @Override public void run(){
            long t=SystemClock.elapsedRealtime();
            if(timerEnd!=0){timerLeft=Math.max(0,(timerEnd-t+999)/1000);if(timerLeft==0){
                timerEnd=0;notice("タイマーが終了しました");
                try{ToneGenerator tone=new ToneGenerator(AudioManager.STREAM_MUSIC,60);tone.startTone(ToneGenerator.TONE_PROP_BEEP2,460);handler.postDelayed(tone::release,750);}catch(Exception ignored){}
            }}
            if(current.equals("clock")&&timerDisplay!=null)updateClock();
            if(current.equals("music"))updateAudio();
            int min=Calendar.getInstance().get(Calendar.MINUTE);
            if(min!=lastMinute){lastMinute=min;refreshStatus();Weather.refresh(sp,false);home.invalidate();}
            handler.postDelayed(this,tab==1&&current.equals("clock")&&swStart!=0?90:500);
        }
    };
    @Override protected void onCreate(Bundle s){
        super.onCreate(s);scale=getResources().getDisplayMetrics().density;sp=getSharedPreferences("haruomi",MODE_PRIVATE);
        ArrayList<String> saved=new ArrayList<>();
        for(int i=0;i<sp.getInt("slotCount",DOCK_END);i++)saved.add(get("slot"+i,i<DOCK_END?DEFAULTS[i]:""));
        slots=new HomeSlots(saved);
        hidden.addAll(sp.getStringSet("hidden",Collections.emptySet()));
        devicePhotos=new DevicePhotos(this);
        cloudPhotos=new CloudPhotos(this);
        browser=new HaruBrowser(this);
        notifications=new NotificationCenter(this);
        controller=new LauncherController(this);
        wakeClock=new WakeClock(this);
        waitingOverlay=s!=null&&s.getBoolean("waitingOverlay");
        root=new FrameLayout(this);root.setBackgroundColor(BG);
        motion=new PageMotion(this);
        home=new HomeView(this);root.addView(home,new FrameLayout.LayoutParams(MATCH,MATCH));
        handle=new GestureBar(this);root.addView(handle,new FrameLayout.LayoutParams(WRAP,WRAP,Gravity.BOTTOM|Gravity.LEFT));
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot)syncBar();
        });
        setContentView(root);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v,i)->{
            systemEdge=GestureBar.systemEdge(i);
            keyboardUp=BarKeyboard.visible(v,i,false);
            if(Build.VERSION.SDK_INT>=30){
                int flags=WindowInsets.Type.displayCutout()|WindowInsets.Type.ime();
                if(!flag("full",true))flags|=WindowInsets.Type.navigationBars();
                Insets in=i.getInsets(flags);v.setPadding(in.left,in.top,in.right,in.bottom);
            }
            syncBar();
            return i;
        });
        BarKeyboard.watchLegacy(root,false,visible->{
            if(keyboardUp!=visible){keyboardUp=visible;syncBar();}
        });
        for(String id:get("recent","").split(","))if(!id.isEmpty()&&!isHidden(id))recent.add(id);
        track=opt("track",0);if(track<0||track>=SONGS.length)track=0;bars();getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        home.postDelayed(this::scanApps,1000);
        handleReturn(getIntent());
    }
    boolean handleEnabled(){
        return flag("full",true)&&flag("handle",true)&&!(keyboardUp&&BarKeyboard.enabled(sp));
    }
    int handleSpace(){
        if(!handleEnabled())return 0;
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)handle.getLayoutParams();
        return p.bottomMargin+p.height;
    }
    BarPlacement barArea(int w,int h){
        return new BarPlacement(w,h,scale,systemEdge,false);
    }
    void syncBar(){
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)handle.getLayoutParams();
        int w=root.getWidth()-root.getPaddingLeft()-root.getPaddingRight();
        int h=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom();
        android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
        BarPlacement area=barArea(w>0?w:metrics.widthPixels,h>0?h:metrics.heightPixels);
        boolean wide=GestureBar.landscape(this);
        int edge=keyboardUp?0:area.bottom(GestureBar.savedLift(sp,wide));
        int left=area.left(GestureBar.savedX(sp,wide));
        if(p.bottomMargin!=edge||p.leftMargin!=left||p.width!=area.handleWidth||p.height!=area.handleHeight){
            p.width=area.handleWidth;p.height=area.handleHeight;p.leftMargin=left;p.bottomMargin=edge;
            handle.setLayoutParams(p);
            home.invalidate();
        }
        int wanted=handleEnabled()?View.VISIBLE:View.GONE;
        if(handle.getVisibility()!=wanted){
            handle.setVisibility(wanted);
            home.invalidate();
        }
        if(page!=null){
            int bottom=handleSpace();
            if(page.getPaddingBottom()!=bottom)page.setPadding(0,0,0,bottom);
        }
    }
    void editBar(){
        if(barEditor!=null)return;
        dismissPanel();hideKeys();BarService.stopPreview();
        barEditor=new BarEditor(this);
        root.addView(barEditor,new FrameLayout.LayoutParams(MATCH,MATCH));
        if(page!=null)page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }
    void closeBarEditor(){
        if(barEditor==null)return;
        root.removeView(barEditor);barEditor=null;
        if(page!=null)page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        syncBar();home.invalidate();
    }
    void bars(){
        boolean full=flag("full",true);syncBar();
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=getWindow().getInsetsController();if(c==null)return;
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsets.Type.statusBars());
            if(full)c.hide(WindowInsets.Type.navigationBars());else c.show(WindowInsets.Type.navigationBars());
            root.requestApplyInsets();
        }else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|(full?View.SYSTEM_UI_FLAG_HIDE_NAVIGATION:0));
    }
    @Override public void onWindowFocusChanged(boolean yes){
        super.onWindowFocusChanged(yes);
        if(yes)bars();
        if(notifications!=null){if(yes)notifications.resume();else notifications.pause();}
    }
    private void handleReturn(Intent i){
        if(i==null)return;
        String action=i.getAction();
        if(ExternalBar.HOME.equals(action)||ExternalBar.HISTORY.equals(action)){
            appReturn=true;dismissPanel();showHome();
            if(ExternalBar.HISTORY.equals(action))history();
        }else if("jp.haruomi.space.CLOCK_SHORTCUT".equals(action)){
            String key=i.getStringExtra("shortcut");
            if("camera".equals(key)||"clock".equals(key))root.post(()->{
                if(resumed&&!getSystemService(KeyguardManager.class).isKeyguardLocked())open(key);
            });
        }
    }
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);controller.newIntent(i);handleReturn(i);
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putBoolean("waitingOverlay",waitingOverlay);super.onSaveInstanceState(out);
    }
    @Override protected void onStart(){super.onStart();wakeClock.start();}
    @Override protected void onResume(){
        super.onResume();resumed=true;quietHandoff=false;controller.resume();
        if("face".equals(current))faceSettings();
        notifications.resume();
        if(waitingOverlay){
            waitingOverlay=false;
            boolean granted=BarService.allowed(this);
            sp.edit().putBoolean("externalBar",granted).apply();
            notice(granted?"他のアプリでもバーを表示します":"「他のアプリの上に表示」が許可されていません");
            settings();
        }else if("settings".equals(current)&&flag("externalBar",false)&&!BarService.allowed(this)){
            sp.edit().putBoolean("externalBar",false).apply();settings();
        }
        BarService.resume(this);
        if("settings".equals(current))refreshBarStatus();
        if(appReturn){appReturn=false;if(current.isEmpty())motion.land();else if(page!=null)motion.enter(page);}
        Weather.start(home,sp);
        devicePhotos.resume();cloudPhotos.resume();browser.resume();
        lastMinute=-1;handler.removeCallbacks(ticker);handler.post(ticker);
    }
    @Override public void startActivityForResult(Intent intent,int code,Bundle opts){
        if(code>=0)quietHandoff=true;
        try{super.startActivityForResult(intent,code,opts);}
        catch(RuntimeException failed){quietHandoff=false;throw failed;}
    }
    @Override protected void onPause(){
        notifications.pause();home.stopPaging();
        BarService.leave(quietHandoff||waitingOverlay||isChangingConfigurations());
        browser.pause();Weather.stop(home);devicePhotos.detach();wakeClock.pause();resumed=false;handler.removeCallbacks(ticker);if(playing())mp.pause();super.onPause();
    }
    @Override protected void onStop(){
        wakeClock.stop();
        super.onStop();
    }
    @Override protected void onDestroy(){
        motion.cancel();browser.destroy();devicePhotos.detach();cloudPhotos.destroy();listing++;wakeClock.detach();controller.detach();dismissPanel();
        if(mp!=null)mp.release();mp=null;worker.shutdownNow();handler.removeCallbacksAndMessages(null);super.onDestroy();
    }
    @Override public void onConfigurationChanged(Configuration conf){
        super.onConfigurationChanged(conf);scale=getResources().getDisplayMetrics().density;home.clearBackground();bars();
        if(current.equals("drawer"))root.post(()->{if(current.equals("drawer"))drawer();});
    }
    @Override public void onBackPressed(){
        if(barEditor!=null){closeBarEditor();return;}
        if("web".equals(current)&&browser.back())return;
        if(current.isEmpty()){if(!controller.keepHome())moveTaskToBack(true);return;}
        if(!parentPage.isEmpty()){String id=parentPage;parentPage="";open(id);}else showHome();
    }
    int dp(float v){return Math.round(v*scale);}
    int opt(String k,int d){return sp.getInt(k,d);}
    String get(String k,String d){return sp.getString(k,d);}
    boolean flag(String k,boolean d){return sp.getBoolean(k,d);}
    void put(String k,String v){sp.edit().putString(k,v).apply();}
    void num(String k,int v){sp.edit().putInt(k,v).apply();}
    void tap(){if(flag("vibrate",true))home.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);}
    void notice(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    String percent(){return battery>=0&&battery<=100?battery+"%":"";}
    void refreshStatus(){
        if(worker.isShutdown())return;
        worker.execute(()->{
            int level=-1;boolean connected=false;
            try{
                level=getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                ConnectivityManager cm=getSystemService(ConnectivityManager.class);
                NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());
                connected=n!=null&&n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            }catch(RuntimeException ignored){}
            final int nextLevel=level;final boolean nextWifi=connected;
            handler.post(()->{
                if(isDestroyed()||(battery==nextLevel&&wifi==nextWifi))return;
                battery=nextLevel;wifi=nextWifi;home.invalidate();
            });
        });
    }
    String title(String id){
        for(int i=0;i<keys.length;i++)if(id.equals(keys[i]))return titles[i];
        return labels.containsKey(id)?labels.get(id):get("label"+id,"Android");
    }
    Bitmap icon(String key,boolean white){
        String file="icons/"+key+(white?"_w":"_b")+".png";
        if(!art.containsKey(file))try(InputStream in=getAssets().open(file)){
            Bitmap image=BitmapFactory.decodeStream(in);
            if(image!=null)art.putIfAbsent(file,image);
        }catch(Exception ignored){}
        return art.get(file);
    }
    String slot(int i){return slots.get(i);}
    Drawable pinnedIcon(String id){return pinned.get(id);}
    void chooseSlot(int slot){parentPage="";select=slot;drawer();}
    private void saveSlots(){
        int previous=opt("slotCount",DOCK_END);
        SharedPreferences.Editor write=sp.edit().putInt("slotCount",slots.size());
        for(int i=0;i<slots.size();i++)write.putString("slot"+i,slot(i));
        for(int i=slots.size();i<previous;i++)write.remove("slot"+i);
        write.apply();
        pinned.keySet().retainAll(slots.snapshot());
    }
    void pin(String id){
        int dest=select;
        if(dest==ADD)dest=slots.add(id);
        else if(dest>=0&&dest<slots.size())slots.place(dest,id);
        else return;
        saveSlots();
        if(id.startsWith("@")){
            put("label"+id,title(id));
            ComponentName target=launchers.get(id);
            if(target!=null&&iconCache.get(target)!=null)
                pinned.put(id,iconCache.get(target).newDrawable(getResources()));
            if(!pinned.containsKey(id))scanApps();
        }
        home.focusSlot(dest);showHome();
    }
    void removeSlot(int slot){
        slots.remove(slot);saveSlots();showHome();
        notice("ホームから外しました");
    }
    private String hiddenKey(String id){
        int slash=id.indexOf('/');
        return id.startsWith("@")&&slash>0?id.substring(0,slash):id;
    }
    boolean isHidden(String id){return hidden.contains(hiddenKey(id));}
    void hideApp(String id){
        String key=hiddenKey(id);
        if(id.isEmpty())return;
        put("label"+key,title(id));hidden.add(key);
        for(int i=slots.size()-1;i>=0;i--)if(i<slots.size()&&isHidden(slot(i)))slots.remove(i);
        recent.removeIf(this::isHidden);
        sp.edit().putStringSet("hidden",new HashSet<>(hidden)).putString("recent",TextUtils.join(",",recent)).apply();
        saveSlots();showHome();
        notice("非表示にしました。設定から戻せます");
    }
    void restoreApp(String id){
        hidden.remove(hiddenKey(id));
        sp.edit().putStringSet("hidden",new HashSet<>(hidden)).apply();
    }
    void hiddenApps(){
        parentPage="settings";screen("hidden","非表示のアプリ");
        add(txt("「表示する」でアプリ一覧に戻します。端末の設定や他のランチャーには影響しません。",15,MID));
        if(hidden.isEmpty())add(txt("非表示のアプリはありません。アイコンを長押しすると非表示にできます。",16,WHITE));
        for(String id:new ArrayList<>(hidden)){
            LinearLayout row=box(true);TextView name=txt(title(id),16,WHITE);
            name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
            slotView(row,name,MATCH);row.addView(button("表示する",()->{restoreApp(id);hiddenApps();}),dp(112),MATCH);
            add(row,dp(60));
        }
    }
    void editSlot(int i){
        if(slot(i).isEmpty()){chooseSlot(i);return;}
        dismissPanel();
        panel=new AlertDialog.Builder(this).setTitle(title(slot(i)))
            .setItems(new String[]{"ほかのアプリと入れ替える",dock(i)?"ドックから外す":"ホームから外す","非表示にする"},
                (dialog,n)->{if(n==0)chooseSlot(i);else if(n==1)removeSlot(i);else hideApp(slot(i));})
            .setNegativeButton("キャンセル",null).show();
    }
    void scanApps(){
        if(worker.isShutdown())return;
        Set<String> saved=slots.snapshot();
        worker.execute(()->{
            PackageManager pm=getPackageManager();Map<String,ComponentName> targets=new LinkedHashMap<>();
            Map<String,String> names=new HashMap<>();Map<String,Drawable> fav=new HashMap<>();
            try{
                List<ResolveInfo> all=new ArrayList<>(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0));
                for(ResolveInfo r:all){
                    ActivityInfo ai=r.activityInfo;String key="@"+ai.packageName;
                    if(!ai.exported||ai.packageName.equals(getPackageName()))continue;
                    if(targets.containsKey(key))key+="/"+ai.name;
                    if(targets.containsKey(key))continue;
                    targets.put(key,new ComponentName(ai.packageName,ai.name));
                    names.put(key,r.loadLabel(pm).toString());
                    if(saved.contains(key))try{fav.put(key,r.loadIcon(pm));}catch(RuntimeException badIcon){}
                }
            }catch(RuntimeException error){return;}
            handler.post(()->{
                if(isDestroyed())return;
                boolean changed=!loaded||!names.equals(labels)||!targets.equals(launchers);
                launchers.clear();launchers.putAll(targets);labels.clear();labels.putAll(names);pinned.keySet().retainAll(targets.keySet());fav.keySet().retainAll(slots.snapshot());pinned.putAll(fav);loaded=true;
                if(changed)iconCache.evictAll();
                if(changed||!fav.isEmpty())home.invalidate();
                if(!changed)return;
                if("drawer".equals(current)&&filter!=null)filterDrawer();
                else if("history".equals(current))history();
            });
        });
    }
    private void remember(String id){
        if(isHidden(id))return;
        recent.remove(id);recent.add(0,id);
        while(recent.size()>20)recent.remove(recent.size()-1);
        put("recent",TextUtils.join(",",recent));
    }
    void launch(Intent i){launch(i,null);}
    void launch(Intent i,String id){
        try{
            if(id==null&&(Intent.ACTION_VIEW.equals(i.getAction())||MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA.equals(i.getAction()))){
                ComponentName actual=i.resolveActivity(getPackageManager());
                if(actual!=null&&launchers.containsKey("@"+actual.getPackageName()))id="@"+actual.getPackageName();
            }
            startActivity(i);
            if(id!=null){appReturn=true;remember(id);}
        }catch(RuntimeException ex){
            notice("対応するアプリが見つかりません");
        }
    }
    void open(String key){
        if("gallery".equals(key)&&cloudPhotos.openHome())return;
        if(key.startsWith("@")){
            if(isHidden(key))return;
            ComponentName n=launchers.get(key);
            if(n==null){
                if(loaded)notice("アプリが見つかりません。長押しで入れ替えられます");
                else notice("アプリ一覧を更新しています");
                scanApps();return;
            }
            launch(Intent.makeMainActivity(n).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),key);return;
        }
        switch(key){
            case "camera":launch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));return;
            case "next":play((track+1)%musicNames.size());return;
            case "prev":play((track+musicNames.size()-1)%musicNames.size());return;
            case "play":toggleAudio();return;
            case "add":chooseSlot(ADD);return;
            case "drawer":select=BROWSE;drawer();return;
            case "history":history();return;
            case "quick":quick();return;
            case "weather":weatherSettings();return;
            case "notices":notifications.open();return;
            case "face":faceSettings();return;
            case "about":about();return;
        }
        if("drawer".equals(current)||"history".equals(current))parentPage=current;
        remember(key);
        switch(key){
            case "clock":clock();break;case "cal":calendar();break;case "notes":notes();break;case "todo":todo();break;
            case "calc":calculator();break;case "dot":drawing();break;case "web":browser.show();break;
            case "music":music();break;case "gallery":gallery();break;case "settings":settings();break;
        }
    }
    void hideKeys(){
        if(getCurrentFocus()!=null)getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getCurrentFocus().getWindowToken(),0);
    }
    void showHome(){
        closeBarEditor();
        String source=current;
        leaveList();hideKeys();parentPage="";current="";select=-1;
        home.setVisibility(View.VISIBLE);home.invalidate();
        if(page!=null){motion.close(page,source);page=null;body=null;scroll=null;}
        bars();
    }
    interface Changed {void text(String text);}
    void observe(EditText field,Changed c){field.addTextChangedListener(new TextWatcher(){
        public void beforeTextChanged(CharSequence s,int a,int b,int d){}
        public void onTextChanged(CharSequence s,int a,int b,int d){}
        public void afterTextChanged(Editable e){c.text(e.toString());}
    });}
    LinearLayout box(boolean row){LinearLayout v=new LinearLayout(this);v.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    GradientDrawable shape(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    TextView txt(String text,int size,int color){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);t.setIncludeFontPadding(false);t.setPadding(dp(3),dp(5),dp(3),dp(5));return t;
    }
    TextView button(String name,Runnable job){return action(name,CARD,job);}
    TextView action(String name,int color,Runnable job){
        TextView t=txt(name,15,color==WHITE?BG:WHITE);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(50));t.setBackground(shape(color,40));t.setPadding(dp(12),dp(9),dp(12),dp(9));
        t.setOnClickListener(v->{tap();job.run();});t.setFocusable(true);
        t.setOnTouchListener((v,e)->{v.setAlpha(e.getAction()==MotionEvent.ACTION_DOWN?.65f:1f);return false;});return t;
    }
    ImageButton iconButton(String name,String label,Runnable job){
        ImageButton b=new ImageButton(this);b.setContentDescription(label);b.setBackground(shape(CARD,50));b.setImageBitmap(icon(name,true));
        b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setOnClickListener(v->{tap();job.run();});return b;
    }
    void slotView(LinearLayout l,View v,int height){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,1);lp.setMargins(dp(4),0,dp(4),0);l.addView(v,lp);}
    LinearLayout row(View...items){LinearLayout l=box(true);for(View v:items)slotView(l,v,WRAP);return l;}
    void add(View v){add(v,WRAP);}
    void add(View v,int height){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH,height);lp.bottomMargin=dp(13);body.addView(v,lp);}
    void heading(String s){TextView t=txt(s,13,MID);t.setTypeface(Typeface.MONOSPACE);t.setLetterSpacing(.08f);add(t);}
    EditText input(String hint,String value,boolean single){
        EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setTextSize(17);e.setTextColor(WHITE);e.setHintTextColor(MID);
        e.setBackground(shape(CARD,20));e.setPadding(dp(18),dp(16),dp(18),dp(16));e.setSingleLine(single);if(!single)e.setGravity(Gravity.TOP|Gravity.START);return e;
    }
    void screen(String id){screen(id,title(id));}
    void beginPage(String id){
        closeBarEditor();
        boolean entering=!id.equals(current);
        motion.cancel();leaveList();hideKeys();current=id;home.stopPaging();home.setVisibility(View.INVISIBLE);
        if(page!=null){page.animate().cancel();root.removeView(page);}body=null;scroll=null;
        page=box(false);page.setGravity(Gravity.TOP);page.setBackgroundColor(BG);
        root.addView(page,new FrameLayout.LayoutParams(MATCH,MATCH));handle.bringToFront();syncBar();
        if(entering)motion.enter(page);
    }
    void screen(String id,String title){
        beginPage(id);
        LinearLayout bar=box(true);bar.setPadding(dp(16),dp(8),dp(16),dp(8));
        bar.addView(iconButton("back","戻る",this::onBackPressed),dp(46),dp(46));
        TextView h=txt(title,20,WHITE);h.setGravity(Gravity.CENTER);h.setTypeface(Typeface.DEFAULT_BOLD);
        slotView(bar,h,dp(48));bar.addView(iconButton("home","ホーム",this::showHome),dp(46),dp(46));page.addView(bar,MATCH,WRAP);
        scroll=new ScrollView(this);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        page.addView(scroll,new LinearLayout.LayoutParams(MATCH,0,1));
        body=box(false);body.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);body.setPadding(dp(16),dp(12),dp(16),dp(26));
        final int maxWidth=dp(id.equals("drawer")?1100:id.equals("calc")?510:760);
        final LinearLayout content=body;
        scroll.addView(content,new FrameLayout.LayoutParams(MATCH,WRAP,Gravity.CENTER_HORIZONTAL));
        scroll.addOnLayoutChangeListener((view,x,y,x2,y2,ox,oy,ox2,oy2)->{
            int width=Math.min(x2-x,maxWidth);
            if(width>0&&content.getLayoutParams().width!=width){
                ViewGroup.LayoutParams lp=content.getLayoutParams();lp.width=width;content.setLayoutParams(lp);
            }
        });
    }
    void dismissPanel(){
        if(panel!=null){panel.dismiss();panel=null;}
    }
    void appMenu(String id){
        dismissPanel();
        int old=slots.indexOf(id);
        ArrayList<String> items=new ArrayList<>();
        items.add(old<0?"ホームに追加":"ホームで表示");
        items.add("場所を指定して入れ替える");
        items.add("非表示にする");
        if(id.startsWith("@"))items.add("アプリ情報");
        panel=new AlertDialog.Builder(this).setTitle(title(id)).setItems(items.toArray(new String[0]),(dialog,j)->{
            if(j==0){
                if(old<0){select=ADD;pin(id);}else{home.focusSlot(old);showHome();}
            }else if(j==2)hideApp(id);
            else if(j==3){
                launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+id.substring(1).split("/")[0])));
            }else{
                String[] positions=new String[slots.size()];
                for(int k=0;k<positions.length;k++){
                    String place=dock(k)?"ドック "+(k-DOCK_START+1):"ホーム "+(cellForSlot(k)+1);
                    positions[k]=place+"    "+(slot(k).isEmpty()?"空き":title(slot(k)));
                }
                panel=new AlertDialog.Builder(this).setTitle("入れ替える場所").setItems(positions,(p,n)->{
                    select=n;pin(id);
                }).setNegativeButton("キャンセル",null).show();
            }
        }).setNegativeButton("キャンセル",null).show();
    }
    void confirm(String text,Runnable then){
        dismissPanel();panel=new AlertDialog.Builder(this).setMessage(text).setNegativeButton("キャンセル",null).setPositiveButton("OK",(d,k)->then.run()).show();
    }
    SeekBar slider(int value,java.util.function.IntConsumer cb){
        SeekBar seek=new SeekBar(this);seek.setMax(100);seek.setProgress(value);seek.setMinimumHeight(dp(44));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){if(user)cb.accept(n);}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });return seek;
    }

    EditText filter;
    LinearLayout results;
    void drawer(){
        screen("drawer",select==ADD?"ホームに追加":dock(select)?"ドックに置くアプリ":select>=0?"ホームに置くアプリ":"アプリ一覧");
        if(select==BROWSE)add(txt("アプリを長押しするとホームに追加できます。",14,MID));
        if(select==ADD)add(txt("追加するアプリを選びます。ホームとドックにあるアプリは除いています。",14,MID));
        filter=input("アプリを検索","",true);add(filter);results=box(false);add(results);
        final EditText activeInput=filter;
        observe(filter,s->{if(filter==activeInput)filterDrawer();});filterDrawer();scanApps();
    }
    void filterDrawer(){
        String q=filter.getText().toString().trim().toLowerCase(Locale.ROOT);
        listing++;results.removeAllViews();int cols=Math.max(3,Math.min(9,(Math.min(root.getWidth(),dp(1100))-dp(24))/dp(87)));
        for(int group=0;group<2;group++){
            List<String> list=new ArrayList<>();
            if(group==0)list.addAll(Arrays.asList(DEFAULTS));else list.addAll(launchers.keySet());
            list.removeIf(k->isHidden(k)||(select==ADD&&slots.indexOf(k)>=0)||!(title(k)+k).toLowerCase(Locale.ROOT).contains(q));
            if(group==1)list.sort((x,y)->title(x).compareToIgnoreCase(title(y)));
            if(list.isEmpty())continue;
            TextView h=txt(group==0?"HARUOMI OS":"ANDROID",13,MID);h.setTypeface(Typeface.MONOSPACE);
            results.addView(h,MATCH,dp(46));
            LinearLayout line=null;
            for(int i=0;i<list.size();i++){
                if(i%cols==0){line=box(true);results.addView(line,MATCH,dp(98));}
                String id=list.get(i);
                LinearLayout tile=box(false);tile.setGravity(Gravity.CENTER);
                ImageView img=group==0?new ImageView(this):new AppImage(launchers.get(id));
                img.setBackground(shape(CARD,40));img.setScaleType(ImageView.ScaleType.FIT_CENTER);
                if(group==0){
                    int pad=dp(12);img.setPadding(pad,pad,pad,pad);
                    if("cal".equals(id))img.setImageResource(getResources().getIdentifier("calendar","drawable",getPackageName()));
                    else img.setImageBitmap(icon(id,true));
                }
                tile.addView(img,dp(55),dp(55));TextView t=txt(title(id),12,WHITE);
                t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);t.setGravity(Gravity.CENTER);tile.addView(t,MATCH,WRAP);
                if(select==BROWSE)tile.setOnLongClickListener(v->{tap();appMenu(id);return true;});
                tile.setOnClickListener(v->{tap();if(select!=BROWSE)pin(id);else open(id);});slotView(line,tile,MATCH);
            }
            if(line!=null)while(line.getChildCount()<cols)slotView(line,new View(this),MATCH);
        }
        if(results.getChildCount()==0&&loaded)results.addView(txt(select==ADD&&q.isEmpty()?"追加できるアプリはすべて配置済みです":"一致するアプリがありません",15,MID));
        if(!loaded)results.addView(txt("端末のアプリを読み込み中…",14,MID));
    }
    void history(){
        screen("history");
        add(txt("HaruomiOS から開いたアプリを新しい順に表示します。",14,MID));
        int shown=0;
        for(String k:recent){
            if(isHidden(k))continue;
            boolean androidApp=k.startsWith("@");
            if(androidApp&&!launchers.containsKey(k))continue;
            LinearLayout line=box(true);line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(dp(12),0,dp(12),0);line.setBackground(shape(CARD,20));
            ImageView image=androidApp?new AppImage(launchers.get(k)):new ImageView(this);
            if(!androidApp){
                if(k.equals("cal"))image.setImageResource(getResources().getIdentifier("calendar","drawable",getPackageName()));
                else image.setImageBitmap(icon(k,true));
                image.setPadding(dp(6),dp(6),dp(6),dp(6));
            }
            line.addView(image,dp(42),dp(42));
            TextView label=txt(title(k),16,WHITE);label.setSingleLine();label.setEllipsize(TextUtils.TruncateAt.END);
            label.setPadding(dp(14),0,dp(10),0);slotView(line,label,MATCH);
            line.addView(txt(androidApp?"Android":"HaruomiOS",12,MID));
            line.setOnClickListener(v->{tap();open(k);});
            line.setOnLongClickListener(v->{tap();appMenu(k);return true;});
            add(line,dp(66));shown++;
        }
        if(!loaded)add(txt("アプリを読み込み中…",15,MID));
        else if(shown==0)add(txt("まだ履歴がありません",16,MID));
        if(!recent.isEmpty())add(button("履歴を消去",()->{recent.clear();put("recent","");history();}));
    }
    void quick(){
        if(!resumed||isFinishing()||isDestroyed())return;
        dismissPanel();hideKeys();
        panel=ControlPanel.show(this);
    }
    TextView exitButton(){
        return controller.keepHome()?button("標準ホームを変更",controller::homeSettings)
            :button("元のホームへ",()->{showHome();moveTaskToBack(true);});
    }
    void brightness(float n){WindowManager.LayoutParams p=getWindow().getAttributes();p.screenBrightness=n;getWindow().setAttributes(p);}
    TextView pref(String id,String name,boolean def){
        boolean yes=flag(id,def);return action(name+(yes?"　ON":"　OFF"),yes?WHITE:CARD,()->{
            sp.edit().putBoolean(id,!yes).apply();
            if(id.equals(BarKeyboard.PREF))BarService.stopPreview();
            if(id.equals("full")||id.equals("handle")||id.equals(BarKeyboard.PREF)){bars();home.invalidate();}
            int y=scroll.getScrollY();settings();ScrollView updated=scroll;updated.post(()->updated.scrollTo(0,y));
        });
    }
    void wallpaper(int n){num("wall",n);home.clearBackground();showHome();}
    final Map<Integer,Bitmap> wallpaperThumbs=new ConcurrentHashMap<>();
    void wallpaperChoices(boolean lock){
        int selected=opt(lock?"clockWall":"wall",lock?-1:0);
        LinearLayout line=null;
        for(int i=0;i<Wallpapers.CHOICES.length;i++){
            if(i%4==0){line=box(true);add(line,dp(94));}
            int id=Wallpapers.CHOICES[i];
            FrameLayout card=new FrameLayout(this);
            GradientDrawable bg=shape(CARD,18);
            if(selected==id)bg.setStroke(dp(2),WHITE);
            card.setBackground(bg);card.setClipToOutline(true);
            card.setPadding(dp(2),dp(2),dp(2),dp(2));
            ImageView thumb=new ImageView(this);thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setColorFilter(Wallpapers.filter(id));card.addView(thumb,MATCH,MATCH);
            int thumbID=id<4?0:id;
            Bitmap cached=wallpaperThumbs.get(thumbID);
            if(cached!=null)thumb.setImageBitmap(cached);
            else worker.execute(()->{
                Bitmap b=wallpaperThumbs.get(thumbID);
                if(b==null)b=Wallpapers.load(this,thumbID,"square.webp",8);
                if(b==null)return;
                wallpaperThumbs.put(thumbID,b);Bitmap image=b;
                handler.post(()->{if(!isDestroyed()&&thumb.isAttachedToWindow())thumb.setImageBitmap(image);});
            });
            TextView label=txt((selected==id?"✓ ":"")+Wallpapers.NAMES[id],13,WHITE);
            label.setSingleLine();label.setGravity(Gravity.CENTER);label.setBackgroundColor(0x99101216);
            card.addView(label,new FrameLayout.LayoutParams(MATCH,dp(30),Gravity.BOTTOM));
            card.setOnClickListener(v->{
                tap();
                if(lock){num("clockWall",id);faceSettings();}
                else wallpaper(id);
            });
            slotView(line,card,MATCH);
        }
    }
    private TextView barStatus;
    private void refreshBarStatus(){
        if(barStatus==null||!"settings".equals(current))return;
        boolean allowed=BarService.allowed(this),run=BarService.running();
        String msg=!allowed?"「他のアプリの上に表示」の許可が必要です。":!flag("externalBar",false)?"端末の表示許可あり。バーはオフです。":
            run?"表示許可あり  •  バーを実行中":"表示許可あり  •  起動中または停止中。「表示テスト」で再起動できます。";
        if(BarService.attached())msg+="  •  表示テスト中";
        barStatus.setText(msg);
    }
    void toggleExternalBar(){
        if(BarService.enabled(this)){BarService.disable(this);settings();return;}
        if(BarService.allowed(this)){
            sp.edit().putBoolean("externalBar",true).apply();BarService.enable(this,true);settings();return;
        }
        confirm("他のアプリを使っている間も下のバーと操作ボタンを表示します。Android で HaruomiOS の「他のアプリの上に表示」を許可してください。常時表示はここから停止できます。",()->{
            waitingOverlay=true;
            try{
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));
            }catch(RuntimeException unhandled){
                try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}
                catch(RuntimeException denied){waitingOverlay=false;notice("端末の設定で「他のアプリの上に表示」を検索してください");}
            }
        });
    }
    private void barOptions(){
        add(button("下のバーの位置",this::editBar));
        add(pref(BarKeyboard.PREF,"キーボード表示中はバーを隠す",true));
        boolean show=BarService.enabled(this);
        add(action("他のアプリでもバーを表示"+(show?"　ON":"　OFF"),show?WHITE:CARD,this::toggleExternalBar));
        barStatus=txt("",14,MID);add(barStatus);refreshBarStatus();barStatus.postDelayed(this::refreshBarStatus,900);
        if(show){
            add(row(button("表示テスト",()->{
                BarService.enable(this,true);notice("12秒間、外部アプリ用のバーを表示します");
                barStatus.postDelayed(this::refreshBarStatus,650);barStatus.postDelayed(this::refreshBarStatus,12500);
            }),button("端末のアプリ設定",()->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))))));
            add(txt("バーの右の丸いボタンか、白い線の下スワイプでコントロールセンター。タップか上スワイプでホーム、長押しで履歴。横に払うと次にホームに戻るまで隠れます。",14,MID));
            add(txt("一部の画面では Android が重ね表示を制限します。途中で消える場合は端末のアプリ設定で省電力の制限を確認してください。",14,MID));
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                add(button("通知からも開けるようにする",()->requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},74)));
        }
    }
    TextView weatherLabel;
    void weatherSettings(){
        screen("weather","天気");
        boolean enabled=Weather.enabled(sp);
        add(action("ホームとロック画面の天気"+(enabled?"　ON":"　OFF"),enabled?WHITE:CARD,()->{
            sp.edit().putBoolean("weather",!enabled).apply();Weather.refresh(sp,true);weatherSettings();
        }));
        if(enabled){
            weatherLabel=txt(Weather.description(sp),20,WHITE);add(weatherLabel);
            add(row(button("地域を変更",()->{
                dismissPanel();
                panel=new AlertDialog.Builder(this).setTitle("天気の地域")
                    .setSingleChoiceItems(Forecast.CITIES,Weather.city(sp),(dialog,index)->{
                        dialog.dismiss();num("weatherCity",index);Weather.refresh(sp,true);weatherSettings();
                    }).show();
            }),button("更新",()->{Weather.refresh(sp,true);weatherLabel.setText(Weather.description(sp));})));
        }else weatherLabel=null;
        add(txt("初期設定は名古屋です。GPS は使いません。表示中は選んだ都市の中心座標で約30分ごとに天気を取得します。通信できない時は前の気温に * を付け、3時間以上たつと --° に切り替えます。",15,MID));
        add(txt("天気データは Open-Meteo 提供。気温は摂氏に丸め、天気コードをアイコンに変換しています。",15,MID));
        add(row(button("Open-Meteo",()->launch(new Intent(Intent.ACTION_VIEW,Uri.parse("https://open-meteo.com/")))),
                button("CC BY 4.0",()->launch(new Intent(Intent.ACTION_VIEW,Uri.parse("https://creativecommons.org/licenses/by/4.0/"))))));
    }
    void settings(){
        screen("settings");heading("LAUNCHER");
        add(action(controller.active?"標準ホームを変更":"標準ホームにする",WHITE,controller::selectHome));
        if(!controller.active)add(button("ホームアプリの選択画面",controller::homeSettings));
        add(txt(controller.active?"HaruomiOS を使用中です。元に戻すには「標準ホームを変更」で元のランチャーを選びます。"
            :"Android の確認画面で HaruomiOS を選ぶと、ホームボタンでここに戻れます。",14,MID));
        add(button("非表示のアプリ    "+hidden.size(),this::hiddenApps));
        add(button("ロック画面の設定",this::faceSettings));
        add(button("通知センター",()->{parentPage="settings";notifications.open();}));
        add(button("Google フォト連携",cloudPhotos::settings));
        add(button("天気   /   "+(Weather.enabled(sp)?Forecast.CITIES[Weather.city(sp)]:"OFF"),()->{
            parentPage="settings";weatherSettings();
        }));
        heading("CONTROL CENTER");barOptions();
        add(button("コントロールセンター",this::quick));
        add(button("クイック設定に追加",()->ControlTile.offer(this)));
        add(txt("ホーム右上か白いバーを下にスワイプすると開きます。アイコンを長押しすると機能名が出ます。他のアプリからは端末のクイック設定に追加した HaruomiOS からも開けます。",14,MID));
        add(pref("full","全画面表示",true));
        if(flag("full",true))add(pref("handle","下のジェスチャーバー",true));
        add(txt(!flag("full",true)?"端末のナビゲーションバーを使用します。":flag("handle",true)?"白いバーをタップするか、バーに指を置いて上にスワイプします。ホームではアプリ一覧が開き、内蔵アプリからはホームに戻ります。画面の端から払うと端末のボタンが一時的に出ることがあります。":"内蔵アプリの右上にある家のボタンでホームに戻れます。",14,MID));
        heading("WALLPAPER");wallpaperChoices(false);
        add(button("自分の写真を使う",this::gallery));heading("LIQUID GLASS");
        LinearLayout line;
        TextView level=txt("ガラスの強さ    "+opt("glass",70)+"%",16,WHITE);add(level);
        add(slider(opt("glass",70),v->{num("glass",v);level.setText("ガラスの強さ    "+v+"%");}));
        line=box(true);
        for(int j=0;j<3;j++){int n=j;
            TextView v=action(new String[]{"モノクロ","ガラス","ホワイト"}[j],opt("icons",0)==j?WHITE:CARD,()->{num("icons",n);showHome();});
            v.setTextSize(14);v.setPadding(1,2,1,2);slotView(line,v,dp(50));
        }
        add(line);heading("HOME");add(pref("square","角丸のアイコン",false));add(pref("motion","アニメーション",true));add(pref("vibrate","タップの振動",true));
        add(button("アプリの配置を戻す",()->confirm("ホームのアイコン配置を元に戻しますか？",()->{slots=new HomeSlots(Collections.emptyList());for(int i=0;i<slots.size();i++)if(isHidden(slot(i)))slots.remove(i);saveSlots();home.focusSlot(0);showHome();})));
        add(button("HaruomiOS について",this::about));add(button("Android の設定",()->launch(new Intent(Settings.ACTION_SETTINGS))));
    }
    void notificationAccess(){
        if(Build.VERSION.SDK_INT>=30)try{
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    new ComponentName(this,LockNotifications.class).flattenToString()));
            return;
        }catch(RuntimeException ignored){}
        launch(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }
    void faceSettings(){
        parentPage="settings";
        screen("face","ロック画面");
        add(action("時計とウィジェットを編集",WHITE,()->LockEditor.open(this)));
        add(button("ロック画面を開く",controller::showLock));
        boolean wake=flag("wakeClock",true);
        add(action("消灯時に時計を準備する"+(wake?"　ON":"　OFF"),wake?WHITE:CARD,()->{
            sp.edit().putBoolean("wakeClock",!wake).apply();faceSettings();
        }));
        boolean access=LockNotifications.allowed(this),requested=flag("lockAlerts",false);
        String mode=!requested?"OFF":access?"ON":"許可待ち";
        add(action("ロック画面に通知　"+mode,requested&&access?WHITE:CARD,()->{
            if(requested){sp.edit().putBoolean("lockAlerts",false).apply();faceSettings();return;}
            confirm("Android の通知へのアクセスを許可すると通知の内容を読める権限が付与されます。ロック画面にはアプリ名と件数だけを表示します。ホームの本文表示は別の設定です。通知履歴の保存や送信はしません。",()->{
                sp.edit().putBoolean("lockAlerts",true).apply();
                faceSettings();
                if(!LockNotifications.allowed(this))notificationAccess();
            });
        }));
        TextView status=txt(LockNotifications.status(this),15,WHITE);
        add(status);
        if(requested){
            status.postDelayed(()->{
                if(resumed&&status.isAttachedToWindow())status.setText(LockNotifications.status(this));
            },1300);
        }
        if(access||requested)add(button(access?"通知へのアクセスを管理":"通知へのアクセスを許可する",this::notificationAccess));
        add(txt("メッセージの本文と非表示アプリの通知は表示しません。通知へのアクセスの取り消しは端末の設定で行えます。",14,MID));
        heading("WALLPAPER");wallpaperChoices(true);
        add(button("背景を黒に戻す",()->{num("clockWall",-1);faceSettings();}));
        for(String key:new String[]{"doubleLock","shortcuts"}){
            String title=key.equals("doubleLock")?"ホームの余白をダブルタップ":"時計とカメラのショートカット";
            boolean on=flag(key,true);
            add(action(title+(on?"　ON":"　OFF"),on?WHITE:CARD,()->{sp.edit().putBoolean(key,!on).apply();faceSettings();}));
        }
        add(txt("消灯時に時計を準備すると、次の点灯時に HaruomiOS の時計を先に表示します。中央のボタンをタップするか、上にスワイプして戻ります。",15,MID));
        add(txt("端末のロックと本人確認は Android が管理します。端末の制限により標準ロック画面が出る場合があります。",15,MID));
    }
    void about(){
        screen("about");heading("HARUOMI OS    /    0.5.3");add(txt(Build.MODEL+"    •    Android "+Build.VERSION.RELEASE,21,WHITE));
        add(txt("ホームを上にスワイプするとアプリ一覧。左上から下にスワイプすると通知、右上からはコントロールセンターを開きます。",17,WHITE));
        add(txt("ホームの＋でアプリを追加します。1ページに8個まで置けて、ドックの4個は別枠です。左右にスワイプしてページを切り替え、アイコンを長押しして入れ替えや取り外しができます。",16,WHITE));
        add(txt("このアプリの設定やメモは端末内に保存されます。アンインストールすると消えます。端末のロック方法は Android の設定で管理します。",15,MID));
        add(txt("ホームの余白を長押しすると設定、ダブルタップするとロック画面を開きます。「下のバーの位置」で白いバーをドラッグして保存できます。",16,WHITE));
        add(button("HaruomiOS の設定",this::settings));
        add(exitButton());
    }
    String duration(long secs){return String.format(Locale.US,"%02d:%02d",secs/60,secs%60);}
    void updateClock(){
        long t=swBase+(swStart==0?0:SystemClock.elapsedRealtime()-swStart);
        String text=tab==0?duration(timerLeft):duration(t/1000)+"."+t%1000/100;
        if(!timerDisplay.getText().toString().equals(text))timerDisplay.setText(text);
        String label=(tab==0?timerEnd:swStart)>0?"一時停止":"開始";
        if(!startButton.getText().toString().equals(label))startButton.setText(label);
    }
    void clock(){
        screen("clock");add(row(action("タイマー",tab==0?WHITE:CARD,()->{tab=0;clock();}),action("ストップウォッチ",tab==1?WHITE:CARD,()->{tab=1;clock();})));
        timerDisplay=txt("",Math.min(74,(int)(root.getWidth()/scale/(tab==1?5.9:4.4))),WHITE);
        timerDisplay.setTypeface(Typeface.MONOSPACE);timerDisplay.setGravity(Gravity.CENTER);add(timerDisplay,dp(131));
        if(tab==0){
            LinearLayout l=box(true);for(int n:new int[]{1,3,5,10,25}){
                TextView v=action(n+"分",n*60==preset?WHITE:CARD,()->{timerEnd=0;timerLeft=preset=n*60;clock();});
                v.setTextSize(14);v.setPadding(0,0,0,0);slotView(l,v,dp(50));
            }add(l);
        }
        startButton=action("開始",RED,()->{
            long t=SystemClock.elapsedRealtime();
            if(tab==0){
                if(timerEnd!=0){timerLeft=Math.max(0,(timerEnd-t+999)/1000);timerEnd=0;}
                else {if(timerLeft<=0)timerLeft=preset;timerEnd=t+timerLeft*1000;}
            }else if(swStart==0)swStart=t;else {swBase+=t-swStart;swStart=0;}
            updateClock();
        });
        add(row(button("リセット",()->{if(tab==0){timerEnd=0;timerLeft=preset;}else swStart=swBase=0;updateClock();}),startButton));
        updateClock();add(txt("タイマーの終了音は HaruomiOS を開いている間に鳴ります。",14,MID));
    }
    String songName(){return musicNames.get(track);}
    boolean playing(){try{return mp!=null&&prepared&&mp.isPlaying();}catch(Exception e){return false;}}
    void volume(){if(prepared&&mp!=null){float v=opt("volume",70)/100f;mp.setVolume(v,v);}}
    void updateAudio(){
        if(playLabel==null)return;
        String x=playing()?"一時停止":"再生";if(!x.equals(playLabel.getText().toString()))playLabel.setText(x);
        if(mp!=null&&prepared)try{
            int cur=mp.getCurrentPosition(),len=mp.getDuration();
            if(!position.isPressed())position.setProgress((int)(cur*100L/Math.max(1,len)));
            elapsed.setText(duration(cur/1000)+"    /    "+duration(Math.max(0,len)/1000));
        }catch(IllegalStateException ignored){}
    }
    void audioChanged(){home.invalidate();if("music".equals(current))music();}
    void toggleAudio(){
        if(mp==null){play(track);return;}if(!prepared)return;
        if(mp.isPlaying())mp.pause();else mp.start();audioChanged();
    }
    void audioError(MediaPlayer m){
        if(m!=mp)return;mp=null;prepared=false;m.release();notice("再生できません。別の曲を選んでください");audioChanged();
    }
    void play(int n){
        if(mp!=null)mp.release();
        track=n;if(n<SONGS.length)num("track",n);
        MediaPlayer m=mp=new MediaPlayer();prepared=false;
        try{
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            m.setOnErrorListener((player,what,extra)->{audioError(player);return true;});
            m.setOnCompletionListener(player->{if(mp==player&&resumed)play((track+1)%tracks.size());});
            m.setOnPreparedListener(player->{if(player!=mp)return;prepared=true;volume();if(resumed)player.start();audioChanged();});
            if(n<SONGS.length)try(AssetFileDescriptor f=getAssets().openFd(SONGS[n].toLowerCase(Locale.ROOT)+".mp3")){m.setDataSource(f.getFileDescriptor(),f.getStartOffset(),f.getLength());}
            else m.setDataSource(this,tracks.get(n));
            m.prepareAsync();home.invalidate();
        }catch(Exception e){audioError(m);}
    }
    void music(){
        screen("music");heading("NOW PLAYING");
        TextView title=txt(songName(),28,WHITE);title.setGravity(Gravity.CENTER);add(title);
        elapsed=txt("00:00",14,MID);elapsed.setGravity(Gravity.CENTER);add(elapsed);
        position=slider(0,v->{if(prepared&&mp!=null&&mp.getDuration()>0)mp.seekTo((int)(mp.getDuration()*(v/100f)));});add(position);
        playLabel=action(playing()?"一時停止":"再生",WHITE,this::toggleAudio);
        add(row(button("前の曲",()->open("prev")),playLabel,button("次の曲",()->open("next"))));
        heading("PLAYLIST");add(button("＋ 音楽を追加",()->pick(true)));
        for(int i=0;i<musicNames.size();i++){int n=i;add(action((i==track?"●  ":"")+musicNames.get(i),i==track?WHITE:CARD,()->play(n)));}
        add(txt("選んだ曲はこのアプリを終了するまでリストに残ります。",14,MID));updateAudio();
    }

    ArrayList<String> array(String name){
        ArrayList<String> rows=new ArrayList<>();try{JSONArray j=new JSONArray(get(name,"[]"));for(int i=0;i<j.length();i++)rows.add(j.getString(i));}catch(Exception ignored){}return rows;
    }
    void saveArray(String name,List<String> rows){put(name,new JSONArray(rows).toString());}
    void notes(){
        screen("notes");ArrayList<String> ids=array("noteIds");
        add(action("＋ 新規メモ",WHITE,()->{String id="n"+System.currentTimeMillis();ids.add(0,id);saveArray("noteIds",ids);note(id);}));
        if(ids.isEmpty())add(txt("メモはこのアプリ内に保存されます。",15,MID));
        for(String k:ids){
            String text=get(k,"").trim();if(text.isEmpty())text="新規メモ";
            TextView v=button(text,()->note(k));v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);v.setMaxLines(2);v.setEllipsize(TextUtils.TruncateAt.END);v.setPadding(dp(22),dp(15),dp(22),dp(15));v.setBackground(shape(CARD,23));add(v);
        }
    }
    void note(String key){
        screen("editor","メモ");parentPage="notes";EditText box=input("ここにメモを入力",get(key,""),false);
        observe(box,s->put(key,s));add(row(button("削除",()->confirm("このメモを削除しますか？",()->{
            ArrayList<String> ids=array("noteIds");ids.remove(key);saveArray("noteIds",ids);sp.edit().remove(key).apply();parentPage="";notes();
        })),action("完了",WHITE,()->{parentPage="";notes();})));
        add(box,Math.max(dp(240),root.getHeight()-dp(182)));
        if(box.length()==0){box.requestFocus();box.post(()->getSystemService(InputMethodManager.class).showSoftInput(box,InputMethodManager.SHOW_IMPLICIT));}
    }
    void todo(){
        screen("todo");ArrayList<String> list=array("tasks");
        EditText task=input("タスクを追加","",true);
        Runnable create=()->{String t=task.getText().toString().trim();if(t.isEmpty())return;list.add(0,"0"+t);saveArray("tasks",list);todo();};
        LinearLayout top=box(true);slotView(top,task,WRAP);top.addView(iconButton("plus","追加",create),dp(48),dp(48));add(top);
        task.setImeOptions(EditorInfo.IME_ACTION_DONE);task.setOnEditorActionListener((v,k,e)->{create.run();return true;});
        int count=0;for(String item:list)if(item.startsWith("1"))count++;heading(count+" / "+list.size()+"  DONE");
        for(int i=0;i<list.size();i++){
            int j=i;String t=list.get(i);boolean checked=t.startsWith("1");
            LinearLayout line=box(true);TextView item=button((checked?"●  ":"○  ")+t.substring(1),()->{list.set(j,(checked?"0":"1")+t.substring(1));saveArray("tasks",list);todo();});
            if(checked){item.setTextColor(MID);item.setPaintFlags(item.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);}
            item.setGravity(Gravity.CENTER_VERTICAL);slotView(line,item,WRAP);
            line.addView(iconButton("cross","削除",()->confirm("このタスクを削除しますか？",()->{list.remove(j);saveArray("tasks",list);todo();})),dp(43),dp(43));add(line);
        }
    }
    String keyDay(int date){return selected.get(Calendar.YEAR)+"-"+(selected.get(Calendar.MONTH)+1)+"-"+date;}
    void calendar(){
        screen("cal");int d=selected.get(Calendar.DAY_OF_MONTH),m=selected.get(Calendar.MONTH),y=selected.get(Calendar.YEAR);
        Calendar copy=(Calendar)selected.clone();copy.set(Calendar.DAY_OF_MONTH,1);
        int skip=copy.get(Calendar.DAY_OF_WEEK)-1,len=copy.getActualMaximum(Calendar.DAY_OF_MONTH);
        LinearLayout top=box(true);
        top.addView(iconButton("back","前の月",()->{selected.add(Calendar.MONTH,-1);calendar();}),dp(45),dp(45));
        TextView month=txt(y+"年 "+(m+1)+"月",22,WHITE);month.setGravity(Gravity.CENTER);slotView(top,month,WRAP);
        top.addView(iconButton("forward","次の月",()->{selected.add(Calendar.MONTH,1);calendar();}),dp(45),dp(45));add(top);
        LinearLayout grid=box(false),line=box(true);grid.addView(line,MATCH,dp(34));
        for(String k:new String[]{"日","月","火","水","木","金","土"}){TextView day=txt(k,13,k.equals("日")?RED:MID);day.setGravity(Gravity.CENTER);slotView(line,day,MATCH);}
        for(int i=0;i<((len+skip+6)/7)*7;i++){
            if(i%7==0){line=box(true);grid.addView(line,MATCH,dp(43));}
            int n=i-skip+1;
            if(n<=0||n>len)slotView(line,new View(this),MATCH);
            else{
                TextView v=action(""+n,n==d?WHITE:0,()->{selected.set(Calendar.DAY_OF_MONTH,n);calendar();});v.setPadding(0,0,0,0);v.setMinHeight(0);
                if(!get(keyDay(n),"").trim().isEmpty())v.setTextColor(RED);
                slotView(line,v,dp(40));
            }
        }
        add(grid);add(row(txt((m+1)+"月"+d+"日",16,WHITE),button("今日",()->{selected.setTimeInMillis(System.currentTimeMillis());calendar();})));
        String key=keyDay(d);EditText ev=input("この日の予定を入力",get(key,""),false);observe(ev,v->put(key,v));add(ev,dp(124));
    }
    String number="0",op="",expr="";
    boolean fresh;
    double operand;
    TextView display,equation;
    static String fmt(double f){
        if(!Double.isFinite(f))return "エラー";
        return java.math.BigDecimal.valueOf(f).round(new java.math.MathContext(12)).stripTrailingZeros().toString();
    }
    void calculate(String k){
        if(k.equals("AC")||number.equals("エラー")){number="0";fresh=false;op="";expr="";}
        try{
            if(k.matches("[0-9.]")){
                if(fresh){fresh=false;number="0";if(op.isEmpty())expr="";}
                if(k.equals(".")){if(!number.contains(".")&&!number.contains("E"))number+=".";}
                else if(number.length()<14)number=number.equals("0")?k:number+k;
            }else if(k.equals("⌫")){
                if(!fresh)number=number.length()<2||number.contains("E")?"0":number.substring(0,number.length()-1);
                if(number.equals("-"))number="0";
            }else if(k.equals("±")||k.equals("%")){
                double f=Double.parseDouble(number);number=fmt(k.equals("±")?-f:f*((op.equals("+")||op.equals("−"))?operand:1)/100.);fresh=false;
            }else if(!k.equals("AC")){
                if(!op.isEmpty()&&(!fresh||k.equals("="))){
                    double b=Double.parseDouble(number);expr=fmt(operand)+" "+op+" "+number+" =";
                    number=fmt(op.equals("+")?operand+b:op.equals("−")?operand-b:op.equals("×")?operand*b:operand/b);
                }
                if(k.equals("=")||number.equals("エラー"))op="";
                else{op=k;operand=Double.parseDouble(number);expr=number+" "+k;}
                fresh=true;
            }
        }catch(NumberFormatException e){number="エラー";}
        display.setText(number);equation.setText(expr);
    }
    void calculator(){
        screen("calc");equation=txt(expr,16,MID);equation.setGravity(Gravity.END);add(equation);
        display=txt(number,51,WHITE);display.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);display.setSingleLine();display.setAutoSizeTextTypeUniformWithConfiguration(16,55,1,android.util.TypedValue.COMPLEX_UNIT_SP);add(display,dp(70));
        int h=Math.max(dp(43),Math.min(dp(91),(root.getHeight()-dp(285))/5));
        String[] choices={"AC","±","%","÷","7","8","9","×","4","5","6","−","1","2","3","+","0",".","⌫","="};
        for(int i=0;i<5;i++){
            LinearLayout line=box(true);
            for(int j=0;j<4;j++){String key=choices[i*4+j];TextView v=action(key,j==3?(i==4?RED:WHITE):i==0?0xff454547:CARD,()->calculate(key));v.setTextSize(23);v.setPadding(0,0,0,0);slotView(line,v,h);}
            add(line);
        }
    }
    void pick(boolean audio){
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(audio?"audio/*":"image/*"),audio?22:23);}
        catch(Exception e){notice("ファイル選択を開けません");}
    }
    File pictureDir(){File f=new File(getFilesDir(),"images");f.mkdirs();return f;}
    Bitmap photoBitmap(String name,int limit){
        if(!name.matches("[0-9]+[.]jpg"))return null;
        try{return decode(ImageDecoder.createSource(new File(pictureDir(),name)),limit);}catch(Exception e){return null;}
    }
    Bitmap decode(ImageDecoder.Source s,int limit)throws IOException{
        return ImageDecoder.decodeBitmap(s,(decoder,info,src)->{
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();int max=Math.max(w,h);
            if(max>limit)decoder.setTargetSize(Math.max(1,(int)(w*(double)limit/max)),Math.max(1,(int)(h*(double)limit/max)));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==LauncherController.HOME_REQUEST||request==LauncherController.FACE_REQUEST){
            controller.result(request,result,data);return;
        }
        if(request==CloudPhotos.REQUEST){
            if(result==RESULT_OK&&data!=null)cloudPhotos.receive(data);
            return;
        }
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;
        if(request==22){
            String label="マイミュージック";
            try(android.database.Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(c!=null&&c.moveToFirst())label=c.getString(0);
            }catch(Exception ignored){}
            tracks.add(uri);musicNames.add(label==null?"マイミュージック":label);play(tracks.size()-1);music();
        }else if(request==23){
            worker.execute(()->{
                try{saveImage(decode(ImageDecoder.createSource(getContentResolver(),uri),2400));}
                catch(Exception e){handler.post(()->notice("写真を開けませんでした"));}
            });
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==74&&"settings".equals(current))settings();
        if(code==DevicePhotos.REQUEST){
            sp.edit().putBoolean("photoAsked",true).apply();
            devicePhotos.permissionResult();
        }
    }
    void saveImage(Bitmap b){saveImage(b,false);}
    void saveImage(Bitmap b,boolean asWall){
        File file=new File(pictureDir(),System.currentTimeMillis()+".jpg");
        try(OutputStream out=new FileOutputStream(file)){
            if(!b.compress(Bitmap.CompressFormat.JPEG,94,out))throw new IOException();
            handler.post(()->{
                if(isDestroyed())return;
                if(asWall){put("photo",file.getName());wallpaper(4);}
                else{cloudPhotos.autoExport(file.getName());notice("写真に保存しました");if("gallery".equals(current))gallery();}
            });
        }catch(Exception e){file.delete();handler.post(()->notice("保存できませんでした"));}
    }
    void gallery(){
        screen("gallery");
        cloudPhotos.section();
        devicePhotos.section();
        heading("HARUOMI OS");
        add(row(action("＋ 写真を追加",WHITE,()->pick(false)),button("壁紙の設定",this::settings)));
        String[] pictures=pictureDir().list();if(pictures==null||pictures.length==0){
            add(txt("選んだ画像のコピーをアプリ内に保存します。写真をタップして壁紙にできます。",15,MID));return;
        }
        Arrays.sort(pictures,Collections.reverseOrder());int n=0;LinearLayout l=null;
        for(String name:pictures){
            if(n++%3==0){l=box(true);add(l,dp(124));}
            ImageView img=new ImageView(this);img.setBackground(shape(CARD,22));img.setClipToOutline(true);img.setScaleType(ImageView.ScaleType.CENTER_CROP);img.setContentDescription("写真を開く");
            img.setOnClickListener(v->photo(name));slotView(l,img,MATCH);
            worker.execute(()->{Bitmap b=photoBitmap(name,410);handler.post(()->{if(!isDestroyed()&&img.isAttachedToWindow())img.setImageBitmap(b);});});
        }
        if(l!=null)while(l.getChildCount()<3)slotView(l,new View(this),MATCH);
    }
    void photo(String name){
        screen("photo","写真");parentPage="gallery";
        ImageView img=new ImageView(this);img.setScaleType(ImageView.ScaleType.FIT_CENTER);img.setImageBitmap(photoBitmap(name,2048));add(img,Math.max(dp(200),root.getHeight()-dp(197)));
        add(button("端末に書き出す",()->cloudPhotos.export(name)));
        add(row(action("壁紙にする",WHITE,()->{put("photo",name);wallpaper(4);}),button("削除",()->confirm("アプリ内のコピーを削除しますか？",()->{
            if(new File(pictureDir(),name).delete()){
                if(name.equals(get("photo",""))){put("photo","");if(opt("wall",0)==4)num("wall",0);home.clearBackground();}
                parentPage="";gallery();
            }else notice("削除できませんでした");
        }))));
    }
    int ink=1;
    void drawing(){
        screen("dot");DotPad pad=new DotPad();int side=Math.min(Math.min(root.getWidth()-dp(40),dp(500)),Math.max(dp(210),root.getHeight()-dp(233)));
        body.addView(pad,side,side);LinearLayout l=box(true);l.setPadding(0,dp(12),0,0);
        for(int i=0;i<4;i++){
            int k=i;TextView t=action(i==0?"消す":i==1?"白":i==2?"赤":"灰",pad.colors[k],()->{ink=k;for(int j=0;j<4;j++)l.getChildAt(j).setAlpha(j==ink?1f:.54f);});
            t.setAlpha(i==ink?1f:.54f);slotView(l,t,dp(46));
        }
        add(l);add(row(button("戻す",pad::undo),button("クリア",pad::clear),action("写真に保存",WHITE,()->{
            Bitmap copy=Bitmap.createBitmap(960,960,Bitmap.Config.ARGB_8888);pad.paint(new Canvas(copy),960);worker.execute(()->saveImage(copy));
        })));
    }
    final class DotPad extends View{
        static final int SIZE=16;
        final int[] colors={0xff363638,WHITE,RED,0xff99999c};
        final ArrayDeque<char[]> undo=new ArrayDeque<>();
        char[] points=get("drawing",new String(new char[256]).replace((char)0,'0')).toCharArray();
        Paint p=new Paint(1);int last=-1;
        DotPad(){super(MainActivity.this);setContentDescription("16 × 16 ドット絵");}
        void save(){put("drawing",new String(points));invalidate();}
        void remember(){if(undo.size()>32)undo.removeLast();undo.push(points.clone());}
        void undo(){if(!undo.isEmpty()){points=undo.pop();save();}}
        void clear(){remember();Arrays.fill(points,'0');save();}
        void paint(Canvas c,int size){
            c.drawColor(0xff1d1d1e);float step=size/16f;
            for(int i=0;i<256;i++){p.setColor(colors[points[i]-'0']);c.drawCircle(((i%16)+.5f)*step,(i/16+.5f)*step,step*.39f,p);}
        }
        @Override protected void onDraw(Canvas c){paint(c,getWidth());}
        @Override public boolean onTouchEvent(MotionEvent e){
            int act=e.getActionMasked();if(act==MotionEvent.ACTION_DOWN){getParent().requestDisallowInterceptTouchEvent(true);remember();last=-1;}
            int x=Math.max(0,Math.min(15,(int)(e.getX()*SIZE/getWidth()))),y=Math.max(0,Math.min(15,(int)(e.getY()*SIZE/getHeight())));
            if(last>=0){
                int a=last%16,b=last/16,len=Math.max(Math.abs(x-a),Math.abs(y-b));
                for(int j=1;j<len;j++)points[Math.round(a+(x-a)*j/(float)len)+16*Math.round(b+(y-b)*j/(float)len)]=(char)('0'+ink);
            }
            last=x+y*16;points[last]=(char)('0'+ink);invalidate();
            if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){getParent().requestDisallowInterceptTouchEvent(false);last=-1;save();}return true;
        }
    }
}
