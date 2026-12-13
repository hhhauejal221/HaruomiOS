package jp.haruomi.space;

public final class HomePagingCheck {
    static void expect(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args){
        int cases=0;
        for(int w:new int[]{300,412,600,800,1280,1600}){
            for(int count:new int[]{1,2,3,10,17}){
                for(int i=0;i<count;i++){
                    float prev=-1;
                    for(int step=-100;step<=100;step++){
                        float delta=step*.01f*w;
                        float p=HomePaging.drag(i,delta,w,count);
                        expect(p>=prev&&p>-.06f&&p<count-1+.06f);
                        if(count==1)expect(p==0);
                        if(i>0&&i<count-1)expect(Math.abs(p-i-delta/w)<.00001);
                        prev=p;
                        for(int speed:new int[]{-2200,-150,0,200,2800}){
                            int next=HomePaging.release(i,delta,speed,w,count);
                            expect(next>=0&&next<count&&Math.abs(next-i)<=1);
                            long time=HomePaging.duration(next-p,speed);
                            expect(time>=105&&time<=295);
                            cases++;
                        }
                    }
                }
            }
            expect(HomePaging.release(1,25,90,w,3)==1);
            expect(HomePaging.release(1,25,880,w,3)==2);
            expect(HomePaging.release(1,-25,-880,w,3)==0);
            expect(HomePaging.release(1,w*.6f,-1000,w,3)==1);
            expect(HomePaging.release(1,-w*.6f,0,w,3)==0);
            expect(HomePaging.release(.83f,120,1200,w,3)==2);
            expect(HomePaging.release(.83f,-120,-1200,w,3)==0);
            expect(HomePaging.release(0,-120,-1200,w,3)==0);
            expect(HomePaging.release(2,120,1200,w,3)==2);
        }
        System.out.println("PASS: "+cases+" drag, slow release, fast flick, reversal and edge cases");
    }
}
