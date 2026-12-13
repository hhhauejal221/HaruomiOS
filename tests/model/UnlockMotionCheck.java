package jp.haruomi.space;

public final class UnlockMotionCheck {
    private static void require(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
    }
    public static void main(String[] args){
        int cases=0;
        for(float density:new float[]{1,1.5f,2,2.25f,3,4})for(int height:new int[]{320,420,600,820,1000,1600}){
            float pixels=height*density;
            float t=Math.min(pixels*.12f,64*density);
            require(!UnlockMotion.accepts(0,t,pixels,density),"short drag");
            require(!UnlockMotion.accepts(0,-pixels,pixels,density),"downwards");
            require(!UnlockMotion.accepts(-t-2,t+1,pixels,density),"sideways");
            require(UnlockMotion.accepts(t/2,t+1,pixels,density),"upwards");
            float limit=UnlockMotion.travel(pixels,density),last=0;
            require(UnlockMotion.lift(-1,limit)==0,"no reverse pull");
            for(int i=0;i<=height;i++){
                float lift=UnlockMotion.lift(i*density,limit);
                require(lift>=last&&lift<limit,"monotonic and bounded");
                require(lift-last<=density,"bounded velocity");
                float base=lift*limit/(.85f*(limit-lift));
                require(Math.abs(UnlockMotion.lift(base,limit)-lift)<.001f,"no jump on re-grab");
                long slow=UnlockMotion.finishMs(lift,limit,0);
                long quick=UnlockMotion.finishMs(lift,limit,3200);
                require(quick<slow&&quick>=78&&slow<=156,"duration");
                last=lift;cases++;
            }
        }
        System.out.println("PASS: "+cases+" unlock distances, thresholds, speed and re-grab continuity");
    }
}
