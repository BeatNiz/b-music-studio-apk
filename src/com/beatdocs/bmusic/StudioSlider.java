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
        paint.setColor(fill);c.drawLine(left,y,x,y,paint);
        if(isPressed()||isFocused()){paint.setColor(dark?0xff926e38:0xffe0cba5);c.drawCircle(x,y,12*unit,paint);}
        paint.setColor(dark?Skin.HERO:skin.surface);c.drawCircle(x,y,8*unit,paint);
        paint.setColor(isEnabled()?fill:0xff928d83);c.drawCircle(x,y,6*unit,paint);
    }
}
