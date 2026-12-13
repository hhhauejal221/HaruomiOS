package jp.haruomi.space;

import android.app.Activity;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.view.*;
import java.util.*;

/** Bind only IDs allocated by this host and only after the user chooses a provider. */
final class AndroidWidgets {
    private static final int BIND=861,CONFIGURE=862;
    private final MainActivity a;
    private final HomeWidgets shelf;
    private static final class Host extends AppWidgetHost {
        Host(Activity a){super(a,5601);}
        void releaseViews(){clearViews();}
    }
    private final Host host;
    private final AppWidgetManager manager;
    private int pending=-1;
    private boolean listening,started;
    AndroidWidgets(MainActivity activity,HomeWidgets parent){
        a=activity;shelf=parent;
        manager=AppWidgetManager.getInstance(a);
        host=new Host(a);
    }
    void restore(Bundle state){
        if(state!=null)pending=state.getInt("binding",-1);
        // Recover abandoned allocations after a picker was killed. Never delete a saved widget.
        if(a.sp.contains("bindingId")){
            int id=a.opt("bindingId",-1);
            if(id!=pending){
                if(!shelf.stack.entries.contains("android:"+id))delete(id);
                a.sp.edit().remove("bindingId").apply();
            }
        }
    }
    void save(Bundle out){out.putInt("binding",pending);}
    void start(){
        started=true;
        if(!listening&&WidgetStack.id(shelf.stack.current)>0)try{
            host.startListening();listening=true;
        }catch(RuntimeException blocked){a.notice("ウィジェットの更新を開始できませんでした");}
    }
    void stop(){
        started=false;
        if(listening)try{host.stopListening();}catch(RuntimeException ignored){}
        listening=false;
    }
    void clear(){
        if(listening&&WidgetStack.id(shelf.stack.current)<0){
            boolean visible=started;stop();started=visible;
        }
        host.releaseViews();
    }
    void delete(int id){
        if(id>0)try{host.deleteAppWidgetId(id);}catch(RuntimeException ignored){}
    }
    AppWidgetProviderInfo info(int id){
        try{return manager.getAppWidgetInfo(id);}catch(RuntimeException unavailable){return null;}
    }
    String label(AppWidgetProviderInfo provider){
        if(provider==null)return "利用できないウィジェット";
        try{
            String value=provider.loadLabel(a.getPackageManager());
            if(value!=null&&!value.trim().isEmpty())return value.trim();
        }catch(RuntimeException ignored){}
        return provider.provider.getPackageName();
    }
    List<AppWidgetProviderInfo> providers(){
        List<AppWidgetProviderInfo> items=new ArrayList<>();
        try{
            for(AppWidgetProviderInfo p:manager.getInstalledProviders()){
                if((p.widgetCategory&AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)!=0
                        &&(p.widgetFeatures&AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER)==0
                        &&!a.isHidden("@"+p.provider.getPackageName()))items.add(p);
            }
        }catch(RuntimeException unavailable){/* The local cards are still available. */}
        return items;
    }
    void pick(AppWidgetProviderInfo provider){
        if(pending>0){a.notice("ウィジェットの設定が進行中です");return;}
        try{
            pending=host.allocateAppWidgetId();
            if(pending<=0){cancel(true);return;}
            a.num("bindingId",pending);
            Bundle options=new Bundle();
            options.putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN);
            if(manager.bindAppWidgetIdIfAllowed(pending,provider.getProfile(),provider.provider,options)){
                configure();return;
            }
            Intent request=new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,pending)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,provider.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,provider.getProfile())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS,options);
            a.startActivityForResult(request,BIND);
        }catch(RuntimeException blocked){cancel(true);}
    }
    private void configure(){
        AppWidgetProviderInfo provider=info(pending);
        if(provider==null){cancel(true);return;}
        if(provider.configure==null){complete();return;}
        try{host.startAppWidgetConfigureActivityForResult(a,pending,0,CONFIGURE,null);}
        catch(RuntimeException missing){cancel(true);}
    }
    boolean result(int request,int result){
        if(request!=BIND&&request!=CONFIGURE)return false;
        if(pending<=0)return true;
        if(result!=Activity.RESULT_OK)cancel(false);
        else if(request==BIND)configure();
        else complete();
        return true;
    }
    private void cancel(boolean error){
        delete(pending);pending=-1;a.sp.edit().remove("bindingId").apply();
        if(error)a.notice("このウィジェットを追加できませんでした");
    }
    private void complete(){
        if(info(pending)==null){cancel(true);return;}
        int id=pending;pending=-1;
        shelf.choose("android:"+id);
        a.sp.edit().remove("bindingId").apply();
    }
    View create(int id){
        AppWidgetProviderInfo provider=info(id);
        if(provider==null)return null;
        try{
            AppWidgetHostView widget=host.createView(a,id,provider);
            if(started)start();
            widget.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            return widget;
        }catch(RuntimeException unavailable){return null;}
    }
}
