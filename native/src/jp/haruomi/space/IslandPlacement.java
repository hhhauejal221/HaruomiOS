package jp.haruomi.space;

/** Fractions of available travel keep both ends reachable even when the song title changes width. */
final class IslandPlacement {
    static final int RANGE=10000,CENTER=RANGE/2;
    private final int left,top,travelX,travelY;
    IslandPlacement(int width,int height,int pillWidth,int pillHeight,int edge){
        int dx=Math.max(0,width-pillWidth),dy=Math.max(0,height-pillHeight);
        left=Math.min(edge*2,dx/2);top=Math.min(edge,dy/2);
        travelX=dx-2*left;travelY=dy-2*top;
    }
    static String xKey(boolean wide){return wide?"islandXWide":"islandXTall";}
    static String yKey(boolean wide){return wide?"islandYWide":"islandYTall";}
    private static int clamp(int n){return Math.max(0,Math.min(RANGE,n));}
    int left(int x){return left+Math.round(travelX*(clamp(x)/(float)RANGE));}
    int top(int y){return top+Math.round(travelY*(clamp(y)/(float)RANGE));}
    int xAt(float x){return travelX==0?CENTER:clamp(Math.round((x-left)*RANGE/travelX));}
    int yAt(float y){return travelY==0?0:clamp(Math.round((y-top)*RANGE/travelY));}
}
