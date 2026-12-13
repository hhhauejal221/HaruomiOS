package jp.haruomi.space;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import android.view.animation.PathInterpolator;

/** Animate real views without screenshots, retaining only one outgoing page. */
final class PageMotion {
    private final MainActivity a;
    private final PathInterpolator ease=new PathInterpolator(.21f,.78f,.22f,1f);
    private View outgoing;
    PageMotion(MainActivity owner){a=owner;}
    static boolean enabled(android.content.Context context){
        return ValueAnimator.areAnimatorsEnabled()&&context.getSharedPreferences("haruomi",0).getBoolean("motion",true);
    }
    void cancel(){
        if(outgoing!=null){
            View old=outgoing;outgoing=null;
            old.animate().cancel();a.root.getOverlay().remove(old);
        }
        a.home.animate().cancel();a.home.setAlpha(1);a.home.setScaleX(1);a.home.setScaleY(1);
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
