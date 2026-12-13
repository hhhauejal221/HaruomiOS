package jp.haruomi.space;

/** One row of eight in landscape, two rows of four in portrait. */
final class HomeGrid {
    final int columns;
    final float icon,step,firstY,markerY;
    HomeGrid(boolean portrait,float unit,float w,float h,float top,float dockTop){
        columns=portrait?4:8;
        int rows=HomeSlots.PAGE_SIZE/columns;
        float gap=Math.min(20*unit,h*.035f);
        float aboveDock=dockTop-gap;
        float available=Math.max(0,aboveDock-top);
        float pitch=available/rows;
        float labels=Math.min(26*unit,Math.max(19*unit,h*.031f));
        float ideal=portrait?Math.min(w*.15f,h*.081f):Math.min(w*.072f,h*.095f);
        icon=Math.max(0,Math.min(Math.min(ideal,86*unit),pitch-labels-4*unit));
        step=Math.min(pitch,icon+labels+Math.min(26*unit,h*.027f));
        firstY=aboveDock-labels-icon/2;
        markerY=dockTop-gap/2;
    }
    float y(int index){
        int row=(HomeSlots.PAGE_SIZE-1-index)/columns;
        return firstY-row*step;
    }
}
