package com.beatdocs.bmusic;

import android.graphics.Typeface;
import android.widget.*;

final class StudioSettings {
    static final String DARK="appearance.dark";
    private static final String KEEP_AWAKE="display.keepAwake", PLAY_ON_SELECT="library.playOnSelect";
    private static final String SOUNDS="interaction.nativeSounds";
    private final Studio ui;
    boolean sounds(){return ui.prefs.getBoolean(SOUNDS,true);}
    void applySounds(android.view.View view){
        view.setSoundEffectsEnabled(sounds());
        if(view instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)applySounds(group.getChildAt(i));
        }
    }

    StudioSettings(Studio ui){this.ui=ui;}
    boolean playOnSelect(){return ui.prefs.getBoolean(PLAY_ON_SELECT,true);}
    void applyDisplay(){ui.desk.root.setKeepScreenOn(ui.prefs.getBoolean(KEEP_AWAKE,false));}

    private void section(LinearLayout panel,String title){
        TextView label=ui.label(title,16,ui.skin.accent);
        label.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        label.setPadding(0,ui.dp(10),0,ui.dp(2));panel.addView(label);
    }
    private RadioButton theme(RadioGroup row,String label,int id){
        RadioButton b=new RadioButton(ui.skin.context);b.setId(id);b.setText(label);
        b.setButtonDrawable(R.drawable.choice_radio);b.setTextColor(ui.skin.text);b.setMinHeight(ui.dp(48));
        row.addView(b,new RadioGroup.LayoutParams(0,-2,1));return b;
    }
    private CheckBox option(LinearLayout panel,String label,boolean checked){
        CheckBox b=new CheckBox(ui.skin.context);b.setText(label);b.setChecked(checked);
        panel.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;
    }
    void show(){show(ui.prefs.getBoolean(KEEP_AWAKE,false),sounds(),playOnSelect(),0);}
    private void restoreTheme(){
        boolean saved=ui.prefs.getBoolean(DARK,false);
        if(ui.skin.dark!=saved){ui.changeTheme(saved);applyDisplay();}
    }
    private void show(boolean keepAwake,boolean soundEnabled,boolean playSelection,int scrollY){
        LinearLayout panel=ui.box(1);ui.pad(panel,16);
        section(panel,"Tema");
        RadioGroup themes=new RadioGroup(ui.skin.context);themes.setOrientation(LinearLayout.HORIZONTAL);
        panel.addView(themes);theme(themes,"Claro",R.id.theme_light);
        RadioButton dark=theme(themes,"Oscuro",R.id.theme_dark);
        themes.check(ui.skin.dark?R.id.theme_dark:R.id.theme_light);
        panel.addView(ui.label("El cambio se ve al instante. Guarda el tema que prefieras o cancela para volver al anterior.",14,ui.skin.muted));
        section(panel,"Pantalla");
        CheckBox awake=option(panel,"Mantener la pantalla encendida mientras uso la app",keepAwake);
        section(panel,"Sonido");
        CheckBox feedback=option(panel,"Sonidos de interacción",soundEnabled);
        panel.addView(ui.label("Usa el sonido táctil de Android al pulsar botones y listas.",14,ui.skin.muted));
        section(panel,"Biblioteca");
        CheckBox autoplay=option(panel,"Reproducir al seleccionar una canción",playSelection);
        ScrollView scroll=new ScrollView(ui.skin.context);scroll.addView(panel);
        Runnable save=()->{
            ui.prefs.edit().putBoolean(DARK,dark.isChecked()).putBoolean(KEEP_AWAKE,awake.isChecked())
                .putBoolean(PLAY_ON_SELECT,autoplay.isChecked()).putBoolean(SOUNDS,feedback.isChecked()).apply();
            applySounds(ui.desk.root);
            applyDisplay();
        };
        StudioDialog preview=ui.skin.dialog().lesson(Lesson.SETTINGS).setTitle("Ajustes").setView(scroll)
            .setNegativeButton("Cancelar",(d,i)->restoreTheme())
            .setPositiveButton("Guardar",(dialog,which)->save.run()).create();
        section(panel,"Tutorial");
        ui.button(panel,"Volver a empezar el tutorial",()->{
            save.run();
            preview.dismissWithoutAdvancingGuide();
            ui.tutorial.restart();
        });
        panel.addView(ui.label("Guarda estos ajustes y abre la guía desde el primer paso.",14,ui.skin.muted));
        preview.setOnCancelListener(d->restoreTheme());
        themes.setOnCheckedChangeListener((group,id)->{
            boolean useDark=id==R.id.theme_dark;
            if(useDark==ui.skin.dark)return;
            preview.dismissWithoutAdvancingGuide();
            ui.changeTheme(useDark);applyDisplay();
            show(awake.isChecked(),feedback.isChecked(),autoplay.isChecked(),scroll.getScrollY());
        });
        preview.show();
        if(scrollY>0)scroll.post(()->scroll.scrollTo(0,scrollY));
    }
}
