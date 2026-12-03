package com.beatdocs.bmusic;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.SeekBar;

/** Keep the platform's touch, keyboard and accessibility handling on a full-height target. */
final class StudioSlider extends SeekBar {
    final boolean dark;
    final Skin skin;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final float unit;
    private int start,end,neutral=-1;
    void setNeutral(int progress){neutral=progress;invalidate();}
    private boolean loop;
    void setRange(int a,int b,boolean enabled){
        if(start==a && end==b && loop==enabled)return;
        start=a;end=b;loop=enabled;invalidate();
    }
    StudioSlider(Studio ui,boolean dark){
        super(ui.skin.context);skin=ui.skin;this.dark=dark;unit=ui.getResources().getDisplayMetrics().density;
        setPadding(ui.dp(14),0,ui.dp(14),0);setMinimumHeight(ui.dp(48));
    }
    protected synchronized void onDraw(Canvas c){
        float left=getPaddingLeft(),right=getWidth()-getPaddingRight(),y=getHeight()/2f;
        float x=left+(right-left)*getProgress()/Math.max(1,getMax());
        int fill=dark?Skin.GOLD:skin.accent;
        paint.setStrokeWidth(4*unit);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(dark||skin.dark?0xff686562:0xffc9c1b5);c.drawLine(left,y,right,y,paint);
        float origin=left;
        if(neutral>=0 && neutral<=getMax()){
            origin=left+(right-left)*neutral/Math.max(1,getMax());
            paint.setColor(skin.muted);paint.setStrokeWidth(2*unit);
            c.drawLine(origin,y-5*unit,origin,y+5*unit,paint);
            paint.setStrokeWidth(4*unit);
        }
        paint.setColor(fill);c.drawLine(origin,y,x,y,paint);
        if(end>start && (start>0 || end<getMax()) && getMax()>0){
            float a=left+(right-left)*(start/(float)getMax());
            float b=left+(right-left)*(Math.min(end,getMax())/(float)getMax());
            paint.setColor(fill);paint.setAlpha(loop?105:64);paint.setStrokeWidth(7*unit);c.drawLine(a,y,b,y,paint);
            paint.setAlpha(255);paint.setStrokeWidth(2*unit);
            c.drawLine(a,y-5*unit,a,y+3*unit,paint);c.drawLine(b,y-3*unit,b,y+5*unit,paint);
            paint.setTextSize(11*unit);paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.CENTER);
            c.drawText("A",a,y-8*unit,paint);c.drawText("B",b,y+15*unit,paint);
        }
        if(isPressed()||isFocused()){paint.setColor(dark?0xff926e38:0xffe0cba5);c.drawCircle(x,y,12*unit,paint);}
        paint.setColor(dark?Skin.HERO:skin.surface);c.drawCircle(x,y,8*unit,paint);
        paint.setColor(isEnabled()?fill:0xff928d83);c.drawCircle(x,y,6*unit,paint);
    }
}
