package com.beatdocs.bmusic;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Personal typography shared by rehearsal, stage and the settings preview. */
final class LyricStyle {
    enum Option {
        TEXT_COLOR("Color de letra",0,colors()),
        ADVANCE_COLOR("Color del avance",0,colors()),
        SIZE("Tamaño",1,"Pequeño","Mediano","Grande","Extra grande"),
        FONT("Fuente",0,"Moderna","Clásica","Redondeada","Monoespaciada"),
        TRACKING("Espacio entre letras",1,"Estrecho","Normal","Amplio"),
        LEADING("Espacio entre líneas",1,"Compacto","Normal","Amplio"),
        ALIGN("Alineación",1,"Izquierda","Centro","Derecha"),
        FILL("Avance de la letra",1,"Por palabra","Relleno progresivo","Subrayado progresivo","Contorno progresivo","Relleno y subrayado"),
        EFFECT("Efecto de la frase actual",0,"Natural","Sombra","Resplandor");
        final String label;
        final int initial;
        final String[] choices;
        Option(String label,int initial,String... choices){
            this.label=label;this.initial=initial;this.choices=choices;
        }
        private static String[] colors(){return new String[]{"Del tema","Ámbar","Azul","Turquesa","Verde","Coral","Neutro"};}
        String key(){return "karaoke.style."+name();}
    }
    private final Studio ui;
    private final int[] values=new int[Option.values().length];
    private static final int[] sizes={24,32,40,48}, gaps={3,8,16};
    private static final String[] fonts={"sans-serif","serif","sans-serif-rounded","monospace"};
    private static final int[] gravity={Gravity.LEFT,Gravity.CENTER_HORIZONTAL,Gravity.RIGHT};
    LyricStyle(Studio ui){
        this.ui=ui;
        for(Option o:Option.values()){
            int fallback=o==Option.SIZE && ui.prefs.getBoolean("karaoke.large",false)?2:o.initial;
            int value=ui.prefs.getInt(o.key(),fallback);
            values[o.ordinal()]=value>=0 && value<o.choices.length?value:fallback;
        }
    }
    private int get(Option o){return values[o.ordinal()];}
    private static final int[] LIGHT={0xff855600,0xff21568a,0xff006567,0xff38602c,0xff9b4130,0xff34393b};
    private static final int[] DARK={0xffffc775,0xffa6d1ff,0xff84ddd6,0xffb1dc99,0xffffb29e,0xfff0f0ea};
    private int color(Option option,int themeColor){
        int choice=get(option);
        return choice==0?themeColor:(ui.skin.dark?DARK:LIGHT)[choice-1];
    }
    int advanceColor(){return color(Option.ADVANCE_COLOR,ui.skin.accent);}
    boolean progressive(){return get(Option.FILL)!=FillingLyric.WORD;}
    boolean compactPreview(){
        android.content.res.Configuration c=ui.getResources().getConfiguration();
        return c.screenHeightDp < 685 && Math.min(c.screenWidthDp,c.screenHeightDp) < 480;
    }
    void applyPreview(TextView line,boolean active){
        apply(line,active);
        if(compactPreview()){
            int size=get(Option.SIZE);
            line.setTextSize(active?18+size*2:14+size);
            line.setPadding(ui.dp(4),ui.dp(2),ui.dp(4),ui.dp(2));
        }
    }
    void apply(TextView line,boolean active){
        int size=sizes[get(Option.SIZE)],spacing=get(Option.LEADING),effect=get(Option.EFFECT);
        line.setTextColor(color(Option.TEXT_COLOR,active?ui.skin.text:ui.skin.muted));
        if(line instanceof FillingLyric){
            FillingLyric lyric=(FillingLyric)line;
            lyric.setAccent(advanceColor());lyric.setMode(get(Option.FILL));
        }
        line.setTextSize(active?size:Math.round(size*.72f));
        line.setTypeface(Typeface.create(fonts[get(Option.FONT)],active?Typeface.BOLD:Typeface.NORMAL));
        line.setLetterSpacing((get(Option.TRACKING)-1)*.045f);
        line.setLineSpacing(ui.dp(spacing*2),1f);
        line.setGravity(Gravity.CENTER_VERTICAL|gravity[get(Option.ALIGN)]);
        line.setPadding(ui.dp(12),ui.dp(gaps[spacing]),ui.dp(12),ui.dp(gaps[spacing]));
        if(!active || effect==0)line.setShadowLayer(0,0,0,0);
        else if(effect==1)line.setShadowLayer(ui.dp(2),0,ui.dp(2),ui.skin.dark?0xdd000000:0x88523626);
        else line.setShadowLayer(ui.dp(5),0,0,ui.skin.dark?0xddefa943:0x91896737);
    }
    void edit(Runnable changed){
        LyricStyle draft=new LyricStyle(ui);
        LinearLayout box=ui.box(1);ui.pad(box,12);
        FillingLyric sample=new FillingLyric(ui);sample.setText("Que mi voz llegue al cielo");sample.setTextColor(ui.skin.text);
        TextView following=ui.label("Y el eco vuelva a cantar",22,ui.skin.muted);
        box.addView(sample);box.addView(following);
        Button[] fields=new Button[values.length];
        android.animation.ValueAnimator sweep=android.animation.ValueAnimator.ofFloat(0,sample.length()*.65f);
        sweep.setDuration(2100);sweep.setInterpolator(new android.view.animation.LinearInterpolator());
        sweep.addUpdateListener(a->sample.fill((float)a.getAnimatedValue()));
        Runnable preview=()->{
            sweep.cancel();
            draft.apply(sample,true);draft.apply(following,false);
            if(draft.progressive()){
                sample.setText("Que mi voz llegue al cielo");
                if(android.animation.ValueAnimator.areAnimatorsEnabled())sweep.start();else sample.fill(10.5f);
            }else{
                sample.fill(0);
                android.text.SpannableString words=new android.text.SpannableString("Que mi voz llegue al cielo");
                words.setSpan(new android.text.style.ForegroundColorSpan(draft.advanceColor()),7,10,0);
                sample.setText(words);
            }
            for(Option o:Option.values())fields[o.ordinal()].setText(o.label+" · "+o.choices[draft.get(o)]);
        };
        for(Option o:Option.values()){
            fields[o.ordinal()]=ui.button(box,"",()->ui.skin.dialog().setTitle(o.label)
                .setSingleChoiceItems(o.choices,draft.get(o),(dialog,index)->{
                    dialog.dismiss();draft.values[o.ordinal()]=index;preview.run();
                }).show());
        }
        ui.button(box,"Restablecer estilo",()->{
            for(Option o:Option.values())draft.values[o.ordinal()]=o.initial;
            preview.run();
        });
        preview.run();
        StudioDialog settings=ui.skin.dialog().setTitle("Estilo de letra").setView(box).setNegativeButton("Cancelar",null)
            .setPositiveButton("Aplicar",(dialog,index)->{
                SharedPreferences.Editor prefs=ui.prefs.edit();
                for(Option o:Option.values()){
                    values[o.ordinal()]=draft.get(o);prefs.putInt(o.key(),get(o));
                }
                prefs.apply();changed.run();
            }).create();
        settings.setOnDismissListener(d->sweep.cancel());settings.show();
    }
}
