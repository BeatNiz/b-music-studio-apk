package com.beatdocs.bmusic;

import android.content.SharedPreferences;
import android.media.audiofx.Equalizer;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/** Controls the current player's session effect. Band levels are in millibels. */
final class EqualizerPanel {
    private static final int OFF=-1,CUSTOM=-2;
    final Studio ui;
    private Equalizer effect;
    private StudioDialog dialog,picker;
    private EqProfiles profiles;
    private TextView association;
    private Switch enabled;
    private Button profile,audition;
    private TextView[] gains;
    private SeekBar[] sliders;
    private BandCurve curve;

    private final class BandCurve extends View {
        final float[] position,level;
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        BandCurve(int count){
            super(ui);position=new float[count];level=new float[count];
            double first=Math.log(Math.max(1,effect.getCenterFreq((short)0)));
            double last=Math.log(Math.max(1,effect.getCenterFreq((short)(count-1))));
            for(short i=0;i<count;i++)position[i]=last>first?
                    (float)((Math.log(Math.max(1,effect.getCenterFreq(i)))-first)/(last-first)):.5f;
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas canvas){
            float pad=ui.dp(10),width=getWidth()-2*pad,height=getHeight()-2*pad;
            if(width<=0 || height<=0)return;
            float zero=pad+height*high/(high-low);
            pen.setStrokeWidth(ui.dp(1));pen.setColor(ui.skin.line);
            canvas.drawLine(pad,zero,pad+width,zero,pen);
            float previousX=0,previousY=0;
            pen.setStrokeWidth(ui.dp(2));pen.setColor(ui.skin.accent);
            for(int i=0;i<position.length;i++){
                float x=pad+width*position[i],y=pad+height*(high-level[i])/(high-low);
                if(i>0)canvas.drawLine(previousX,previousY,x,y,pen);
                canvas.drawCircle(x,y,ui.dp(3),pen);previousX=x;previousY=y;
            }
        }
    }
    private short low,high;
    private boolean syncing;
    EqualizerPanel(Studio ui){this.ui=ui;}

