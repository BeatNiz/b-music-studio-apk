package com.beatdocs.bmusic;

import android.content.Context;
import android.media.*;
import android.os.*;
import android.view.Surface;
import org.json.*;

/** All player operations and range opens run off the activity thread. */
final class RoomPlayback {
    final AccountSession session;final int count;final AudioManager audio;
    final HandlerThread thread=new HandlerThread("BMS pantalla");final Handler work;
    final java.util.function.Consumer<JSONObject> state;
    private final AudioManager.OnAudioFocusChangeListener focus;
    private final AudioAttributes attributes=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private final AudioFocusRequest request;
    private MediaPlayer player;private ProjectedLibrary.RemoteAudio source;private Surface display;
    private boolean ready,wantsPlay,hasFocus;private int current=-1,waitingAt=-1;
    private final Runnable tick=new Runnable(){public void run(){report("");work.postDelayed(this,1000);}};
    RoomPlayback(Context ctx,AccountSession session,int count,java.util.function.Consumer<JSONObject> state){
        this.session=session;this.count=count;this.state=state;audio=ctx.getSystemService(AudioManager.class);thread.start();work=new Handler(thread.getLooper());
        focus=change->{if(change<0){hasFocus=false;command("pause",0);}};
        request=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes).setOnAudioFocusChangeListener(focus,work).build();work.post(tick);
    }
    void surface(Surface view){work.post(()->{display=view;if(player!=null)try{player.setSurface(view);}catch(RuntimeException ignored){}});}
    void command(String op,int value){work.post(()->{
        try{
            if("select".equals(op)){if(value>=0&&value<count)load(value);return;}
            if(player==null)return;
            if("pause".equals(op)){wantsPlay=false;if(ready&&player.isPlaying())player.pause();}
            if("play".equals(op)){wantsPlay=true;if(ready)start();}
            if("seek".equals(op)){if(ready)player.seekTo(Math.max(0,Math.min(value,player.getDuration())),MediaPlayer.SEEK_CLOSEST);else waitingAt=value;}
            report("");
        }catch(Exception e){fail(e.getMessage());}
    });}
    private void start(){
        if(!hasFocus)hasFocus=audio.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        if(hasFocus)player.start();else{wantsPlay=false;report("No se pudo obtener la salida de audio.");}
    }
    private void load(int id)throws Exception{
        releasePlayer();current=id;wantsPlay=true;report("");
        source=session.source(id);MediaPlayer next=new MediaPlayer();player=next;
        next.setAudioAttributes(attributes);next.setSurface(display);
        next.setOnPreparedListener(p->{if(p!=player)return;try{ready=true;if(waitingAt>=0)p.seekTo(waitingAt);if(wantsPlay)start();report("");}catch(RuntimeException e){fail(e.getMessage());}});
        next.setOnCompletionListener(p->{if(p==player){wantsPlay=false;report("");}});
        next.setOnErrorListener((p,what,extra)->{if(p==player)fail("No se pudo reproducir esta pista en el receptor.");return true;});
        next.setDataSource(source);next.prepareAsync();
    }
    private void fail(String error){releasePlayer();report(error==null?"No se pudo abrir la pista.":error);}
    private void report(String error){
        try{
            JSONObject msg=AccountSession.packet("state",current).put("ready",ready).put("playing",ready&&player.isPlaying())
                .put("position",ready?player.getCurrentPosition():0).put("duration",ready?player.getDuration():0);
            if(!error.isEmpty())msg.put("error",error);state.accept(msg);session.send(msg);
        }catch(JSONException|IllegalStateException ignored){}
    }
    private void releasePlayer(){
        ready=false;waitingAt=-1;wantsPlay=false;
        if(source!=null){source.close();source=null;}
        if(player!=null){MediaPlayer last=player;player=null;last.setOnErrorListener(null);last.release();}
    }
    void close(){work.removeCallbacksAndMessages(null);work.post(()->{releasePlayer();audio.abandonAudioFocusRequest(request);thread.quitSafely();});}
}
