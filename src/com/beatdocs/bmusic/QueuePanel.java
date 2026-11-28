package com.beatdocs.bmusic;

import android.app.*;
import android.os.*;
import android.widget.*;
import org.json.*;
import java.util.*;

final class QueuePanel {
    final Studio ui;
    JSONObject lists;
    String active;
    int mode;
    QueuePanel(Studio ui){
        this.ui=ui;try{lists=new JSONObject(ui.prefs.getString("playlists","{}"));}
        catch(JSONException ex){lists=new JSONObject();}
        active=ui.prefs.getString("queue","");mode=ui.prefs.getInt("order",0);
    }
    void save(){ui.prefs.edit().putString("playlists",lists.toString()).putString("queue",active).putInt("order",mode).apply();}
    void migrateReferences(){
        boolean changed=false;
        for(Iterator<String> names=lists.keys();names.hasNext();){
            JSONArray ids=lists.optJSONArray(names.next());
            if(ids==null)continue;
            for(int i=0;i<ids.length();i++){
                String id=ids.optString(i);Track t=ui.playback.byReference.get(id);
                if(t!=null && !id.equals(t.reference)){
                    try{ids.put(i,t.reference);changed=true;}catch(JSONException invalid){throw new IllegalStateException(invalid);}
                }
            }
        }
        if(changed)save();
    }
    private int indexOf(JSONArray ids,Track t){
        for(int i=0;i<ids.length();i++){
            String id=ids.optString(i);
            if(id.equals(t.key)||id.equals(t.reference))return i;
        }
        return -1;
    }
    private void editSong(String name,Track t,boolean remove){
        JSONArray ids=lists.optJSONArray(name);int index=indexOf(ids,t);
        if(index<0)return;
        ArrayList<String> all=new ArrayList<String>();
        for(int i=0;i<ids.length();i++)all.add(ids.optString(i));
        if(remove)all.remove(index);
        else{
            int previous=index-1;
            while(previous>=0 && !ui.playback.byReference.containsKey(all.get(previous)))previous--;
            if(previous<0)return;
            Collections.swap(all,previous,index);
        }
        try{lists.put(name,new JSONArray(all));save();}catch(JSONException invalid){throw new IllegalStateException(invalid);}
    }
    void show(){
        ArrayList<String> items=new ArrayList<String>();items.add("Nueva lista");items.add("Orden de reproducción");
        items.add("Temporizador"+(ui.playback.deadline>0?" · "+((ui.playback.deadline-SystemClock.uptimeMillis()+59999)/60000)+" min":""));
        ArrayList<String> names=new ArrayList<String>();for(Iterator<String> it=lists.keys();it.hasNext();)names.add(it.next());
        Collections.sort(names,String.CASE_INSENSITIVE_ORDER);items.addAll(names);
        ui.skin.dialog().lesson(Lesson.LISTS).setTitle("Listas y reproducción").setItems(items.toArray(new String[0]),(d,i)->{
            if(i==0){EditText input=new EditText(ui.skin.context);input.setSingleLine(true);input.setHint("Nombre de la lista");
                ui.skin.dialog().setTitle("Nueva lista").setView(input).setNegativeButton("Cancelar",null)
                    .setPositiveButton("Crear",(dlg,n)->{String name=input.getText().toString().trim();
                        if(name.length()==0 || lists.has(name)){ui.toast("Elige un nombre único");return;}
                        try{lists.put(name,new JSONArray());save();edit(name);}catch(JSONException ignore){}
                    }).show();}
            else if(i==1)ui.skin.dialog().setTitle("Al terminar una canción").setSingleChoiceItems(
                new String[]{"Detener","Siguiente","Repetir canción","Repetir lista","Aleatorio"},mode,(dlg,n)->{mode=n;save();dlg.dismiss();}).show();
            else if(i==2)ui.skin.dialog().setTitle("Temporizador").setItems(new String[]{"Desactivado","5 min","15 min","30 min","60 min"},(dlg,n)->{
                ui.playback.sleepAfter(new int[]{0,5,15,30,60}[n]);
            }).show();
            else edit(names.get(i-3));
        }).show();
    }
    void edit(String name){
        JSONArray ids=lists.optJSONArray(name);
        ArrayList<Track> songs=ui.playback.available(ids);ArrayList<String> items=new ArrayList<String>();
        items.add("Añadir la canción seleccionada");items.add("Reproducir lista");items.add("Eliminar lista");
        for(Track t:songs)items.add(t.title);
        int missing=ids.length()-songs.size();
        if(missing>0)items.add(missing==1?"1 pista no disponible":missing+" pistas no disponibles");
        ui.skin.dialog().setTitle(name).setItems(items.toArray(new String[0]),(d,i)->{
            if(i==0){if(ui.e.track==null){ui.toast("Selecciona una canción en la biblioteca");return;}
                Track current=ui.playback.byReference.get(ui.e.track.reference);
                if(current==null)current=ui.e.track;
                if(indexOf(ids,current)<0){ids.put(current.reference);save();}edit(name);}
            else if(i==1){
                ArrayList<Track> playable=ui.playback.available(lists.optJSONArray(name));
                if(playable.isEmpty()){ui.toast(ids.length()>0?"Las pistas de esta lista no están disponibles.":"La lista está vacía");return;}
                active=name;if(mode==0)mode=1;save();ui.open(playable.get(0));}
            else if(i==2){ui.skin.dialog().setMessage("¿Eliminar la lista "+name+"?").setNegativeButton("Cancelar",null)
                .setPositiveButton("Eliminar",(dlg,n)->{lists.remove(name);if(name.equals(active))active="";save();}).show();}
            else if(i-3==songs.size()){ui.toast("Se conserva su lugar hasta que vuelvan a la biblioteca.");}
            else {Track t=songs.get(i-3);
                ui.skin.dialog().setTitle(t.title).setItems(new String[]{"Reproducir","Subir en la lista","Quitar de la lista"},(dlg,n)->{
                    if(n==0){
                        Track available=ui.playback.byReference.get(t.reference);
                        if(available==null){ui.toast("La pista no está disponible.");return;}
                        active=name;save();ui.open(available);return;
                    }
                    editSong(name,t,n==2);edit(name);
                }).show();}
        }).show();
    }
}
