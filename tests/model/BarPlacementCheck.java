package jp.haruomi.space;

public final class BarPlacementCheck {
    private static void expect(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        expect(!BarPlacement.xKey(true).equals(BarPlacement.xKey(false)));
        expect(!BarPlacement.liftKey(true).equals(BarPlacement.liftKey(false)));
        int count=0;
        for(int[] size:new int[][]{{1280,800},{800,1280},{900,600},{600,900},{390,844},{320,500},{540,320},{212,480}}){
            for(float d:new float[]{1,1.25f,1.5f,2,2.625f,3.5f}){
                int w=Math.round(size[0]*d),h=Math.round(size[1]*d);
                for(int edge:new int[]{0,12,28,48,72,96}){
                    int system=Math.round(edge*d);
                    BarPlacement local=new BarPlacement(w,h,d,system,false);
                    BarPlacement other=new BarPlacement(w,h-system,d,0,true);
                    expect(local.bottom(0)==Math.max(system,Math.round(28*d)));
                    expect(other.bottom(0)==Math.round(16*d));
                    if(local.maxLift>=24)expect(local.bottom(24)==local.bottom(0)+Math.round(24*d));
                    expect(Math.abs(local.centerX(500)-w*.5f)<=.5f);
                    expect(local.left(-1)==0&&local.left(1001)+local.handleWidth==w);
                    expect(local.bottom(-500)>=system&&other.bottom(-500)>=0);
                    expect(local.centerY(500)>=local.handleHeight/2f);
                    expect(local.liftAt(0)==local.maxLift&&local.liftAt(h)==local.minLift);
                    for(int lift=-16;lift<=180;lift++){
                        expect(local.liftAt(local.centerY(lift))==local.limit(lift));
                        expect(other.liftAt(other.centerY(lift))==other.limit(lift));
                    }
                    int extWidth=Math.round(182*d),center=(extWidth-Math.round(44*d)-Math.round(6*d))/2;
                    for(int x=0;x<=1000;x+=5){
                        int left=other.overlayLeft(x,extWidth,center);
                        expect(left>=0&&left+extWidth<=w);
                        expect(Math.abs(local.centerX(x)-local.centerX(local.xAt(local.centerX(x))))<=1);
                        if(x==500&&w>=Math.round(236*d))expect(Math.abs(left+center-w*.5f)<=1);
                        if(x>0)expect(local.left(x)>=local.left(x-5));
                        count++;
                    }
                }
            }
        }
        System.out.println("PASS: bar travel, drag conversion, system edges, external button and "+count+" positions");
    }
}
