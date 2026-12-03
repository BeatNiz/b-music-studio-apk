package com.beatdocs.bmusic;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Responsive six-button transport shared by the player and both karaoke views. */
class MediaTransport extends LinearLayout {
    private final Studio ui;
    private final ImageButton[] buttons;
    final ImageButton previous,rewind,play,stop,forward,next;
    private int columns,cell;
    MediaTransport(Studio ui,String previousLabel,String nextLabel,Runnable previousAction,Runnable rewindAction,
                   Runnable playAction,Runnable stopAction,Runnable forwardAction,Runnable nextAction){
        super(ui);this.ui=ui;setOrientation(VERTICAL);setGravity(Gravity.CENTER_HORIZONTAL);
        for(int i=0;i<3;i++){LinearLayout row=ui.box(HORIZONTAL);row.setGravity(Gravity.CENTER);row.setBackground(ui.skin.shape(ui.skin.soft,ui.skin.line,24));addView(row,new LayoutParams(-2,-2));}
        previous=icon(ui,R.drawable.media_previous,previousLabel,false,previousAction);
        rewind=icon(ui,R.drawable.media_rewind,"Retroceder 10 segundos",false,rewindAction);
        play=icon(ui,R.drawable.media_play,"Reproducir",true,playAction);
        stop=icon(ui,R.drawable.media_stop,"Detener",false,stopAction);
        forward=icon(ui,R.drawable.media_forward,"Avanzar 10 segundos",false,forwardAction);
        next=icon(ui,R.drawable.media_next,nextLabel,false,nextAction);
        buttons=new ImageButton[]{previous,rewind,play,stop,forward,next};
        int inset=ui.dp(3);
        for(ImageButton b:buttons){
            boolean primary=b==play;
            b.setBackground(new android.graphics.drawable.InsetDrawable(
                ui.skin.states(primary?Skin.GOLD:0,0,ui.skin.pressed,20),inset));
        }
    }
    void playing(boolean active){
        describe(play,active?R.drawable.media_pause:R.drawable.media_play,active?"Pausar":"Reproducir");
    }
    static ImageButton icon(Studio ui,int resource,String label,boolean primary,Runnable action){
        ImageButton b=new ImageButton(ui.skin.context);
        int tint=primary?Skin.INK:ui.skin.text;
        b.setImageTintList(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[0]},
            new int[]{(tint&0xffffff)|0x60000000,tint}));
        b.setBackground(ui.skin.states(primary?Skin.GOLD:ui.skin.surface,primary?0:ui.skin.line,ui.skin.pressed,primary?22:12));
        b.setScaleType(ImageView.ScaleType.CENTER);b.setPadding(0,0,0,0);
        b.setSoundEffectsEnabled(ui.settings.sounds());b.setOnClickListener(v->action.run());
        describe(b,resource,label);return b;
    }
    static void describe(ImageButton b,int icon,String label){
        if(label.contentEquals(b.getContentDescription()==null?"":b.getContentDescription()))return;
        b.setImageResource(icon);b.setContentDescription(label);b.setTooltipText(label);
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w);
        int count=width>=ui.dp(48)*6?6:width>=ui.dp(48)*3?3:2;
        int size=Math.min(ui.dp(62),width/count);
        if(columns!=count || size!=cell){
            columns=count;cell=size;
            for(int i=0;i<getChildCount();i++)((LinearLayout)getChildAt(i)).removeAllViews();
            for(int i=0;i<buttons.length;i++){
                LinearLayout row=(LinearLayout)getChildAt(i/count);
                LayoutParams lp=new LayoutParams(Math.min(ui.dp(56),size),ui.dp(48));
                int gap=size-lp.width;lp.leftMargin=gap/2;lp.rightMargin=gap-lp.leftMargin;
                row.addView(buttons[i],lp);
            }
            for(int i=0;i<getChildCount();i++)getChildAt(i).setVisibility(i*count<buttons.length?VISIBLE:GONE);
        }
        super.onMeasure(w,h);
    }
}
