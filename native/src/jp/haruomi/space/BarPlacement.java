package jp.haruomi.space;

/** Coordinates relative to the usable window. X is a fraction of travel, lift is in dp. */
final class BarPlacement {
    static final int RANGE=1000, CENTER=RANGE/2;
    final int width, height, handleWidth, handleHeight, standard, minLift, maxLift;
    private final float density;
    private final int travel;

    BarPlacement(int w,int h,float scale,int systemEdge,boolean external){
        width=Math.max(0,w);height=Math.max(0,h);density=scale;
        handleWidth=Math.min(width,dp(224));
        handleHeight=dp(48);
        travel=width-handleWidth;
        // Overlay windows already fit system bars. The launcher draws edge-to-edge.
        int floor=external?0:Math.max(0,systemEdge);
        standard=Math.max(dp(external?16:28),floor);
        minLift=-Math.min(16,(int)((standard-floor)/density));
        int room=Math.max(0,(int)((height-standard-handleHeight)/density));
        // Keep enough space for home widgets, the dock and scrollable app content.
        maxLift=Math.max(0,Math.min(180,Math.min(room/3,room-320)));
    }
    static String xKey(boolean wide){return wide?"barXWide":"barXTall";}
    static String liftKey(boolean wide){return wide?"barLiftWide":"barLiftTall";}
    private int dp(float v){return Math.round(v*density);}
    static int clamp(int n,int lo,int hi){return Math.max(lo,Math.min(hi,n));}
    int limit(int lift){return clamp(lift,minLift,maxLift);}
    int left(int x){return Math.round(travel*(clamp(x,0,RANGE)/(float)RANGE));}
    int bottom(int lift){return standard+dp(limit(lift));}
    float centerX(int x){return left(x)+handleWidth*.5f;}
    float centerY(int lift){return height-bottom(lift)-handleHeight*.5f;}
    int xAt(float px){
        return travel==0?CENTER:clamp(Math.round((px-handleWidth*.5f)*RANGE/travel),0,RANGE);
    }
    int liftAt(float py){return limit(Math.round((centerY(0)-py)/density));}
    // The external control-center button sits to the right of the white line.
    int overlayLeft(int x,int windowWidth,int lineCenter){
        return clamp(Math.round(centerX(x))-lineCenter,0,Math.max(0,width-windowWidth));
    }
}
