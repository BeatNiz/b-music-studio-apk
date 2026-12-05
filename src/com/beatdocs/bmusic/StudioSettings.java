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

    private RadioButton theme(RadioGroup row,String label,int id){
        RadioButton b=new RadioButton(ui.skin.context);b.setId(id);b.setText(label);
        b.setButtonDrawable(R.drawable.choice_radio);b.setTextColor(ui.skin.text);b.setMinHeight(ui.dp(48));
        row.addView(b,new RadioGroup.LayoutParams(0,-2,1));return b;
    }
    private CheckBox option(LinearLayout panel,String label,boolean checked){
        CheckBox b=new CheckBox(ui.skin.context);b.setText(label);b.setChecked(checked);b.setTextColor(ui.skin.text);b.setMinHeight(ui.dp(48));
        panel.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;
    }
    private void advanced(boolean[] draft,int[] scales){
        StudioPanel layout=new StudioPanel(ui);LinearLayout box=layout.left;
        CheckBox[] fields=new CheckBox[draft.length];Button[] selectors=new Button[scales.length];
        int[] sizes=scales.clone();
        Runnable describe=()->{
            for(DisplayScale s:DisplayScale.values())selectors[s.ordinal()].setText(s.label+" · "+s.choices[sizes[s.ordinal()]]);
        };
        ui.button(box,"Elegir una distribución",()->ui.skin.dialog().setTitle("Usar como punto de partida")
            .setItems(new String[]{"Original","Biblioteca compacta","Lectura cómoda","Escenario de canto"},(d,i)->{
                for(DisplayOption o:DisplayOption.values())fields[o.ordinal()].setChecked(o.standard);
                java.util.Arrays.fill(sizes,1);
                if(i==1){
                    fields[DisplayOption.COMPACT.ordinal()].setChecked(true);
                    fields[DisplayOption.ART.ordinal()].setChecked(false);
                    fields[DisplayOption.ICONS.ordinal()].setChecked(true);
                    sizes[DisplayScale.WIDTH.ordinal()]=2;
                }else if(i==2){
                    sizes[DisplayScale.NAMES.ordinal()]=2;sizes[DisplayScale.ARTWORK.ordinal()]=0;
                    fields[DisplayOption.LIGHTS.ordinal()].setChecked(false);
                }else if(i==3){
                    fields[DisplayOption.FULL.ordinal()].setChecked(true);
                    fields[DisplayOption.CLOCK.ordinal()].setChecked(false);
                    fields[DisplayOption.LOOP_HELP.ordinal()].setChecked(false);
                }
                describe.run();
            }).show());
        for(String group:new String[]{"Biblioteca","Reproductor","Barra superior","Pantalla de canto"}){
            box=group.equals("Biblioteca")||group.equals("Barra superior")?layout.left:layout.right;
            LinearLayout details=ui.box(1);details.setBackground(ui.skin.shape(ui.skin.soft,0,10));ui.pad(details,8);
            Button header=ui.button(box,"",()->{});
            Runnable caption=()->header.setText(group+(details.getVisibility()==android.view.View.VISIBLE?"  ▴":"  ▾"));
            header.setOnClickListener(v->{details.setVisibility(details.getVisibility()==android.view.View.VISIBLE?android.view.View.GONE:android.view.View.VISIBLE);caption.run();});
            box.addView(details);details.setVisibility(group.equals("Biblioteca")?android.view.View.VISIBLE:android.view.View.GONE);caption.run();
            for(DisplayScale s:DisplayScale.values())if(s.section.equals(group)){
                selectors[s.ordinal()]=ui.button(details,"",()->ui.skin.dialog().setTitle(s.label)
                    .setSingleChoiceItems(s.choices,sizes[s.ordinal()],(dialog,n)->{dialog.dismiss();sizes[s.ordinal()]=n;describe.run();}).show());
            }
            for(DisplayOption o:DisplayOption.values())if(o.section.equals(group))
                fields[o.ordinal()]=option(details,o.label,draft[o.ordinal()]);
        }
        describe.run();
        ui.skin.dialog().workspace(R.drawable.ic_settings).setTitle("Configuración avanzada").setView(layout)
            .setNegativeButton("Cancelar",null).setPositiveButton("Aceptar",(d,i)->{
                for(DisplayOption o:DisplayOption.values())draft[o.ordinal()]=fields[o.ordinal()].isChecked();
                System.arraycopy(sizes,0,scales,0,sizes.length);
            }).show();
    }
    void show(){
        boolean[] draft=new boolean[DisplayOption.values().length];
        for(DisplayOption o:DisplayOption.values())draft[o.ordinal()]=o.enabled(ui);
        int[] scales=new int[DisplayScale.values().length];
        for(DisplayScale s:DisplayScale.values())scales[s.ordinal()]=s.read(ui);
        show(draft,scales,ui.prefs.getBoolean(KEEP_AWAKE,false),sounds(),playOnSelect(),ui.prefs.getBoolean("library.grouped",true),0);}
    private void restoreTheme(){
        boolean saved=ui.prefs.getBoolean(DARK,false);
        if(ui.skin.dark!=saved){ui.changeTheme(saved);applyDisplay();}
    }
    private void show(boolean[] draft,int[] scales,boolean keepAwake,boolean soundEnabled,boolean playSelection,boolean grouped,int scrollY){
        StudioPanel layout=new StudioPanel(ui);
        LinearLayout panel=layout.section(layout.left,"Tema",R.drawable.ic_settings);
        RadioGroup themes=new RadioGroup(ui.skin.context);themes.setOrientation(LinearLayout.HORIZONTAL);
        panel.addView(themes);theme(themes,"Claro",R.id.theme_light);
        RadioButton dark=theme(themes,"Oscuro",R.id.theme_dark);
        themes.check(ui.skin.dark?R.id.theme_dark:R.id.theme_light);
        panel.addView(ui.label("El cambio se ve al instante. Guarda el tema que prefieras o cancela para volver al anterior.",14,ui.skin.muted));
        panel=layout.section(layout.left,"Pantalla y sonido",R.drawable.ic_eq);
        CheckBox awake=option(panel,"Mantener la pantalla encendida mientras uso la app",keepAwake);
        CheckBox feedback=option(panel,"Sonidos de interacción",soundEnabled);
        panel.addView(ui.label("Usa el sonido táctil de Android al pulsar botones y listas.",14,ui.skin.muted));
        panel=layout.section(layout.right,"Biblioteca",R.drawable.ic_queue);
        CheckBox autoplay=option(panel,"Reproducir al seleccionar una canción",playSelection);
        CheckBox groups=option(panel,"Agrupar archivos por categoría",grouped);
        ScrollView scroll=new ScrollView(ui.skin.context);scroll.addView(layout);
        Runnable save=()->{
            android.content.SharedPreferences.Editor editor=ui.prefs.edit();
            for(DisplayOption o:DisplayOption.values())editor.putBoolean(o.key,draft[o.ordinal()]);
            for(DisplayScale s:DisplayScale.values())editor.putInt(s.key,scales[s.ordinal()]);
            editor.putBoolean(DARK,dark.isChecked()).putBoolean(KEEP_AWAKE,awake.isChecked())
                .putBoolean("library.grouped",groups.isChecked()).putBoolean(PLAY_ON_SELECT,autoplay.isChecked()).putBoolean(SOUNDS,feedback.isChecked()).apply();
            ui.desk.layout();ui.desk.applyAppearance();ui.refresh();applySounds(ui.desk.root);
            applyDisplay();
        };
        StudioDialog preview=ui.skin.dialog().workspace(R.drawable.ic_settings).lesson(Lesson.SETTINGS).setTitle("Ajustes").setView(scroll)
            .setNegativeButton("Cancelar",(d,i)->restoreTheme())
            .setPositiveButton("Guardar",(dialog,which)->save.run()).create();
        panel=layout.section(layout.left,"Distribución",R.drawable.ic_mix);
        layout.action(panel,"Configuración avanzada",()->advanced(draft,scales));
        panel=layout.section(layout.right,"Dispositivos",R.drawable.ic_queue);
        layout.action(panel,"Cuenta y dispositivos",()->AccountRoom.open(ui));
        layout.action(panel,"Tutorial de vinculación",()->AccountRoom.openGuide(ui));
        panel=layout.section(layout.right,"Tutorial",R.drawable.media_play);
        layout.action(panel,"Continuar o elegir un tema",()->{
            save.run();preview.dismissWithoutAdvancingGuide();ui.tutorial.menu();
        });
        layout.action(panel,"Volver a empezar el tutorial",()->{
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
            show(draft,scales,awake.isChecked(),feedback.isChecked(),autoplay.isChecked(),groups.isChecked(),scroll.getScrollY());
        });
        preview.show();
        if(scrollY>0)scroll.post(()->scroll.scrollTo(0,scrollY));
    }
}
