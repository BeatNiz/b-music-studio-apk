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
    ArrayList<Track> songs(String name){
        ArrayList<Track> ordered=new ArrayList<Track>();JSONArray ids=lists.optJSONArray(name);
        if(ids!=null){HashMap<String,Track> byKey=new HashMap<String,Track>();
            for(Track t:ui.tracks)byKey.put(t.key,t);
            for(int i=0;i<ids.length();i++){Track t=byKey.get(ids.optString(i));if(t!=null)ordered.add(t);}
        }return ordered;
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
        ArrayList<Track> songs=songs(name);ArrayList<String> items=new ArrayList<String>();
        items.add("Añadir la canción seleccionada");items.add("Reproducir lista");items.add("Eliminar lista");
        for(Track t:songs)items.add(t.title);
        ui.skin.dialog().setTitle(name).setItems(items.toArray(new String[0]),(d,i)->{
            if(i==0){if(ui.e.track==null){ui.toast("Selecciona una canción en la biblioteca");return;}
                if(!songs.contains(ui.e.track)){lists.optJSONArray(name).put(ui.e.track.key);save();}edit(name);}
            else if(i==1){if(songs.isEmpty()){ui.toast("La lista está vacía");return;}
                active=name;if(mode==0)mode=1;save();ui.open(songs.get(0));}
            else if(i==2){ui.skin.dialog().setMessage("¿Eliminar la lista "+name+"?").setNegativeButton("Cancelar",null)
                .setPositiveButton("Eliminar",(dlg,n)->{lists.remove(name);if(name.equals(active))active="";save();}).show();}
            else {int index=i-3;Track t=songs.get(index);
                ui.skin.dialog().setTitle(t.title).setItems(new String[]{"Reproducir","Subir en la lista","Quitar de la lista"},(dlg,n)->{
                    if(n==0){active=name;save();ui.open(t);return;}
                    if(n==1 && index>0)Collections.swap(songs,index,index-1);if(n==2)songs.remove(index);
                    JSONArray ids=new JSONArray();for(Track item:songs)ids.put(item.key);
                    try{lists.put(name,ids);save();}catch(JSONException ignore){}edit(name);
                }).show();}
        }).show();
    }
}
