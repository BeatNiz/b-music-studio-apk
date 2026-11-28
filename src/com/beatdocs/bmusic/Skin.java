package com.beatdocs.bmusic;

import android.content.res.ColorStateList;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Paint and touch states shared by the desk and by the studio dialogs. */
final class Skin {
    static final int INK=0xff262527, MUTED=0xff655f58, OCHRE=0xff79500e,
        PAPER=0xfffffcf6, BACK=0xfff2eee7, LINE=0xffd6cec1, SOFT=0xfff1ece3,
        HERO=0xff202125, HERO_2=0xff38383c, PALE=0xffd8d3ca, GOLD=0xfff6c366;
    static final int[] SLEEVES={R.drawable.sleeve_0,R.drawable.sleeve_1,R.drawable.sleeve_2,R.drawable.sleeve_3,R.drawable.sleeve_4};
    static final int[] THUMBS={R.drawable.thumb_0,R.drawable.thumb_1,R.drawable.thumb_2,R.drawable.thumb_3,R.drawable.thumb_4};
    final Studio ui;
    final boolean dark;
    final int text,muted,accent,surface,background,line,soft,selected,pressed;
    final Context context;

    Skin(Studio ui,boolean dark){
        this.ui=ui;this.dark=dark;
        text=dark?0xfff7f3ec:INK; muted=dark?0xffc7c2ba:MUTED;
        accent=dark?0xfff0c576:OCHRE; surface=dark?0xff26272b:PAPER;
        background=dark?0xff17181b:BACK; line=dark?0xff514d47:LINE;
        soft=dark?0xff333337:SOFT; selected=dark?0xff483c2d:0xfff5e6c9;
        pressed=dark?0xff5c503d:0xffe6d3ae;
        context=new ContextThemeWrapper(ui,dark?R.style.StudioNight:R.style.StudioTheme);
    }
    static int sleeve(Track t){return t==null||t.uri==null?0:1+(t.key.hashCode()&0x7fffffff)%4;}
    GradientDrawable shape(int fill,int stroke,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(ui.dp(radius));
        if(stroke!=0)g.setStroke(ui.dp(1),stroke);return g;
    }
    StateListDrawable states(int fill,int stroke,int pressed,int radius){
        StateListDrawable d=new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed},shape(pressed,accent,radius));
        d.addState(new int[]{android.R.attr.state_focused},shape(fill,0xffad762a,radius));
        d.addState(new int[0],shape(fill,stroke,radius));return d;
    }
    void button(Button b,int fill,int stroke,int text,int radius){
        int pressed=(fill==HERO_2||fill==INK)?0xff504a41:fill==GOLD?0xffe6ac42:this.pressed;
        b.setSoundEffectsEnabled(ui.settings.sounds());
        b.setBackgroundDrawable(states(fill,stroke,pressed,radius));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[0]},
            new int[]{dark&&fill!=GOLD?0xffb6b0a5:text==PAPER?PALE:0xff6e655b,text}));
        b.setMinWidth(ui.dp(48));b.setMinimumWidth(ui.dp(48));b.setMinHeight(ui.dp(48));b.setMinimumHeight(ui.dp(48));
        b.setPadding(ui.dp(13),ui.dp(4),ui.dp(13),ui.dp(4));b.setGravity(Gravity.CENTER);
        b.setTransformationMethod(null);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setTextSize(15);
    }
    void icon(TextView v,int resource){
        icon(v,resource,false);
    }
    void icon(TextView v,int resource,boolean right){
        Drawable glyph=ui.getResources().getDrawable(resource).mutate();
        int tint=resource==R.drawable.ic_saved?GOLD:v.getCurrentTextColor();
        glyph.setColorFilter(tint,PorterDuff.Mode.SRC_IN);
        v.setCompoundDrawablesWithIntrinsicBounds(right?null:glyph,null,right?glyph:null,null);
        v.setCompoundDrawablePadding(ui.dp(7));
    }
    StudioDialog.Builder dialog(){return new StudioDialog.Builder(this);}
}
