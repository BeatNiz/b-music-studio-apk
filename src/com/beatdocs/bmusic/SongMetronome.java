package com.beatdocs.bmusic;

import android.content.SharedPreferences;
import android.os.Handler;

/** Carries the beat grid with the player, including playback without an activity. */
final class SongMetronome implements Runnable {
    final Engine engine;
    final SharedPreferences prefs;
    final Handler handler=new Handler();
    int bpm=96,anchor;
    boolean enabled,known;
    PulseMap map;
    private boolean scheduled,aligned;
    private long nextBeat;
    private double deadline;
    private long lastBeat=Long.MIN_VALUE;

    SongMetronome(Engine engine,SharedPreferences prefs){this.engine=engine;this.prefs=prefs;}
    void load(Track track){
        stop();
        bpm=Math.max(35,Math.min(240,prefs.getInt("bpm"+track.key,96)));
        map=PulseMap.decode(prefs.getString("beatMap"+track.key,""));
        anchor=prefs.getInt("beatOrigin"+track.key,0);
        known=prefs.contains("bpm"+track.key);
        enabled=known && prefs.getBoolean("clickOn"+track.key,false);
    }
    void setGrid(int tempo,int origin){
        map=null;bpm=tempo;anchor=origin;known=true;
        String key=engine.track.key;
        prefs.edit().remove("beatMap"+key).putInt("bpm"+key,bpm).putInt("beatOrigin"+key,anchor).apply();
        resync();
    }
    void setDetected(PulseMap pulses){
        map=pulses;bpm=map.bpm;anchor=map.times[0];known=true;
        String key=engine.track.key;
        prefs.edit().putString("beatMap"+key,map.encode()).putInt("bpm"+key,bpm).putInt("beatOrigin"+key,anchor).apply();
        resync();
    }
    void restore(boolean hasTempo,int tempo,int origin,boolean on,String marks){
        map=hasTempo?PulseMap.decode(marks):null;
        known=hasTempo;bpm=tempo;anchor=origin;enabled=hasTempo && on;
        String key=engine.track.key;
        SharedPreferences.Editor edit=prefs.edit().putBoolean("clickOn"+key,enabled);
        if(map!=null)edit.putString("beatMap"+key,marks);else edit.remove("beatMap"+key);
        if(known)edit.putInt("bpm"+key,bpm).putInt("beatOrigin"+key,anchor);
        else edit.remove("bpm"+key).remove("beatOrigin"+key);
        edit.apply();resync();
    }
    int volume(){return prefs.getInt("metronome.volume",55);}
    int division(){return prefs.getInt("metronome.division",1);}
    void sound(int volume,int division){
        prefs.edit().putInt("metronome.volume",volume).putInt("metronome.division",division).apply();
        stop();refresh();
    }
    void enable(boolean value){
        enabled=value;
        prefs.edit().putBoolean("clickOn"+engine.track.key,enabled).apply();
        resync();
    }
    private void stop(){
        handler.removeCallbacks(this);scheduled=false;aligned=false;lastBeat=Long.MIN_VALUE;
    }
    void resync(){
        handler.removeCallbacks(this);scheduled=false;aligned=false;lastBeat=Long.MIN_VALUE;
        refresh();
    }
    private void schedule(long delay){scheduled=true;handler.postDelayed(this,Math.max(1,delay));}
    void refresh(){
        if(!enabled || volume()==0 || !engine.playing || engine.counting || !engine.prepared){stop();return;}
        if(engine.phraseWaiting() || engine.seeking || (!engine.phraseMode && engine.useCache() && (!engine.cached.ready || engine.cached.seeking))){
            handler.removeCallbacks(this);scheduled=false;aligned=false;return;
        }
        if(!scheduled)schedule(1);
    }
    private void runMapped(int pos){
        int division=division();
        boolean entering=engine.repeatAB && engine.loopEntryPending;
        engine.loopEntryPending=false;
        if(!aligned || entering){
            int from=entering?engine.a:pos-Math.round(24*engine.speed/100f);
            if(engine.repeatAB)from=Math.max(from,engine.a);
            nextBeat=map.firstAt(from,division);
            aligned=true;
        }
        int size=map.size(division);
        if(nextBeat>=size)return;
        int target=map.position((int)nextBeat,division);
        if(engine.repeatAB && target>=engine.b)return;
        long delay=Math.round((target-pos)*100.0/engine.speed);
        if(delay>8){schedule(Math.min(120,delay));return;}
        if(delay>=-85 || (entering && target==engine.a)){
            boolean sounded=engine.click(volume());
            if(android.util.Log.isLoggable("BMusicBeat",android.util.Log.DEBUG))
                android.util.Log.d("BMusicBeat","mark="+target+" pos="+pos+" tone="+sounded);
        }
        do{nextBeat++;}while(nextBeat<size && map.position((int)nextBeat,division)<=Math.max(pos,target));
        if(nextBeat<size)schedule(1);
    }
    public void run(){
        scheduled=false;
        int pos=engine.stream==null?engine.pos():engine.stream.audiblePosition();
        if(pos<0){schedule(20);return;}
        if(map!=null){runMapped(pos);return;}
        long now=android.os.SystemClock.uptimeMillis();
        double sourcePeriod=60000.0/bpm/division(),period=sourcePeriod*100/engine.speed;
        double index=(pos-anchor)/sourcePeriod;
        boolean entering=engine.repeatAB && engine.loopEntryPending;
        engine.loopEntryPending=false;
        if(entering || !aligned || now-deadline>period/2){
            nextBeat=(long)Math.ceil(index-24/period);
            if(engine.repeatAB){
                // A belongs to the phrase, even if the first audio position arrives late.
                long first=(long)Math.ceil((engine.a-anchor-.5)/sourcePeriod);
                if(entering && pos<=anchor+(first+.5)*sourcePeriod)nextBeat=first;
                else nextBeat=Math.max(first,nextBeat);
            }
            deadline=now+Math.max(0,(nextBeat-index)*period);
            aligned=true;
        }
        // B is exclusive. The seek callback schedules the next pass from A.
        if(engine.repeatAB && Math.round(anchor+nextBeat*sourcePeriod)>=engine.b)return;
        if(deadline-now>3){schedule(Math.round(deadline-now));return;}
        if(engine.repeatAB){
            // After a Bluetooth restart the media clock can initially stand still.
            // Wait for the audio to reach this beat before emitting its click.
            double remaining=(nextBeat-index)*period;
            if(remaining>12){deadline=now+Math.min(30,remaining);schedule(Math.round(deadline-now));return;}
        }
        boolean sounded=engine.click(volume());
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
