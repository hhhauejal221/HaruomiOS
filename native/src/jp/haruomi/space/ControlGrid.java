package jp.haruomi.space;

import android.content.Context;
import android.view.ViewGroup;

/** Rows retain their original touch targets and accessibility order on rotation. */
final class ControlGrid extends ViewGroup {
    private ControlGeometry geometry;
    ControlGrid(Context c){super(c);setClickable(true);}
    private int exact(int px){return MeasureSpec.makeMeasureSpec(Math.max(1,px),MeasureSpec.EXACTLY);}
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w);
        geometry=new ControlGeometry(width,getChildCount(),getResources().getDisplayMetrics().density);
        for(int i=0;i<getChildCount();i++){
            getChildAt(i).measure(exact(geometry.right[i]-geometry.left[i]),exact(geometry.bottom[i]-geometry.top[i]));
        }
        setMeasuredDimension(width,resolveSize(geometry.height,h));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        for(int i=0;i<getChildCount();i++)getChildAt(i).layout(
            geometry.left[i],geometry.top[i],geometry.right[i],geometry.bottom[i]);
    }
}
