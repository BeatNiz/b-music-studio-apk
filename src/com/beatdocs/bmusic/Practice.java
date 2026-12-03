package com.beatdocs.bmusic;

import android.app.*;
import android.media.*;
import android.os.*;
import android.widget.*;
import org.json.*;
import java.util.*;

final class Practice {
    final Studio ui;
    final TreeMap<Integer,String> cues=new TreeMap<Integer,String>();
    final Handler h=new Handler();
    TextView lyric;
    int lastCue=-2;
    long firstTap,lastTap;
    int taps;
    TempoStream export;Waveform overview;
    final Fragments fragments;
    Practice(Studio studio){ui=studio;fragments=new Fragments(studio);}
    String key(String type){return type+ui.e.track.key;}
    void load(){
        cancelDetection();if(rhythmPanel!=null){rhythmPanel.dismiss();rhythmPanel=null;}overview=null;cues.clear();lastCue=-2;lyric.setText("");lyric.setVisibility(android.view.View.GONE);firstTap=lastTap=0;taps=0;
        try{
            JSONArray all=new JSONArray(ui.prefs.getString(key("cues"),"[]"));
            for(int i=0;i<all.length();i++){JSONArray c=all.getJSONArray(i);cues.put(c.getInt(0),c.getString(1));}
        }catch(JSONException ignore){}
    }
    void save(){
        JSONArray all=new JSONArray();
        for(Map.Entry<Integer,String> c:cues.entrySet())all.put(new JSONArray().put(c.getKey()).put(c.getValue()));
        ui.prefs.edit().putString(key("cues"),all.toString()).apply();lastCue=-2;showCue(ui.e.pos());
    }
    void showCue(int pos){
        Map.Entry<Integer,String> c=cues.floorEntry(pos);int at=c==null?-1:c.getKey();
        if(lastCue!=at){lyric.setText(c==null?"":c.getValue());lyric.setVisibility(c==null?android.view.View.GONE:android.view.View.VISIBLE);lastCue=at;}
    }
    void editCue(final int at,boolean exists){
        EditText input=new EditText(ui.skin.context);input.setSingleLine(true);input.setHint("Intro, coro o línea de la letra");
        if(exists)input.setText(cues.get(at));
        StudioDialog.Builder d=ui.skin.dialog().setTitle("Marca en "+Studio.time(at)).setView(input)
            .setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(dialog,i)->{
                String text=input.getText().toString().trim();if(text.length()>0){cues.put(at,text);save();}
            });
        if(exists)d.setNeutralButton("Eliminar",(dialog,i)->{cues.remove(at);save();});
        d.show();
    }
    void marks(){
        ArrayList<String> names=new ArrayList<String>();names.add("Añadir sección o letra aquí");
        final ArrayList<Integer> times=new ArrayList<Integer>(cues.keySet());
        for(Integer t:times)names.add(Studio.time(t)+"   "+cues.get(t));
        ui.skin.dialog().lesson(Lesson.MARKS).setTitle("Secciones y letras").setItems(names.toArray(new String[0]),(d,i)->{
            if(i==0){int at=ui.e.pos();editCue(at,cues.containsKey(at));return;}
            int at=times.get(i-1);
            ui.skin.dialog().setTitle(cues.get(at)).setItems(new String[]{"Ir a "+Studio.time(at),"Editar marca"},(a,n)->{
                if(n==0)ui.e.seek(at);else editCue(at,true);
            }).show();
        }).show();
    }
    void range(String title,int min,int max,int current, Mixer.Change changed){
        LinearLayout panel=ui.box(1);ui.pad(panel,14);
        TextView value=ui.label(Integer.toString(current),23,ui.skin.accent);panel.addView(value);
        SeekBar picker=new StudioSlider(ui,false);picker.setContentDescription(title);picker.setMax(max-min);picker.setProgress(current-min);
        panel.addView(picker,new LinearLayout.LayoutParams(-1,ui.dp(48)));
        picker.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int n,boolean user){value.setText(Integer.toString(min+n));}
        });
        LinearLayout row=ui.box(0);panel.addView(row);
        ui.button(row,"−1",()->picker.setProgress(picker.getProgress()-1));
        ui.button(row,"+1",()->picker.setProgress(picker.getProgress()+1));
        ui.skin.dialog().setTitle(title).setView(panel).setNegativeButton("Cancelar",null)
            .setPositiveButton("Aplicar",(d,i)->changed.set(picker.getProgress()+min)).show();
    }
    void tempo(){
        String[] values={"Más lenta · 75 %","Normal · 100 %","Más rápida · 125 %","Elegir otra velocidad…"};
        int current=ui.e.speed;
        ui.skin.dialog().lesson(Lesson.SLOW).setTitle("Velocidad").setSingleChoiceItems(values,current==75?0:current==100?1:current==125?2:3,(d,i)->{
            d.dismiss();
            if(i==3)range("Velocidad (%)",25,250,current,this::applySpeed);
            else applySpeed(75+25*i);
        }).show();
    }
    private void applySpeed(int requested){
        ui.e.setSpeed(requested);
        if(ui.e.speed!=requested)return;
        if(requested==75)ui.tutorial.done(Lesson.SLOW);
        else if(requested==100)ui.tutorial.done(Lesson.NORMAL);
    }
    StudioDialog countdown;
    Runnable countStep;
    void cancelCount(){
        if(countStep!=null){h.removeCallbacks(countStep);countStep=null;}
        if(countdown!=null){StudioDialog d=countdown;countdown=null;d.dismiss();}
    }
    void countIn(){
        cancelCount();ui.e.pause();
        countdown=ui.skin.dialog().setTitle("Entrada de cuatro pulsos")
            .setMessage("4").setNegativeButton("Cancelar",(d,i)->cancelCount()).create();
        countdown.setOnCancelListener(d->cancelCount());countdown.show();
        countStep=new Runnable(){int left=4;public void run(){
            if(left==0){cancelCount();ui.e.play();return;}
            countdown.setMessage(""+left--);ui.e.click(ui.playback.beat.volume());
            h.postDelayed(this,6000000L/(ui.playback.beatTempo()*ui.e.speed));
        }};h.post(countStep);
    }
    TempoStream detection;
    StudioDialog rhythmPanel,analysisPanel;
    void cancelDetection(){
        if(detection!=null){detection.cancel();detection=null;}
        if(analysisPanel!=null){analysisPanel.dismiss();analysisPanel=null;}
    }
    void detect(final Track track,final boolean turnOn,final Runnable refresh){
        detect(track,turnOn,refresh,false);
    }
    void detect(final Track track,final boolean turnOn,final Runnable refresh,boolean followSong){
        cancelDetection();
        ui.e.pause();
        final TempoDetector tracker=new TempoDetector();
        analysisPanel=ui.skin.dialog().setTitle("Detectar tempo")
            .setMessage("Buscando un pulso que se repita en varias partes de la canción…")
            .setNegativeButton("Cancelar",(d,i)->cancelDetection()).create();
        analysisPanel.setOnCancelListener(d->cancelDetection());
        final StudioDialog pending=analysisPanel;
        h.postDelayed(()->{if(analysisPanel==pending && !ui.isFinishing())pending.show();},160);
        detection=new TempoStream(ui,track,100,0,0,0,0,(job,error)->{
            if(detection!=job)return;
            detection=null;analysisPanel.dismiss();analysisPanel=null;
            if(!track.equals(ui.e.track)||ui.isFinishing())return;
            if(error!=null){refresh.run();ui.toast(error);return;}
            TempoDetector.Grid grid=tracker.result;
            if(grid!=null || job.detectedPulses!=null){
                if(job.detectedPulses!=null)ui.playback.beat.setDetected(job.detectedPulses);
                else ui.playback.beat.setGrid(grid.bpm,grid.origin);
                if(turnOn)ui.playback.beat.enable(true);
                refresh.run();ui.desk.update();ui.toast(job.detectedPulses!=null?"Pulsos de la canción guardados":"Tempo detectado · "+grid.bpm+" BPM");
            }else{
                refresh.run();
                ui.skin.dialog().setTitle("Marca el tempo a mano")
                    .setMessage("No se pudo identificar un pulso estable. Puedes marcarlo con toques o elegir los BPM de la canción.")
                    .setPositiveButton("Entendido",null).show();
            }
        });
        detection.neuralStarted=()->{if(analysisPanel==pending)pending.setMessage("Analizando las negras de la canción en esta tablet…");};
        detection.detector=tracker;detection.neuralOnly=followSong;detection.start();
    }
    void rhythm(){
        final SongMetronome beat=ui.playback.beat;
        final Track track=ui.e.track;
        LinearLayout p=ui.box(1);ui.pad(p,12);
        p.addView(ui.label(track.title,18,ui.skin.text));
        CheckBox on=new CheckBox(ui.skin.context);on.setText("Activar pulso en esta canción");p.addView(on);
        TextView value=ui.label("",21,ui.skin.accent);p.addView(value);
        Runnable refresh=()->{
            on.setChecked(beat.enabled);
            String tempo=beat.map==null?beat.bpm+" BPM":beat.bpm+" BPM de referencia · clic en los pulsos detectados";
            if(ui.e.speed!=100)tempo+=" · a esta velocidad, "+Math.round(beat.bpm*ui.e.speed/100f)+" BPM";
            value.setText(beat.known?tempo:"Tempo por determinar");
        };
        refresh.run();
        Button volume=ui.button(p,"Volumen del clic · "+beat.volume()+" %",()->{});
        volume.setOnClickListener(v->range("Volumen del clic (%)",0,100,beat.volume(),n->{
            beat.sound(n,beat.division());volume.setText("Volumen del clic · "+n+" %");
        }));
        String[] figures={"Negras · un clic por pulso","Corcheas · dos clics por pulso"};
        Button figure=ui.button(p,figures[beat.division()-1],()->{});
        figure.setOnClickListener(v->ui.skin.dialog().setTitle("Figura del metrónomo").setSingleChoiceItems(figures,beat.division()-1,(d,i)->{
            beat.sound(beat.volume(),i+1);figure.setText(figures[i]);d.dismiss();
        }).show());
        if(!beat.known)p.addView(ui.label("Activar el pulso por primera vez pausa la pista para detectar su tempo.",14,ui.skin.muted));
        on.setOnClickListener(v->{
            if(!beat.known){on.setChecked(false);detect(track,true,refresh);return;}
            beat.enable(on.isChecked());ui.desk.update();
        });
        ui.button(p,"Detectar tempo (pausa la canción)",()->detect(track,false,refresh));
        ui.button(p,"Seguir las negras de la canción",()->detect(track,true,refresh,true));
        ui.button(p,"Elegir pulsos por minuto",()->range("Pulsos por minuto",35,240,beat.bpm,n->{
            if(track.equals(ui.e.track)){beat.setGrid(n,beat.anchor);refresh.run();ui.desk.update();}
        }));
        ui.button(p,"Marcar ritmo con toques",()->{
            long now=SystemClock.uptimeMillis();
            if(lastTap==0 || now-lastTap>2000){firstTap=now;taps=0;value.setText("Vuelve a tocar al ritmo");}
            else if(now>lastTap){
                taps++;int guess=Math.round(60000f*taps/(now-firstTap));
                if(guess>=35 && guess<=240){beat.setGrid(guess,ui.e.playing?ui.e.pos():beat.anchor);refresh.run();ui.desk.update();}
            }
            lastTap=now;
        });
        ui.button(p,"Alinear un pulso aquí",()->{
            if(!beat.known){ui.toast("Primero elige o detecta el tempo");return;}
            beat.setGrid(beat.bpm,ui.e.pos());ui.toast("Pulso alineado a esta posición");
        });
        p.addView(ui.label("El pulso se guarda para esta pista y sigue tus cambios de velocidad.",14,ui.skin.muted));
        rhythmPanel=ui.skin.dialog().lesson(Lesson.BEAT).setTitle("Metrónomo").setView(p).setPositiveButton("Listo",null).create();
        rhythmPanel.setOnDismissListener(d->{if(d==rhythmPanel)rhythmPanel=null;});rhythmPanel.show();
    }
    void export(){export(false);}
    void export(boolean fragment){
        final Track selected=ui.e.track;
        if(selected==null || !ui.e.prepared)return;
        ExportEqualizer curve=ExportEqualizer.capture(ui.e.eq);
        LinearLayout box=ui.box(1);ui.pad(box,16);
        CheckBox apply=new CheckBox(ui.skin.context);apply.setText("Aplicar ecualizador");
        apply.setTextColor(ui.skin.text);apply.setMinHeight(ui.dp(48));apply.setEnabled(curve!=null);
        box.addView(apply);
        String detail=curve==null?"El ecualizador no está disponible para esta pista.":
                curve.flat?"La curva actual es plana (0 dB).":"Usa las bandas y ganancias del ecualizador de escucha.";
        box.addView(ui.label(detail,15,ui.skin.muted));
        ui.skin.dialog().lesson(fragment?Lesson.EXPORT_AB:Lesson.EXPORT).setTitle(fragment?"Exportar fragmento A–B":"Exportar canción completa").setView(box)
            .setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,i)->{
                if(ui.e.track!=selected || !ui.e.prepared){ui.toast("Vuelve a elegir la pista.");return;}
                ExportEqualizer filter=apply.isChecked()?curve:null;
                Edition.choose(ui,new Track[]{selected},edition->{
                    if(ui.e.track==selected && ui.e.prepared)export(fragment,edition,filter);
                    else ui.toast("Vuelve a elegir la pista.");
                });
            }).show();
    }
    private void export(boolean fragment,Edition edition,ExportEqualizer filter){
        final Engine e=ui.e;
        if(export!=null){ui.toast("Hay una práctica en preparación.");return;}
        e.pause();
        final String source=e.track.reference;
        final String name=e.track.title.replace('/','_')+(fragment?" - fragmento":" - práctica")+(filter==null?"":" - EQ")+".wav";
        final java.io.File stage=ui.files.exportStage();
        StudioDialog dialog=ui.skin.dialog().setTitle("Preparando WAV").setMessage(fragment?"Se guarda el tramo "+Studio.time(e.a)+" – "+Studio.time(e.b)+" con la velocidad y el tono actuales.":"Se guarda la canción completa con el tempo y el tono actuales. Se añadirá a Modificadas.")
                .setNegativeButton("Cancelar",(d,i)->cancelExport()).create();
        dialog.setOnCancelListener(d->cancelExport());dialog.show();
        export=new TempoStream(ui,e.track,e.speed,e.semitones,e.cents,fragment?e.a:0,0,(job,error)->{
            if(job!=export){stage.delete();return;}export=null;dialog.dismiss();
            if(ui.isFinishing()){stage.delete();return;}
            if(error==null && job.savedFile!=null)ui.files.saveEdition(job.savedFile,name,source,edition,fragment?"Fragmentos":"Modificadas");
            else ui.skin.dialog().setMessage(error!=null?error:"No se pudo guardar el WAV.").setPositiveButton("Listo",null).show();
        });
        export.exportCurve=filter;export.cacheTarget=stage;export.endMs=fragment?e.b:0;export.exporting=true;export.start();
    }
    void cancelExport(){if(export!=null){export.cancel();export=null;}}
    void waveform(){
        ui.e.pause();
        if(overview!=null){overview.show(ui);return;}
        final Waveform data=new Waveform(ui.e.duration());
        StudioDialog d=ui.skin.dialog().setTitle("Analizando la canción").setMessage("Calculando la forma de onda y el pulso…")
            .setNegativeButton("Cancelar",(a,b)->cancelExport()).create();
        d.setOnCancelListener(v->cancelExport());d.show();
        export=new TempoStream(ui,ui.e.track,100,0,0,0,0,(job,error)->{
            if(export!=job)return;export=null;d.dismiss();if(ui.isFinishing())return;
            if(error!=null){ui.toast(error);return;}overview=data;data.show(ui);
        });export.analysis=data;export.start();
    }
    void options(){
        java.util.ArrayList<String> entries=new java.util.ArrayList<>(java.util.Arrays.asList(
            "Secciones y letras","Guardar velocidad y tono de esta canción","Entrar tras cuatro pulsos",
            "Ver forma de onda y estimar el pulso","Ajustar afinación fina"));
        if(DisplayOption.EXPORT.enabled(ui)||ui.tutorial.exporting())entries.add("Exportar pista o fragmento…");
        ui.skin.dialog().lesson(Lesson.OPTIONS).setTitle("Más opciones de práctica").setItems(entries.toArray(new String[0]),(d,i)->{
            Engine e=ui.e;
            switch(i){
                case 0: marks(); break;
                case 1:
                    ui.prefs.edit().putInt(key("speed"),e.speed).putInt(key("tone"),e.semitones)
                        .putInt(key("fine"),e.cents).apply();
                    ui.toast("Velocidad y tono guardados para esta canción");break;
                case 2: countIn(); break;
                case 3: waveform(); break;
                case 4: range("Afinación fina (cents)",-99,99,e.cents,n->e.setTransform(e.speed,e.semitones,n));break;
                case 5: ui.files.exportMenu(); break;
            }
        }).show();
    }
}
