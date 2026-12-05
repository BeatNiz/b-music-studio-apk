package com.beatdocs.bmusic;

import android.media.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import org.billthefarmer.mididriver.MidiDriver;

/** The native Sonivox synthesizer is owned by one audio worker, including shutdown. */
final class MidiSound {
    final MidiStudio ui;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final AtomicInteger generation=new AtomicInteger();
    private final AudioManager manager;
    private final AudioFocusRequest focus;
    boolean playing;
    volatile int messages;
    MidiSound(MidiStudio ui){
        this.ui=ui;manager=ui.getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener(change->{if(change<0)ui.runOnUiThread(this::stop);}).build();
    }
    void stop(){
        generation.incrementAndGet();if(playing){playing=false;manager.abandonAudioFocusRequest(focus);ui.transport();}
    }
    void play(MidiDocument doc){
        stop();
        List<MidiDocument.Event> sequence=new ArrayList<>();
        for(List<MidiDocument.Event> tr:doc.tracks)sequence.addAll(tr);
        if(sequence.stream().noneMatch(e->(e.op>>4)==9&&e.b()>0)){ui.say("Añade una nota para escuchar.");return;}
        if(manager.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){ui.say("El audio está ocupado.");return;}
        final int id=generation.incrementAndGet(),ppq=doc.division;playing=true;messages=0;ui.transport();
        final boolean fluid=FluidBank.selected(ui);
        worker.execute(()->{
            MidiDriver driver=null;boolean[] started={false};String error=null;
            try{
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
                sequence.sort(Comparator.comparingInt(e->e.tick));
                if(id!=generation.get())return;
                if(fluid){
                    FluidBank.play(this,sequence,ppq,id);
                    return;
                }
                driver=MidiDriver.getInstance();driver.setOnMidiStartListener(()->started[0]=true);driver.start();
                if(!started[0])throw new IllegalStateException();driver.setVolume(85);
                int last=0,tempo=500000;double elapsed=0;long start=SystemClock.elapsedRealtimeNanos();
                for(MidiDocument.Event e:sequence){
                    elapsed+=(e.tick-last)*(double)tempo*1000/ppq;last=e.tick;
                    long remaining;
                    while(id==generation.get()&&(remaining=(long)elapsed-(SystemClock.elapsedRealtimeNanos()-start))>0)
                        LockSupport.parkNanos(Math.min(remaining,30000000));
                    if(id!=generation.get())return;
                    if(e.isMeta(81))tempo=e.tempo();
                    else if(e.op<240){if(!driver.write(e.message()))throw new IllegalStateException();messages++;}
                }
                for(int i=0;i<10&&id==generation.get();i++)SystemClock.sleep(25);
            }catch(RuntimeException|LinkageError fail){android.util.Log.e("BMS-MIDI","Reproducción MIDI",fail);error="El sintetizador no pudo reproducir esta pista.";}
            finally{
                if(driver!=null){if(started[0])driver.stop();driver.setOnMidiStartListener(null);}
                final String feedback=error;
                ui.runOnUiThread(()->{if(id==generation.get()){stop();if(feedback!=null)ui.say(feedback);}});
            }
        });
    }
    void close(){stop();worker.shutdown();}
}
