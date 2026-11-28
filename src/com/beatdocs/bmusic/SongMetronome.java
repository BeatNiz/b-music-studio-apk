package com.beatdocs.bmusic;

import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;

/** Carries the beat grid with the player, including playback without an activity. */
final class SongMetronome implements Runnable {
    final Engine engine;
    final SharedPreferences prefs;
    final Handler handler=new Handler();
    ToneGenerator tone;
    int bpm=96,anchor;
    boolean enabled,known;
    private boolean scheduled,aligned;
    private long nextBeat;
    private double deadline;
    private long lastBeat=Long.MIN_VALUE;

    SongMetronome(Engine engine,SharedPreferences prefs){this.engine=engine;this.prefs=prefs;}
    void load(Track track){
        stop();
        bpm=Math.max(35,Math.min(240,prefs.getInt("bpm"+track.key,96)));
        anchor=prefs.getInt("beatOrigin"+track.key,0);
        known=track.uri==null || prefs.contains("bpm"+track.key);
        enabled=known && prefs.getBoolean("clickOn"+track.key,false);
    }
    void setGrid(int tempo,int origin){
        bpm=tempo;anchor=origin;known=true;
        String key=engine.track.key;
        prefs.edit().putInt("bpm"+key,bpm).putInt("beatOrigin"+key,anchor).apply();
        resync();
    }
    void enable(boolean value){
        enabled=value;
        prefs.edit().putBoolean("clickOn"+engine.track.key,enabled).apply();
        resync();
    }
    private void stop(){
        handler.removeCallbacks(this);scheduled=false;aligned=false;lastBeat=Long.MIN_VALUE;
        if(tone!=null){tone.release();tone=null;}
    }
    void resync(){
        handler.removeCallbacks(this);scheduled=false;aligned=false;lastBeat=Long.MIN_VALUE;
        refresh();
    }
    private void schedule(long delay){scheduled=true;handler.postDelayed(this,Math.max(1,delay));}
    void refresh(){
        if(!enabled || !engine.playing || !engine.prepared){stop();return;}
        if(engine.seeking || (engine.useCache() && (!engine.cached.ready || engine.cached.seeking))){
            handler.removeCallbacks(this);scheduled=false;aligned=false;return;
        }
        if(!scheduled)schedule(1);
    }
    public void run(){
        scheduled=false;
        if(tone==null)try{tone=new ToneGenerator(AudioManager.STREAM_MUSIC,55);}
        catch(RuntimeException unavailable){return;}
        int pos=engine.stream==null?engine.pos():engine.stream.audiblePosition();
        if(pos<0){schedule(20);return;}
        long now=android.os.SystemClock.uptimeMillis();
        double sourcePeriod=60000.0/bpm,period=sourcePeriod*100/engine.speed;
        double index=(pos-anchor)/sourcePeriod;
        if(!aligned || now-deadline>period/2){
            nextBeat=(long)Math.ceil(index-24/period);
            deadline=now+Math.max(0,(nextBeat-index)*period);
            aligned=true;
        }
        if(deadline-now>3){schedule(Math.round(deadline-now));return;}
        boolean sounded=tone.startTone(ToneGenerator.TONE_PROP_BEEP,28);
        if(android.util.Log.isLoggable("BMusicBeat",android.util.Log.DEBUG))
            android.util.Log.d("BMusicBeat","time="+now+" index="+nextBeat+" pos="+pos+" speed="+engine.speed+" tone="+sounded);
        lastBeat=nextBeat++;
        // Old MediaPlayers report position in jumps. Correct drift gently without
        // skipping a click at a slightly late position report.
        double offset=(lastBeat-index)*period;
        double correction=Math.max(-15,Math.min(15,offset*.25));
        deadline+=period+correction;
        schedule(Math.round(deadline-android.os.SystemClock.uptimeMillis()));
    }
}
