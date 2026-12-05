package com.beatdocs.bmusic;

import android.content.SharedPreferences;

/** Only the most recent rehearsal is retained, independently of playlists. */
final class LastRehearsal {
    final String reference,title;
    final int a,b,speed,position,tone,fine;
    final boolean repeat,section,countIn;

    LastRehearsal(SharedPreferences prefs){
        reference=prefs.getString("last.track","");
        title=prefs.getString("last.title","");
        a=prefs.getInt("last.a",0);
        b=prefs.getInt("last.b",0);
        speed=prefs.getInt("last.speed",100);
        tone=prefs.getInt("last.tone",0);
        fine=prefs.getInt("last.fine",0);
        countIn=prefs.getBoolean("last.countIn",false);
        position=prefs.getInt("last.position",0);
        repeat=prefs.getBoolean("last.repeat",false);
        section=prefs.getBoolean("last.section",false);
    }

    static void save(SharedPreferences prefs,Engine e){
        if(!e.prepared || e.track==null || e.seeking)return;
        boolean section=e.a>0 || e.b<e.duration() || e.repeatAB;
        prefs.edit().putString("last.track",e.track.reference).putString("last.title",e.track.title)
            .putInt("last.a",e.a).putInt("last.b",e.b).putInt("last.speed",e.speed)
            .putInt("last.position",e.pos()).putBoolean("last.repeat",e.repeatAB)
            .putBoolean("last.section",section).putBoolean("last.countIn",e.countBeforeLoop)
            .putInt("last.tone",e.semitones).putInt("last.fine",e.cents).apply();
    }

    String label(){
        String location=section?Studio.time(a)+"–"+Studio.time(b):Studio.time(position);
        return "Continuar "+title+" · "+location+" · "+speed+" %";
    }
}
