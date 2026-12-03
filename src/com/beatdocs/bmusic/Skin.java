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
        PAPER=0xfffffcf6, BACK=0xfff0efeb, LINE=0xffdcd7cf, SOFT=0xfff1efea,
        HERO=0xff26282a, HERO_2=0xff38383c, PALE=0xffd8d3ca, GOLD=0xffefc47c;
    static final int[] SLEEVES={R.drawable.sleeve_0,R.drawable.sleeve_1,R.drawable.sleeve_2,R.drawable.sleeve_3,R.drawable.sleeve_4};
    static final int[] THUMBS={R.drawable.thumb_0,R.drawable.thumb_1,R.drawable.thumb_2,R.drawable.thumb_3,R.drawable.thumb_4};
    final Studio ui;
    final boolean dark;
    final int text,muted,accent,surface,player,background,line,soft,selected,pressed;
    final Context context;

    Skin(Studio ui,boolean dark){
        this.ui=ui;this.dark=dark;
        text=dark?0xfff7f3ec:INK; muted=dark?0xffc7c2ba:MUTED;
        accent=dark?0xfff0c576:OCHRE; surface=dark?0xff25282a:PAPER;
        player=dark?0xff2e3335:0xfff1e5d0;
        background=dark?0xff1c1d20:BACK; line=dark?0xff514d47:LINE;
        soft=dark?0xff313538:SOFT; selected=dark?0xff483c2d:0xfff5e6c9;
        pressed=dark?0xff5c503d:0xffe6d3ae;
        context=new ContextThemeWrapper(ui,dark?R.style.StudioNight:R.style.StudioTheme);
    }
    GradientDrawable playerPanel(){
        GradientDrawable panel=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{player,dark?0xff26292c:surface,dark?0xff292a2c:0xfff4efe7});
        panel.setCornerRadius(ui.dp(16));panel.setStroke(ui.dp(1),line);return panel;
    }
    void roundArt(ImageView art,int radius){
        art.setBackground(shape(surface,0,radius));art.setClipToOutline(true);
    }
    void tab(Button tab,boolean active){
        tab.setSelected(active);
        button(tab,active?selected:0,active?line:0,active?accent:muted,14);
        tab.setTypeface(Typeface.create(active?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
    }
    void actionIconWhenWide(Button button,int icon){
        android.graphics.drawable.Drawable glyph=ui.getDrawable(icon).mutate();
        glyph.setTint(ui.skin.accent);glyph.setBounds(0,0,ui.dp(20),ui.dp(20));
        button.addOnLayoutChangeListener((v,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom)->{
            boolean room=right-left>=ui.dp(Math.round(175*Math.max(1f,ui.getResources().getConfiguration().fontScale)));
            if((button.getCompoundDrawables()[0]!=null)==room)return;
            button.setCompoundDrawables(room?glyph:null,null,null,null);
            button.setGravity(room?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.CENTER);
            int pad=ui.dp(room?12:6);button.setPadding(pad,ui.dp(3),pad,ui.dp(3));button.setCompoundDrawablePadding(ui.dp(8));
        });
    }
    void numeric(TextView v){v.setFontFeatureSettings("tnum");}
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
        b.setTransformationMethod(null);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setTextSize(15);
    }
    void icon(TextView v,int resource){
        icon(v,resource,false);
    }
    void icon(TextView v,int resource,boolean right){
        Drawable glyph=ui.getResources().getDrawable(resource).mutate();
        int tint=resource==R.drawable.ic_saved?accent:v.getCurrentTextColor();
        glyph.setColorFilter(tint,PorterDuff.Mode.SRC_IN);
        v.setCompoundDrawablesWithIntrinsicBounds(right?null:glyph,null,right?glyph:null,null);
        v.setCompoundDrawablePadding(ui.dp(7));
    }
    StudioDialog.Builder dialog(){return new StudioDialog.Builder(this);}
}
