package jp.haruomi.space;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.ArrayList;

import static jp.haruomi.space.MainActivity.*;

/** Read the system's image collection only while the Photos view is in use. */
final class DevicePhotos {
    static final int REQUEST=45;
    private static final int LIMIT=36;
    private static final Uri COLLECTION=MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
    private final MainActivity a;
    private boolean watching;
    private int offset;
    private final Runnable refresh;
    private final ContentObserver observer;
    DevicePhotos(MainActivity host){
        a=host;
        refresh=()->{if(a.resumed&&"gallery".equals(a.current)&&enabled()){offset=0;a.gallery();}};
        observer=new ContentObserver(a.handler){
            @Override public void onChange(boolean self){
                a.handler.removeCallbacks(refresh);a.handler.postDelayed(refresh,450);
            }
        };
    }
    private boolean granted(String name){return a.checkSelfPermission(name)==PackageManager.PERMISSION_GRANTED;}
    private String readPermission(){
        return Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_IMAGES:Manifest.permission.READ_EXTERNAL_STORAGE;
    }
    boolean full(){return granted(readPermission());}
    boolean selected(){return Build.VERSION.SDK_INT>=34&&granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);}
    boolean enabled(){return a.flag("syncPhotos",false)&&(full()||selected());}
    private void request(){
        String[] permissions=Build.VERSION.SDK_INT>=34
            ? new String[]{readPermission(),Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED}
            : new String[]{readPermission()};
        a.requestPermissions(permissions,REQUEST);
    }
    void permissionResult(){
        boolean ok=full()||selected();
        a.sp.edit().putBoolean("syncPhotos",ok).apply();offset=0;
        if(!ok)a.notice("写真のアクセスはオフです。個別に追加することもできます");
        if("gallery".equals(a.current))a.gallery();
    }
    void detach(){
        a.handler.removeCallbacks(refresh);
        if(watching)try{a.getContentResolver().unregisterContentObserver(observer);}catch(RuntimeException ignored){}
        watching=false;
    }
    void resume(){
        if("gallery".equals(a.current))a.gallery();
        if("devicePhoto".equals(a.current)){
            if(enabled())open(activePhoto);else a.gallery();
        }
    }
    void section(){
        boolean on=enabled();
        a.add(a.action("端末の写真と同期"+(on?"　ON":"　OFF"),on?WHITE:CARD,()->{
            offset=0;
            if(on){a.sp.edit().putBoolean("syncPhotos",false).apply();a.gallery();}
            else if(full()||selected())permissionResult();
            else request();
        }));
        if(!on){
            a.add(a.txt("許可した写真とスクリーンショットをこの端末から読み込みます。元の写真は変更しません。",14,MID));
            if(a.flag("photoAsked",false))
                a.add(a.button("Android の写真の権限を確認",()->a.launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.getPackageName())))));
            return;
        }
        if(!full()&&selected())a.add(a.button("許可した写真を選び直す",this::request));
        a.heading(full()?"端末の写真":"許可した写真");
        LinearLayout container=a.box(false);a.add(container);
        container.addView(a.txt("読み込み中…",14,MID));
        if(a.resumed&&!watching)try{
            a.getContentResolver().registerContentObserver(COLLECTION,true,observer);watching=true;
        }catch(RuntimeException ignored){}
        int version=a.listing,first=offset;
        a.worker.execute(()->read(container,version,first));
    }
    private void read(LinearLayout container,int version,int first){
        if(version!=a.listing)return;
        ArrayList<Uri> photos=new ArrayList<>();
        boolean unavailable=false;
        String id=MediaStore.Images.Media._ID;
        String sort=MediaStore.Images.Media.DATE_ADDED;
        Bundle args=new Bundle();
        args.putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS,new String[]{sort,id});
        args.putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION,ContentResolver.QUERY_SORT_DIRECTION_DESCENDING);
        args.putInt(ContentResolver.QUERY_ARG_LIMIT,LIMIT+1);
        args.putInt(ContentResolver.QUERY_ARG_OFFSET,first);
        args.putString(ContentResolver.QUERY_ARG_SQL_SELECTION,MediaStore.Images.Media.IS_PENDING+"=0");
        try(Cursor cursor=a.getContentResolver().query(COLLECTION,new String[]{id,sort},args,null)){
            if(cursor==null)throw new IOException();
            while(version==a.listing&&photos.size()<=LIMIT&&cursor.moveToNext())
                photos.add(ContentUris.withAppendedId(COLLECTION,cursor.getLong(0)));
        }catch(Exception e){unavailable=true;}
        final boolean error=unavailable;
        a.handler.post(()->{
            if(a.isDestroyed()||version!=a.listing||!enabled())return;
            if(!error&&first>0&&photos.isEmpty()){offset=0;a.gallery();return;}
            container.removeAllViews();
            if(photos.isEmpty())container.addView(a.txt(error?"端末の写真を読み込めませんでした":"表示できる写真がありません",14,MID));
            LinearLayout line=null;
            int columns=a.getResources().getConfiguration().screenWidthDp>=600?5:3;
            for(int i=0;i<Math.min(LIMIT,photos.size());i++){
                if(i%columns==0){
                    line=a.box(true);
                    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH,a.dp(118));
                    p.bottomMargin=a.dp(8);container.addView(line,p);
                }
                a.slotView(line,new Tile(photos.get(i),version),MATCH);
            }
            if(line!=null)while(line.getChildCount()<columns)a.slotView(line,new View(a),MATCH);
            if(first>0||photos.size()>LIMIT){
                LinearLayout nav=a.box(true);
                if(first>0)a.slotView(nav,a.button("前の写真",()->{offset=first-LIMIT;a.gallery();}),a.dp(52));
                if(photos.size()>LIMIT)a.slotView(nav,a.button("次の写真",()->{offset=first+LIMIT;a.gallery();}),a.dp(52));
                container.addView(nav);
            }
        });
    }
    private final class Tile extends ImageView {
        final Uri uri;
        final int version;
        boolean requested;
        Tile(Uri item,int ver){
            super(a);uri=item;version=ver;
            setBackground(a.shape(CARD,18));setClipToOutline(true);setScaleType(ScaleType.CENTER_CROP);
            setContentDescription("端末の写真を開く");setOnClickListener(v->open(item));
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            if(requested||version!=a.listing||a.worker.isShutdown())return;
            requested=true;
            a.worker.execute(()->{
                if(version!=a.listing)return;
                try{
                    Bitmap bitmap=a.getContentResolver().loadThumbnail(uri,new Size(320,320),null);
                    a.handler.post(()->{if(version==a.listing&&isAttachedToWindow())setImageBitmap(bitmap);});
                }catch(Exception unavailable){/* Deleted or permission changed. */}
            });
        }
    }
    private Uri activePhoto;
    private Bitmap load(Uri uri,int size)throws IOException{
        return a.decode(ImageDecoder.createSource(a.getContentResolver(),uri),size);
    }
    private void open(Uri uri){
        if(uri==null||!enabled()){a.gallery();return;}
        activePhoto=uri;a.screen("devicePhoto","端末の写真");a.parentPage="gallery";
        ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        a.add(image,Math.max(a.dp(180),a.root.getHeight()-a.handleSpace()-a.dp(194)));
        int version=a.listing;
        a.worker.execute(()->{
            try{
                Bitmap bitmap=load(uri,2048);
                a.handler.post(()->{if(version==a.listing&&image.isAttachedToWindow())image.setImageBitmap(bitmap);});
            }catch(Exception bad){a.handler.post(()->{if(version==a.listing){a.notice("写真を開けませんでした");a.gallery();}});}
        });
        a.add(a.action("ホームの壁紙にする",WHITE,()->a.worker.execute(()->{
            if(version!=a.listing)return;
            try{a.saveImage(load(uri,2600),true);}
            catch(Exception bad){a.handler.post(()->a.notice("画像を読み込めませんでした"));}
        })));
        a.add(a.txt("壁紙にすると、この画像のコピーをアプリ内に保存します。",14,MID));
    }
}
