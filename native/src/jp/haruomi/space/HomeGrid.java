package jp.haruomi.space;

/** Geometry in pixels. Keep the tab order stable when a small window only fits half a page. */
final class HomeGrid {
    final int columns,capacity;
    final float icon,step,firstY,markerY;
    HomeGrid(boolean portrait,float unit,float w,float h,float top,float dockTop){
        columns=portrait?4:8;
        int rows=portrait?4:2;
        float gap=Math.min(20*unit,h*.035f);
        float aboveDock=dockTop-gap;
        float available=Math.max(0,aboveDock-top);
        if(available/rows<64*unit)rows/=2;
        capacity=rows*columns;
        float pitch=available/rows;
        float labels=Math.min(26*unit,Math.max(19*unit,h*.031f));
        float ideal=portrait?Math.min(w*.15f,h*.081f):Math.min(w*.072f,h*.095f);
        icon=Math.max(0,Math.min(Math.min(ideal,86*unit),pitch-labels-4*unit));
        step=Math.min(pitch,icon+labels+Math.min(26*unit,h*.027f));
        firstY=aboveDock-labels-icon/2;
        markerY=dockTop-gap/2;
    }
    float y(int index){
        int group=index/8;
        int row=group*(8/columns)+(7-index%8)/columns;
        return firstY-row*step;
    }
}
