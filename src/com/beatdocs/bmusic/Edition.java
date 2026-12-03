package com.beatdocs.bmusic;

import android.net.Uri;
import android.media.MediaScannerConnection;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import org.json.*;

/** A replacement applies to the imported library copy, after a complete edit exists. */
final class Edition {
    final Track track;
    final File original;
    final long size,modified;
    Edition(Track track,File original){
        this.track=track;this.original=original;size=original.length();modified=original.lastModified();
    }
    static void choose(Studio ui,Track[] inputs,Consumer<Edition> action){
        ArrayList<Edition> targets=new ArrayList<>();
        HashSet<File> unique=new HashSet<>();
        for(Track t:inputs){
            if(t==null||t.uri==null)continue;
            Uri ref=Uri.parse(t.reference);
            if(!"file".equals(ref.getScheme()))continue;
            try{
                File f=new File(ref.getPath()).getCanonicalFile();
                if(f.isFile() && Track.managed(f) && unique.add(f))
                    targets.add(new Edition(t,f));
            }catch(IOException ignored){}
        }
        if(targets.isEmpty()){action.accept(null);return;}
        ArrayList<String> labels=new ArrayList<>();labels.add("Conservar original y guardar copia");
        for(Edition target:targets)labels.add("Reemplazar «"+target.original.getName()+"»");
        ui.skin.dialog().setTitle("Guardar edición").setItems(labels.toArray(new String[0]),(d,i)->{
            if(i==0){action.accept(null);return;}
            Edition selected=targets.get(i-1);
            ui.skin.dialog().setTitle("Reemplazar pista").setMessage("La versión editada ocupará el lugar de «"+selected.original.getName()+"» en tus listas. Podrás recuperar el audio anterior desde la papelera.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Reemplazar",(w,n)->action.accept(selected)).show();
        }).setNegativeButton("Cancelar",null).show();
    }
    void apply(Studio ui,File edited)throws IOException{
        synchronized(Edition.class){
            if(!edited.isFile()||edited.length()==0||!Track.managed(edited)||original.equals(edited.getCanonicalFile()))
                throw new IOException("La versión editada aún no está disponible.");
            if(!original.isFile()||size!=original.length()||modified!=original.lastModified())
                throw new IOException("La pista original cambió durante la edición.");
            new TrackTrash(Track.importDirectory()).move(original);
        }
        String ref=Uri.fromFile(edited).toString();
        ui.runOnUiThread(()->{
            updateLists(ui,track,ref);
            if(!ui.isFinishing() && ui.e.track!=null && matches(ui.e.track.reference))
                ui.open(new Track(edited.getName(),track.artist,Uri.fromFile(edited)),false);
            MediaScannerConnection.scanFile(ui.getApplicationContext(),new String[]{original.getPath(),edited.getPath()},null,(path,uri)->ui.runOnUiThread(()->{if(!ui.isFinishing())ui.browser.scan();}));
        });
    }
    static void updateLists(Studio ui,Track track,String ref){
            for(Iterator<String> it=ui.queue.lists.keys();it.hasNext();){
                JSONArray list=ui.queue.lists.optJSONArray(it.next());if(list==null)continue;
                for(int i=0;i<list.length();i++)if((track.reference.equals(list.optString(i))||track.key.equals(list.optString(i))))try{list.put(i,ref);}catch(JSONException impossible){throw new IllegalStateException(impossible);}
            }
            ui.queue.save();
            for(int i=0;i<2;i++)if((track.reference.equals(ui.prefs.getString("stem"+i,""))||track.key.equals(ui.prefs.getString("stem"+i,""))))ui.prefs.edit().putString("stem"+i,ref).apply();
    }
    private boolean matches(String id){return track.reference.equals(id)||track.key.equals(id);}
}
