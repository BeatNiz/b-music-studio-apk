package com.beatdocs.bmusic;

import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Paint;
import android.text.TextPaint;
import android.graphics.RectF;
import android.text.Layout;
import android.widget.TextView;

/** Draw the sung part over the same shaped and wrapped glyphs as the base text. */
final class FillingLyric extends TextView {
    private final Path prefix=new Path(),glyph=new Path(),slice=new Path();
    private final RectF bounds=new RectF();
    private int accent;
    void setAccent(int color){if(color!=accent){accent=color;invalidate();}}
    // Values 0 and 1 preserve the saved switch from earlier versions.
    static final int WORD=0,FILL=1,UNDERLINE=2,OUTLINE=3,COMBINED=4;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int mode=FILL;
    private float progress;
    void setMode(int style){if(style!=mode){mode=style;invalidate();}}

    FillingLyric(Studio ui){super(ui);accent=ui.skin.accent;}
    void fill(float offset){
        if(progress!=offset){progress=offset;invalidate();}
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        Layout layout=getLayout();
        if(mode==WORD || progress<=0 || layout==null || length()==0)return;
        int end=Math.min((int)progress,length());
        float fraction=progress-end;
        layout.getSelectionPath(0,end,prefix);
        if(fraction>0 && end<length()){
            layout.getSelectionPath(end,end+1,glyph);
            glyph.computeBounds(bounds,true);
            float width=bounds.width()*fraction;
            if(layout.isRtlCharAt(end))bounds.left=bounds.right-width;
            else bounds.right=bounds.left+width;
            slice.reset();slice.addRect(bounds,Path.Direction.CW);
            glyph.op(slice,Path.Op.INTERSECT);prefix.op(glyph,Path.Op.UNION);
        }
        int save=canvas.save();
        canvas.translate(getCompoundPaddingLeft(),getBaseline()-layout.getLineBaseline(0));
        canvas.clipPath(prefix);
        if(mode!=UNDERLINE){
            TextPaint paint=layout.getPaint();
            int original=paint.getColor();
            Paint.Style style=paint.getStyle();
            float width=paint.getStrokeWidth();
            paint.setColor(accent);
            if(mode==OUTLINE){
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f,getTextSize()*.045f));
            }
            layout.draw(canvas);
            paint.setColor(original);paint.setStyle(style);paint.setStrokeWidth(width);
        }
        if(mode==UNDERLINE || mode==COMBINED){
            pen.setColor(accent);pen.setStrokeWidth(Math.max(1f,getTextSize()*.06f));
            int last=layout.getLineForOffset(end);
            for(int i=0;i<=last;i++){
                float y=Math.min(layout.getLineBottom(i)-pen.getStrokeWidth()/2,
                    layout.getLineBaseline(i)+getTextSize()*.12f);
                canvas.drawLine(layout.getLineLeft(i),y,layout.getLineRight(i),y,pen);
            }
        }
        canvas.restoreToCount(save);
    }
}
