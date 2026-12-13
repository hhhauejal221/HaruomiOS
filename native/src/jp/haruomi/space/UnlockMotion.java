package jp.haruomi.space;

/** Distances are pixels. The threshold is unchanged, speed only changes the exit duration. */
final class UnlockMotion {
    private UnlockMotion(){}
    static boolean accepts(float dx,float up,float height,float density){
        return up>Math.min(height*.12f,64f*density)&&up>Math.abs(dx);
    }
    static float travel(float height,float density){return Math.min(.22f*height,174f*density);}
    static float lift(float up,float travel){
        // Nearly 1:1 near the finger, progressively less motion on long pulls.
        if(up<=0||travel<=0)return 0;
        float distance=.85f*up;
        return travel*(distance/(travel+distance));
    }
    static long finishMs(float lift,float travel,float speedDp){
        float fraction=travel<=0?0f:Math.max(0,Math.min(1,lift/travel));
        return Math.round(156-48*fraction-30*Math.min(1,Math.max(0,speedDp)/1700f));
    }
}
