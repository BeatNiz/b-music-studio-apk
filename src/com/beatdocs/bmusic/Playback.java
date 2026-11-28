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
    final Runnable loop=new Runnable(){public void run(){if(engine.repeatAB&&engine.playing){engine.tick();h.postDelayed(this,60);}}};
    void open(Track t,boolean startPlaying){
        beat.load(t);
        engine.open(t,prefs.getInt("A"+t.key,0),prefs.getInt("B"+t.key,0),startPlaying);
        if(screen!=null)screen.displayTrack(t);
        if(announced&&!startPlaying)changed();
    }
    public void ready(){
        String key=engine.track.key;
        engine.setTransform(prefs.getInt("speed"+key,100),prefs.getInt("tone"+key,0),prefs.getInt("fine"+key,0));
        int eq=prefs.getInt("eq",-1);
        if(engine.eq!=null)try{
            if(eq==-2)Studio.restoreBands(engine.eq,prefs);
            else if(eq>=0&&eq<engine.eq.getNumberOfPresets()){engine.eq.usePreset((short)eq);engine.eq.setEnabled(true);}
        }catch(RuntimeException ignored){}
        if(screen!=null)screen.ready();
    }
    public void clockChanged(){beat.resync();}
    public void changed(){
        beat.refresh();
        h.removeCallbacks(loop);if(engine.playing&&engine.repeatAB)h.postDelayed(loop,60);
        if(screen!=null)screen.changed();
        if(announced!=engine.playing){
            announced=engine.playing;Intent intent=new Intent(app,PlayerService.class);
            if(announced)app.startService(intent);else app.stopService(intent);
        }else if(announced&&PlayerService.active!=null)PlayerService.active.refresh();
    }
    public void error(String text){changed();if(screen!=null)screen.error(text);}
    public void completed(){advance(false);}
    void advance(boolean manual){
        Track current=engine.track;if(current==null)return;
        int mode=prefs.getInt("order",0);
        if(!manual&&mode==0)return;
        if(!manual&&mode==2){engine.seek(0);engine.play();return;}
        List<Track> items=library;String active=prefs.getString("queue","");
        if(active.length()>0){
            try{items=available(new JSONObject(prefs.getString("playlists","{}")).optJSONArray(active));}
            catch(JSONException ignored){return;}
        }
        if(items.isEmpty())return;int at=items.indexOf(current);if(at<0)return;
        int n=items.size();int next=mode==4&&n>1?(at+1+new Random().nextInt(n-1))%n:at+1;
        if(!manual&&next==n&&mode==1)return;open(items.get(next%n),true);
    }
}
