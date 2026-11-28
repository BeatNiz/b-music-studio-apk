package com.beatdocs.bmusic;

import android.media.*;
import java.io.*;
import java.util.UUID;

/** Render demanding speeds once, then use the device's PCM player and native seeks. */
final class CachedPractice {
    final Engine engine;
    File saved;
    TempoStream job;
    MediaPlayer player;
    boolean ready,seeking;
    CachedPractice(Engine e){
        engine=e;File dir=directory();
        if(dir!=null){File[] old=dir.listFiles();if(old!=null)for(File f:old)
            if(f.getName().endsWith(".partial") || f.getName().endsWith(".wav"))f.delete();}
    }
    File directory(){
        File base=engine.context.getExternalCacheDir();
        return base==null?null:new File(base,"prepared-audio");
    }
    int position(){return ready?Math.min(engine.duration(),(int)((long)player.getCurrentPosition()*engine.speed/100L)):engine.cursor;}
    void seek(int sourceMs){if(ready){seeking=true;player.seekTo((int)(sourceMs*100L/engine.speed));}}
    void play(){
        if(ready){player.start();return;}
        if(job!=null || player!=null)return;
        File dir=directory();
        if(dir==null){failed("Almacenamiento temporal no disponible");return;}
        File target=new File(dir,UUID.randomUUID().toString()+".wav");
        job=new TempoStream(engine.context,engine.track,engine.speed,engine.semitones,engine.cents,0,0,(finished,error)->{
            if(job!=finished){if(finished.savedFile!=null)finished.savedFile.delete();return;}
            job=null;if(error!=null){failed(error);return;}
            saved=finished.savedFile;
            try{
                final MediaPlayer m=new MediaPlayer();player=m;
                m.setAudioSessionId(engine.player.getAudioSessionId());
                m.setAudioStreamType(AudioManager.STREAM_MUSIC);m.setDataSource(saved.toString());
                m.setOnSeekCompleteListener(p->{if(player==p){seeking=false;engine.listener.clockChanged();}});
                m.setOnPreparedListener(p->{if(player!=p)return;ready=true;seek(engine.cursor);
                    if(engine.playing)p.start();android.util.Log.i("BMusic","prepared_cache tempo="+engine.speed+" bytes="+saved.length());engine.listener.changed();});
                m.setOnCompletionListener(p->{if(player!=p)return;engine.playing=false;engine.cursor=0;
                    if(engine.repeatAB){seek(engine.a);engine.play();}else{seek(0);engine.listener.changed();engine.listener.completed();}});
                m.setOnErrorListener((p,what,extra)->{if(player==p)failed("No se pudo reproducir el WAV preparado");return true;});
                m.prepareAsync();
            }catch(Exception ex){failed("No se pudo abrir el audio preparado");}
        });
        job.cacheTarget=target;job.exporting=true;job.start();
    }
    void failed(String msg){clear();engine.playing=false;engine.listener.error(msg);}
    void pause(){
        if(job!=null){job.cancel();job=null;}
        if(ready && player.isPlaying()){engine.cursor=position();player.pause();}
    }
    void clear(){
        if(job!=null){job.cancel();job=null;}
        ready=false;seeking=false;if(player!=null){player.release();player=null;}
        if(saved!=null){saved.delete();saved=null;}
    }
}
