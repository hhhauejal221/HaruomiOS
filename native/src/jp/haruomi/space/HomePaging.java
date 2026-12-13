package jp.haruomi.space;

/** Unit-free page positions. Distances and velocities are positive toward the next page. */
final class HomePaging {
    private HomePaging(){}
    static int bound(int page,int count){return Math.max(0,Math.min(count-1,page));}

    static float drag(float origin,float distance,float width,int count){
        if(count<=1||width<=0)return 0;
        float pos=origin+Math.max(-1f,Math.min(1f,distance/width));
        float edge=Math.max(0f,Math.min(count-1f,pos));
        float extra=pos-edge;
        // Compress a drag beyond either end to less than 6% of a screen.
        return edge+extra*.18f/(1f+3f*Math.abs(extra));
    }
    static int release(float origin,float distanceDp,float speedDp,float widthDp,int count){
        int from=bound(Math.round(origin),count);
        if(count<=1||widthDp<=0)return 0;
        float pos=drag(origin,distanceDp,widthDp,count);
        boolean flick=Math.abs(speedDp)>=550&&Math.abs(distanceDp)>10;
        if(flick&&distanceDp*speedDp<0){
            // A reversal at the end of a drag should return to this page.
            return bound((int)(speedDp>0?Math.ceil(pos):Math.floor(pos)),count);
        }
        if(flick||Math.abs(distanceDp)>=Math.min(96f,widthDp*.22f))
            return bound(from+(distanceDp>0?1:-1),count);
        return bound(Math.round(pos),count);
    }
    static long duration(float remaining,float speedDp){
        float fraction=Math.min(1f,Math.abs(remaining));
        return Math.round(Math.max(105,110+185*Math.sqrt(fraction)-Math.min(75,Math.abs(speedDp)/30)));
    }
}
