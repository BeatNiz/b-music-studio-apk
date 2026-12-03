package com.beatdocs.bmusic;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Side lighting for the karaoke preview and singing screen. The reading area stays quiet. */
final class StageLights extends Drawable {
    private final boolean dark;
    private final Studio ui;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outline=new Path();
    private final LinearGradient[] beams=new LinearGradient[2];
    private final Path[] cones={new Path(),new Path()};
    private final RadialGradient[] lamps=new RadialGradient[2];
    private LinearGradient backdrop;
    private final float radius;
    private float balance=.5f;
    private ValueAnimator fade;

    StageLights(Studio ui){this.ui=ui;dark=ui.skin.dark;radius=ui.dp(16);}
    @Override protected void onBoundsChange(Rect b){
        int w=b.width(),h=b.height();if(w<=0 || h<=0)return;
        outline.reset();outline.addRoundRect(0,0,w,h,radius,radius,Path.Direction.CW);
        int[] colors=dark?new int[]{0xff273139,0xff181e21,0xff181c1c,0xff302c25}:
            new int[]{0xffdce3e4,0xfff7f6f1,0xfffaf7ef,0xffe9e2d3};
        backdrop=new LinearGradient(0,0,0,h,colors,new float[]{0,.32f,.73f,1},Shader.TileMode.CLAMP);
        for(int side=0;side<2;side++){
            float x=w*(side==0?.07f:.93f),sign=side==0?1:-1;
            int hue=side==0?(dark?0x0088adbc:0x007898a2):(dark?0x00edbc72:0x00c29253);
            cones[side].reset();cones[side].moveTo(x-sign*w*.008f,0);cones[side].lineTo(x+sign*w*.008f,0);
            cones[side].lineTo(x+sign*w*.46f,h*.78f);cones[side].lineTo(x+sign*w*.10f,h*.78f);cones[side].close();
            beams[side]=new LinearGradient(0,0,0,h*.78f,hue|0x70000000,hue,Shader.TileMode.CLAMP);
            lamps[side]=new RadialGradient(x,0,Math.max(1,Math.min(w*.42f,h*.55f)),new int[]{hue|0xa0000000,hue|0x42000000,hue},new float[]{0,.33f,1},Shader.TileMode.CLAMP);
        }
    }
    void phrase(int index,boolean moving){
        stop();if(!DisplayOption.LIGHTS.enabled(ui)){balance=.5f;invalidateSelf();return;}float target=(index&1)==0?.22f:.78f;
        if(!moving || !ValueAnimator.areAnimatorsEnabled()){balance=target;invalidateSelf();return;}
        fade=ValueAnimator.ofFloat(balance,target);fade.setDuration(380);
        fade.addUpdateListener(a->{balance=(float)a.getAnimatedValue();invalidateSelf();});fade.start();
    }
    void stop(){if(fade!=null){fade.cancel();fade=null;}}
    @Override public void draw(Canvas c){
        if(backdrop==null)return;
        Rect b=getBounds();int w=b.width(),h=b.height();
        c.save();c.translate(b.left,b.top);c.clipPath(outline);
        paint.setShader(backdrop);paint.setAlpha(255);c.drawRect(0,0,w,h,paint);
        for(int i=0;i<2;i++){
            float level=i==0?balance:1-balance;
            paint.setAlpha((int)(135+100*level));paint.setShader(lamps[i]);c.drawRect(0,0,w,h,paint);
            paint.setShader(beams[i]);c.drawPath(cones[i],paint);
        }
        paint.setShader(null);paint.setAlpha(255);c.restore();
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
