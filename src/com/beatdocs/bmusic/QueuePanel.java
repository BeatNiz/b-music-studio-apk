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
    void save(){ui.prefs.edit().putString("playlists",lists.toString()).putString("queue",active).putInt("order",mode).apply();if(ui.desk!=null)ui.desk.updateTrackArrows();}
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
    private void editSong(String name,Track t,int action){
        JSONArray ids=lists.optJSONArray(name);int index=indexOf(ids,t);
        if(index<0)return;
        ArrayList<String> all=new ArrayList<String>();
        for(int i=0;i<ids.length();i++)all.add(ids.optString(i));
        if(action==3)all.remove(index);
        else{
            int direction=action==1?-1:1;
            int previous=index+direction;
            while(previous>=0 && previous<all.size() && !ui.playback.byReference.containsKey(all.get(previous)))previous+=direction;
            if(previous<0||previous>=all.size())return;
            Collections.swap(all,previous,index);
        }
        try{lists.put(name,new JSONArray(all));save();}catch(JSONException invalid){throw new IllegalStateException(invalid);}
    }
    void organize(List<String> references){
        if(references.isEmpty())return;
        ArrayList<String> names=new ArrayList<>();
        for(Iterator<String> it=lists.keys();it.hasNext();)names.add(it.next());
        Collections.sort(names,String.CASE_INSENSITIVE_ORDER);names.add(0,"Crear una lista…");
        ui.skin.dialog().setTitle(references.size()==1?"Añadir pista a una lista":"Añadir "+references.size()+" pistas a una lista")
            .setItems(names.toArray(new String[0]),(d,i)->{
                if(i>0){append(names.get(i),references);return;}
                EditText input=new EditText(ui.skin.context);input.setSingleLine();input.setHint("Nombre de la lista");
                ui.skin.dialog().setTitle("Nueva lista").setView(input).setNegativeButton("Cancelar",null)
                    .setPositiveButton("Crear y añadir",(dialog,n)->{
                        String name=input.getText().toString().trim();
                        if(name.isEmpty()||lists.has(name)){ui.toast("Elige un nombre nuevo para la lista.");return;}
                        append(name,references);
                    }).show();
            }).show();
    }

    private void append(String name,List<String> references){
        JSONArray ids=lists.optJSONArray(name);
        if(ids==null)ids=new JSONArray();
        HashSet<String> present=new HashSet<>();
        for(int i=0;i<ids.length();i++){
            String id=ids.optString(i);Track track=ui.playback.byReference.get(id);
            present.add(track==null?id:track.reference);
        }
        int added=0;
        for(String ref:references)if(present.add(ref)){ids.put(ref);added++;}
        try{lists.put(name,ids);save();}catch(JSONException e){throw new IllegalStateException(e);}
        ui.toast(added==0?"Estas pistas ya están en «"+name+"».":"Añadidas a «"+name+"»: "+added);
    }

    void show(){
        ArrayList<String> names=new ArrayList<>();
        for(Iterator<String> it=lists.keys();it.hasNext();)names.add(it.next());
        Collections.sort(names,String.CASE_INSENSITIVE_ORDER);
        String[] orders={"Detener","Siguiente","Repetir canción","Repetir lista","Aleatorio"};
        StudioPanel header=new StudioPanel(ui);
        LinearLayout listsBox=header.section(header.left,"Mis listas",R.drawable.ic_queue);
        final StudioDialog[] home=new StudioDialog[1];
        Button create=header.action(listsBox,"Nueva lista",()->{
            home[0].dismiss();EditText input=new EditText(ui.skin.context);input.setSingleLine(true);input.setHint("Nombre de la lista");
            ui.skin.dialog().setTitle("Nueva lista").setView(input).setNegativeButton("Cancelar",(d,n)->show())
                .setPositiveButton("Crear",(d,n)->{String name=input.getText().toString().trim();
                    if(name.isEmpty()||lists.has(name)){ui.toast("Elige un nombre único");show();return;}
                    try{lists.put(name,new JSONArray());save();edit(name);}catch(JSONException invalid){throw new IllegalStateException(invalid);}
                }).show();
        });ui.skin.button(create,Skin.GOLD,0,Skin.INK,12);
        if(names.isEmpty())listsBox.addView(ui.label("Crea una lista para ensayar varias canciones en orden.",14,ui.skin.muted));
        LinearLayout playback=header.section(header.right,"Reproducción",R.drawable.media_play);
        header.action(playback,"Al terminar · "+orders[mode],()->{
            home[0].dismiss();ui.skin.dialog().setTitle("Al terminar una canción").setSingleChoiceItems(orders,mode,(d,n)->{mode=n;save();d.dismiss();show();}).show();
        });
        long minutes=Math.max(0,(ui.playback.deadline-SystemClock.uptimeMillis()+59999)/60000);
        header.action(playback,"Temporizador · "+(minutes==0?"Desactivado":minutes+" min"),()->{
            home[0].dismiss();ui.skin.dialog().setTitle("Temporizador").setItems(new String[]{"Desactivado","5 min","15 min","30 min","60 min"},(d,n)->{ui.playback.sleepAfter(new int[]{0,5,15,30,60}[n]);show();}).show();
        });
        String[] rows=new String[names.size()];
        for(int i=0;i<rows.length;i++){
            String name=names.get(i);int size=lists.optJSONArray(name).length();
            rows[i]=name+"  ·  "+size+(size==1?" pista":" pistas")+(name.equals(active)?"  ·  Activa":"");
        }
        home[0]=ui.skin.dialog().workspace(R.drawable.ic_queue).lesson(Lesson.LISTS).setTitle("Listas y reproducción")
            .listHeader(header).setItems(rows,(d,i)->edit(names.get(i))).create();
        home[0].show();
    }
    void edit(String name){edit(name,0,0);}
    void edit(String name,int first,int offset){
        JSONArray ids=lists.optJSONArray(name);
        ArrayList<Track> songs=ui.playback.available(ids);ArrayList<String> items=new ArrayList<String>();
        for(Track t:songs)items.add(t.title);
        int missing=ids.length()-songs.size();
        if(missing>0)items.add(missing==1?"1 pista no disponible":missing+" pistas no disponibles");
        StudioPanel header=new StudioPanel(ui);
        LinearLayout rehearsal=header.section(header.left,"Ensayar",R.drawable.media_play);
        LinearLayout manage=header.section(header.right,"Organizar",R.drawable.ic_queue);
        final StudioDialog[] page=new StudioDialog[1];
        Runnable origin=()->edit(name,page[0].firstRow,page[0].rowOffset);
        Button play=header.action(rehearsal,"Reproducir lista",()->{
            ArrayList<Track> available=ui.playback.available(lists.optJSONArray(name));
            if(available.isEmpty()){ui.toast("Elige al menos una pista disponible.");return;}
            page[0].dismiss();active=name;if(mode==0)mode=1;save();ui.openFromList(available.get(0),name,origin);
        });play.setEnabled(!songs.isEmpty());ui.skin.button(play,Skin.GOLD,0,Skin.INK,12);
        header.action(manage,"Añadir la canción seleccionada",()->{
            Track current=ui.e.track;if(current==null){ui.toast("Selecciona una canción en la biblioteca");return;}
            if(indexOf(ids,current)>=0){ui.toast("Esta canción ya está en la lista.");return;}
            ids.put(current.reference);save();page[0].dismiss();edit(name);
        });
        header.action(manage,"Eliminar lista",()->ui.skin.dialog().setMessage("¿Eliminar la lista "+name+"?").setNegativeButton("Cancelar",null)
            .setPositiveButton("Eliminar",(d,n)->{page[0].dismiss();lists.remove(name);if(name.equals(active))active="";save();show();}).show());
        if(songs.isEmpty())rehearsal.addView(ui.label(missing>0?"Las pistas volverán a estar disponibles cuando regresen a la biblioteca.":"Añade la canción seleccionada para empezar.",14,ui.skin.muted));
        page[0]=ui.skin.dialog().workspace(R.drawable.ic_queue).setTitle(name).listHeader(header).setItems(items.toArray(new String[0]),(d,i)->{
            if(i==songs.size()){ui.toast("Se conserva su lugar hasta que vuelvan a la biblioteca.");origin.run();return;}
            Track t=songs.get(i);
            ui.skin.dialog().setTitle(t.title).setItems(new String[]{"Reproducir","Subir en la lista","Bajar en la lista","Quitar de la lista"},(dlg,n)->{
                if(n==0){
                    Track available=ui.playback.byReference.get(t.reference);
                    if(available==null){ui.toast("La pista no está disponible.");origin.run();return;}
                    active=name;save();ui.openFromList(available,name,origin);return;
                }
                editSong(name,t,n);origin.run();
            }).show();
        }).create();page[0].show();page[0].scrollToRow(first,offset);
    }
}
