package jp.haruomi.space;

/** A single layout for canvas hit targets and real Android widget children. */
final class HomeGeometry {
    final boolean portrait,inline;
    final float height,bar,gap,icon,dock,top;
    final int left,right,start,end;
    HomeGeometry(int width,int fullHeight,float u,int handle,int island,boolean center){
        float w=width,h=fullHeight;
        portrait=w<=1.1f*h;
        height=h=Math.max(0,h-Math.max(h*.042f,Math.max(handle,10*u)));
        inline=island>0&&center&&w>=680*u;
        gap=inline?0:island;
        float status=Math.min(Math.max(h*.029f,18*u),31*u);
        bar=inline?Math.max(status,28*u):status+gap;
        top=Math.max((bar-gap)*2.25f+gap,h*.117f);
        icon=portrait?Math.min(Math.min(.138f*w,.077f*h),76*u):Math.min(Math.min(.065f*w,h*.087f),78*u);
        dock=h-icon*1.42f;
        left=Math.round(Math.max(w*.05f,(w-780*u)*.5f));right=width-left;
        start=Math.round(Math.max((bar-gap)*2.25f+gap,h*.09f));
        // Keep the app labels, page indicator and all eight shortcuts out of the widget bounds.
        int rows=portrait?2:1;
        float room=dock-Math.min(20*u,h*.035f)-rows*(Math.min(58*u,icon)+30*u)-12*u;
        end=Math.round(Math.min(room,start+Math.min(235*u,h*(portrait?.32f:.41f))));
    }
    boolean fits(){return right>left&&end>start;}
}