    private static int last(SharedPreferences p){
        int mode=p.getInt("eq",OFF);return mode==OFF?p.getInt("eq.last",CUSTOM):mode;
    }
    static void restore(Equalizer fx,SharedPreferences p){
        int mode=last(p);
        if(mode>=0 && mode<fx.getNumberOfPresets())fx.usePreset((short)mode);
        else loadBands(fx,p,false);
        fx.setEnabled(p.getInt("eq",OFF)!=OFF);
    }
    private static void loadBands(Equalizer fx,SharedPreferences p,boolean flat){
        short[] range=fx.getBandLevelRange();
        for(short i=0;i<fx.getNumberOfBands();i++){
            int gain=flat?0:p.getInt("band"+i,0);
            fx.setBandLevel(i,(short)Math.max(range[0],Math.min(range[1],gain)));
        }
    }
    private static String frequency(int milliHz){
        int hz=Math.round(milliHz/1000f);
        return hz<1000?hz+" Hz":new java.text.DecimalFormat("0.#").format(hz/1000.0)+" kHz";
    }
    private static String zone(int freq){
        return freq<200000?"Graves":freq<500000?"Medios bajos":freq<2000000?"Medios":freq<6000000?"Presencia":"Agudos";
    }
    private static String db(short gain){return gain==0?"0 dB":String.format(Locale.getDefault(),"%+.1f dB",gain/100f);}
    void close(){
        if(picker!=null)picker.dismiss();
        if(dialog!=null)dialog.dismiss();
    }
    void playState(){
        if(dialog!=null && dialog.isShowing()){
            audition.setText(ui.e.playing?"Pausar pista":"Escuchar pista");
            ui.skin.icon(audition,ui.e.playing?R.drawable.media_pause:R.drawable.media_play);
        }
    }
    private void unavailable(){
        close();ui.toast("Esta salida no permite ajustar el ecualizador.");
    }
    private void edit(Runnable action){
        if(effect==null || effect!=ui.e.eq || !ui.e.prepared){unavailable();return;}
        try{action.run();refresh();}
        catch(RuntimeException rejected){unavailable();}
    }
    private void remember(int mode,boolean on){
        if(profiles.associated()){profiles.own(effect,on);return;}
        SharedPreferences.Editor p=ui.prefs.edit().putInt("eq",on?mode:OFF).putInt("eq.last",mode);
        if(mode==CUSTOM)for(short i=0;i<effect.getNumberOfBands();i++)p.putInt("band"+i,effect.getBandLevel(i));
        p.apply();
    }
    private void power(boolean on){
        if(effect.getEnabled()!=on && effect.setEnabled(on)!=android.media.audiofx.AudioEffect.SUCCESS)throw new IllegalStateException("efecto");
    }
    private void child(StudioDialog.Builder builder){
        picker=builder.create();
        picker.setOnDismissListener(d->{if(picker==d)picker=null;});picker.show();
    }
    private void choose(){
        edit(()->{
            java.util.ArrayList<String> saved=profiles.names(),choices=new java.util.ArrayList<>();
            for(String name:saved)choices.add("Vincular · "+name);
            int custom=choices.size();choices.add("Mi ajuste general");
            int count=effect.getNumberOfPresets();
            for(short i=0;i<count;i++)choices.add(effect.getPresetName(i));
            int mode=last(ui.prefs),index=profiles.associated()?saved.indexOf(profiles.name()):
                    (mode>=0 && mode<count?custom+1+mode:custom);
            child(ui.skin.dialog().setTitle("Perfil de sonido").setSingleChoiceItems(choices.toArray(new String[0]),index,(d,i)->{
                d.dismiss();edit(()->{
                    if(i<custom){profiles.use(saved.get(i),effect);return;}
                    int chosen=i-custom-1;
                    if(i==custom)loadBands(effect,ui.prefs,false);else effect.usePreset((short)chosen);
                    power(true);remember(i==custom?CUSTOM:chosen,true);
                });
            }));
        });
    }
    private void saveProfile(){
        LinearLayout box=ui.box(1);ui.pad(box,16);
        EditText input=new EditText(ui.skin.context);input.setTextColor(ui.skin.text);
        input.setSingleLine();input.setHint("Nombre del perfil");input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(64)});
        if(profiles.name()!=null){input.setText(profiles.name());input.selectAll();}
        box.addView(input);
        CheckBox link=new CheckBox(ui.skin.context);link.setTextColor(ui.skin.text);link.setText("Asociar a esta canción");link.setChecked(true);box.addView(link);
        child(ui.skin.dialog().guide(Tutorial.Panel.PROFILE_FORM).setTitle("Guardar perfil").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,i)->edit(()->{
            String name=input.getText().toString().trim();
            if(name.isEmpty()){ui.toast("Escribe un nombre para el perfil.");saveProfile();return;}
            ExportEqualizer snapshot=ExportEqualizer.capture(effect);
            if(snapshot==null)throw new IllegalStateException("Curva no disponible");
            for(String existing:profiles.names())if(existing.equalsIgnoreCase(name)){
                child(ui.skin.dialog().setTitle("Actualizar «"+existing+"»").setMessage("Las canciones vinculadas a este perfil recuperarán la nueva curva.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Actualizar",(w,n)->edit(()->profiles.save(existing,snapshot,link.isChecked(),effect.getEnabled()))));return;
            }
            profiles.save(name,snapshot,link.isChecked(),effect.getEnabled());
        })));
    }
    private void manage(){
        boolean associated=profiles.associated();
        java.util.ArrayList<String> entries=new java.util.ArrayList<>();
        entries.add("Guardar perfil con nombre…");
        entries.add(associated?"Quitar asociación":"Guardar curva solo para esta canción");
        java.util.ArrayList<String> saved=profiles.names();
        if(!saved.isEmpty()){entries.add("Vincular un perfil guardado…");entries.add("Eliminar un perfil…");}
        child(ui.skin.dialog().guide(Tutorial.Panel.PROFILE_MENU).setTitle(ui.e.track.title).setItems(entries.toArray(new String[0]),(d,i)->edit(()->{
            if(i==0){saveProfile();return;}
            if(i==1){
                if(associated){profiles.clear();restore(effect,ui.prefs);}
                else profiles.own(effect,effect.getEnabled());
                return;
            }
            boolean delete=i==3;
            child(ui.skin.dialog().setTitle(delete?"Eliminar un perfil":"Vincular a esta canción").setItems(saved.toArray(new String[0]),(w,n)->edit(()->{
                String name=saved.get(n);
                if(!delete){profiles.use(name,effect);return;}
                child(ui.skin.dialog().setTitle("Eliminar «"+name+"»").setMessage("Las canciones vinculadas conservarán su curva como ajuste propio.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(x,y)->edit(()->profiles.delete(name))));
            })));
        })));
    }
    private void refresh(){
        syncing=true;
        try{
            int mode=last(ui.prefs);boolean on=effect.getEnabled();
            enabled.setChecked(on);enabled.setText(on?"Ecualización activa":"Sonido original");
            String name=mode>=0&&mode<effect.getNumberOfPresets()?effect.getPresetName((short)mode):"Mi ajuste";
            boolean associated=profiles.associated();
            if(associated)name=profiles.name()==null?"Curva propia":profiles.name();
            profile.setText("Perfil · "+name);
            association.setText(associated?"Guardado para «"+ui.e.track.title+"»":"Usando el ajuste general");
            for(short i=0;i<sliders.length;i++){
                short gain=effect.getBandLevel(i);curve.level[i]=gain;gains[i].setText(db(gain));sliders[i].setProgress(gain-low);
            }
            curve.invalidate();
        }finally{syncing=false;}
        playState();
    }
    void show(){
        close();effect=ui.e.eq;if(effect==null){unavailable();return;}
        try{
            profiles=new EqProfiles(ui.prefs,ui.e.track);
            short[] range=effect.getBandLevelRange();low=range[0];high=range[1];
            int count=effect.getNumberOfBands();if(count==0 || high<=low){unavailable();return;}
            StudioPanel panel=new StudioPanel(ui);
            LinearLayout sound=panel.section(panel.left,"Escucha",R.drawable.ic_eq);
            enabled=new Switch(ui.skin.context);enabled.setTextColor(ui.skin.text);enabled.setMinHeight(ui.dp(48));sound.addView(enabled);
            enabled.setOnCheckedChangeListener((b,on)->{if(!syncing)edit(()->{
                if(profiles.associated()){power(on);profiles.enabled(on);return;}
                int mode=last(ui.prefs);
                if(on){
                    if(mode>=0 && mode<effect.getNumberOfPresets())effect.usePreset((short)mode);
                    else{mode=CUSTOM;loadBands(effect,ui.prefs,false);}
                }
                power(on);remember(mode,on);
            });});
            profile=panel.action(sound,"Perfil",this::choose);
            association=ui.label("",15,ui.skin.muted);sound.addView(association);
            panel.action(sound,"Perfiles por canción",this::manage);
            audition=panel.action(sound,"Escuchar pista",()->{if(ui.e.playing)ui.e.pause();else ui.e.play();playState();});
            sound.addView(ui.label("Alterna el interruptor para comparar el ajuste con el sonido original.",14,ui.skin.muted));
            sound.addView(ui.desk.heading("Curva de bandas",15));
            curve=new BandCurve(count);sound.addView(curve,new LinearLayout.LayoutParams(-1,ui.dp(76)));
            LinearLayout bands=panel.section(panel.right,"Bandas de frecuencia",R.drawable.ic_mix);
            gains=new TextView[count];sliders=new SeekBar[count];
            for(short i=0;i<count;i++){
                final short band=i;int freq=effect.getCenterFreq(i);String label=zone(freq)+" · "+frequency(freq);
                LinearLayout row=ui.desk.row(bands);row.addView(ui.label(label,15,ui.skin.text),ui.desk.weight());
                TextView gain=gains[i]=ui.label("",15,ui.skin.accent);ui.skin.numeric(gain);row.addView(gain);
                StudioSlider slider=new StudioSlider(ui,ui.skin.dark);sliders[i]=slider;slider.setContentDescription(label);
                slider.setMax(high-low);slider.setNeutral(-low);bands.addView(slider,new LinearLayout.LayoutParams(-1,ui.dp(48)));
                slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
                    public void onProgressChanged(SeekBar s,int n,boolean user){
                        if(user&&!syncing)edit(()->{effect.setBandLevel(band,(short)(n+low));power(true);remember(CUSTOM,true);});
                    }
                });
            }
            panel.action(bands,"Restablecer a 0 dB",()->edit(()->{loadBands(effect,ui.prefs,true);power(true);remember(CUSTOM,true);}));
            refresh();dialog=ui.skin.dialog().workspace(R.drawable.ic_eq).lesson(Lesson.EQ).setTitle("Ecualizador")
                .setView(panel).setPositiveButton("Listo",null).create();
            dialog.setOnDismissListener(d->{if(dialog==d){dialog=null;effect=null;}});dialog.show();playState();
        }catch(RuntimeException unavailable){unavailable();}
    }
}
