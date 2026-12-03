package com.beatdocs.bmusic;

import android.widget.EditText;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;

/** Song-specific practice settings. The stable file reference survives a media rescan. */
final class Fragments {
    final Studio ui;
    Fragments(Studio ui){this.ui=ui;}

    private String key(Track track){return "fragments."+track.reference;}
    private JSONObject read(Track track) throws JSONException {
        return new JSONObject(ui.prefs.getString(key(track),"{}"));
    }
    private boolean current(Track track){
        if(ui.e.prepared && track.equals(ui.e.track))return true;
        ui.toast("Vuelve a abrir la canción para usar sus fragmentos.");return false;
    }
    void show(){
        final Track track=ui.e.track;
        try{
            JSONObject saved=read(track);
            final ArrayList<String> names=new ArrayList<String>();
            for(Iterator<?> it=saved.keys();it.hasNext();)names.add((String)it.next());
            Collections.sort(names,String.CASE_INSENSITIVE_ORDER);
            String[] options=new String[names.size()+3];
            options[0]="Guardar el tramo actual · "+Studio.time(ui.e.a)+" – "+Studio.time(ui.e.b);
            options[1]=ui.e.progressive?"Mantener "+ui.e.speed+" % en las siguientes vueltas":"Práctica progresiva del tramo A–B";
            options[2]="Rutina por secciones…";
            for(int i=0;i<names.size();i++)options[i+3]=names.get(i);
            ui.skin.dialog().setTitle("Mis fragmentos · "+track.title).setItems(options,(d,i)->{
                if(!current(track))return;
                if(i==0)name(track);
                else if(i==1){
                    if(ui.e.progressive){ui.e.progressive=false;ui.toast("Se mantiene la velocidad actual.");}
                    else progressive(track,ui.e.a,ui.e.b);
                }else if(i==2)new RehearsalRoutine(ui).show();else actions(track,names.get(i-3),saved.optJSONObject(names.get(i-3)));
            }).show();
        }catch(JSONException invalid){ui.toast("No se pudo leer la lista de fragmentos.");}
    }
    private void name(final Track track){
        EditText input=new EditText(ui.skin.context);input.setSingleLine(true);input.setHint("Por ejemplo, Coro");
        ui.skin.dialog().setTitle("Nombre del fragmento").setView(input).setNegativeButton("Cancelar",null)
            .setPositiveButton("Guardar",(d,i)->{
                if(!current(track))return;
                String name=input.getText().toString().trim();
                if(name.isEmpty()){ui.toast("Escribe un nombre para el fragmento.");return;}
                try{
                    JSONObject saved=read(track);
                    if(saved.has(name))ui.skin.dialog().setTitle("¿Reemplazar «"+name+"»?")
                        .setMessage("Se guardarán los límites y los ajustes actuales.")
                        .setNegativeButton("Cancelar",null).setPositiveButton("Reemplazar",(a,b)->save(track,name)).show();
                    else save(track,name);
                }catch(JSONException invalid){ui.toast("No se pudo leer la lista de fragmentos.");}
            }).show();
    }
    private void save(Track track,String name){
        if(!current(track))return;
        Engine e=ui.e;SongMetronome beat=ui.playback.beat;
        try{
            JSONObject entry=new JSONObject().put("start",e.a).put("end",e.b).put("speed",e.speed)
                .put("tone",e.semitones).put("fine",e.cents).put("known",beat.known).put("bpm",beat.bpm)
                .put("beatMap",beat.map==null?"":beat.map.encode()).put("anchor",beat.anchor).put("click",beat.enabled).put("count",e.countBeforeLoop)
                .put("division",beat.division()).put("volume",beat.volume());
            JSONObject all=read(track).put(name,entry);
            ui.prefs.edit().putString(key(track),all.toString()).apply();ui.toast("Fragmento guardado · "+name);
            ui.tutorial.done(Lesson.SAVE_FRAGMENT);
        }catch(JSONException invalid){ui.toast("No se pudo guardar el fragmento.");}
    }
    private void progressive(Track track,int a,int b){
        if(a<0||b>ui.e.duration()||b-a<250){ui.toast("Revisa el inicio y fin del fragmento.");return;}
        ui.skin.dialog().setTitle("Subir cada dos vueltas hasta 100 %")
            .setItems(new String[]{"Desde 50 % · subir 10 puntos","Desde 75 % · subir 5 puntos","Desde 90 % · subir 5 puntos"},(d,i)->{
                if(!current(track))return;
                ui.practice.cancelCount();ui.e.a=a;ui.e.b=b;ui.persist();
                ui.e.startProgressive(new int[]{50,75,90}[i],i==0?10:5);
            }).show();
    }
    private void actions(final Track track,final String name,final JSONObject entry){
        if(entry==null){ui.toast("No se pudo leer el fragmento.");return;}
        android.widget.LinearLayout box=ui.box(1);
        box.addView(ui.label(Studio.time(entry.optInt("start"))+" – "+Studio.time(entry.optInt("end"))+
            " · "+entry.optInt("speed")+" % · "+entry.optInt("tone")+" semitonos",16,ui.skin.text));
        StudioDialog dialog=ui.skin.dialog().setTitle(name).setView(box)
            .setPositiveButton("Practicar",(d,i)->play(track,entry))
            .setNegativeButton("Cerrar",null).setNeutralButton("Eliminar",(d,i)->ui.skin.dialog()
                .setTitle("¿Eliminar «"+name+"»?").setMessage("La canción seguirá en tu biblioteca.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(a,b)->{
                    try{JSONObject all=read(track);all.remove(name);ui.prefs.edit().putString(key(track),all.toString()).apply();}
                    catch(JSONException invalid){ui.toast("No se pudo eliminar el fragmento.");}
                }).show()).create();
        ui.button(box,"Práctica progresiva",()->{dialog.dismiss();progressive(track,entry.optInt("start"),entry.optInt("end"));});dialog.show();
    }
    private void play(Track track,JSONObject entry){
        if(!current(track))return;
        Engine e=ui.e;
        try{
            int a=entry.getInt("start"),b=entry.getInt("end"),speed=entry.getInt("speed");
            int tone=entry.getInt("tone"),fine=entry.getInt("fine"),bpm=entry.getInt("bpm"),origin=entry.getInt("anchor");
            boolean known=entry.getBoolean("known"),click=entry.getBoolean("click"),count=entry.getBoolean("count");
            if(a<0 || b<=a || b>e.duration() || speed<25 || speed>250 || Math.abs(tone)>12 ||
                    Math.abs(fine)>99 || bpm<35 || bpm>240){ui.toast("El fragmento ya no coincide con la pista.");return;}
            ui.practice.cancelCount();e.pause();e.exitLoop();e.setTransform(speed,tone,fine);
            if(e.speed!=speed || e.semitones!=tone || e.cents!=fine)return;
            e.a=a;e.b=b;e.countBeforeLoop=count;
            SongMetronome beat=ui.playback.beat;
            beat.sound(Math.max(0,Math.min(100,entry.optInt("volume",beat.volume()))),entry.optInt("division",beat.division())==2?2:1);
            ui.playback.beat.restore(known,bpm,origin,click,entry.optString("beatMap",""));
            ui.persist();e.startLoop();
            if(e.repeatAB && e.playing)ui.tutorial.done(Lesson.OPEN_FRAGMENT);
        }catch(JSONException invalid){ui.toast("No se pudieron recuperar los ajustes del fragmento.");}
    }
}
