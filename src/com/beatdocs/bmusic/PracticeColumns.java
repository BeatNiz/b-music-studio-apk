package com.beatdocs.bmusic;

import android.view.View;
import android.widget.LinearLayout;

/** Switch at the measured pane width, including when the library takes part of the window. */
class PracticeColumns extends LinearLayout {
    final LinearLayout left,right;
    private final Studio ui;
    private final int breakpoint,gap;
    private final float leftWeight;
    private final boolean equalHeight;
    private int mode=-1;
    PracticeColumns(Studio ui,int breakpoint,int gap,float leftWeight,boolean equalHeight){
        super(ui);this.ui=ui;this.breakpoint=breakpoint;this.gap=ui.dp(gap);this.leftWeight=leftWeight;this.equalHeight=equalHeight;
        left=ui.box(VERTICAL);right=ui.box(VERTICAL);addView(left);addView(right);setBaselineAligned(false);
    }
    boolean split(int width,float scale){return width>=ui.dp(Math.round(breakpoint*scale));}
    @Override protected void onMeasure(int w,int h){
        float scale=Math.max(1f,getResources().getConfiguration().fontScale);
        boolean split=split(View.MeasureSpec.getSize(w)-getPaddingLeft()-getPaddingRight(),scale);
        int next=split?1:0;
        if(mode!=next){
            mode=next;setOrientation(split?HORIZONTAL:VERTICAL);
            int height=equalHeight?LayoutParams.MATCH_PARENT:LayoutParams.WRAP_CONTENT;
            left.setLayoutParams(split?new LayoutParams(0,height,leftWeight):new LayoutParams(-1,-2,equalHeight?1:0));
            LayoutParams second=split?new LayoutParams(0,height,1-leftWeight):new LayoutParams(-1,-2,equalHeight?.8f:0);
            if(split)second.leftMargin=gap;else second.topMargin=gap;right.setLayoutParams(second);
        }
        super.onMeasure(w,h);
    }
}
