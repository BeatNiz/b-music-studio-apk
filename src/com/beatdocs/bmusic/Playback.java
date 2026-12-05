package com.beatdocs.bmusic;

import android.content.*;
import android.os.*;
import java.util.*;
import org.json.*;

/** One player for the UI, media buttons and foreground service. */
final class Playback implements Engine.Listener {
    static Playback shared;
    final Context app;
    final Engine engine;
    final SongMetronome beat;
    final SharedPreferences prefs;
    Studio screen;
    final Handler h=new Handler();
    final ArrayList<Track> library=new ArrayList<Track>();
    final HashMap<String,Track> byReference=new HashMap<String,Track>();
    void setLibrary(List<Track> tracks){
        library.clear();library.addAll(tracks);
        byReference.clear();
        for(Track t:tracks){byReference.put(t.key,t);byReference.put(t.reference,t);}
    }
    ArrayList<Track> available(JSONArray references){
        ArrayList<Track> tracks=new ArrayList<Track>();
        if(references!=null)for(int i=0;i<references.length();i++){
            Track t=byReference.get(references.optString(i));
            if(t!=null)tracks.add(t);
        }
        return tracks;
    }
    boolean announced;
    long deadline;
    final Runnable sleep=new Runnable(){public void run(){deadline=0;engine.pause();if(screen!=null)screen.mixer.stop();}};
    void sleepAfter(int minutes){h.removeCallbacks(sleep);deadline=minutes==0?0:SystemClock.uptimeMillis()+minutes*60000L;
        if(minutes>0)h.postAtTime(sleep,deadline);}

    static Playback get(Context c){if(shared==null)shared=new Playback(c.getApplicationContext());return shared;}
    Playback(Context context){app=context;engine=new Engine(context,this);prefs=app.getSharedPreferences("practice",0);beat=new SongMetronome(engine,prefs);setLibrary(Collections.singletonList(Track.demo()));}
    final Runnable loop=new Runnable(){public void run(){if(engine.repeatAB&&engine.playing&&!engine.counting){engine.tick();scheduleLoop();}}};
    private void scheduleLoop(){
        h.removeCallbacks(loop);
        if(engine.playing&&engine.repeatAB&&!engine.counting){
            int remaining=engine.b-engine.pos();
            h.postDelayed(loop,Math.max(30,Math.min(500,remaining*100L/engine.speed)));
        }
    }
    public int beatVolume(){return beat.volume();}
    public int beatTempo(){return beat.map==null?beat.bpm:beat.map.tempoAt(engine.repeatAB?engine.a:engine.pos());}
    private LastRehearsal restoring;
    private boolean loading;
    private final Runnable checkpoint=new Runnable(){public void run(){
        if(!engine.playing)return;
        remember();
        h.postDelayed(this,15000);
    }};
    void remember(){
        if(loading)return;
        LastRehearsal.save(prefs,engine);
        if(screen!=null && screen.desk.resumeRehearsal.getVisibility()==android.view.View.VISIBLE)screen.showLast();
    }
    void open(Track t,boolean startPlaying){open(t,startPlaying,null);}
    void open(Track t,boolean startPlaying,LastRehearsal last){
        restoring=last;
        loading=true;
        beat.load(t);
        engine.open(t,last==null?prefs.getInt("A"+t.key,0):last.a,last==null?prefs.getInt("B"+t.key,0):last.b,startPlaying);
        if(screen!=null)screen.displayTrack(t);
        if(announced&&!startPlaying)changed();
    }
    public void ready(){
        String key=engine.track.key;
        LastRehearsal last=restoring;
        engine.setTransform(last==null?prefs.getInt("speed"+key,100):last.speed,
            last==null?prefs.getInt("tone"+key,0):last.tone,last==null?prefs.getInt("fine"+key,0):last.fine);
        if(engine.eq!=null)try{
            if(!new EqProfiles(prefs,engine.track).restore(engine.eq))EqualizerPanel.restore(engine.eq,prefs);
        }catch(RuntimeException unavailable){}
        if(last!=null){
            engine.countBeforeLoop=last.countIn;
            engine.repeatAB=last.repeat && engine.b>engine.a;
            engine.seek(last.section?engine.a:last.position);
        }
        restoring=null;
        loading=false;
        if(screen!=null)screen.ready();
    }
    public void clockChanged(){beat.resync();scheduleLoop();if(!engine.playing && !engine.seeking)remember();}
    public void changed(){
        remember();
        h.removeCallbacks(checkpoint);
        if(engine.playing)h.postDelayed(checkpoint,15000);
        beat.refresh();
        scheduleLoop();
        if(screen!=null)screen.changed();
        if(announced!=engine.playing){
            announced=engine.playing;Intent intent=new Intent(app,PlayerService.class);
            if(announced)app.startService(intent);else app.stopService(intent);
        }else if(announced&&PlayerService.active!=null)PlayerService.active.refresh();
    }
    public void error(String text){changed();if(screen!=null)screen.error(text);}
    public void completed(){if(screen!=null && screen.vocal.karaokeTake){screen.vocal.playbackEnded();return;}advance(false);}
    private List<Track> queueTracks(){
        String name=prefs.getString("queue","");
        if(name.isEmpty())return library;
        try{return available(new JSONObject(prefs.getString("playlists","{}")).optJSONArray(name));}
        catch(JSONException invalid){return Collections.emptyList();}
    }
    private List<Track> manualQueue(){
        List<Track> tracks=queueTracks();
        return engine.track==null || tracks.contains(engine.track)?tracks:library;
    }
    boolean canChangeTrack(){
        List<Track> tracks=manualQueue();
        return !tracks.isEmpty() && (tracks.size()>1 || !tracks.contains(engine.track));
    }
    void changeTrack(int direction){
        List<Track> tracks=manualQueue();int count=tracks.size();
        if(count==0)return;
        int index=tracks.indexOf(engine.track);
        if(count==1 && index==0)return;
        int target=index<0?(direction>0?0:count-1):Math.floorMod(index+direction,count);
        open(tracks.get(target),engine.playing || (!engine.prepared && engine.autoStart));
    }
    void advance(boolean manual){
        Track current=engine.track;if(current==null)return;
        int mode=prefs.getInt("order",0);
        if(!manual&&mode==0)return;
        if(!manual&&mode==2){engine.seek(0);engine.play();return;}
        List<Track> items=queueTracks();
        if(items.isEmpty())return;int at=items.indexOf(current);if(at<0)return;
        int n=items.size();int next=mode==4&&n>1?(at+1+new Random().nextInt(n-1))%n:at+1;
        if(!manual&&next==n&&mode==1)return;open(items.get(next%n),true);
    }
}
