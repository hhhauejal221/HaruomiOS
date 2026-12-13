package jp.haruomi.space;

import java.util.*;

public final class HomeModelCheck {
    private static void expect(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        ArrayList<String> old=new ArrayList<>(Arrays.asList(HomeSlots.DEFAULTS));
        old.set(5,"@music");old.set(10,"@browser");
        HomeSlots s=new HomeSlots(old);
        expect(s.cells()==8&&s.size()==12);
        for(int i=0;i<12;i++)expect(old.get(i).equals(s.get(i)));
        for(int i=8;i<120;i++){
            int slot=s.add("@extra"+i);
            expect(slot==HomeSlots.slotForCell(i)&&i==HomeSlots.cellForSlot(slot));
            expect(s.pages()==1+i/8);
            expect(s.add("@extra"+i)==slot);
            expect("@browser".equals(s.get(10)));
        }
        expect(s.add("@browser")==10);
        s.place(10,"@extra30");
        expect("@browser".equals(s.get(HomeSlots.slotForCell(30))));
        expect("@extra30".equals(s.get(10)));
        s.remove(5);expect(s.add("@replacement")==5);
        s.remove(11);expect(s.add("@new")!=11);
        s.place(11,"@new");expect(s.cells()==120);
        ArrayList<String> copy=new ArrayList<>();
        for(int i=0;i<s.size();i++)copy.add(s.get(i));
        HomeSlots restored=new HomeSlots(copy);
        for(int i=0;i<copy.size();i++)expect(restored.get(i).equals(copy.get(i)));
        expect(restored.pages()==15);
        for(int i=119;i>=8;i--){
            restored.remove(HomeSlots.slotForCell(i));
            expect(restored.pages()==(i+7)/8);
        }
        expect(restored.pages()==1&&restored.add("@ninth")==HomeSlots.DOCK_END&&restored.pages()==2);
        expect(restored.get(10).equals("@extra30")&&restored.get(11).equals("@new"));
        int n=0;
        for(int[] shape:new int[][]{{1440,900},{900,1440},{900,600},{600,900},{390,844},{360,740},{480,720},{1024,768},{640,360}}){
            for(float density:new float[]{1,1.5f,2,2.75f,3}){
                BarPlacement placement=new BarPlacement(Math.round(shape[0]*density),Math.round(shape[1]*density),density,Math.round(56*density),false);
                float highest=(placement.bottom(placement.maxLift)+placement.handleHeight)/density;
                for(float offset:new float[]{76,96,108,132,highest})for(boolean weather:new boolean[]{true,false}){
                    float w=shape[0]*density,h=(shape[1]-offset)*density;
                    boolean portrait=shape[0]<=shape[1]*1.1;
                    float ts=portrait?Math.min(w*.428f,h*.5f):Math.min(w*.32f,h*.464f);
                    float pw=portrait?Math.min(w*.408f,h*.46f):Math.min(w*.3f,h*.42f);
                    float fs=Math.min(density*23,Math.max(density*13,Math.min(w*.037f,h*.026f)));
                    float top=Math.max(Math.min(Math.max(h*.029f,18*density),31*density)*2.25f,h*.117f)
                        +Math.max(ts*.319f+2*fs,h*.011f+pw*.409f)+8*density;
                    if(weather&&portrait)top+=2.53f*Math.min(21*density,Math.min(fs*1.04f,ts/8.5f));
                    float dd=portrait?Math.min(Math.min(.138f*w,.077f*h),76*density):Math.min(Math.min(.065f*w,h*.087f),78*density);
                    float bottom=h-1.42f*dd;
                    HomeGrid g=new HomeGrid(portrait,density,w,h,top,bottom);
                    expect(HomeSlots.PAGE_SIZE==8&&g.columns==(portrait?4:8));
                    expect(g.icon>0);
                    for(int i=0;i<HomeSlots.PAGE_SIZE;i++){
                        expect(g.y(i)-g.icon/2>=top-0.1f);
                        expect(g.y(i)+g.icon/2+18*density<=bottom);
                        if(i>=g.columns)expect(Math.abs(g.y(i)-g.y(i-g.columns))>g.icon);
                    }
                    n++;
                }
            }
        }
        System.out.println("PASS: upgrade, add, move, swap, remove, restore, 120 apps, 8 per page and "+n+" grid configurations");
    }
}
