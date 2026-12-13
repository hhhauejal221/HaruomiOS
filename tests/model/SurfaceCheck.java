package jp.haruomi.space;

import java.util.*;

public final class SurfaceCheck {
    static void test(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static void light(){
        GlassMotion g=new GlassMotion();
        test(!g.frame(100,0),"rest");
        g.touch(.4f,-.6f,true);test(g.frame(116,.1f),"start");
        test(g.flow<0&&g.stretch()>0&&g.press>0,"drag to left");
        for(int i=2;i<8;i++)g.frame(100+i*16,.1f-.01f*i);
        test(g.flow>0&&g.stretch()<.07f,"reverse");
        g.touch(0,0,false);test(g.tilt(3,-2),"tilt");
        for(int i=8;i<100;i++)g.frame(100+i*16,.03f);
        test(!g.frame(2000,.03f)&&g.stretch()==0&&g.press==0&&g.x==1&&g.y==-1,"settled");
        test(!g.tilt(.999f,-.998f),"sensor noise");
        g.reset();test(!g.frame(9999,4)&&g.x==0&&g.y==0,"resume without jump");
    }
    private static void island(){
        test(!IslandPlacement.xKey(true).equals(IslandPlacement.xKey(false)),"rotate x");
        test(!IslandPlacement.yKey(true).equals(IslandPlacement.yKey(false)),"rotate y");
        for(int w:new int[]{140,360,640,900,1800,2880})for(int h:new int[]{100,320,600,1800}){
            for(int pill:new int[]{110,188,354}){
                int pw=Math.min(w,pill),ph=Math.min(98,h);
                IslandPlacement pos=new IslandPlacement(w,h,pw,ph,4);
                test(Math.abs(2*pos.left(IslandPlacement.CENTER)+pw-w)<=1,"center");
                for(int f=-400;f<=10400;f+=37){
                    int x=pos.left(f),y=pos.top(f);
                    test(x>=0&&x+pw<=w&&y>=0&&y+ph<=h,"edge");
                    test(pos.left(pos.xAt(x))==x&&pos.top(pos.yAt(y))==y,"round trip");
                }
            }
        }
    }
    private static void widgets(){
        WidgetStack stack=new WidgetStack(Arrays.asList("clock","clock","android:0","bad","android:12","android:01"),"clock");
        test(stack.entries.size()==2,"restore");
        stack.select("power");stack.next();test(stack.current.equals("clock"),"wrap");
        stack.select("power");stack.select("power");test(stack.entries.size()==3,"no duplicate");
        stack.remove("power");test(stack.current.equals("clock"),"fallback");
        stack.select("");test(stack.current.isEmpty()&&stack.entries.size()==2,"restore default");
        stack.select("android:12");stack.remove("clock");stack.remove("android:12");
        test(stack.entries.isEmpty()&&stack.current.isEmpty(),"last removal");
        for(int[] dims:new int[][]{{360,640,1},{640,360,1},{900,600,1},{1800,2880,2},{2880,1800,2},{1080,2340,3}}){
            for(int island:new int[]{0,56,93}){
                int w=dims[0],h=dims[1],u=dims[2];
                HomeGeometry g=new HomeGeometry(w,h,u,76*u,island*u,false);
                HomeGrid grid=new HomeGrid(g.portrait,u,w,g.height,g.end+8*u,g.dock);
                test(g.fits()&&g.start>=g.bar+14*u&&g.end<=g.dock,"widget fits");
                test(grid.y(0)-grid.icon/2>=g.end&&grid.icon>0,"icons clear");
                test(grid.markerY<g.dock&&g.dock<g.height,"dock clear");
            }
        }
    }
    public static void main(String[] args){
        light();island();widgets();
        System.out.println("Glass motion, island placement, widget persistence and grid checks passed");
    }
}
