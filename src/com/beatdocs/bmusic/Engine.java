package com.beatdocs.bmusic;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.media.audiofx.Equalizer;
import android.os.SystemClock;
import android.util.Log;
final class Engine implements AudioManager.OnAudioFocusChangeListener {
    interface Listener {void clockChanged(); void completed(); void ready(); void changed(); void error(String message);}
    final Context context; final Listener listener; final AudioManager audio;
    MediaPlayer player; Equalizer eq; boolean prepared,playing,seeking,repeatAB,autoStart;
    CachedPractice cached;boolean preferCache;
    TempoStream stream; int speed=100, semitones=0, cents=0, cursor;
    int a,b; long started,seekAt; Track track;
    Engine(Context c, Listener l){context=c;listener=l;audio=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);cached=new CachedPractice(this);}
    void open(Track t,int start,int end,boolean startPlaying){
        release(); preferCache=false;autoStart=startPlaying;speed=100;semitones=0;cents=0;cursor=0;track=t; a=start; b=end; started=SystemClock.elapsedRealtime();
        final MediaPlayer p=new MediaPlayer(); player=p;
        try{
            p.setAudioStreamType(AudioManager.STREAM_MUSIC);
            if(t.uri==null){AssetFileDescriptor f=context.getAssets().openFd("estudio.wav");try{p.setDataSource(f.getFileDescriptor(),f.getStartOffset(),f.getLength());}finally{f.close();}}
            else p.setDataSource(context,t.uri);
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener(){public void onPrepared(MediaPlayer m){
                if(m!=player)return; prepared=true;
                if(a<0 || a>=duration())a=0;if(b<=a || b>duration())b=duration();
                try{eq=new Equalizer(0,m.getAudioSessionId());}catch(RuntimeException unavailable){eq=null;}
                Log.i("BMusic","prepared source="+(track.uri==null?"demo":"library")+" ms="+(SystemClock.elapsedRealtime()-started));
                listener.ready();if(autoStart)play();if(!playing)listener.changed();
            }});
            p.setOnSeekCompleteListener(new MediaPlayer.OnSeekCompleteListener(){public void onSeekComplete(MediaPlayer m){
                if(m!=player)return;seeking=false;if(nativePlayback())listener.clockChanged();Log.i("BMusic","seek_ms="+(SystemClock.elapsedRealtime()-seekAt));
            }});
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener(){public void onCompletion(MediaPlayer m){
                if(m!=player)return;playing=false;if(repeatAB){seek(a);play();}else {listener.changed();listener.completed();}
            }});
            p.setOnErrorListener(new MediaPlayer.OnErrorListener(){public boolean onError(MediaPlayer m,int what,int extra){
                if(m==player){release();listener.error("No se pudo reproducir esta pista ("+what+", "+extra+").");}return true;
            }});
            p.prepareAsync();
        }catch(Exception e){release();listener.error("El archivo no está disponible o su formato no es compatible.");}
    }
    int duration(){return prepared?player.getDuration():0;}
    int pos(){return !prepared?0:nativePlayback()?player.getCurrentPosition():useCache()?cached.position():stream!=null?stream.position:cursor;}
    void stopStream(){if(stream!=null){cursor=stream.position;stream.cancel();stream=null;}}
    boolean useCache(){return speed>150 || preferCache;}
    boolean nativePlayback(){return speed==100 && semitones==0 && cents==0;}
    void setSpeed(int value){setTransform(value,semitones,cents);}
    void transpose(int steps){setTransform(speed,Math.max(-12,Math.min(12,steps)),cents);}
    void setTransform(int value,int steps,int fine){
        if(!prepared||(value==speed && steps==semitones && fine==cents))return;
        String mime=track.uri==null?"audio/wav":context.getContentResolver().getType(track.uri);
        if((value!=100 || steps!=0 || fine!=0) && track.uri!=null && mime!=null && !mime.contains("mpeg") && !mime.contains("mp3") && !mime.contains("wav")){
            listener.error("El cambio de tempo o tono admite MP3 y WAV PCM de 16 bits.");return;
        }
        boolean resume=playing;int at=pos();pause();cached.clear();preferCache=false;speed=value;semitones=steps;cents=fine;cursor=at;
        if(nativePlayback())seek(at);
        if(resume)play();else listener.changed();
    }
    void startStream(){
        stream=new TempoStream(context,track,speed,semitones,cents,cursor,player.getAudioSessionId(),(finished,err)->{
            if(stream!=finished)return;
            stream=null;
            if(finished.needsCache){
                cursor=finished.position;preferCache=true;cached.play();listener.changed();return;
            }
            playing=false;
            if(err!=null){cursor=finished.position;listener.error(err);return;}
            cursor=0;if(repeatAB){cursor=a;play();}else {listener.changed();listener.completed();}
        });stream.start();
    }
    void play(){
        if(!prepared||playing||audio.requestAudioFocus(this,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)return;
        playing=true;
        if(nativePlayback())player.start();else if(useCache())cached.play();else startStream();
        listener.changed();
    }
    void pause(){
        if(!prepared)autoStart=false;
        if(playing){Log.i("BMusic","pause pitch="+semitones+" tempo="+speed+" position="+pos());if(nativePlayback())player.pause();else if(useCache())cached.pause();else stopStream();playing=false;listener.changed();}
    }
    void seek(int ms){
        if(!prepared)return;int target=Math.max(0,Math.min(duration(),ms));
        if(nativePlayback()){seekAt=SystemClock.elapsedRealtime();seeking=true;player.seekTo(target);}
        else if(useCache()){cursor=target;cached.seek(target);}
        else {stopStream();cursor=target;if(playing)startStream();}
        listener.clockChanged();
    }
    void tick(){if(playing&&(!useCache()||cached.ready)&&repeatAB&&!seeking&&pos()>=b){Log.i("BMusic","loop boundary_ms="+pos()+" B="+b);seek(a);}}
    public void onAudioFocusChange(int change){if(change<0)pause();}
    void release(){cached.clear();stopStream();prepared=false;playing=false;seeking=false;repeatAB=false;if(eq!=null){eq.release();eq=null;}if(player!=null){player.release();player=null;}audio.abandonAudioFocus(this);}
}
