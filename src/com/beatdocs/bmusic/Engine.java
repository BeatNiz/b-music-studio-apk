package com.beatdocs.bmusic;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.media.audiofx.Equalizer;
import android.os.SystemClock;
import android.util.Log;
final class Engine implements AudioManager.OnAudioFocusChangeListener {
    interface Listener {int beatTempo(); int beatVolume(); void clockChanged(); void completed(); void ready(); void changed(); void error(String message);}
    final Context context; final Listener listener; final AudioManager audio;
    MediaPlayer player; Equalizer eq; boolean prepared,playing,seeking,repeatAB,autoStart;
    CachedPractice cached;boolean preferCache;
    TempoStream stream; int speed=100, semitones=0, cents=0, cursor;
    // While the phrase owns the output, the full-song player stays parked.
    boolean phraseMode;
    private boolean phraseUnavailable;
    TempoStream phrase;
    private long reportedLap;
    int a,b; long started,seekAt,loopClockStart=-1; Track track;
    boolean countBeforeLoop, counting, loopEntryPending;
    final android.os.Handler countHandler=new android.os.Handler();
    private SoundPool clickPool;
    private int clickSample;
    private boolean clickReady;
    private void prepareClick(){
        clickPool=new SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).build();
        clickPool.setOnLoadCompleteListener((pool,id,status)->{
            if(pool==clickPool && id==clickSample)clickReady=status==0;
        });
        clickSample=clickPool.load(context,R.raw.practice_click,1);
    }
    boolean click(int volume){
        if(volume<=0 || !clickReady)return false;
        float gain=Math.min(100,volume)/100f;
        return clickPool.play(clickSample,gain,gain,1,0,1f)!=0;
    }
    int pulsesLeft;
    long pulseInterval,nextPulse;
    final Runnable countPulse=new Runnable(){public void run(){
        if(!counting)return;
        if(pulsesLeft==0){finishCount();return;}
        click(listener.beatVolume());
        pulsesLeft--;
        nextPulse+=pulseInterval;
        countHandler.postAtTime(this,nextPulse);
    }};
    Engine(Context c, Listener l){context=c;listener=l;audio=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);cached=new CachedPractice(this);}
    void open(Track t,int start,int end,boolean startPlaying){
        release(); prepareClick(); preferCache=false;autoStart=startPlaying;speed=100;semitones=0;cents=0;cursor=0;track=t; a=start; b=end; started=SystemClock.elapsedRealtime();
        final MediaPlayer p=new MediaPlayer(); player=p;
        try{
            p.setAudioStreamType(AudioManager.STREAM_MUSIC);
            if(t.uri==null){AssetFileDescriptor f=context.getAssets().openFd(Track.DEMO_ASSET);try{p.setDataSource(f.getFileDescriptor(),f.getStartOffset(),f.getLength());}finally{f.close();}}
            else p.setDataSource(context,t.uri);
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener(){public void onPrepared(MediaPlayer m){
                if(m!=player)return; prepared=true;
                if(a<0 || a>=duration())a=0;if(b<=a || b>duration())b=duration();
                try{eq=new Equalizer(0,m.getAudioSessionId());}catch(RuntimeException unavailable){eq=null;}
                Log.i("BMusic","prepared source="+(track.uri==null?"demo":"library")+" ms="+(SystemClock.elapsedRealtime()-started));
                listener.ready();if(autoStart)play();if(!playing)listener.changed();
            }});
            p.setOnSeekCompleteListener(new MediaPlayer.OnSeekCompleteListener(){public void onSeekComplete(MediaPlayer m){
                if(m!=player || phraseMode)return;seeking=false;
                if(nativePlayback()){
                    if(repeatAB && loopClockStart>=0 && !counting)loopClockStart=SystemClock.elapsedRealtime();
                    listener.clockChanged();
                }Log.i("BMusic","seek_ms="+(SystemClock.elapsedRealtime()-seekAt));
            }});
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener(){public void onCompletion(MediaPlayer m){
                if(m==player && !phraseMode && nativePlayback())completedOutput();
            }});
            p.setOnErrorListener(new MediaPlayer.OnErrorListener(){public boolean onError(MediaPlayer m,int what,int extra){
                if(m==player){release();listener.error("No se pudo reproducir esta pista ("+what+", "+extra+").");}return true;
            }});
            p.prepareAsync();
        }catch(Exception e){release();listener.error("El archivo no está disponible o su formato no es compatible.");}
    }
    int duration(){return prepared?player.getDuration():0;}
    int pos(){
        if(!prepared)return 0;
        if(phraseMode){
            int at=phrase==null?-1:phrase.audiblePosition();
            return at<0?cursor:at;
        }
        if(!nativePlayback())return useCache()?cached.position():stream!=null?stream.position:cursor;
        int position=player.getCurrentPosition();
        // Some routes transiently report the old position after seeking. The
        // source cannot have advanced faster than real time since restarting at A.
        if(repeatAB && loopClockStart>=0 && playing)
            return (int)Math.min(position,a+SystemClock.elapsedRealtime()-loopClockStart);
        return position;
    }
    void stopStream(){if(stream!=null){cursor=stream.position;stream.cancel();stream=null;}}
    boolean useCache(){return speed>150 || preferCache;}
    boolean nativePlayback(){return speed==100 && semitones==0 && cents==0;}
    void setSpeed(int value){setTransform(value,semitones,cents);}
    void transpose(int steps){setTransform(speed,Math.max(-12,Math.min(12,steps)),cents);}
    void setTransform(int value,int steps,int fine){
        if(!prepared||(value==speed && steps==semitones && fine==cents))return;
        String mime=track.uri==null?"audio/wav":context.getContentResolver().getType(track.uri);
        if((value!=100 || steps!=0 || fine!=0) && track.uri!=null && mime!=null && !mime.contains("mpeg") && !mime.contains("mp3") && !mime.contains("wav") && !(android.os.Build.VERSION.SDK_INT>=21 && (mime.contains("mp4") || mime.contains("m4a")))){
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
            if(err!=null){playing=false;cursor=finished.position;listener.error(err);return;}
            cursor=0;completedOutput();
        });stream.start();
    }
    void completedOutput(){
        if(!playing || counting)return;
        if(repeatAB){nextLap(true);return;}
        playing=false;listener.changed();listener.completed();
    }
    void startOutput(){
        if(phraseMode)startPhrase();else if(nativePlayback())player.start();else if(useCache())cached.play();else startStream();
    }
    void pauseOutput(){
        if(phraseMode)stopPhrase();else if(nativePlayback())player.pause();else if(useCache())cached.pause();else stopStream();
    }
    void clearCount(){
        counting=false;countHandler.removeCallbacks(countPulse);
    }
    void finishCount(){
        clearCount();
        if(!playing)return;
        if(fixedLoop() && !phraseMode){phraseMode=true;cursor=a;seeking=false;}
        if(repeatAB && nativePlayback())loopClockStart=SystemClock.elapsedRealtime();
        startOutput();listener.changed();
    }
    boolean phraseWaiting(){return phraseMode && (phrase==null || !phrase.started);}
    private boolean fixedLoop(){return repeatAB && !progressive && !countBeforeLoop && !phraseUnavailable;}
    private void startPhrase(){
        reportedLap=0;
        TempoStream job=new TempoStream(context,track,speed,semitones,cents,a,player.getAudioSessionId(),(finished,error)->{
            if(phrase!=finished)return;
            // Keep Android's original transport available for sources a PCM decoder cannot open.
            int at=finished.started?finished.position:cursor;
            stopPhrase();phraseUnavailable=true;phraseMode=false;playing=false;
            Log.w("BMusic","Bucle PCM no disponible: "+error);
            seek(at);play();
        });
        job.endMs=b;job.phrase=new PhraseAudio(cursor);
        job.outputStarted=()->{if(phrase==job)listener.clockChanged();};
        phrase=job;job.start();
    }
    private void stopPhrase(){
        if(phrase!=null){cursor=pos();phrase.cancel();phrase=null;}
    }
    boolean progressive;
    int laps,increment;
    org.json.JSONArray routine;
    int routineStep,routineLap;
    void startRoutine(org.json.JSONArray steps){
        if(!prepared||steps.length()==0)return;
        for(int i=0;i<steps.length();i++){
            org.json.JSONObject s=steps.optJSONObject(i);
            if(s==null||s.optInt("a",-1)<0||s.optInt("b")>duration()||s.optInt("b")-s.optInt("a")<250||
                    s.optInt("speed")<25||s.optInt("speed")>250||s.optInt("reps")<1||s.optInt("reps")>99||
                    s.optInt("rise")<0||s.optInt("rise")>50||Math.abs(s.optInt("tone"))>12||Math.abs(s.optInt("fine"))>99){
                listener.error("Revisa los límites y la velocidad de las secciones.");return;
            }
        }
        pause();exitLoop();
        try{routine=new org.json.JSONArray(steps.toString());}catch(org.json.JSONException invalid){return;}
        routineStep=0;routineLap=0;runSection();
    }
    private void runSection(){
        org.json.JSONObject s=routine.optJSONObject(routineStep);
        pause();repeatAB=false;if(phraseMode)seek(pos());
        int base=s.optInt("speed");
        int speedNow=base>=100?base:Math.min(100,base+routineLap*s.optInt("rise"));
        setTransform(speedNow,s.optInt("tone"),s.optInt("fine"));
        if(speed!=speedNow||semitones!=s.optInt("tone")||cents!=s.optInt("fine")){exitLoop();return;}
        a=s.optInt("a");b=s.optInt("b");startLoop(false);if(!repeatAB)routine=null;
    }
    private boolean routineBoundary(){
        if(routine==null)return false;
        org.json.JSONObject s=routine.optJSONObject(routineStep);routineLap++;
        if(routineLap>=s.optInt("reps")){
            if(++routineStep>=routine.length()){int end=b;pause();exitLoop();seek(end);return true;}
            routineLap=0;runSection();return true;
        }
        if(s.optInt("rise")>0&&speed<100){runSection();return true;}
        return false;
    }
    String routineStatus(){
        if(routine==null||routineStep>=routine.length())return "";
        org.json.JSONObject s=routine.optJSONObject(routineStep);
        return s.optString("name")+" · sección "+(routineStep+1)+"/"+routine.length()+" · vuelta "+(routineLap+1)+"/"+s.optInt("reps");
    }
    void startProgressive(int initial,int step){
        if(!prepared || b-a<250){listener.error("Marca una sección de al menos un cuarto de segundo.");return;}
        pause();exitLoop();setSpeed(initial);
        if(speed!=initial)return;
        increment=step;laps=0;startLoop(true);
    }
    private void nextLap(boolean idle){
        if(routineBoundary())return;
        if(progressive && ++laps%2==0 && speed<100){
            if(!idle)pauseOutput();
            playing=false;
            setSpeed(Math.min(100,speed+increment));
            if(speed>=100)progressive=false;
            idle=true;
        }
        restartLoop(idle);
    }
    void startLoop(){routine=null;startLoop(false);}
    private void startLoop(boolean accelerate){
        if(!prepared)return;
        progressive=accelerate && speed<100;phraseUnavailable=false;
        repeatAB=true;
        if(!playing && audio.requestAudioFocus(this,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
            repeatAB=false;progressive=false;listener.error("Otra aplicación está usando el audio.");return;
        }
        boolean idle=!playing;
        playing=true;
        restartLoop(idle);
        if(!idle && !countBeforeLoop)listener.changed();
    }
    void exitLoop(){
        routine=null;
        progressive=false;
        repeatAB=false;
        if(phraseMode)seek(pos());
        if(counting)finishCount();else listener.changed();
    }
    private void restartLoop(boolean idle){
        // Change transports while stopped. A fixed loop keeps the same output on later passes.
        boolean restart=idle || countBeforeLoop || fixedLoop() || phraseMode;
        if(restart){if(!idle)pauseOutput();playing=false;}
        seek(a);
        loopEntryPending=true;
        if(nativePlayback())loopClockStart=SystemClock.elapsedRealtime();
        playing=true;
        if(countBeforeLoop){
            counting=true;pulsesLeft=4;nextPulse=SystemClock.uptimeMillis();
            pulseInterval=Math.round(6000000.0/(listener.beatTempo()*speed));
            countPulse.run();
        }else if(restart)startOutput();
        if(restart)listener.changed();
    }
    void play(){
        if(!prepared||playing||audio.requestAudioFocus(this,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)return;
        if(phraseMode){
            if(!fixedLoop())seek(cursor);
            else if(cursor<a || cursor>=b)cursor=a;
        }else if(fixedLoop()){
            int at=pos();
            if(at>=a)seek(at<b?at:a);
        }
        playing=true;
        startOutput();
        listener.changed();
    }
    void pause(){
        loopEntryPending=false;loopClockStart=-1;
        if(!prepared)autoStart=false;
        if(playing){Log.i("BMusic","pause pitch="+semitones+" tempo="+speed+" position="+pos());if(counting)clearCount();else pauseOutput();playing=false;listener.changed();}
    }
    void stopAtStart(){
        pause();
        if(repeatAB)exitLoop();
        seek(0);
    }
    void skipBy(int milliseconds){
        if(prepared)seek((int)Math.max(0,Math.min(duration(),(long)pos()+milliseconds)));
    }
    void seek(int ms){
        loopEntryPending=false;loopClockStart=-1;
        if(!prepared)return;boolean resumeCount=counting;if(resumeCount){clearCount();playing=false;}int target=Math.max(0,Math.min(duration(),ms));
        boolean wasPhrase=phraseMode;
        boolean inPhrase=fixedLoop() && target>=a && target<b;
        if(wasPhrase)stopPhrase();
        else if(inPhrase && playing)pauseOutput();
        phraseMode=inPhrase;
        if(inPhrase){
            cursor=target;seeking=false;
            if(playing)startPhrase();
        }
        else if(nativePlayback()){seekAt=SystemClock.elapsedRealtime();seeking=true;player.seekTo(target,MediaPlayer.SEEK_CLOSEST);if(wasPhrase && playing)player.start();}
        else if(useCache()){cursor=target;cached.seek(target);if(wasPhrase && playing)cached.play();}
        else {stopStream();cursor=target;if(playing)startStream();}
        if(resumeCount){playing=true;startOutput();listener.changed();}
        listener.clockChanged();
    }
    void tick(){
        if(phraseMode){
            if(!playing || phrase==null)return;
            if(phrase.startMs!=a || phrase.endMs!=b){
                int at=pos();seek(at>=a && at<b?at:a);return;
            }
            long lap=phrase.phraseLaps();
            if(lap>reportedLap){
                long delta=lap-reportedLap;reportedLap=lap;
                if(routine!=null){while(delta-->0)if(routineBoundary())return;listener.changed();}
                if(!fixedLoop()){nextLap(false);return;}
                loopEntryPending=true;listener.clockChanged();
            }
            return;
        }
        if(playing&&!counting&&(!useCache()||(cached.ready&&!cached.seeking))&&repeatAB&&!seeking&&pos()>=b){Log.i("BMusic","loop boundary_ms="+pos()+" B="+b);nextLap(false);}}
    public void onAudioFocusChange(int change){if(change<0)pause();}
    void release(){
        routine=null;
        stopPhrase();phraseMode=false;phraseUnavailable=false;progressive=false;
        clickReady=false;
        if(clickPool!=null){clickPool.release();clickPool=null;}
        loopEntryPending=false;loopClockStart=-1;clearCount();countBeforeLoop=false;cached.clear();stopStream();prepared=false;playing=false;seeking=false;repeatAB=false;if(eq!=null){eq.release();eq=null;}if(player!=null){player.release();player=null;}audio.abandonAudioFocus(this);}
}
