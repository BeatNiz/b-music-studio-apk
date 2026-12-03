package com.beatdocs.bmusic;

import android.content.*;
import android.net.Uri;
import java.io.File;
import java.util.*;

final class Versions {
    static final String GROUP="versions.group.", PRIMARY="versions.primary.";
    final Studio ui;
    final Map<String,List<Track>> rows=new LinkedHashMap<>();
    Versions(Studio ui){this.ui=ui;}
    static synchronized void link(SharedPreferences prefs,String original,String version){
        if(original.equals(version))return;
        String id=prefs.getString(GROUP+original,null);
        if(id!=null && id.equals(prefs.getString(GROUP+version,null)))return;
        SharedPreferences.Editor edit=prefs.edit();
        if(id==null){id=UUID.randomUUID().toString();edit.putString(GROUP+original,id).putBoolean(PRIMARY+original,true);}
        edit.putString(GROUP+version,id).remove(PRIMARY+version).apply();
    }
    static void saved(Context context,String original,File output){
        link(context.getSharedPreferences("practice",0),original,Uri.fromFile(output).toString());
    }
    String id(Track t){return ui.prefs.getString(GROUP+t.reference,t.reference);}
    void collapse(List<Track> tracks){
        rows.clear();
        for(Track t:tracks){
            List<Track> members=rows.computeIfAbsent(id(t),key->new ArrayList<>());
            if(ui.prefs.getBoolean(PRIMARY+t.reference,false))members.add(0,t);else members.add(t);
        }
        tracks.clear();for(List<Track> members:rows.values())tracks.add(members.get(0));
        // Associated documents live inside the version picker. The player list itself contains only audio.
        if(ui.karaoke.panel==null && !ui.onlySaved && ui.browser.category==0 && ui.browser.query.isEmpty()){
            addCompanions(ui.browser.documents);
            addCompanions(ui.browser.videos);
        }
    }
    private void addCompanions(List<Track> files){
        for(Track file:files){
            List<Track> members=rows.get(id(file));
            if(members!=null && !ui.prefs.getBoolean("hidden:"+file.reference,false))members.add(file);
        }
    }
    boolean contains(Track row,Track current){
        if(row.equals(current))return true;
        List<Track> members=rows.get(id(row));
        return current!=null && members!=null && members.contains(current);
    }
    int count(Track t){List<Track> members=rows.get(id(t));return members==null?1:members.size();}
    void open(Track t,boolean actions){
        List<Track> found=rows.get(id(t));
        if(found==null||found.size()<2){select(t,actions);return;}
        List<Track> members=new ArrayList<>(found);
        String[] names=new String[members.size()];
        for(int i=0;i<names.length;i++){
            Track member=members.get(i);
            names[i]=member.title+" · "+(ui.prefs.getBoolean(PRIMARY+member.reference,false)?"Original":member.categoryName());
        }
        ui.skin.dialog().setTitle("Versiones de "+t.title).setItems(names,(d,i)->select(members.get(i),actions)).setNegativeButton("Cerrar",null).show();
    }
    private void select(Track t,boolean actions){
        if(actions){
            if(t.video||t.document){
                ui.skin.dialog().setTitle(t.title).setItems(new String[]{"Opciones del archivo","Organizar versiones"},(d,i)->{
                    if(i==1)organize(t);else if(t.video)VideoStage.library(ui);else ui.browser.fileActions(t);
                }).show();
            }else ui.browser.tools.menu(t);
        }else if(t.video)VideoStage.play(ui,new File(t.uri.getPath()));
        else if(t.document)ui.browser.fileActions(t);
        else{
            if(ui.rehearsalList.isEmpty()){ui.queue.active="";ui.queue.save();}
            ui.openFromLibrary(t);
        }
    }
    void organize(Track t){
        List<Track> choices=new ArrayList<>();
        for(Track other:ui.tracks)if(!id(other).equals(id(t)))choices.add(other);
        String[] names=new String[choices.size()];
        for(int i=0;i<names.length;i++)names[i]=choices.get(i).title+" · "+choices.get(i).categoryName();
        StudioDialog.Builder box=ui.skin.dialog().setTitle("¿De qué canción es esta versión?").setNegativeButton("Cancelar",null);
        if(names.length>0)box.setItems(names,(d,n)->{link(ui.prefs,choices.get(n).reference,t.reference);ui.refresh();});
        else box.setMessage("No hay otra canción disponible para vincular.");
        if(ui.prefs.contains(GROUP+t.reference))box.setNeutralButton("Separar versión",(d,n)->{
            ui.prefs.edit().remove(GROUP+t.reference).remove(PRIMARY+t.reference).apply();ui.refresh();
        });
        box.show();
    }
}
