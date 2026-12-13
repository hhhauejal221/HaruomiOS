package jp.haruomi.space;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static jp.haruomi.space.MainActivity.*;
import static jp.haruomi.space.BarPlacement.*;

/** An in-place editor. Dragging never changes the live bar until the user saves. */
final class BarEditor extends FrameLayout {
    private final MainActivity a;
    private final LinearLayout controls;
    private final TextView orientation,across,rise;
    private final SeekBar horizontal,vertical;
    private final int[] x=new int[2],lift=new int[2];
    private final boolean[] changed=new boolean[2];
    private int index;
    private BarPlacement area;
    final Guide guide;

    BarEditor(MainActivity activity){
        super(activity);a=activity;
        setBackgroundColor(0xff101011);setClickable(true);
        setAccessibilityPaneTitle("下のバーの位置");
        for(int n=0;n<2;n++){
            x[n]=clamp(GestureBar.savedX(a.sp,n==1),0,RANGE);
            lift[n]=GestureBar.savedLift(a.sp,n==1);
        }
        guide=new Guide();
        addView(guide,new LayoutParams(MATCH,MATCH));
        controls=a.box(false);
        controls.setPadding(a.dp(14),a.dp(10),a.dp(14),a.dp(14));
        GradientDrawable glass=a.shape(0xff1b1b1e,26);
        glass.setStroke(Math.max(1,a.dp(.8f)),0x22ffffff);
        controls.setBackground(glass);controls.setClipToOutline(true);
        addView(controls,new LayoutParams(MATCH,WRAP,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        ScrollView scroll=new ScrollView(a);
        controls.addView(scroll,new LinearLayout.LayoutParams(MATCH,WRAP,1));
        LinearLayout body=a.box(false);
        body.setPadding(a.dp(4),a.dp(4),a.dp(4),a.dp(2));
        scroll.addView(body,new ScrollView.LayoutParams(MATCH,WRAP));
        LinearLayout heading=a.box(true);
        TextView title=a.txt("下のバーの位置",21,WHITE);title.setTypeface(Typeface.DEFAULT_BOLD);
        heading.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        orientation=a.txt("",13,WHITE);orientation.setBackground(a.shape(0xff343438,16));
        orientation.setPadding(a.dp(11),a.dp(5),a.dp(11),a.dp(5));heading.addView(orientation);
        body.addView(heading,MATCH,WRAP);
        body.addView(a.txt("白いバーをドラッグして調整。縦向きと横向きで別々の位置を保存できます。",14,MID),MATCH,WRAP);
        across=a.txt("",14,WHITE);rise=a.txt("",14,WHITE);
        horizontal=a.slider(0,n->change(n,lift[index]));
        horizontal.setMax(RANGE);
        vertical=a.slider(0,n->change(x[index],n+area.minLift));
        addSlider(body,across,horizontal,"左右の位置");
        addSlider(body,rise,vertical,"高さ");
        body.addView(a.row(a.button("左",()->change(0,lift[index])),
                a.button("中央",()->change(CENTER,lift[index])),
                a.button("右",()->change(RANGE,lift[index]))),MATCH,WRAP);
        TextView reset=a.txt("この向きを初期位置に戻す",14,MID);
        reset.setGravity(Gravity.CENTER);reset.setMinHeight(a.dp(48));reset.setFocusable(true);
        reset.setOnClickListener(v->{a.tap();change(CENTER,0);});body.addView(reset,MATCH,WRAP);
        controls.addView(a.row(a.button("キャンセル",a::closeBarEditor),a.action("保存",WHITE,this::save)),MATCH,WRAP);
    }
    private void addSlider(LinearLayout body,TextView label,SeekBar bar,String description){
        LinearLayout row=a.box(true);row.addView(label,a.dp(103),WRAP);
        bar.setContentDescription(description);bar.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        bar.setProgressTintList(ColorStateList.valueOf(RED));bar.setThumbTintList(ColorStateList.valueOf(WHITE));
        row.addView(bar,new LinearLayout.LayoutParams(0,a.dp(48),1));body.addView(row,MATCH,WRAP);
    }
    @Override protected void onMeasure(int ws,int hs){
        int width=MeasureSpec.getSize(ws),height=MeasureSpec.getSize(hs);
        BarPlacement next=a.barArea(width,height);
        int mode=GestureBar.landscape(a)?1:0;
        if(area==null||mode!=index||width!=area.width||height!=area.height||
                next.standard!=area.standard||next.minLift!=area.minLift||next.maxLift!=area.maxLift){
            index=mode;area=next;
            orientation.setText(index==1?"横向き":"縦向き");
            vertical.setMax(area.maxLift-area.minLift);
            vertical.setEnabled(vertical.getMax()>0);
            horizontal.setEnabled(area.width>area.handleWidth);
            LayoutParams lp=(LayoutParams)controls.getLayoutParams();
            lp.width=Math.max(1,Math.min(a.dp(472),width-a.dp(24)));
            lp.bottomMargin=Math.max(0,Math.min(height-a.dp(118),area.bottom(area.maxLift)+a.dp(72)));
            refresh();
        }
        LayoutParams lp=(LayoutParams)controls.getLayoutParams();
        lp.topMargin=a.dp(10);
        super.onMeasure(ws,hs);
        lp.topMargin=Math.max(lp.topMargin,(height-lp.bottomMargin-controls.getMeasuredHeight())/2);
    }
    private void change(int fraction,int dp){
        x[index]=clamp(fraction,0,RANGE);lift[index]=area.limit(dp);changed[index]=true;
        refresh();
    }
    private void refresh(){
        int level=area.limit(lift[index]),pos=x[index];
        horizontal.setProgress(pos);vertical.setProgress(level-area.minLift);
        across.setText("左右   "+(pos==CENTER?"中央":Math.round(pos/10f)+"%"));
        rise.setText("高さ   "+(level==0?"標準":(level>0?"+":"")+level+" dp"));
        guide.invalidate();
    }
    void save(){
        SharedPreferences.Editor write=a.sp.edit();
        for(int n=0;n<2;n++)if(changed[n]){
            write.putInt(xKey(n==1),x[n]).putInt(liftKey(n==1),lift[n]);
        }
        write.apply();a.closeBarEditor();a.notice("バーの位置を保存しました");
    }
    final class Guide extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean dragging;
        private float dx,dy;
        Guide(){super(BarEditor.this.a);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        private void pill(Canvas c,float cx,float cy,int w,int h,int color){
            float hw=a.dp(w)*.5f,hh=a.dp(h)*.5f;p.setColor(color);
            c.drawRoundRect(cx-hw,cy-hh,cx+hw,cy+hh,hh,hh,p);
        }
        @Override protected void onDraw(Canvas c){
            float cx=area.centerX(x[index]),cy=area.centerY(lift[index]);
            float left=area.centerX(0),right=area.centerX(RANGE);
            float top=area.centerY(area.maxLift),low=area.centerY(area.minLift);
            float mid=getWidth()*.5f;
            p.setColor(0x0dffffff);
            c.drawRoundRect(a.dp(10),top-a.dp(28),getWidth()-a.dp(10),low+a.dp(28),a.dp(22),a.dp(22),p);
            p.setColor(0x35ffffff);
            int step=Math.max(1,a.dp(20));
            for(float px=mid;px<=right;px+=step){
                for(float py=low;py>=top;py-=step){
                    c.drawCircle(px,py,a.dp(1),p);
                    if(px>mid)c.drawCircle(getWidth()-px,py,a.dp(1),p);
                }
            }
            p.setStrokeWidth(Math.max(1,a.dp(1)));
            p.setColor(x[index]==CENTER?RED:0x55ffffff);
            c.drawLine(mid,top-a.dp(14),mid,low+a.dp(14),p);
            p.setColor(0x45ffffff);c.drawLine(left,cy,right,cy,p);
            pill(c,cx,cy,142,44,dragging?RED:0xff39393d);
            pill(c,cx,cy,110,4,WHITE);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            float px=e.getX(),py=e.getY();
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(py<area.centerY(area.maxLift)-a.dp(32)||py>area.centerY(area.minLift)+a.dp(32))return false;
                    float cx=area.centerX(x[index]),cy=area.centerY(lift[index]);
                    boolean hit=Math.abs(px-cx)<=a.dp(76)&&Math.abs(py-cy)<=a.dp(28);
                    dx=hit?cx-px:0;dy=hit?cy-py:0;dragging=true;
                    if(!hit)move(px,py);
                    invalidate();return true;
                case MotionEvent.ACTION_MOVE:
                    if(dragging)move(px,py);return true;
                case MotionEvent.ACTION_UP:
                    if(dragging)move(px,py);
                    dragging=false;invalidate();return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging=false;invalidate();return true;
            }
            return true;
        }
        private void move(float px,float py){
            float pos=px+dx;
            int next=Math.abs(pos-getWidth()*.5f)<=a.dp(6)?CENTER:area.xAt(pos);
            change(next,area.liftAt(py+dy));
        }
    }
}
