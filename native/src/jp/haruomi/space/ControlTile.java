package jp.haruomi.space;

import android.app.*;
import android.content.*;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.*;
import android.widget.Toast;

/** A user-added shortcut. The system can start it even after the launcher has left memory. */
public final class ControlTile extends TileService {
    private static void say(Context c,String s){Toast.makeText(c,s,Toast.LENGTH_LONG).show();}
    static void offer(Activity host){
        String manual="端末のクイック設定の編集から「HaruomiOS」を追加してください";
        if(Build.VERSION.SDK_INT>=33){
            try{
                host.getSystemService(StatusBarManager.class).requestAddTileService(
                    new ComponentName(host,ControlTile.class),"HaruomiOS",
                    Icon.createWithResource(host,ControlPanel.icon(host,"controls")),
                    host.getMainExecutor(),status->{
                        if(status==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED||
                           status==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                            say(host,"クイック設定の「HaruomiOS」から開けます");
                        else if(status!=StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED)say(host,manual);
                    });
                return;
            }catch(RuntimeException ignored){}
        }
        say(host,manual);
    }
    @Override public void onStartListening(){
        Tile tile=getQsTile();
        if(tile!=null){tile.setState(Tile.STATE_INACTIVE);tile.updateTile();}
    }
    @Override public void onClick(){
        if(isLocked())unlockAndRun(this::show);else show();
    }
    private void show(){
        try{
            Intent start=ControlActivity.intent(this);
            if(Build.VERSION.SDK_INT>=34)
                startActivityAndCollapse(PendingIntent.getActivity(this,1,start,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            else startActivityAndCollapse(start);
        }catch(RuntimeException denied){say(this,"ロックを解除してから開いてください");}
    }
}
