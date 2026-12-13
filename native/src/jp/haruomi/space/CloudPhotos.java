package jp.haruomi.space;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static jp.haruomi.space.MainActivity.*;

/** Selected items stay with the picker provider. Only explicitly granted URI references are kept. */
final class CloudPhotos {
    private static final String APP="com.google.android.apps.photos";
    private static final int PAGE=12;
    static final int REQUEST=91;
    private final MainActivity a;
    private final ArrayList<Uri> linked=new ArrayList<>();
    private final Set<Uri> temporary=new HashSet<>();
    private final ExecutorService io=Executors.newFixedThreadPool(2);
    private int first;
    private Uri detail;
    CloudPhotos(MainActivity owner){
        a=owner;
        try{
            JSONArray list=new JSONArray(a.get("linkedPhotos","[]"));
            for(int i=0;i<list.length();i++){
                Uri item=Uri.parse(list.getString(i));
                if(valid(item))linked.add(item);
            }
        }catch(JSONException invalid){linked.clear();}
    }
    private static boolean valid(Uri uri){
        return uri!=null&&"content".equals(uri.getScheme())&&uri.getAuthority()!=null&&!uri.getAuthority().isEmpty();
    }
    void destroy(){io.shutdownNow();}
    private void save(){
        JSONArray list=new JSONArray();
        for(Uri item:linked)if(!temporary.contains(item))list.put(item.toString());
        a.put("linkedPhotos",list.toString());
    }
    private void picker(){
        if(Build.VERSION.SDK_INT>=33)try{
            Intent pick=new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                .putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,Math.min(150,MediaStore.getPickImagesMaxLimit()));
            a.startActivityForResult(pick,REQUEST);return;
        }catch(RuntimeException ignored){}
        try{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            a.startActivityForResult(pick,REQUEST);
        }catch(RuntimeException ignored){a.notice("写真選択ツールを開けません。Google フォトからご確認ください");}
    }
    void receive(Intent data){
        Set<Uri> selected=new LinkedHashSet<>();
        if(valid(data.getData()))selected.add(data.getData());
        ClipData clip=data.getClipData();
        if(clip!=null)for(int i=0;i<clip.getItemCount();i++){
            Uri item=clip.getItemAt(i).getUri();
            if(valid(item))selected.add(item);
        }
        if(selected.isEmpty())return;
        a.notice("選んだ写真を連携しています");
        io.execute(()->{
            Set<Uri> onlyNow=new HashSet<>();
            for(Uri item:selected){
                if(Thread.currentThread().isInterrupted())return;
                try{a.getContentResolver().takePersistableUriPermission(item,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
                catch(RuntimeException denied){onlyNow.add(item);}
            }
            a.handler.post(()->{
                if(a.isDestroyed())return;
                for(Uri u:selected){
                    if(!onlyNow.contains(u))temporary.remove(u);
                    else if(!linked.contains(u))temporary.add(u);
                }
                linked.removeAll(selected);linked.addAll(0,selected);
                first=0;save();
                if("gallery".equals(a.current)||"photoLink".equals(a.current))a.gallery();
                a.notice(onlyNow.isEmpty()?selected.size()+" 枚を連携しました":"一部の写真は今回だけ表示できます");
            });
        });
    }
    private Intent app(){
        return a.isHidden("@"+APP)?null:a.getPackageManager().getLaunchIntentForPackage(APP);
    }
    boolean openHome(){
        if(!a.flag("openGooglePhotos",false)||!a.current.isEmpty())return false;
        Intent start=app();if(start==null)return false;
        a.launch(start.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),"@"+APP);return true;
    }
    private void google(){
        if(a.isHidden("@"+APP)){a.notice("Google フォトは非表示になっています");return;}
        Intent start=app();
        if(start!=null)a.launch(start.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),"@"+APP);
        else a.launch(new Intent(Intent.ACTION_VIEW,Uri.parse("https://photos.google.com/")));
    }
    void settings(){
        a.parentPage="settings".equals(a.current)?"settings":"photoLink".equals(a.current)?a.parentPage:"gallery";
        a.screen("photoLink","Google フォト連携");
        a.add(a.action("Google フォトを開く",WHITE,this::google));
        boolean direct=a.flag("openGooglePhotos",false);
        a.add(a.action("ホームの「写真」で Google フォトを開く"+(direct?"　ON":"　OFF"),direct?WHITE:CARD,()->{
            if(!direct&&app()==null){a.notice("端末で Google フォトを使用できるか確認してください");return;}
            a.sp.edit().putBoolean("openGooglePhotos",!direct).apply();settings();
        }));
        a.add(a.txt("同期済みの写真を全部見るには Google フォトを開きます。HaruomiOS 内には写真選択ツールで選んだ画像だけを表示します。",15,MID));
        a.add(a.button("クラウド メディアの設定",()->{
            if(Build.VERSION.SDK_INT>=33)try{
                a.quietHandoff=true;
                a.startActivity(new Intent(MediaStore.ACTION_PICK_IMAGES_SETTINGS));return;
            }catch(RuntimeException ignored){a.quietHandoff=false;}
            a.notice("Google フォトの設定から「写真選択ツール」を許可してください");google();
        }));
        a.add(a.txt("Google フォトが選択画面に出ないときは、Google フォトの設定 → アプリとデバイス → Google フォトへのアクセス → 写真選択ツールを確認してください。対応状況は端末によって異なります。",15,MID));
        a.add(a.button("写真を選んで連携",this::picker));
        a.add(a.button("HaruomiOS の写真を開く",()->{a.parentPage="";a.gallery();}));
        if(!linked.isEmpty())a.add(a.button("連携をすべて解除",()->a.confirm(
            "選んだ写真のリンクを外します。Google フォトの元の画像や保存済みの壁紙は残ります。",()->{
                unlink(new ArrayList<>(linked));settings();
            })));
        a.heading("HARUOMI OS");
        boolean auto=a.flag("exportPhotos",false);
        a.add(a.action("新しい画像を端末にも保存"+(auto?"　ON":"　OFF"),auto?WHITE:CARD,()->{
            if(auto){a.sp.edit().putBoolean("exportPhotos",false).apply();settings();return;}
            a.confirm("これから「写真を追加」でコピーした画像と保存したドット絵を、端末の Pictures/HaruomiOS にも保存します。ほかの写真アプリから見えるようになり、端末の設定に応じてバックアップされます。",()->{
                a.sp.edit().putBoolean("exportPhotos",true).apply();settings();
            });
        }));
        a.add(a.txt("Google フォトの「デバイスのフォルダをバックアップ」で HaruomiOS を選ぶと、そのフォルダの画像が対象になります。既存の画像は開いて「端末に書き出す」を押します。連携した写真や壁紙のコピーは自動で書き出しません。",14,MID));
    }
    void section(){
        a.heading("GOOGLE PHOTOS");
        a.add(a.row(a.action("Google フォトを開く",WHITE,this::google),a.button("連携設定",this::settings)));
        a.add(a.button("写真を選んで連携"+(linked.isEmpty()?"":"　•　"+linked.size()+" 枚"),this::picker));
        if(linked.isEmpty()){
            a.add(a.txt("クラウドの写真は選んだ分だけここに表示します。全件は Google フォトで確認できます。",14,MID));return;
        }
        int cols=a.getResources().getConfiguration().screenWidthDp>=600?6:3;
        int end=Math.min(linked.size(),first+PAGE);
        int version=a.listing;
        LinearLayout row=null;
        for(int i=first;i<end;i++){
            if((i-first)%cols==0){row=a.box(true);a.add(row,a.dp(108));}
            Uri u=linked.get(i);
            ImageView tile=new ImageView(a);
            tile.setScaleType(ImageView.ScaleType.CENTER_CROP);tile.setBackground(a.shape(CARD,18));tile.setClipToOutline(true);
            tile.setContentDescription("連携した写真を開く");tile.setOnClickListener(v->open(u));a.slotView(row,tile,MATCH);
            io.execute(()->{
                if(version!=a.listing)return;
                Bitmap thumb=null;
                try{thumb=a.getContentResolver().loadThumbnail(u,new Size(320,320),null);}
                catch(Exception ignored){
                    try{thumb=load(u,320);}catch(Exception unavailable){}
                }
                Bitmap result=thumb;
                a.handler.post(()->{
                    if(version!=a.listing||a.isDestroyed())return;
                    if(result!=null)tile.setImageBitmap(result);
                    else{tile.setImageResource(ControlPanel.icon(a,"reset"));tile.setScaleType(ImageView.ScaleType.CENTER);}
                });
            });
        }
        if(row!=null)while(row.getChildCount()<cols)a.slotView(row,new View(a),MATCH);
        if(linked.size()>PAGE){
            LinearLayout nav=a.box(true);
            if(first>0)a.slotView(nav,a.button("前の写真",()->{first-=PAGE;a.gallery();}),a.dp(54));
            if(end<linked.size())a.slotView(nav,a.button("次の写真",()->{first+=PAGE;a.gallery();}),a.dp(54));
            a.add(nav);
        }
    }
    private Bitmap load(Uri u,int size)throws IOException{
        return a.decode(ImageDecoder.createSource(a.getContentResolver(),u),size);
    }
    private void unlink(List<Uri> items){
        linked.removeAll(items);temporary.removeAll(items);first=0;save();
        for(Uri item:items)try{
            a.getContentResolver().releasePersistableUriPermission(item,Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }catch(RuntimeException ignored){}
    }
    void resume(){if("linkedPhoto".equals(a.current)&&detail!=null)open(detail);}
    private void open(Uri u){
        detail=u;a.screen("linkedPhoto","連携した写真");a.parentPage="gallery";
        ImageView img=new ImageView(a);img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        a.add(img,Math.max(a.dp(180),a.root.getHeight()-a.handleSpace()-a.dp(245)));
        int version=a.listing;
        TextView hint=a.txt("読み込み中…",14,MID);a.add(hint);
        io.execute(()->{
            if(version!=a.listing)return;
            try{
                Bitmap b=load(u,2048);
                a.handler.post(()->{if(version==a.listing){
                    img.setImageBitmap(b);hint.setText("壁紙にした画像はアプリ内にコピーされます。");
                }});
            }catch(Exception denied){
                a.handler.post(()->{if(version==a.listing)hint.setText("画像を読み込めません。通信を確認するか、もう一度写真を選んでください。");});
            }
        });
        a.add(a.row(a.action("壁紙にする",WHITE,()->io.execute(()->{
            try{Bitmap b=load(u,2600);if(version==a.listing)a.saveImage(b,true);}
            catch(Exception denied){a.handler.post(()->a.notice("画像を読み込めませんでした"));}
        })),a.button("読み直す",()->open(u))));
        a.add(a.button("この写真の連携を解除",()->{
            unlink(Collections.singletonList(u));a.parentPage="";a.gallery();
        }));
    }
    // A deliberate export to a device folder. No account access or upload by HaruomiOS.
    void export(String file){
        if(!file.matches("[0-9]+[.]jpg"))return;
        a.confirm("この画像のコピーを端末の Pictures/HaruomiOS に保存します。Google フォトのバックアップは端末の設定に従います。",()->publish(file));
    }
    void autoExport(String file){
        if(a.flag("exportPhotos",false))publish(file);
    }
    private void publish(String file){
        if(!file.matches("[0-9]+[.]jpg")||io.isShutdown())return;
        io.execute(()->{
            ContentResolver r=a.getContentResolver();
            ContentValues meta=new ContentValues();
            meta.put(MediaStore.Images.Media.DISPLAY_NAME,"Haruomi-"+file);
            meta.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
            meta.put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/HaruomiOS");
            meta.put(MediaStore.Images.Media.IS_PENDING,1);
            Uri target=null;
            try{
                target=r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,meta);
                if(target==null)throw new IOException();
                try(InputStream in=new FileInputStream(new File(a.pictureDir(),file));OutputStream out=r.openOutputStream(target)){
                    if(out==null)throw new IOException();
                    byte[] chunk=new byte[16384];int n;while((n=in.read(chunk))!=-1)out.write(chunk,0,n);
                }
                meta.clear();meta.put(MediaStore.Images.Media.IS_PENDING,0);
                if(r.update(target,meta,null,null)!=1)throw new IOException();
                a.handler.post(()->a.notice("Pictures/HaruomiOS に保存しました"));
            }catch(Exception denied){
                if(target!=null)try{r.delete(target,null,null);}catch(RuntimeException ignored){}
                a.handler.post(()->a.notice("端末に保存できませんでした"));
            }
        });
    }
}
