package jp.haruomi.space;

/** Reflow the existing rows in a second column when both halves have room. */
final class ControlGeometry {
    static boolean split(int width,float u){return width>=Math.round(618*u);}
    static int width(int available,float u){
        return Math.min(available,Math.round((split(available,u)?660:396)*u));
    }
    final boolean wide;
    final int height;
    final int[] left,top,right,bottom;
    ControlGeometry(int width,int rows,float u){
        wide=split(width,u);
        left=new int[rows];top=new int[rows];right=new int[rows];bottom=new int[rows];
        int pad=Math.round(13*u),space=Math.round(8*u),half=width/2;
        int first=wide?rows/2:rows;
        int y=pad,max=0;
        for(int i=0;i<rows;i++){
            boolean second=i>=first;
            if(i==first)y=pad;
            int rowHeight=Math.round(u*(wide?76:i<2?70:64));
            left[i]=second?half+space:pad;
            right[i]=wide&&!second?half-space:width-pad;
            top[i]=y;bottom[i]=y+=rowHeight;
            max=Math.max(max,y);
        }
        height=max+pad;
    }
    static float thumb(float start,float end,int progress,int max,boolean rtl){
        float fraction=Math.min(1,Math.max(0,progress/(float)Math.max(1,max)));
        return start+(end-start)*(rtl?1-fraction:fraction);
    }
}
