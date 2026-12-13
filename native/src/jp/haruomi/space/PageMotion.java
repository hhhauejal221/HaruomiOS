package jp.haruomi.space;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import android.view.animation.PathInterpolator;

/** Animate real views without screenshots, retaining only one outgoing page. */
final class PageMotion {
    private final MainActivity a;
    private final PathInterpolator ease=new PathInterpolator(.21f,.78f,.22f,1f);
    private View outgoing,returnIcon;
    private boolean returning;

    PageMotion(MainActivity owner){a=owner;}
    static boolean enabled(android.content.Context context){
        return ValueAnimator.areAnimatorsEnabled()&&context.getSharedPreferences("haruomi",0).getBoolean("motion",true);
    }
    void cancelReturn(){
        if(!returning)return;
        a.home.animate().cancel();
        clearReturn();
    }
    private void clearReturn(){
        returning=false;
        if(returnIcon!=null){
            returnIcon.animate().cancel();a.root.getOverlay().remove(returnIcon);returnIcon=null;
        }
        a.home.setScaleX(1);a.home.setScaleY(1);a.home.resetPivot();
    }
    // The system owns the closing Android task. Animate only our own surface
    // and the pinned icon. No screen capture or app content is needed.
    void returnHome(String key){
        cancel();
        HomeView home=a.home;
        if(!a.resumed||!enabled(a)||home.getVisibility()!=View.VISIBLE||!home.isLaidOut())return;
        returning=true;
        RectF icon=home.pinnedBounds(key);
        float cx=icon==null?home.getWidth()*.5f:icon.centerX();
        float cy=icon==null?home.getHeight()*.72f:icon.centerY();
        home.setPivotX(cx);home.setPivotY(cy);
        // Start a little larger than the viewport to avoid dark edges.
        home.setScaleX(1.056f);home.setScaleY(1.056f);
        home.animate().scaleX(1).scaleY(1).setDuration(365).setInterpolator(ease)
            .withEndAction(this::clearReturn).start();
        if(icon==null)return;
        android.graphics.drawable.Drawable art=a.pinnedIcon(key);
        if(art==null||art.getConstantState()==null)return;
        android.widget.ImageView tile=new android.widget.ImageView(a);
        tile.setImageDrawable(art.getConstantState().newDrawable(a.getResources()).mutate());
        tile.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
        tile.setBackgroundColor(MainActivity.WHITE);
        tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        final float radius=icon.width()*(a.flag("square",false)?.305f:.5f);
        tile.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),radius);}
        });
        tile.setClipToOutline(true);
        Rect bounds=new Rect();icon.round(bounds);bounds.offset(home.getLeft(),home.getTop());
        tile.layout(bounds.left,bounds.top,bounds.right,bounds.bottom);
        tile.setScaleX(1.62f);tile.setScaleY(1.62f);
        a.root.getOverlay().add(tile);returnIcon=tile;
        tile.animate().scaleX(1).scaleY(1).setDuration(310).setInterpolator(ease).start();
    }
    void cancel(){
        cancelReturn();
        if(outgoing!=null){
            View old=outgoing;outgoing=null;
            old.animate().cancel();a.root.getOverlay().remove(old);
        }
        a.home.animate().cancel();a.home.setAlpha(1);a.home.setScaleX(1);a.home.setScaleY(1);
    }
    void returnPage(View card){
        card.animate().cancel();
        card.setTranslationY(0);card.setAlpha(1);card.setScaleX(1);card.setScaleY(1);
        if(!enabled(a)||!a.resumed)return;
        card.setScaleX(1.034f);card.setScaleY(1.034f);
        card.animate().scaleX(1).scaleY(1).setDuration(300).setInterpolator(ease).start();
    }
    void enter(View card){
        if(!enabled(a)||!a.resumed)return;
        card.setAlpha(.15f);card.setTranslationY(a.dp(20));card.setScaleX(.973f);card.setScaleY(.973f);
        card.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setDuration(220).setInterpolator(ease).start();
    }
    void land(){
        if(!enabled(a)||!a.resumed||a.home.getVisibility()!=View.VISIBLE)return;
        a.home.animate().cancel();
        a.home.setScaleX(.964f);a.home.setScaleY(.964f);a.home.setAlpha(.78f);
        a.home.animate().scaleX(1).scaleY(1).alpha(1).setDuration(275).setInterpolator(ease).start();
    }
    void close(View card,String id){
        cancel();
        if(card==null)return;
        card.animate().cancel();
        if(!a.resumed||!enabled(a)||!card.isLaidOut()||!card.isAttachedToWindow()){
            a.root.removeView(card);return;
        }
        PointF anchor=a.home.anchorFor(id);
        float dx=anchor.x-card.getWidth()/2f,dy=anchor.y-card.getHeight()/2f;
        float radius=a.dp(30);
        card.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),radius);}
        });
        card.setClipToOutline(true);
        // A visual-only overlay cannot swallow the next tap or steal accessibility focus.
        a.root.getOverlay().add(card);outgoing=card;
        card.animate().scaleX(.48f).scaleY(.48f).alpha(0)
            .translationX(dx*.55f).translationY(dy*.55f).setInterpolator(ease).setDuration(245)
            .withEndAction(()->{if(outgoing==card){a.root.getOverlay().remove(card);outgoing=null;}}).start();
        land();
    }
}
