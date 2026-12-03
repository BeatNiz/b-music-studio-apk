package com.beatdocs.bmusic;

import android.content.SharedPreferences;
import android.media.audiofx.Equalizer;
import android.net.Uri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;

/** Each track follows a named curve, has a private curve, or uses the existing general EQ. */
final class EqProfiles {
    private static final String PROFILE="eq.profile.", SONG="eq.song.", ENABLED="eq.enabled.";
    private static final String LINK="@";
    private final SharedPreferences prefs;
    private final String song,enabled;
    EqProfiles(SharedPreferences prefs,Track track){
        this.prefs=prefs;song=SONG+track.reference;enabled=ENABLED+track.reference;
    }
    boolean associated(){return prefs.contains(song);}
    String name(){
        String value=prefs.getString(song,"");
        return value.startsWith(LINK)?value.substring(1):null;
    }
    ArrayList<String> names(){
        ArrayList<String> names=new ArrayList<>();
        for(String key:prefs.getAll().keySet())if(key.startsWith(PROFILE))names.add(Uri.decode(key.substring(PROFILE.length())));
        Collections.sort(names,String.CASE_INSENSITIVE_ORDER);return names;
    }
    boolean restore(Equalizer fx){
        String value=prefs.getString(song,null);
        if(value==null)return false;
        if(value.startsWith(LINK))value=prefs.getString(PROFILE+Uri.encode(value.substring(1)),null);
        ExportEqualizer snapshot=ExportEqualizer.deserialize(value);
        if(snapshot==null)return false;
        snapshot.applyTo(fx);fx.setEnabled(prefs.getBoolean(enabled,true));return true;
    }
    void save(String name,ExportEqualizer curve,boolean associate,boolean on){
        SharedPreferences.Editor edit=prefs.edit().putString(PROFILE+Uri.encode(name),curve.serialize());
        if(associate)edit.putString(song,LINK+name).putBoolean(enabled,on);
        edit.apply();
    }
    void use(String name,Equalizer fx){
        ExportEqualizer curve=ExportEqualizer.deserialize(prefs.getString(PROFILE+Uri.encode(name),null));
        if(curve==null)throw new IllegalStateException("Perfil no disponible");
        curve.applyTo(fx);fx.setEnabled(true);
        prefs.edit().putString(song,LINK+name).putBoolean(enabled,true).apply();
    }
    void own(Equalizer fx,boolean on){
        ExportEqualizer curve=ExportEqualizer.capture(fx);
        if(curve==null)throw new IllegalStateException("Curva no disponible");
        prefs.edit().putString(song,curve.serialize()).putBoolean(enabled,on).apply();
    }
    void enabled(boolean on){prefs.edit().putBoolean(enabled,on).apply();}
    void clear(){prefs.edit().remove(song).remove(enabled).apply();}
    void delete(String name){
        String key=PROFILE+Uri.encode(name),curve=prefs.getString(key,null);
        if(curve==null)return;
        SharedPreferences.Editor edit=prefs.edit().remove(key);
        for(Map.Entry<String,?> e:prefs.getAll().entrySet()){
            if(e.getKey().startsWith(SONG) && (LINK+name).equals(e.getValue()))edit.putString(e.getKey(),curve);
        }
        edit.apply();
    }
}
