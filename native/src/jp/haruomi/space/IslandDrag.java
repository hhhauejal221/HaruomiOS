package jp.haruomi.space;

import android.content.SharedPreferences;
import android.view.*;

/** Header drags move just the capsule. Taps, the close button and transport buttons retain their actions. */
final class IslandDrag implements View.OnTouchListener {
    private final HaruIsland pill;
    private final MainActivity home;
    private final ExternalBar overlay;
    private final SharedPreferences prefs;
    private final int slop,edge;
    private boolean dragging,wide,tracking;
    private int x,y,fromX,fromY;
    private float downX,downY;
    private IslandPlacement dragBounds;

    IslandDrag(HaruIsland view,MainActivity a,ExternalBar host){
        pill=view;home=a;overlay=host;
        prefs=view.getContext().getSharedPreferences("haruomi",0);
        slop=ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        edge=Math.round(4*view.getResources().getDisplayMetrics().density);
        view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->sync());
    }
    private IslandPlacement area(){
        int w,h;
        if(home!=null){
            View root=home.root;
            w=root.getWidth()-root.getPaddingLeft()-root.getPaddingRight();
            h=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom()-home.handleSpace();
        }else{
            BarPlacement room=overlay.placement();w=room.width;
            h=room.height-room.bottom(GestureBar.savedLift(prefs,wide))-room.handleHeight;
        }
        return new IslandPlacement(w,h,pill.getWidth(),pill.getHeight(),edge);
    }
    void sync(){
        if(pill.getVisibility()!=View.VISIBLE||!pill.isAttachedToWindow()||pill.getWidth()==0)return;
        boolean next=GestureBar.landscape(pill.getContext());
        if(next!=wide){tracking=dragging=false;wide=next;}
        if(!dragging){
            x=prefs.getInt(IslandPlacement.xKey(wide),IslandPlacement.CENTER);
            y=prefs.getInt(IslandPlacement.yKey(wide),0);
        }
        place(area());
    }
    private void place(IslandPlacement room){
        int left=room.left(x),top=room.top(y);
        if(home!=null){
            pill.setTranslationX(home.root.getPaddingLeft()+left-pill.getLeft());
            pill.setTranslationY(home.root.getPaddingTop()+top-pill.getTop());
            if(!dragging)home.islandSpace(true);
        }else overlay.moveIsland(pill,left,top);
    }
    void cancel(){tracking=dragging=false;dragBounds=null;}
    void reset(){
        cancel();wide=GestureBar.landscape(pill.getContext());
        prefs.edit().remove(IslandPlacement.xKey(wide)).remove(IslandPlacement.yKey(wide)).apply();
        sync();
    }
    @Override public boolean onTouch(View header,MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            sync();tracking=true;dragBounds=area();
            downX=e.getRawX();downY=e.getRawY();fromX=dragBounds.left(x);fromY=dragBounds.top(y);
            return false;
        }
        if(!tracking)return false;
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
            boolean moved=dragging;cancel();sync();return moved;
        }
        float dx=e.getRawX()-downX,dy=e.getRawY()-downY;
        if(!dragging&&action==MotionEvent.ACTION_MOVE&&dx*dx+dy*dy>slop*slop){
            dragging=true;
            MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
            header.onTouchEvent(cancel);cancel.recycle();
        }
        if(dragging&&(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)){
            x=dragBounds.xAt(fromX+dx);y=dragBounds.yAt(fromY+dy);place(dragBounds);
            if(action==MotionEvent.ACTION_UP){
                prefs.edit().putInt(IslandPlacement.xKey(wide),x).putInt(IslandPlacement.yKey(wide),y).apply();
                cancel();sync();pill.moved();
            }
            return true;
        }
        if(action==MotionEvent.ACTION_UP)cancel();
        return false;
    }
}
