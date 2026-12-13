package jp.haruomi.space;

public final class ControlCheck {
    static void expect(boolean valid,String label){if(!valid)throw new AssertionError(label);}
    public static void main(String[] args){
        int total=0;
        for(float u:new float[]{1,1.3f,2,2.75f,3,4}){
            for(int dp=256;dp<=1600;dp++){
                int available=Math.round(dp*u);
                int w=ControlGeometry.width(available,u);
                expect(w<=available,"sheet fits");
                for(int count:new int[]{4,6}){
                    ControlGeometry g=new ControlGeometry(w,count,u);
                    expect(g.wide==(dp>=618),"column threshold");
                    for(int i=0;i<count;i++){
                        expect(g.left[i]>=0&&g.top[i]>=0&&g.right[i]<=w&&g.bottom[i]<=g.height,"row fits");
                        expect(g.bottom[i]-g.top[i]>=58*u,"touch target height");
                        for(int j=0;j<i;j++)expect(g.top[i]>=g.bottom[j]||g.left[i]>=g.right[j],"row overlap");
                    }
                    int slider=(g.right[0]-g.left[0])/2;
                    float a=23*u,b=slider-23*u;
                    expect(b>a,"positive travel");
                    for(int max:new int[]{0,1,15,100}){
                        float last=a;
                        for(int value=0;value<=max;value++){
                            float x=ControlGeometry.thumb(a,b,value,max,false);
                            float mirror=ControlGeometry.thumb(a,b,value,max,true);
                            expect(x>=last&&x<=b+.001f&&Math.abs(x+mirror-a-b)<.001f,"slider follows progress");
                            last=x;
                        }
                        if(max>0)expect(Math.abs(last-b)<.001f,"reaches maximum");
                    }
                    total++;
                }
            }
        }
        System.out.println("PASS: "+total+" control panel layouts, slider limits and RTL alignment");
    }
}
